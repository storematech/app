package com.quizmaker.android.repository

import com.quizmaker.android.data.remote.dto.GenerateQuizAiQuestionDto
import com.quizmaker.android.data.remote.dto.GenerateQuizAiResponse
import kotlinx.coroutines.CancellationException

// Keep each response within the function's token budget and preserve finished batches on a later failure.
internal suspend fun generateQuizBatches(
    prompt: String,
    count: Int,
    progress: (Int) -> Unit,
    request: suspend (String, Int) -> GenerateQuizAiResponse
): GenerateQuizAiResponse {
    require(count in 1..250)
    val unique = linkedMapOf<String, GenerateQuizAiQuestionDto>()
    var first: GenerateQuizAiResponse? = null
    val batchSize = 15
    var attempts = (count + batchSize - 1) / batchSize + 3
    var stalled = 0
    while (unique.size < count && attempts-- > 0 && stalled < 2) {
        val start = unique.size
        val size = minOf(batchSize, count - start)
        val batchTopic = batchPrompt(prompt, size)
        val instructions = if (count <= batchSize && start == 0) batchTopic else buildString {
            appendLine(batchTopic)
            appendLine("Produce only items ${start + 1} through ${start + size} of a $count-question quiz. Follow source order, continuing from earlier items. Cover new material.")
            if (start > 0) {
                appendLine("Avoid repeating these recent questions:")
                unique.values.toList().takeLast(30).forEach { appendLine(it.text.take(160)) }
            }
        }
        val result = try {
            request(instructions, size)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (unique.isEmpty()) throw error
            break
        }
        if (!result.success) {
            if (unique.isEmpty()) error(result.error ?: "Could not generate questions.")
            break
        }
        if (first == null) first = result
        for (item in result.questions.orEmpty()) {
            if (item.text.isBlank() || item.options.size < 2 || item.options.none { it.isCorrect }) continue
            unique.putIfAbsent(item.text.trim().lowercase(), item)
            if (unique.size == count) break
        }
        stalled = if (start == unique.size) stalled + 1 else 0
        progress(unique.size)
    }
    return checkNotNull(first).copy(questions = unique.values.toList())
}
