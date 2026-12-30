package com.quizmaker.android.repository

import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.network.safeCall
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuizForTaking
import com.quizmaker.android.data.model.toDomain
import com.quizmaker.android.data.remote.dto.OtpFunctionResponse
import com.quizmaker.android.data.remote.dto.QuizAnswerDetailInsertDto
import com.quizmaker.android.data.remote.dto.QuizDto
import com.quizmaker.android.data.remote.dto.QuestionDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import com.quizmaker.android.data.remote.dto.QuizQuestionJoinDto
import com.quizmaker.android.data.remote.dto.QuizResponseDto
import com.quizmaker.android.data.remote.dto.QuizResponseInsertDto
import com.quizmaker.android.data.remote.dto.SendOtpRequest
import com.quizmaker.android.data.remote.dto.VerifyOtpRequest
import com.quizmaker.android.data.remote.dto.VerifyQuizAccessRequest
import com.quizmaker.android.data.remote.dto.VerifyQuizAccessResponse
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Powers the guest "take quiz via share link" flow — mirrors getQuizByShareId(),
 * submitQuizResponseInSupabase(), and the send-otp/verify-otp Edge Function calls in the web app.
 * Phase 1 scope: public shareable-link quizzes only (no learner/group-gated access).
 */
@Singleton
class QuizTakingRepository @Inject constructor(
    private val supabase: SupabaseClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getQuizByShareId(shareId: String): AppResult<QuizForTaking> = safeCall {
        val quizDto = supabase.from("quizzes")
            .select { filter { eq("share_id", shareId) } }
            .decodeSingleOrNull<QuizDto>()
            ?: throw NoSuchElementException("This quiz link is invalid or the quiz has been removed.")

        if (quizDto.serverScored) {
            val paper = supabase.postgrest.rpc("exam_paper", buildJsonObject { put("p_link", shareId) })
                .decodeList<QuestionDto>().map { it.toDomain() }
            check(paper.isNotEmpty()) { "No questions available." }
            return@safeCall QuizForTaking(quizDto.toDomain(),
                if (quizDto.shuffleQuestions == true) paper.shuffled() else paper, serverScored = true)
        }

        val joined = supabase.from("quiz_questions")
            .select(Columns.raw("question_order, questions(*, options(*))")) {
                filter { eq("quiz_id", quizDto.id) }
                order("question_order", Order.ASCENDING)
            }
            .decodeList<QuizQuestionJoinDto>()

        val questions: List<Question> = joined
            .sortedBy { it.questionOrder }
            .map { it.questions.toDomain() }
            .let { list -> if (quizDto.shuffleQuestions == true) list.shuffled() else list }

        QuizForTaking(quiz = quizDto.toDomain(), questions = questions)
    }

    @Serializable
    data class Attempt(val token: String, val seconds: Int)

    @Serializable
    private data class ExamResult(val earned: Double? = null)

    suspend fun beginExam(link: String, email: String) = safeCall {
        supabase.postgrest.rpc("exam_begin", buildJsonObject {
            put("p_link", link)
            put("p_email", email)
        }).decodeAs<Attempt>()
    }

    suspend fun finishExam(token: String, name: String, phone: String, answers: JsonObject) = safeCall {
        supabase.postgrest.rpc("exam_submit", buildJsonObject {
            put("p_token", token)
            put("p_name", name)
            put("p_phone", phone)
            put("p_answers", answers)
        }).decodeAs<ExamResult>().earned ?: 0.0
    }

    suspend fun hasCompletedQuiz(quizId: String, email: String): AppResult<Boolean> = safeCall {
        supabase.from("quiz_responses")
            .select {
                filter {
                    eq("quiz_id", quizId)
                    eq("user_email", email)
                    eq("completed", true)
                }
                limit(1)
            }
            .decodeList<QuizResponseDto>()
            .isNotEmpty()
    }

    suspend fun sendOtp(email: String, quizId: String, quizTitle: String): AppResult<Unit> = safeCall {
        val response = supabase.functions.invoke("send-otp") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SendOtpRequest(email = email, quizId = quizId, quizTitle = quizTitle)))
        }
        val result = json.decodeFromString<OtpFunctionResponse>(response.bodyAsText())
        if (!result.success) error(result.error ?: "Failed to send the verification code.")
    }

    suspend fun verifyOtp(email: String, quizId: String, otpCode: String): AppResult<Unit> = safeCall {
        val response = supabase.functions.invoke("verify-otp") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(VerifyOtpRequest(email = email, quizId = quizId, otpCode = otpCode)))
        }
        val result = json.decodeFromString<OtpFunctionResponse>(response.bodyAsText())
        if (!result.success) error(result.error ?: "Invalid or expired verification code.")
    }

    /**
     * Checks whether [userEmail] may take a non-public (all_learners/group) quiz — calls the same
     * `verify-quiz-access` Edge Function the web app already uses (TakeQuiz.tsx), so the
     * learner-roster/group-membership lookup lives in one place shared by both apps. Only meaningful
     * when the quiz's own visibilityType isn't "public" — see TakeQuizViewModel.submitRegistration().
     */
    suspend fun verifyQuizAccess(quizId: String, userEmail: String): AppResult<VerifyQuizAccessResponse> = safeCall {
        val response = supabase.functions.invoke("verify-quiz-access") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(VerifyQuizAccessRequest(quizId = quizId, userEmail = userEmail)))
        }
        json.decodeFromString<VerifyQuizAccessResponse>(response.bodyAsText())
    }

    /**
     * Submits the response + per-question answer details, and returns the earned raw point total.
     *
     * `quiz_responses.score` stores a PERCENTAGE (0-100), not raw points — matching the web app's
     * own convention (see its leaderboard fallback: `Math.round((score/100)*maxPoints)`). [maxPoints]
     * is the sum of points across graded (non-ungraded) questions, used only to convert to that
     * percentage; the raw point total is still what's returned for the on-screen result.
     */
    suspend fun submitQuizResponse(
        quizId: String,
        quizCreatorId: String,
        userEmail: String,
        userName: String?,
        phoneNumber: String?,
        answers: List<GradedAnswer>,
        maxPoints: Double
    ): AppResult<Double> = safeCall {
        // Per-question pointsEarned (written to quiz_answer_details below) can be negative — that's
        // the whole point of negative marking. Only the TOTAL floors at 0, so a student's overall
        // score/percentage never displays as negative.
        val totalScore = answers.sumOf { it.pointsEarned }.coerceAtLeast(0.0)
        val scorePercent = if (maxPoints > 0) (totalScore * 100.0 / maxPoints).roundToInt().coerceAtLeast(0) else 0

        val response = supabase.from("quiz_responses")
            .insert(
                QuizResponseInsertDto(
                    quizId = quizId,
                    userEmail = userEmail,
                    userName = userName,
                    phoneNumber = phoneNumber,
                    score = scorePercent,
                    completed = true,
                    cancelled = false,
                    tabSwitches = 0,
                    device = "Android",
                    location = null,
                    completedAt = Clock.System.now().toString()
                )
            ) { select() }
            .decodeSingle<QuizResponseDto>()

        if (answers.isNotEmpty()) {
            supabase.from("quiz_answer_details").insert(
                answers.map { answer ->
                    QuizAnswerDetailInsertDto(
                        responseId = response.id,
                        questionId = answer.questionId,
                        questionText = answer.questionText,
                        questionType = answer.questionType,
                        answer = answer.answerText,
                        selectedOptionId = answer.selectedOptionId,
                        selectedOptionText = answer.selectedOptionText,
                        correctOptionId = answer.correctOptionId,
                        correctOptionText = answer.correctOptionText,
                        isCorrect = answer.isCorrect,
                        pointsEarned = answer.pointsEarned,
                        status = answer.status
                    )
                }
            )
        }

        // Best-effort, never blocks or fails the student's own submission — if the creator hasn't
        // turned on Auto Create Learners (or this row already exists) the function itself is a
        // no-op; see supabase/sql/learner_auto_create.sql for why this is a security-definer RPC
        // rather than a direct insert (this session has no auth relationship to the quiz creator).
        if (userEmail.contains("@") && userEmail != "anonymous@yunolms.com") {
            runCatching {
                supabase.postgrest.rpc(
                    "auto_create_learner_if_enabled",
                    buildJsonObject {
                        put("p_creator_id", quizCreatorId)
                        put("p_name", userName?.ifBlank { null } ?: userEmail.substringBefore("@"))
                        put("p_email", userEmail)
                    }
                )
            }
        }

        totalScore
    }
}

/** One graded answer, computed client-side before submission. */
data class GradedAnswer(
    val questionId: String,
    val questionText: String,
    val questionType: String,
    val answerText: String?,
    val selectedOptionId: String?,
    val selectedOptionText: String?,
    val correctOptionId: String?,
    val correctOptionText: String?,
    val isCorrect: Boolean,
    val pointsEarned: Double,
    val status: String
)
