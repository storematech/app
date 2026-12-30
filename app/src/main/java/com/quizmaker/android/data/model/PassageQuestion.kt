package com.quizmaker.android.data.model

// Match workspace/utils/passageQuestion.ts. Each item is independently gradable
// and readable in existing exports and clients, even if a quiz is shuffled.
data class PassageQuestion(val passage: String, val prompt: String)
private const val HEADER = "Passage:\n"
private const val SEPARATOR = "\n\nQuestion:\n"

fun questionText(passage: String?, prompt: String): String {
    if (passage == null) return prompt.trim()
    require(passage.isNotBlank() && prompt.isNotBlank())
    return HEADER + passage.trim() + SEPARATOR + prompt.trim()
}

fun readPassage(text: String): PassageQuestion? {
    if (!text.startsWith("Passage:")) return null
    val normalized = text.replace("\r\n", "\n")
    if (!normalized.startsWith(HEADER)) return null
    val split = normalized.lastIndexOf(SEPARATOR)
    if (split <= HEADER.length) return null
    val passage = normalized.substring(HEADER.length, split).trim()
    val prompt = normalized.substring(split + SEPARATOR.length).trim()
    return if (passage.isEmpty() || prompt.isEmpty()) null else PassageQuestion(passage, prompt)
}

fun questionSummary(text: String): String = readVideoQuestion(text)?.let { "Video · " + it.prompt } ?: readFlashcard(text)?.let { "Flashcard · " + it.front } ?: readPassage(text)?.let { "Passage · " + it.prompt } ?: text

internal fun passageAnswerError(
    type: QuestionType,
    options: List<Pair<String, Boolean>>,
    answer: String,
    ungraded: Boolean
): String? = when (type) {
    QuestionType.SINGLE_CHOICE, QuestionType.MULTI_CHOICE -> when {
        options.size < 2 || options.any { it.first.isBlank() } -> "Fill all options or remove empty ones. Keep at least two."
        !ungraded && options.none { it.second } -> "Select a correct answer."
        else -> null
    }
    QuestionType.FILL_IN_BLANK -> if (!ungraded && answer.isBlank()) "Enter the correct answer." else null
    else -> null
}
