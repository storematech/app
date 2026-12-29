package com.quizmaker.android.repository

import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.network.safeCall
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionOption
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.remote.dto.GenerateQuizAiImageInput
import com.quizmaker.android.data.remote.dto.GenerateQuizAiRequest
import com.quizmaker.android.data.remote.dto.GenerateQuizAiResponse
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.plugins.timeout
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** [quizTitle] is the AI's suggested title for the batch, or null if it didn't return one — carried
 *  through to prefill the title field on the Create Quiz screen once the user confirms their selection. */
data class AiGeneratedQuiz(val quizTitle: String?, val questions: List<Question>, val quizDescription: String? = null,
    val figures: Map<String, ByteArray> = emptyMap())

/**
 * Generates quiz questions from a prompt/PDF/photos via the `generate-quiz-ai` Edge Function
 * (which holds the Gemini key server-side — see that function's source for why). [generate] only
 * ever proposes questions for review — it writes nothing to the user's question bank. Each
 * returned [Question] carries a synthetic, client-only id (not a real row id), just stable enough
 * for the review step's checkbox selection to track. [saveQuestions] is the separate, explicit
 * step that actually persists the ones the user kept, called once they confirm — either into an
 * actual quiz (normal Create Quiz flow, pre-selected) or straight into the question bank (Add
 * Questions mode). Regenerating or backing out before that point leaves the question bank
 * untouched, same as any other user input they discarded without submitting.
 */
@Singleton
class AiQuizRepository @Inject constructor(
    private val supabase: SupabaseClient,
    @param:ApplicationContext private val context: Context,
    private val assessmentImages: AssessmentImageRepository,
    private val questionRepository: QuestionRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun generateQuestionsFromPrompt(prompt: String, questionCount: Int, onProgress: (Int) -> Unit = {}): AppResult<AiGeneratedQuiz> =
        generate(prompt, questionCount, pdfBase64 = null, images = null, onProgress = onProgress)

    suspend fun generateQuestionsFromDocument(prompt: String, text: String, questionCount: Int, onProgress: (Int) -> Unit): AppResult<AiGeneratedQuiz> =
        generate(prompt, questionCount, pdfBase64 = null, images = null, onProgress = onProgress, documentText = text)

    /** [pdfBase64] is the raw file's base64 — never persisted, only relayed through the edge function to Gemini. */
    suspend fun generateQuestionsFromPdf(extraPrompt: String, pdfBase64: String, questionCount: Int, onProgress: (Int) -> Unit = {}): AppResult<AiGeneratedQuiz> =
        generate(extraPrompt, questionCount, pdfBase64 = pdfBase64, images = null, onProgress = onProgress)

    /** [images] are (base64, mimeType) pairs for up to a few photos — never persisted, only relayed to Gemini. */
    suspend fun generateQuestionsFromImages(
        extraPrompt: String,
        images: List<Pair<String, String>>,
        questionCount: Int,
        onProgress: (Int) -> Unit = {},
        includeFigures: Boolean = false
    ): AppResult<AiGeneratedQuiz> = generate(
        extraPrompt,
        questionCount,
        pdfBase64 = null,
        onProgress = onProgress,
        includeFigures = includeFigures,
        images = images.map { (base64, mimeType) -> GenerateQuizAiImageInput(mimeType = mimeType, data = base64) }
    )

    private suspend fun generate(
        prompt: String,
        questionCount: Int,
        pdfBase64: String?,
        images: List<GenerateQuizAiImageInput>?,
        onProgress: (Int) -> Unit,
        includeFigures: Boolean = pdfBase64 != null,
        documentText: String? = null
    ): AppResult<AiGeneratedQuiz> = safeCall {
        var completed = 0
        var fallback: PdfQuizFallback? = null
        var usePageText = false
        val result = generateQuizBatches(prompt, questionCount, { count ->
            completed = count
            onProgress(count)
        }) { instructions, count ->
            withContext(Dispatchers.IO) {
                if (pdfBase64 == null) {
                    return@withContext requestQuestions(instructions, count, null, images, includeFigures, documentText)
                }
                val source = fallback ?: try {
                    return@withContext requestQuestions(instructions, count, pdfBase64, null, includeFigures, null)
                } catch (error: Exception) {
                    if (!error.isPdfProviderFailure()) throw error
                    PdfQuizFallback(context, pdfBase64).also { fallback = it }
                }
                val range = source.window(completed, count, questionCount)
                val previewPages = pdfPreviewPages(range)
                if (!usePageText) {
                    try {
                        return@withContext requestQuestions(instructions, count, null, source.photos(previewPages), true, null)
                            .originalPdfPages(previewPages)
                    } catch (error: Exception) {
                        if (!error.isPdfProviderFailure()) throw error
                    }
                }
                val extracted = source.text(range)
                if (extracted.isBlank()) {
                    if (usePageText) {
                        return@withContext requestQuestions(instructions, count, null, source.photos(previewPages), true, null)
                            .originalPdfPages(previewPages)
                    }
                    error("Couldn’t read these scanned PDF pages. Try uploading a clearer scan or individual page photos.")
                }
                usePageText = true
                requestQuestions(instructions, count, null, null, false, extracted)
            }
        }
        val generatedQuestions = result.questions.orEmpty()
        val figures = generatedQuestions.mapIndexedNotNull { index, question ->
            question.figure?.let { importFigure(it, images?.size ?: Int.MAX_VALUE) }?.let { "ai-review-$index" to it }
        }.toMap()
        val crops = withContext(Dispatchers.IO) {
            suspend fun cropSource(data: String, regions: Map<String, QuestionFigure>): Map<String, ByteArray> =
                try {
                    cropQuestionFigures(context, Base64.decode(data, Base64.DEFAULT), pdfBase64 != null, regions)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Preserve usable text questions if the local renderer cannot open this document.
                    emptyMap()
                }
            when {
                figures.isEmpty() -> emptyMap()
                pdfBase64 != null -> cropSource(pdfBase64, figures)
                else -> buildMap {
                    images.orEmpty().forEachIndexed { index, image ->
                        val regions = figures.filterValues { it.page == index + 1 }.mapValues { it.value.copy(page = 1) }
                        if (regions.isNotEmpty()) putAll(cropSource(image.data, regions))
                    }
                }
            }
        }

        val reviewQuestions = generatedQuestions.mapIndexedNotNull { index, aiQuestion ->
            if (aiQuestion.figure != null && "ai-review-$index" !in crops) return@mapIndexedNotNull null
            val options = aiQuestion.options.mapIndexed { optionIndex, option ->
                QuestionOption(id = "ai-review-$index-opt-$optionIndex", text = option.text, isCorrect = option.isCorrect)
            }
            if (options.size < 2 || options.none { it.isCorrect }) return@mapIndexedNotNull null

            Question(
                id = "ai-review-$index",
                text = aiQuestion.text,
                // The prompt occasionally allows more than one correct option for math/physics
                // "which of the following statements is/are true" style questions — reflect that
                // in the question type instead of forcing every AI question into single-choice.
                type = if (options.count { it.isCorrect } > 1) QuestionType.MULTI_CHOICE else QuestionType.SINGLE_CHOICE,
                options = options,
                correctAnswer = null,
                explanation = null,
                difficulty = QuestionDifficulty.MEDIUM,
                tags = listOf("AI Generated"),
                points = 1.0,
                negativePoints = 0.0,
                imageUrl = null,
                isUngraded = false,
                createdAt = null
            )
        }

        if (reviewQuestions.isEmpty()) {
            error("AI generated questions, but none were usable. Please try again.")
        }

        AiGeneratedQuiz(
            quizTitle = result.quizTitle?.trim()?.takeIf { it.isNotEmpty() },
            questions = reviewQuestions,
            figures = crops,
            quizDescription = result.quizDescription?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    private suspend fun requestQuestions(
        prompt: String,
        questionCount: Int,
        pdfBase64: String?,
        images: List<GenerateQuizAiImageInput>?,
        includeFigures: Boolean,
        documentText: String?
    ): GenerateQuizAiResponse {
        val response = supabase.functions.invoke("generate-quiz-ai") {
            contentType(ContentType.Application.Json)
            // The client-wide 30s requestTimeout (see SupabaseModule.kt) is fine for normal
            // queries, but this call now falls back through up to four AI providers server-side
            // before giving up — override just this request so it isn't cut off mid-chain.
            timeout { requestTimeoutMillis = if (pdfBase64 != null || !images.isNullOrEmpty()) 140_000 else 100_000 }
            setBody(
                json.encodeToString(
                    GenerateQuizAiRequest(
                        includeFigures = includeFigures, prompt = prompt, questionCount = questionCount,
                        pdfBase64 = pdfBase64, images = images, documentText = documentText
                    )
                )
            )
        }
        return json.decodeFromString<GenerateQuizAiResponse>(response.bodyAsText())
    }

    /**
     * Persists the given (unsaved, synthetic-id) reviewed questions into [userId]'s question
     * bank, returning the real, saved rows. Uses QuestionRepository.createQuestions' bulk-insert
     * path (two requests total, regardless of batch size) rather than one createQuestion() call
     * per question — a Full Test batch of 75-250 questions used to mean hundreds of sequential
     * HTTP round trips here, where a single transient network blip failed the whole save.
     */
    suspend fun saveQuestions(userId: String, questions: List<Question>, figures: Map<String, ByteArray> = emptyMap()): AppResult<List<Question>> {
        val urls = mutableMapOf<String, String>()
        for (question in questions) {
            val bytes = figures[question.id] ?: continue
            when (val uploaded = assessmentImages.uploadPreparedJpeg(userId, bytes)) {
                is AppResult.Error -> return uploaded
                is AppResult.Success -> urls[question.id] = uploaded.data
            }
        }
        return questionRepository.createQuestions(
            userId = userId,
            questions = questions.map { question ->
                QuestionInsertPayload(
                    text = question.text,
                    type = question.type,
                    points = question.points,
                    negativePoints = question.negativePoints,
                    difficulty = question.difficulty,
                    explanation = question.explanation,
                    tags = question.tags,
                    options = question.options.map { it.text to it.isCorrect },
                    freeTextAnswer = question.correctAnswer,
                    imageUrl = urls[question.id] ?: question.imageUrl,
                    isUngraded = question.isUngraded
                )
            }
        )
    }
}

private fun Exception.isPdfProviderFailure(): Boolean = when (this) {
    is io.github.jan.supabase.exceptions.RestException -> statusCode in 500..599 || statusCode == 429
    is io.ktor.client.plugins.HttpRequestTimeoutException, is java.net.SocketTimeoutException -> true
    else -> false
}
