package com.quizmaker.android.data.model

// Both sides are public study material. Never read the answer key to reveal a card.
data class FlashcardQuestion(val front: String, val back: String)
private const val FRONT = "Flashcard:\n"
private const val BACK = "\n\nBack:\n"

fun flashcardText(front: String, back: String): String {
    require(front.isNotBlank() && back.isNotBlank())
    return FRONT + front.trim() + BACK + back.trim()
}

fun readFlashcard(text: String): FlashcardQuestion? {
    if (!text.startsWith("Flashcard:")) return null
    val normalized = text.replace("\r\n", "\n")
    if (!normalized.startsWith(FRONT)) return null
    val split = normalized.indexOf(BACK)
    if (split <= FRONT.length) return null
    val front = normalized.substring(FRONT.length, split).trim()
    val back = normalized.substring(split + BACK.length).trim()
    return if (front.isEmpty() || back.isEmpty()) null else FlashcardQuestion(front, back)
}
