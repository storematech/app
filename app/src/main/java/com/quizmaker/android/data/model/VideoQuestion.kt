package com.quizmaker.android.data.model

import java.net.URI

// Keep a readable URL for exports and older clients. Only embed validated video IDs.
private const val HEADER_VIDEO = "Video: https://www.youtube.com/watch?v="
private const val QUESTION = "\n\nQuestion:\n"
private val videoId = Regex("[A-Za-z0-9_-]{11}")

data class VideoQuestion(val id: String, val prompt: String) {
    val url get() = "https://www.youtube.com/watch?v=$id"
}

fun youtubeVideoId(input: String): String? {
    val url = runCatching { URI(input.trim()) }.getOrNull() ?: return null
    if (!url.scheme.equals("https", true) || url.rawUserInfo != null || url.port !in listOf(-1, 443)) return null
    val path = url.rawPath?.removeSuffix("/") ?: return null
    val id = when (url.host?.lowercase()) {
        "youtu.be" -> path.removePrefix("/")
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com" -> when {
            path == "/watch" -> url.rawQuery?.split('&')?.firstOrNull { it.startsWith("v=") }?.drop(2)
            path.substringBeforeLast("/") in listOf("/embed", "/shorts", "/live") -> path.substringAfterLast("/")
            else -> null
        }
        else -> null
    }
    return id?.takeIf(videoId::matches)
}

fun videoQuestionText(url: String, prompt: String): String {
    require(prompt.isNotBlank())
    return HEADER_VIDEO + requireNotNull(youtubeVideoId(url)) + QUESTION + prompt.trim()
}

fun readVideoQuestion(text: String): VideoQuestion? {
    if (!text.startsWith(HEADER_VIDEO)) return null
    val parts = text.removePrefix(HEADER_VIDEO).replace("\r\n", "\n").split(QUESTION, limit = 2)
    if (parts.size != 2 || !videoId.matches(parts[0]) || parts[1].isBlank()) return null
    return VideoQuestion(parts[0], parts[1].trim())
}
