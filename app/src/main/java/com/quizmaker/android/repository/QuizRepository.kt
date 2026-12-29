package com.quizmaker.android.repository

import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.network.safeCall
import com.quizmaker.android.data.model.NewQuizSpec
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.data.model.QuizResponse
import com.quizmaker.android.data.model.toDomain
import com.quizmaker.android.data.remote.dto.QuestionDto
import com.quizmaker.android.data.remote.dto.QuizDto
import com.quizmaker.android.data.remote.dto.QuizInsertDto
import com.quizmaker.android.data.remote.dto.QuizQuestionInsertDto
import com.quizmaker.android.data.remote.dto.QuizQuestionJoinDto
import com.quizmaker.android.data.remote.dto.QuizResponseDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/** Minimal row shape for the count-batching queries below — only the `quiz_id` column is selected. */
@Serializable
private data class QuizIdRow(@SerialName("quiz_id") val quizId: String)

/**
 * Reads/writes the `quizzes` + `quiz_responses` tables for the signed-in creator.
 * Mirrors getQuizzesFromSupabase()/getQuizResponsesFromSupabase() in the web app's supabaseService.ts.
 */
@Singleton
class QuizRepository @Inject constructor(
    private val supabase: SupabaseClient
) {
    companion object {
        const val PAGE_SIZE = 20
    }

    suspend fun getQuizzesForUser(userId: String): AppResult<List<Quiz>> = safeCall {
        supabase.from("quizzes")
            .select {
                filter { eq("created_by", userId) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<QuizDto>()
            .map { it.toDomain() }
    }

    /**
     * One page of this user's quizzes, newest first — used by the Quiz List screen's infinite scroll.
     *
     * Excludes Offline Exams (`is_offline_exam = true`) — those are listed separately via
     * [getOfflineExams] — so the migration backfills every pre-existing row to `false`, making this
     * plain equality filter safe (no `null` rows can exist post-migration).
     */
    suspend fun getQuizzesPage(userId: String, offset: Int, limit: Int = PAGE_SIZE): AppResult<List<Quiz>> = safeCall {
        supabase.from("quizzes")
            .select {
                filter { eq("created_by", userId); eq("is_offline_exam", false) }
                order("created_at", Order.DESCENDING)
                range(offset.toLong(), (offset + limit - 1).toLong())
            }
            .decodeList<QuizDto>()
            .map { it.toDomain() }
    }

    /**
     * Server-side title search, capped rather than paginated — search result sets are small in
     * practice. Excludes Offline Exams for the same reason as [getQuizzesPage] — this backs the
     * same Quiz List screen's search box.
     */
    suspend fun searchQuizzesForUser(userId: String, query: String, limit: Int = 50): AppResult<List<Quiz>> = safeCall {
        supabase.from("quizzes")
            .select {
                filter { eq("created_by", userId); eq("is_offline_exam", false); ilike("title", "%$query%") }
                order("created_at", Order.DESCENDING)
                limit(limit.toLong())
            }
            .decodeList<QuizDto>()
            .map { it.toDomain() }
    }

    /** This user's Offline Exams — `quizzes` rows flagged `is_offline_exam = true` — newest first. */
    suspend fun getOfflineExams(userId: String): AppResult<List<Quiz>> = safeCall {
        supabase.from("quizzes")
            .select {
                filter { eq("created_by", userId); eq("is_offline_exam", true) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<QuizDto>()
            .map { it.toDomain() }
    }

    /** Mirrors the web app's two-step lookup: this user's quiz ids, then responses for those ids. */
    suspend fun getResponsesForUser(userId: String): AppResult<List<QuizResponse>> = safeCall {
        val quizIds = supabase.from("quizzes")
            .select { filter { eq("created_by", userId) } }
            .decodeList<QuizDto>()
            .map { it.id }

        if (quizIds.isEmpty()) return@safeCall emptyList()

        supabase.from("quiz_responses")
            .select { filter { isIn("quiz_id", quizIds) } }
            .decodeList<QuizResponseDto>()
            .map { it.toDomain() }
    }

    suspend fun closeQuiz(quizId: String): AppResult<Unit> = safeCall {
        supabase.from("quizzes").update({ set("is_closed", true) }) {
            filter { eq("id", quizId) }
        }
        Unit
    }

    suspend fun deleteQuiz(quizId: String): AppResult<Unit> = safeCall {
        supabase.from("quiz_questions").delete { filter { eq("quiz_id", quizId) } }
        supabase.from("quiz_responses").delete { filter { eq("quiz_id", quizId) } }
        supabase.from("quizzes").delete { filter { eq("id", quizId) } }
        Unit
    }

    suspend fun getQuizById(quizId: String): AppResult<Quiz> = safeCall {
        supabase.from("quizzes")
            .select { filter { eq("id", quizId) } }
            .decodeSingle<QuizDto>()
            .toDomain()
    }

    suspend fun getResponseCountForQuiz(quizId: String): AppResult<Int> = safeCall {
        supabase.from("quiz_responses")
            .select {
                filter { eq("quiz_id", quizId); eq("completed", true) }
                count(Count.EXACT)
                head = true
            }
            .countOrNull()?.toInt() ?: 0
    }

    /** Full questions (with options) linked to a quiz, in display order — used by the Master Paper export. */
    suspend fun getQuestionsForQuiz(quizId: String): AppResult<List<Question>> = safeCall {
        supabase.from("quiz_questions")
            .select(Columns.raw("question_order, questions(*, options(*))")) {
                filter { eq("quiz_id", quizId) }
                order("question_order", Order.ASCENDING)
            }
            .decodeList<QuizQuestionJoinDto>()
            .sortedBy { it.questionOrder }
            .map { it.questions.toDomain() }
    }

    suspend fun getQuestionCountForQuiz(quizId: String): AppResult<Int> = safeCall {
        supabase.from("quiz_questions")
            .select {
                filter { eq("quiz_id", quizId) }
                count(Count.EXACT)
                head = true
            }
            .countOrNull()?.toInt() ?: 0
    }

    /**
     * Batched counterpart to [getResponseCountForQuiz]/[getQuestionCountForQuiz] — one request per
     * table instead of one per quiz, used by the quiz list screen which otherwise fired 2 requests
     * per row (N+1) just to populate the "X questions / Y responses" chips.
     */
    suspend fun getQuestionCountsForQuizzes(quizIds: List<String>): AppResult<Map<String, Int>> = safeCall {
        if (quizIds.isEmpty()) return@safeCall emptyMap()
        supabase.from("quiz_questions")
            .select(Columns.raw("quiz_id")) { filter { isIn("quiz_id", quizIds) } }
            .decodeList<QuizIdRow>()
            .groupingBy { it.quizId }
            .eachCount()
    }

    suspend fun getResponseCountsForQuizzes(quizIds: List<String>): AppResult<Map<String, Int>> = safeCall {
        if (quizIds.isEmpty()) return@safeCall emptyMap()
        supabase.from("quiz_responses")
            .select(Columns.raw("quiz_id")) {
                filter { isIn("quiz_id", quizIds); eq("completed", true) }
            }
            .decodeList<QuizIdRow>()
            .groupingBy { it.quizId }
            .eachCount()
    }

    /**
     * Sums points across possibly-hundreds of question IDs (a Full Test batch can mean 75-250) by
     * chunking the lookup — a single `isIn("id", questionIds)` embeds the whole ID list into that
     * request's URL query string (PostgREST filters are GET params, not a POST body), and a Full
     * Test-sized list of UUIDs pushes that well past the ~8KB query-string limit most proxies in
     * front of Postgrest enforce, failing the request outright with no useful error to the user —
     * this was surfacing as a scary generic error on the Publish step specifically for AI-generated
     * quizzes with more than a couple dozen questions, even though creating/saving the *questions*
     * themselves (a POST body, not a URL) had no such ceiling. 40 UUIDs/chunk keeps every request's
     * filter comfortably under that limit regardless of how large a future full test gets.
     */
    private suspend fun sumQuestionPoints(questionIds: List<String>): Double {
        if (questionIds.isEmpty()) return 0.0
        return questionIds.chunked(40).sumOf { chunk ->
            supabase.from("questions")
                .select { filter { isIn("id", chunk) } }
                .decodeList<QuestionDto>()
                .filter { it.isUngraded != true }
                .sumOf { it.points ?: 1.0 }
        }
    }

    /**
     * Links a quiz to its questions, chunked — confirmed in production (Logcat, PostgrestRestException
     * code 57014, "canceling statement due to statement timeout") that a SINGLE `quiz_questions` insert
     * of ~75 rows (a modest Full Test) can already blow Postgres's statement_timeout, while ~30 rows
     * consistently succeeds. Whatever is making each row expensive — an RLS WITH CHECK policy re-run
     * per row, an AFTER INSERT trigger, a missing index on a FK column — lives entirely server-side and
     * isn't something to fix from here; splitting one big statement into several smaller ones keeps each
     * individual statement's own work well under the timeout regardless of the underlying per-row cost,
     * the same reasoning as [sumQuestionPoints]'s chunking just above. 25/chunk is deliberately smaller
     * than that 40 — this is genuinely slow, not just large, so it gets a tighter margin.
     */
    private suspend fun insertQuizQuestions(quizId: String, questionIds: List<String>) {
        questionIds.chunked(25).forEachIndexed { chunkIndex, chunk ->
            val baseOrder = chunkIndex * 25
            supabase.from("quiz_questions").insert(
                chunk.mapIndexed { indexInChunk, questionId ->
                    QuizQuestionInsertDto(quizId = quizId, questionId = questionId, questionOrder = baseOrder + indexInChunk)
                }
            )
        }
    }

    /**
     * Creates a quiz and links the selected question bank questions to it, mirroring
     * createQuiz()/addQuestionsToQuiz() in the web app's supabaseService.ts. Visibility mirrors
     * the web app's CreateQuiz.tsx: `spec.visibilityType == "public"` (the default) is a public
     * shareable-link quiz; "all_learners"/"group" are enforced server-side by the verify-quiz-access
     * Edge Function at registration time (see TakeQuizViewModel).
     */
    suspend fun createQuiz(userId: String, spec: NewQuizSpec, questionIds: List<String>): AppResult<Quiz> = safeCall {
        val created = supabase.from("quizzes")
            .insert(
                QuizInsertDto(
                    title = spec.title,
                    description = spec.description,
                    createdBy = userId,
                    isPublic = spec.visibilityType == "public",
                    visibilityType = spec.visibilityType,
                    assignedGroupId = spec.assignedGroupId,
                    startsAt = spec.startsAt?.toString(),
                    endsAt = spec.endsAt?.toString(),
                    timeLimit = spec.timeLimit,
                    timeLimitType = spec.timeLimitType,
                    timePerQuestion = spec.timePerQuestion,
                    shuffleQuestions = spec.shuffleQuestions,
                    showResults = spec.showResults,
                    sendResultEmail = spec.sendResultEmail,
                    allowResultPdf = spec.allowResultPdf,
                    showLeaderboard = spec.showLeaderboard,
                    issueCertificate = spec.issueCertificate,
                    certificatePassScore = spec.certificatePassScore,
                    certificateTemplateId = spec.certificateTemplateId,
                    coverImageUrl = spec.coverImageUrl,
                    isOfflineExam = spec.isOfflineExam,
                    showContactDetails = spec.showContactDetails,
                    instructions = spec.instructions,
                    theme = "standard",
                    quizColor = spec.quizColor,
                    collectEmail = spec.collectEmail,
                    collectAddress = spec.collectAddress,
                    collectPhone = spec.collectPhone,
                    requireOtpVerification = spec.requireOtpVerification,
                    allowMultipleAttempts = spec.allowMultipleAttempts,
                    negativeMarkingMode = spec.negativeMarkingMode,
                    negativeMarkingValue = spec.negativeMarkingValue,
                    shareId = generateShareId()
                )
            ) { select() }
            .decodeSingle<QuizDto>()

        if (questionIds.isNotEmpty()) {
            insertQuizQuestions(created.id, questionIds)

            val maxPoints = sumQuestionPoints(questionIds)

            supabase.from("quizzes").update({ set("max_points", maxPoints) }) {
                filter { eq("id", created.id) }
            }
        }

        created.toDomain()
    }

    /** Updates a quiz's settings and replaces its linked questions — mirrors updateQuizInSupabase() in the web app. */
    suspend fun updateQuiz(quizId: String, spec: NewQuizSpec, questionIds: List<String>): AppResult<Quiz> = safeCall {
        val existing = supabase.from("quizzes")
            .select { filter { eq("id", quizId) } }
            .decodeSingle<QuizDto>()

        supabase.from("quizzes")
            .update(
                QuizInsertDto(
                    title = spec.title,
                    description = spec.description,
                    createdBy = existing.createdBy ?: "",
                    isPublic = spec.visibilityType == "public",
                    visibilityType = spec.visibilityType,
                    assignedGroupId = spec.assignedGroupId,
                    startsAt = spec.startsAt?.toString(),
                    endsAt = spec.endsAt?.toString(),
                    timeLimit = spec.timeLimit,
                    timeLimitType = spec.timeLimitType,
                    timePerQuestion = spec.timePerQuestion,
                    shuffleQuestions = spec.shuffleQuestions,
                    showResults = spec.showResults,
                    sendResultEmail = spec.sendResultEmail,
                    allowResultPdf = spec.allowResultPdf,
                    showLeaderboard = spec.showLeaderboard,
                    issueCertificate = spec.issueCertificate,
                    certificatePassScore = spec.certificatePassScore,
                    certificateTemplateId = if (spec.updateCertificateTemplate) spec.certificateTemplateId else existing.certificateTemplateId,
                    coverImageUrl = if (spec.updateCoverImage) spec.coverImageUrl else existing.coverImageUrl,
                    isOfflineExam = spec.isOfflineExam,
                    showContactDetails = spec.showContactDetails,
                    instructions = spec.instructions,
                    theme = existing.theme ?: "standard",
                    quizColor = spec.quizColor,
                    collectEmail = spec.collectEmail,
                    collectAddress = spec.collectAddress,
                    collectPhone = spec.collectPhone,
                    requireOtpVerification = spec.requireOtpVerification,
                    allowMultipleAttempts = spec.allowMultipleAttempts,
                    negativeMarkingMode = spec.negativeMarkingMode,
                    negativeMarkingValue = spec.negativeMarkingValue,
                    shareId = existing.shareId ?: generateShareId()
                )
            ) { filter { eq("id", quizId) } }

        supabase.from("quiz_questions").delete { filter { eq("quiz_id", quizId) } }

        val maxPoints = if (questionIds.isNotEmpty()) {
            insertQuizQuestions(quizId, questionIds)
            sumQuestionPoints(questionIds)
        } else {
            0.0
        }

        supabase.from("quizzes").update({ set("max_points", maxPoints) }) {
            filter { eq("id", quizId) }
        }

        supabase.from("quizzes")
            .select { filter { eq("id", quizId) } }
            .decodeSingle<QuizDto>()
            .toDomain()
    }

    /**
     * Builds the [NewQuizSpec] an Offline Exam uses under the hood — every setting besides title/
     * description/questions is fixed to the exact same default CreateQuizUiState seeds a brand-new
     * quiz with (see CreateQuizViewModel.kt), since an Offline Exam's own creation screen only ever
     * collects a title and questions. "#8b5cf6" mirrors QUIZ_COLOR_SWATCHES.first() there — inlined
     * rather than imported to avoid this repository depending on a ui.quizcreate constant.
     */
    private fun offlineExamSpec(title: String, description: String?): NewQuizSpec = NewQuizSpec(
        title = title.trim(),
        description = description,
        timeLimit = 10,
        timeLimitType = "overall",
        timePerQuestion = null,
        shuffleQuestions = false,
        showResults = true,
        sendResultEmail = true,
        allowResultPdf = true,
        showLeaderboard = false,
        issueCertificate = false,
        certificatePassScore = null,
        isOfflineExam = true,
        showContactDetails = false,
        instructions = null,
        quizColor = "#8b5cf6",
        collectEmail = true,
        collectAddress = false,
        collectPhone = false,
        requireOtpVerification = false,
        allowMultipleAttempts = false,
        negativeMarkingMode = "none",
        negativeMarkingValue = 1.0
    )

    /** Creates an Offline Exam — a real `quizzes` row flagged `is_offline_exam = true`, reusing
     *  [createQuiz] under the hood. See [offlineExamSpec] for the fixed settings this always uses. */
    suspend fun createOfflineExam(userId: String, title: String, description: String?, questionIds: List<String>): AppResult<Quiz> =
        createQuiz(userId, offlineExamSpec(title, description), questionIds)

    /** Updates an Offline Exam's title/description/questions, reusing [updateQuiz] under the hood.
     *  See [offlineExamSpec] for the fixed settings this always resets to on every save. */
    suspend fun updateOfflineExam(quizId: String, title: String, description: String?, questionIds: List<String>): AppResult<Quiz> =
        updateQuiz(quizId, offlineExamSpec(title, description), questionIds)

    /** Copies a quiz's settings and linked questions into a new quiz owned by the same creator. */
    suspend fun duplicateQuiz(quizId: String): AppResult<Quiz> = safeCall {
        val original = supabase.from("quizzes")
            .select { filter { eq("id", quizId) } }
            .decodeSingle<QuizDto>()

        val created = supabase.from("quizzes")
            .insert(
                QuizInsertDto(
                    title = "${original.title} (Copy)",
                    description = original.description,
                    createdBy = original.createdBy ?: "",
                    isPublic = original.isPublic ?: true,
                    visibilityType = original.visibilityType ?: "public",
                    assignedGroupId = original.assignedGroupId,
                    // A duplicate starts unscheduled even if the original had a window — the
                    // original's dates likely no longer make sense for a fresh copy.
                    startsAt = null,
                    endsAt = null,
                    timeLimit = original.timeLimit,
                    timeLimitType = original.timeLimitType ?: "total",
                    timePerQuestion = original.timePerQuestion,
                    shuffleQuestions = original.shuffleQuestions ?: false,
                    showResults = original.showResults ?: true,
                    sendResultEmail = original.sendResultEmail ?: false,
                    allowResultPdf = original.allowResultPdf ?: false,
                    showLeaderboard = original.showLeaderboard ?: true,
                    issueCertificate = original.issueCertificate ?: false,
                    certificatePassScore = original.certificatePassScore,
                    certificateTemplateId = original.certificateTemplateId,
                    coverImageUrl = original.coverImageUrl,
                    isOfflineExam = original.isOfflineExam ?: false,
                    showContactDetails = original.showContactDetails ?: false,
                    instructions = original.instructions,
                    theme = original.theme ?: "standard",
                    quizColor = original.quizColor ?: "#6366f1",
                    collectEmail = original.collectEmail ?: false,
                    collectAddress = original.collectAddress ?: false,
                    collectPhone = original.collectPhone ?: false,
                    requireOtpVerification = original.requireOtpVerification ?: false,
                    allowMultipleAttempts = original.allowMultipleAttempts ?: true,
                    negativeMarkingMode = original.negativeMarkingMode ?: "none",
                    negativeMarkingValue = original.negativeMarkingValue ?: 1.0,
                    shareId = generateShareId()
                )
            ) { select() }
            .decodeSingle<QuizDto>()

        val originalQuestions = supabase.from("quiz_questions")
            .select {
                filter { eq("quiz_id", quizId) }
                order("question_order", Order.ASCENDING)
            }
            .decodeList<QuizQuestionInsertDto>()

        if (originalQuestions.isNotEmpty()) {
            supabase.from("quiz_questions").insert(
                originalQuestions.mapIndexed { index, qq ->
                    QuizQuestionInsertDto(quizId = created.id, questionId = qq.questionId, questionOrder = qq.questionOrder.takeIf { it >= 0 } ?: index)
                }
            )

            supabase.from("quizzes").update({ set("max_points", original.maxPoints ?: 0.0) }) {
                filter { eq("id", created.id) }
            }
        }

        created.toDomain()
    }

    private fun generateShareId(): String {
        val bytes = ByteArray(9)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
