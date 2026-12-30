package com.quizmaker.android.data.model

import org.junit.Assert.*
import org.junit.Test

class PassageQuestionTest {
    @Test fun roundTripPreservesMultilingualParagraphs() {
        val text = "नदी पहाड़ों से आती है।\n\nQuestion:\nWhat is a river?\n" + "Long text. ".repeat(500)
        val saved = questionText(text, "नदी कहाँ से आती है?")
        assertEquals(PassageQuestion(text.trim(), "नदी कहाँ से आती है?"), readPassage(saved))
        assertEquals(readPassage(saved), readPassage(saved.replace("\n", "\r\n")))
    }

    @Test fun sharedTextDoesNotMergeQuestions() {
        val first = questionText("A short story", "Who spoke?")
        val next = questionText("A short story", "Why?")
        assertEquals("Passage:\nA short story\n\nQuestion:\nWho spoke?", first)
        assertEquals("Passage · Why?", questionSummary(next))
        assertNotEquals(first, next)
    }

    @Test fun ordinaryQuestionsKeepTheirText() {
        assertNull(readPassage("Passage: a word in the question"))
        assertNull(readPassage("Passage:\nunfinished"))
        assertEquals("Normal question", questionText(null, " Normal question "))
    }

    @Test fun passageAnswersRespectGrading() {
        val choices = listOf("A" to false, "B" to false)
        assertNotNull(passageAnswerError(QuestionType.MULTI_CHOICE, choices, "", false))
        assertNull(passageAnswerError(QuestionType.MULTI_CHOICE, choices, "", true))
        assertNotNull(passageAnswerError(QuestionType.FILL_IN_BLANK, emptyList(), " ", false))
        assertNull(passageAnswerError(QuestionType.FREE_TEXT, emptyList(), "", false))
    }
}
