package com.quizmaker.android.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuizShareLinkTest {
    @Test
    fun opensCurrentAndLegacyQuizLinks() {
        for (base in listOf("https://yunolms.com", "https://app.yunolms.com", "https://quiz-maker.online", "quizmaker:/")) {
            assertEquals("quiz-01", quizShareIdFromLink("$base/take-quiz/quiz-01?source=share"))
        }
    }

    @Test
    fun ignoresOtherRoutesAndHosts() {
        assertNull(quizShareIdFromLink("https://yunolms.com/flashcards/quiz-01"))
        assertNull(quizShareIdFromLink("https://yunolms.com.example.com/take-quiz/quiz-01"))
        assertNull(quizShareIdFromLink("https://yunolms.com/take-quiz/quiz/01"))
        assertNull(quizShareIdFromLink(null))
    }
}
