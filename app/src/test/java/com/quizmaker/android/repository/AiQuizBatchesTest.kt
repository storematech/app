package com.quizmaker.android.repository

import com.quizmaker.android.data.remote.dto.GenerateQuizAiOptionDto
import com.quizmaker.android.data.remote.dto.GenerateQuizAiQuestionDto
import com.quizmaker.android.data.remote.dto.GenerateQuizAiResponse
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AiQuizBatchesTest {
    private fun question(id: Int) = GenerateQuizAiQuestionDto("Item $id",
        listOf(GenerateQuizAiOptionDto("A", true), GenerateQuizAiOptionDto("B")))

    @Test fun typedPdfCountIsSplitIntoTenBatches() = runBlocking {
        val prompt = "i neeed 140 question from the PDF"
        val requested = requireNotNull(requestedQuizCount(prompt))
        assertEquals(140, requested)
        val batches = mutableListOf<Int>()
        var sequence = 0
        val quiz = generateQuizBatches(prompt, requested, {}) { instructions, size ->
            check(instructions.startsWith("i neeed $size question from the PDF"))
            batches.add(size)
            GenerateQuizAiResponse(true, questions = List(size) { question(sequence++) })
        }
        assertEquals(List(9) { 15 } + 5, batches)
        assertEquals(140, quiz.questions?.size)
        assertEquals(null, requestedQuizCount("Use page 140, where the paper has 50 questions."))
        assertEquals(listOf(11, 15, 19), pdfPreviewPages(11..19))
    }

    @Test fun collects250InBoundedBatches() = runBlocking {
        var index = 0
        val progress = mutableListOf<Int>()
        val result = generateQuizBatches("Topic", 250, { progress.add(it) }) { _, size ->
            check(size in 1..15)
            GenerateQuizAiResponse(true, "Title $index", questions = List(size) { question(index++) })
        }
        assertEquals("Title 0", result.quizTitle)
        assertEquals(List(250, ::question), result.questions)
        assertEquals(17, progress.size)
        assertEquals(250, progress.last())
    }

    @Test fun replacesDuplicatesAndInvalidItems() = runBlocking {
        var calls = 0
        val result = generateQuizBatches("Topic", 3, {}) { _, size ->
            val items = if (calls++ == 0) listOf(question(1), question(1), question(2).copy(options = emptyList()))
                else List(size) { question(it + 2) }
            GenerateQuizAiResponse(true, questions = items)
        }
        assertEquals((1..3).map(::question), result.questions)
    }

    @Test fun preservesProgressAfterNetworkFailure() = runBlocking {
        var calls = 0
        val result = generateQuizBatches("Topic", 50, {}) { _, size ->
            if (++calls > 1) throw java.io.IOException()
            GenerateQuizAiResponse(true, questions = List(size, ::question))
        }
        assertEquals(15, result.questions?.size)
    }
}
