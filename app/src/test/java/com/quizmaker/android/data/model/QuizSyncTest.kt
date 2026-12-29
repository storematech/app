package com.quizmaker.android.data.model

import com.quizmaker.android.data.remote.dto.QuestionDto
import com.quizmaker.android.data.remote.dto.QuizDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class QuizSyncTest {
    private val quiz = QuizDto(id = "quiz", title = "Science Quiz").toDomain()

    private val question = Json.decodeFromString<QuestionDto>(
        """
        {
          "id": "question", "text": "Which is a source of light?", "type": "option",
          "image_url": "https://example.com/science.jpg", "show_answer_immediately": true,
          "future_column": "ignored",
          "options": [{ "id": "moon", "text": "Moon" },
                      { "id": "sun", "text": "Sun", "is_correct": true, "future_column": true }]
        }
        """.trimIndent()
    ).toDomain()

    @Test
    fun decodesQuizMediaAndTemplateAlongsideUnrecognizedColumns() {
        val row = Json.decodeFromString<QuizDto>(
            """
            {
              "id": "quiz", "title": "Science Quiz", "cover_image_url": "https://example.com/cover.jpg",
              "certificate_template_id": "science-template", "future_column": true
            }
            """.trimIndent()
        ).toDomain()
        assertEquals("https://example.com/cover.jpg", row.coverImageUrl)
        assertEquals("science-template", row.certificateTemplateId)
    }

    @Test
    fun oldQuizzesFollowTheirQuestionsAnswerFeedbackSetting() {
        assertEquals("https://example.com/science.jpg", question.imageUrl)
        assertEquals("sun", quiz.immediateAnswerFor(question)?.id)
        assertNull(quiz.immediateAnswerFor(question.copy(showAnswerImmediately = false)))
    }

    @Test
    fun newQuizSettingTakesPrecedenceOverQuestionSetting() {
        assertNull(quiz.copy(showAnswerImmediately = false).immediateAnswerFor(question))
        assertEquals("sun", quiz.copy(showAnswerImmediately = true)
            .immediateAnswerFor(question.copy(showAnswerImmediately = false))?.id)
    }

    @Test
    fun feedbackRequiresSingleChoiceAndACorrectOption() {
        assertNull(quiz.immediateAnswerFor(question.copy(type = QuestionType.MULTI_CHOICE)))
        assertNull(quiz.immediateAnswerFor(question.copy(options = question.options.take(1))))
    }

    @Test
    fun olderQuestionRowsDefaultToNoFeedback() {
        val row = Json.decodeFromString<QuestionDto>(
            """{"id":"older-question","text":"Name a planet.","type":"free-text"}"""
        ).toDomain()
        assertFalse(row.showAnswerImmediately)
        assertNull(row.imageUrl)
    }
}
