package com.quizmaker.android.repository

import com.quizmaker.android.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

internal val studioJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal fun studioId() = UUID.randomUUID().toString()
internal fun obj(vararg entries: Pair<String, JsonElement>) = JsonObject(mapOf(*entries))
internal fun fields(vararg entries: Pair<String, String>) =
    JsonObject(entries.associate { (key, value) -> key to JsonPrimitive(value) })
internal fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
internal fun JsonObject.flag(key: String) = text(key) == "true"
internal fun JsonObject.number(key: String) = text(key).toDoubleOrNull() ?: 0.0
internal fun JsonObject.child(key: String) = get(key) as? JsonObject ?: obj()
internal fun JsonObject.items(key: String) = (get(key) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
internal fun JsonObject.with(key: String, value: JsonElement?) = JsonObject(
    if (value == null) this - key else this + (key to value)
)
internal fun JsonObject.with(key: String, value: String) = with(key, JsonPrimitive(value))
internal fun JsonObject.with(key: String, value: Boolean) = with(key, JsonPrimitive(value))
internal fun JsonObject.with(key: String, value: Number) = with(key, JsonPrimitive(value))
internal fun jsonObjects(value: JsonElement) = (value as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
internal fun String?.jsonValue(): JsonElement = this?.let(::JsonPrimitive) ?: JsonNull

internal class StudioFailure(message: String) : IllegalStateException(message)

@Singleton
internal class StudioApi @Inject constructor(private val supabase: SupabaseClient) {
    internal val http = HttpClient(OkHttp) {
        followRedirects = false
        install(HttpTimeout) {
            requestTimeoutMillis = 125_000
            connectTimeoutMillis = 15_000
            // Studio AI routes can spend up to a minute generating before returning headers.
            socketTimeoutMillis = 65_000
        }
    }

    fun owner(): String = supabase.auth.currentUserOrNull()?.id
        ?: throw StudioFailure("Sign in to open this tool.")

    suspend fun call(path: String, payload: JsonObject, method: HttpMethod = HttpMethod.Post, timeoutMillis: Long? = null): JsonElement =
        studioJson.parseToJsonElement(request(path, payload.toString().encodeToByteArray(), "application/json", method, timeoutMillis).decodeToString())

    suspend fun download(url: String, limit: Int, allowSignedStorage: Boolean = false): ByteArray {
        val host = runCatching { java.net.URI(url) }.getOrNull()
        val trusted = host?.host == java.net.URI(BuildConfig.SUPABASE_URL).host ||
            (allowSignedStorage && host?.host.orEmpty().endsWith(".supabase.co") &&
                host?.path.orEmpty().startsWith("/storage/v1/object/sign/"))
        if (host?.scheme != "https" || !trusted) {
            throw StudioFailure("The file link was invalid.")
        }
        val response = http.get(url)
        if (!response.status.isSuccess() || (response.headers["Content-Length"]?.toLongOrNull() ?: 0) > limit) {
            throw StudioFailure("Couldn’t open this file.")
        }
        return response.bodyAsBytes().also { if (it.size > limit) throw StudioFailure("This file is too large.") }
    }

    suspend fun request(
        path: String,
        body: ByteArray,
        mime: String,
        method: HttpMethod = HttpMethod.Post,
        timeoutMillis: Long? = null
    ): ByteArray {
        val token = supabase.auth.currentSessionOrNull()?.accessToken ?: throw StudioFailure("Sign in to continue.")
        val response = http.request(BuildConfig.SHARE_BASE_URL + path) {
            this.method = method
            if (timeoutMillis != null) timeout {
                requestTimeoutMillis = timeoutMillis
                socketTimeoutMillis = timeoutMillis
            }
            bearerAuth(token)
            header("Content-Type", mime)
            setBody(body)
        }
        if (!response.status.isSuccess()) {
            val message = runCatching { (studioJson.parseToJsonElement(response.bodyAsText()) as JsonObject).text("error") }.getOrDefault("")
            throw StudioFailure(message.ifBlank { "YunoLMS couldn’t complete this request. Try again." })
        }
        return response.bodyAsBytes()
    }
}
