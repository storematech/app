package com.quizmaker.android.data.model

import org.junit.Assert.*
import org.junit.Test

class FlashcardQuestionTest {
    @Test fun flashcardKeepsBothSidesAndSummarizesOnlyTheFront() {
        val text = flashcardText("Capital of India?", "नई दिल्ली")
        assertEquals("Flashcard:\nCapital of India?\n\nBack:\nनई दिल्ली", text)
        assertEquals(FlashcardQuestion("Capital of India?", "नई दिल्ली"), readFlashcard(text.replace("\n", "\r\n")))
        assertEquals("Flashcard · Capital of India?", questionSummary(text))
        assertNull(readFlashcard("Flashcard:\nIncomplete"))
    }

    @Test fun onlyUngradedFreeTextOpensAsCard() {
        val saved = Question("id", flashcardText("Front", "Back"), QuestionType.FREE_TEXT,
            emptyList(), null, null, null, emptyList(), 1.0, 0.0, null, true, null)
        val draft = saved.toDraft()
        assertTrue(draft.flashcard)
        assertEquals("Front", draft.text)
        assertEquals("Back", draft.freeTextAnswer)
        assertFalse(saved.copy(isUngraded = false).toDraft().flashcard)
        assertFalse(saved.copy(type = QuestionType.SINGLE_CHOICE).toDraft().flashcard)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankBack() { flashcardText("Front", "  ") }
}
