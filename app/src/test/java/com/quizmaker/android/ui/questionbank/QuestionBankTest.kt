package com.quizmaker.android.ui.questionbank

import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.NewQuestionDraft
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionImage
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.model.toDomain
import com.quizmaker.android.data.model.toDraft
import com.quizmaker.android.data.remote.dto.QuestionDto
import com.quizmaker.android.repository.prepareQuestionImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionBankTest {
    private val existing = QuestionDto(
        id = "q1", text = "Name the planet", type = "option", imageUrl = "https://example.org/planet.jpg",
        tags = listOf("Space"), difficulty = "easy"
    ).toDomain()

    @Test
    fun textAndGradingEditsKeepTheOriginalUrlWithoutUploading() = runBlocking {
        val edited = existing.toDraft().copy(text = "Name this planet", points = 2.5)
        assertEquals(AppResult.Success(existing.imageUrl), edited.prepareQuestionImage { error("Unexpected upload") })
    }

    @Test
    fun removeClearsTheAttachmentWithoutUploading() = runBlocking {
        val removed = existing.toDraft().copy(image = null)
        assertEquals(AppResult.Success(null), removed.prepareQuestionImage { error("Unexpected upload") })
        assertEquals(AppResult.Success(null), NewQuestionDraft().prepareQuestionImage { error("Unexpected upload") })
    }

    @Test
    fun newAndReplacementImagesUploadForEveryQuestionType() = runBlocking {
        val uri = "content://photos/42"
        val uploaded = AppResult.Success("https://example.org/new.jpg")
        for (type in QuestionType.entries) {
            for (draft in listOf(NewQuestionDraft(), existing.toDraft())) {
                var calls = 0
                val result = draft.copy(type = type, image = QuestionImage.Picked(uri)).prepareQuestionImage {
                    calls++
                    assertEquals(uri, it)
                    uploaded
                }
                assertEquals(1, calls)
                assertEquals(uploaded, result)
            }
        }
    }

    @Test
    fun failedUploadReturnsAnErrorAndCanBeRetried() = runBlocking {
        val draft = existing.toDraft().copy(image = QuestionImage.Picked("content://photos/23"))
        val failure = AppResult.Error("Upload failed")
        assertEquals(failure, draft.prepareQuestionImage { failure })
        val retry = AppResult.Success("https://example.org/retry.jpg")
        assertEquals(retry, draft.prepareQuestionImage { retry })
    }

    @Test
    fun filtersCombineTagSearchAndDifficultyWithoutChangingSelection() {
        val state = QuestionBankUiState(
            questions = listOf(existing, existing.copy(id = "q2", difficulty = QuestionDifficulty.HARD)),
            tagFilter = "Space", difficultyFilter = QuestionDifficulty.EASY, searchQuery = "spa",
            selectedQuestionIds = setOf("q2")
        )
        assertEquals(listOf(existing), state.filtered)
        assertEquals(setOf("q2"), state.selectedQuestionIds)
    }
}
