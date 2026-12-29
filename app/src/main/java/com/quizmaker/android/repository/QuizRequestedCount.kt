package com.quizmaker.android.repository

// Only interpret a requested output quantity. Page numbers and source descriptions are instructions.
private val requestedQuantity = Regex(
    """(?i)(?:^\s*|\b(?:ne+d|want|make|create|generate|prepare|give\s+me|write|extract)\s+(?:exactly\s+|about\s+|up\s+to\s+)?)(\d{1,3})\s*(?:questions?|mcqs?)\b"""
)

internal fun requestedQuizCount(prompt: String): Int? =
    requestedQuantity.findAll(prompt).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 3..250 }

internal fun batchPrompt(prompt: String, size: Int): String = requestedQuantity.replace(prompt) { match ->
    val number = match.groups[1]!!
    match.value.replaceRange(number.range.first - match.range.first, number.range.last - match.range.first + 1, size.toString())
}
