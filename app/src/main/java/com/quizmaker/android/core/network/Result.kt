package com.quizmaker.android.core.network

import android.util.Log
import com.posthog.PostHog
import com.quizmaker.android.core.alert.AlertBus
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString

/**
 * Wraps the outcome of a repository call so ViewModels never deal with raw
 * exceptions from the Supabase SDK directly.
 */
sealed class AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>()
    data class Error(val message: String, val throwable: Throwable? = null) : AppResult<Nothing>()
}

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) action(data)
    return this
}

inline fun <T> AppResult<T>.onError(action: (String) -> Unit): AppResult<T> {
    if (this is AppResult.Error) action(message)
    return this
}

/** Shown for every API/network-layer failure app-wide — see toUserMessage() for why this is a single fixed string. */
const val GENERIC_API_ERROR_MESSAGE = "We're facing high demand. Please try again."

/**
 * [notifyOnError] defaults to true (the app-wide banner). Pass false only for calls whose
 * caller already handles the failure silently/gracefully on its own (e.g. a background gate
 * check that fails open) — a raw failure there is expected/handled, not something the user
 * needs to be told about, and popping the banner for it would just be noise.
 */
suspend fun <T> safeCall(notifyOnError: Boolean = true, block: suspend () -> T): AppResult<T> {
    return try {
        AppResult.Success(block())
    } catch (c: CancellationException) {
        // Not a real failure — fires on completely normal, expected things like leaving a screen
        // or a ViewModel being cleared while this call was still in flight. Must always be
        // rethrown (never swallowed) per structured-concurrency's contract, or the cancellation
        // wouldn't actually propagate — and, in practice, this is exactly what was popping a
        // spurious "high demand" error banner for benign navigation, not a genuine error.
        throw c
    } catch (t: Throwable) {
        // The user only ever sees GENERIC_API_ERROR_MESSAGE (see toUserMessage()'s KDoc for why) —
        // this is the one place the real cause survives, for `adb logcat -s AppResult` while debugging.
        Log.e("AppResult", "Request failed: " + t.javaClass.simpleName)
        val message = t.toUserMessage()
        // Every repository call in the app goes through this one function (login, profile,
        // quiz/question/class/tools creation, AI generation, etc.), so capturing here — rather
        // than at each of those 25+ call sites — gets every one of them into PostHog for free,
        // including anything added later. Silent (notifyOnError = false) failures are captured
        // too: even a background check the user was never shown a banner for is still something
        // worth knowing failed. Screen/session context comes from PostHog's own screen-tracking
        // and session replay (see AnalyticsLogger.logScreenView / QuizMakerApp's sessionReplay)
        // rather than being threaded through every call site here.
        //
        // errorDetail deliberately never reads a RestException's own .message — see
        // edgeFunctionMessage()'s KDoc just below: that string embeds the full request URL and
        // every header, including the Authorization/apikey bearer token (already leaked once,
        // into a user-facing error). .error is the raw response BODY only, safe to send as-is.
        val errorDetail = if (t is RestException) t.error else t.message
        PostHog.capture(
            event = "app_error",
            properties = mapOf(
                "error_type" to (t::class.simpleName ?: t.javaClass.name),
                "error_message" to (errorDetail?.take(500) ?: ""),
                "user_message" to message
            )
        )
        if (notifyOnError) AlertBus.error(message)
        AppResult.Error(message, t)
    }
}

@Serializable
private data class EdgeFunctionErrorBody(val success: Boolean = true, val error: String? = null)

/** PostgREST's OWN native error shape — completely different from our Edge Functions' `{success,
 *  error}` convention above. Every DIRECT table call (`supabase.from("quizzes").insert(...)`, etc.
 *  — as opposed to `supabase.functions.invoke(...)`) that gets rejected server-side (an RLS policy,
 *  a check constraint, a bad column value) returns this shape instead, and `.message` here is the
 *  one human-readable, body-only field in it — same safety story as `.error` above, never leaks
 *  request/header details. */
@Serializable
private data class PostgrestErrorBody(val message: String? = null)

private val edgeFunctionErrorJson = Json { ignoreUnknownKeys = true }

/**
 * [RestException.error] is the failed response's raw BODY text only — never its `.message`, which
 * the SDK builds by appending the full request URL and every header (including the Authorization/
 * apikey bearer token — this leaked once, in a raw AI-generation error) for debugging.
 *
 * Two possible body shapes, tried in order:
 *  1. Our own Edge Functions' `{"success": false, "error": "..."}` (generate-quiz-ai,
 *     verify-razorpay-payment, etc.).
 *  2. PostgREST's native `{"message": "...", "code": "...", ...}`, returned by every DIRECT
 *     `supabase.from(...)` table call instead — kotlinx.serialization's `ignoreUnknownKeys` means
 *     decoding shape 1 against a PostgREST body SILENTLY SUCCEEDS with both fields at their
 *     defaults (success=true, error=null) rather than failing, since neither key exists in a
 *     PostgREST body — so without also trying shape 2, `.takeIf { !it.success }` always discards
 *     a genuine PostgREST failure (an RLS denial, a constraint violation, anything) and every such
 *     error silently collapsed into the generic fallback with the real cause thrown away. This was
 *     never actually specific to Edge Functions; it was written for them first and just never
 *     extended when direct table calls started going through the same safeCall path.
 *
 * Returns null (falls back to the generic message) only when NEITHER shape matches at all, e.g. an
 * upstream 502/504 HTML error page.
 */
private fun RestException.edgeFunctionMessage(): String? {
    val edgeFunctionError = runCatching { edgeFunctionErrorJson.decodeFromString<EdgeFunctionErrorBody>(error) }
        .getOrNull()
        ?.takeIf { !it.success }
        ?.error
        ?.trim()
        ?.takeIf { it.isNotBlank() }
    if (edgeFunctionError != null) return edgeFunctionError

    return runCatching { edgeFunctionErrorJson.decodeFromString<PostgrestErrorBody>(error) }
        .getOrNull()
        ?.message
        ?.trim()
        ?.takeIf { it.isNotBlank() }
}

/**
 * Our own repositories only ever throw IllegalStateException/IllegalArgumentException, via
 * error(...)/require(...), with a short hand-written message that's already meant for the user
 * (e.g. "Enter a valid email address.") — those pass through unchanged. A RestException (thrown by
 * supabase.functions.invoke(...) for any non-2xx response — see edgeFunctionMessage()'s KDoc) tries
 * to recover our own Edge Function's own error text; anything else came from the network/SDK layer
 * more generally, which can embed sensitive request details in its exception message. Never show
 * those verbatim: one consistent, friendly fallback instead, regardless of the underlying cause
 * (timeout, offline, upstream 503, whatever).
 */
private fun Throwable.toUserMessage(): String {
    // Checked before the IllegalArgumentException branch below: kotlinx.serialization's
    // SerializationException (e.g. MissingFieldException from a malformed/unexpected API response
    // body) is itself an IllegalArgumentException subclass, so without this it would otherwise
    // fall into that branch and leak its raw technical parse-error text — never actually meant for
    // a user to see — straight into the UI instead of the generic fallback.
    if (this is SerializationException) {
        return GENERIC_API_ERROR_MESSAGE
    }
    if (this is IllegalStateException || this is IllegalArgumentException) {
        return message?.trim()?.takeIf { it.isNotBlank() } ?: GENERIC_API_ERROR_MESSAGE
    }
    if (this is RestException) {
        return edgeFunctionMessage() ?: GENERIC_API_ERROR_MESSAGE
    }
    return GENERIC_API_ERROR_MESSAGE
}
