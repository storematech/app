package com.quizmaker.android.data.model

import com.quizmaker.android.BuildConfig
import com.quizmaker.android.data.remote.dto.QuizDto
import kotlinx.datetime.Instant

/** Domain-level quiz — mirrors the `Quiz` interface in the web app's src/types/index.ts (Phase 1 subset). */
data class Quiz(
    val id: String,
    val title: String,
    val description: String,
    val createdBy: String,
    val shareId: String,
    val isClosed: Boolean,
    val showLeaderboard: Boolean,
    val issueCertificate: Boolean = false,
    val certificatePassScore: Int? = null,
    /** True for a real exam row in `quizzes` flagged as an "Offline Exam" — same table/columns as
     *  any other quiz, just listed separately (see QuizRepository.getOfflineExams()). */
    val isOfflineExam: Boolean = false,
    val allowMultipleAttempts: Boolean,
    val requireOtpVerification: Boolean,
    val timeLimit: Int?,
    val timeLimitType: String,
    val timePerQuestion: Int?,
    val shuffleQuestions: Boolean,
    val showResults: Boolean,
    val sendResultEmail: Boolean,
    val allowResultPdf: Boolean,
    val showContactDetails: Boolean,
    val instructions: String?,
    val collectEmail: Boolean,
    val collectAddress: Boolean,
    val collectPhone: Boolean,
    val quizColor: String,
    val maxPoints: Double,
    /** 'none' | 'uniform' | 'per_question' — see quiz_negative_marking_mode.sql. Authoring-time
     *  metadata only; grading always reads each question's own negative_points. */
    val negativeMarkingMode: String,
    val negativeMarkingValue: Double,
    val createdAt: Instant?,
    /** Optional attempt window — null means no restriction, matching every quiz created before
     *  this field existed. See TakeQuizViewModel.loadQuiz() for how these gate access. */
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
    /** 'public' | 'all_learners' | 'group' — mirrors the web app's CreateQuiz.tsx visibilityType.
     *  'public' (the default) is today's only behavior: anyone with the share link can take it. */
    val visibilityType: String = "public",
    val assignedGroupId: String? = null,
    val certificateTemplateId: String? = null,
    val coverImageUrl: String? = null,
    val showAnswerImmediately: Boolean? = null
) {
    val shareUrl: String get() = "${BuildConfig.QUIZ_SHARE_BASE_URL}/take-quiz/$shareId"

    fun immediateAnswerFor(question: Question): QuestionOption? {
        if (question.type != QuestionType.SINGLE_CHOICE || !(showAnswerImmediately ?: question.showAnswerImmediately)) return null
        return question.options.firstOrNull { it.isCorrect }
    }
}

/** Bundles the fields collected across the Create Quiz stepper into one payload for QuizRepository.createQuiz(). */
data class NewQuizSpec(
    val title: String,
    val description: String?,
    val timeLimit: Int?,
    val timeLimitType: String,
    val timePerQuestion: Int?,
    val shuffleQuestions: Boolean,
    val showResults: Boolean,
    val sendResultEmail: Boolean,
    val allowResultPdf: Boolean,
    val showLeaderboard: Boolean,
    val issueCertificate: Boolean,
    val certificatePassScore: Int?,
    /** Defaults to false for a regular quiz built through the Create Quiz wizard — set true only
     *  via QuizRepository.createOfflineExam()/updateOfflineExam(). */
    val isOfflineExam: Boolean = false,
    val showContactDetails: Boolean,
    val instructions: String?,
    val quizColor: String,
    val collectEmail: Boolean,
    val collectAddress: Boolean,
    val collectPhone: Boolean,
    val requireOtpVerification: Boolean,
    val allowMultipleAttempts: Boolean,
    val negativeMarkingMode: String,
    val negativeMarkingValue: Double,
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
    val visibilityType: String = "public",
    val assignedGroupId: String? = null,
    val certificateTemplateId: String? = null,
    val updateCertificateTemplate: Boolean = false,
    val coverImageUrl: String? = null,
    val updateCoverImage: Boolean = false
)

fun QuizDto.toDomain(): Quiz = Quiz(
    id = id,
    title = title,
    description = description.orEmpty(),
    createdBy = createdBy.orEmpty(),
    shareId = shareId.orEmpty(),
    isClosed = isClosed ?: false,
    showLeaderboard = showLeaderboard ?: false,
    issueCertificate = issueCertificate ?: false,
    certificatePassScore = certificatePassScore,
    isOfflineExam = isOfflineExam ?: false,
    allowMultipleAttempts = allowMultipleAttempts ?: true,
    requireOtpVerification = requireOtpVerification ?: false,
    timeLimit = timeLimit,
    timeLimitType = timeLimitType ?: "overall",
    timePerQuestion = timePerQuestion,
    shuffleQuestions = shuffleQuestions ?: false,
    showResults = showResults ?: true,
    sendResultEmail = sendResultEmail ?: true,
    allowResultPdf = allowResultPdf ?: true,
    showContactDetails = showContactDetails ?: false,
    instructions = instructions,
    collectEmail = collectEmail ?: true,
    collectAddress = collectAddress ?: false,
    collectPhone = collectPhone ?: false,
    quizColor = quizColor ?: "#8b5cf6",
    maxPoints = maxPoints ?: 0.0,
    negativeMarkingMode = negativeMarkingMode ?: "none",
    negativeMarkingValue = negativeMarkingValue ?: 1.0,
    createdAt = createdAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    startsAt = startsAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    endsAt = endsAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    visibilityType = visibilityType ?: "public",
    assignedGroupId = assignedGroupId,
    certificateTemplateId = certificateTemplateId,
    coverImageUrl = coverImageUrl,
    showAnswerImmediately = showAnswerImmediately
)
