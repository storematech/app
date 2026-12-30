package com.quizmaker.android.core.navigation

import java.net.URI
import java.util.UUID

private val quizHosts = setOf("yunolms.com", "app.yunolms.com", "quiz-maker.online")
private val shareIdPattern = Regex("[a-zA-Z0-9_-]+")

internal fun quizShareIdFromLink(link: String?): String? {
    val uri = link?.let { runCatching { URI(it) }.getOrNull() } ?: return null
    if (uri.rawUserInfo != null || uri.port !in setOf(-1, 443)) return null
    val shareId = when {
        uri.scheme == "https" && uri.host?.lowercase() in quizHosts && uri.path.startsWith("/take-quiz/") ->
            uri.path.removePrefix("/take-quiz/")
        uri.scheme == "quizmaker" && uri.host == "take-quiz" -> uri.path.removePrefix("/")
        else -> return null
    }
    return shareId.takeIf(shareIdPattern::matches)
}

internal fun flashcardShareIdFromLink(link: String?): String? {
    val uri = link?.let { runCatching { URI(it) }.getOrNull() } ?: return null
    if (uri.rawUserInfo != null || uri.port !in setOf(-1, 443)) return null
    if (uri.scheme != "https" || uri.host?.lowercase() !in quizHosts || !uri.path.startsWith("/take-flashcards/")) return null
    val id = uri.path.removePrefix("/take-flashcards/")
    return id.takeIf { it.length == 36 && runCatching { UUID.fromString(it).toString().equals(it, true) }.getOrDefault(false) }
}
