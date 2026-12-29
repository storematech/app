package com.quizmaker.android.core.navigation

import android.net.Uri

/** Sealed set of navigable destinations. Plain string routes — simplest thing that works reliably. */
sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object ForgotPassword : Screen("forgot_password")
    data object CollectPhone : Screen("collect_phone")
    data object NotificationPermission : Screen("notification_permission")
    data object AppIntro : Screen("app_intro")
    data object TrialEnded : Screen("trial_ended")

    data object AiQuiz : Screen("ai_quiz?source={source}") {
        /** [source] = "questions" when launched from the Question Bank's AI button (Add Questions mode). */
        fun createRoute(source: String? = null): String = "ai_quiz?source=${source.orEmpty()}"
    }
    /** AI Quiz's second mode — a real exam's full structure, as opposed to AiQuiz's single prompt. */
    data object FullTest : Screen("full_test")
    data object Dashboard : Screen("dashboard")
    data object QuizList : Screen("quiz_list")
    /** "Offline Exam" list — a real `quizzes` row flagged `is_offline_exam = true`, listed
     *  separately from the main Quiz List. Screen itself is built in a follow-up pass; only the
     *  route is wired up here (see NavGraph.kt's placeholder composable). */
    data object OfflineExamList : Screen("offline_exam_list")

    /** [editQuizId] absent/blank = create mode; present = editing that existing Offline Exam.
     *  Same optional-query-param shape as CreateQuiz's preselectedIds/prefilledTitle above. */
    data object CreateOfflineExam : Screen("create_offline_exam?editQuizId={editQuizId}") {
        fun createRoute(editQuizId: String? = null): String = "create_offline_exam?editQuizId=${editQuizId.orEmpty()}"
    }
    /** Live, editable paper preview shown before an Offline Exam's PDF is downloaded — lets the
     *  user tweak the letterhead (business name/address/subtitle/logo) and see it reflected on the
     *  actual paper before saving that letterhead and sharing the PDF. */
    data object OfflineExamPaperPreview : Screen("offline_exam_paper_preview/{quizId}") {
        fun createRoute(quizId: String): String = "offline_exam_paper_preview/$quizId"
    }
    data object Questions : Screen("questions")
    data object More : Screen("more")
    data object PptMaker : Screen("ppt_maker")
    data object AiMarking : Screen("ai_marking")
    data object Assignments : Screen("assignments")
    data object CourseBuilder : Screen("course_builder")
    data object LiveQuizzes : Screen("live_quizzes")
    data object LiveQuizHost : Screen("live_quiz_host/{liveQuizId}") {
        fun createRoute(id: String) = "live_quiz_host/$id"
    }
    data object TeacherInvitations : Screen("teacher_invitations")
    data object PaidTests : Screen("paid-tests")
    data object Games : Screen("games")
    data object AiQuestionImport : Screen("ai_question_import")
    data object Flashcards : Screen("flashcards")
    data object StudyFlashcards : Screen("study_flashcards/{shareId}") {
        fun createRoute(shareId: String) = "study_flashcards/$shareId"
    }
    data object Profile : Screen("profile")
    data object Settings : Screen("settings")
    data object ReportDesign : Screen("report_design")
    data object CertificateDesigner : Screen("certificate_designer")
    data object BusinessCard : Screen("business_card")

    data object QuizDetail : Screen("quiz_detail/{quizId}") {
        fun createRoute(quizId: String) = "quiz_detail/$quizId"
    }

    /** Shows the share QR code and quick actions after creating a quiz. */
    data object QuizCreated : Screen("quiz_created/{quizId}") {
        fun createRoute(quizId: String) = "quiz_created/$quizId"
    }

    data object CreateQuiz : Screen("create_quiz?preselectedIds={preselectedIds}&prefilledTitle={prefilledTitle}&live={live}") {
        /** [preselectedIds] pre-checks these questions on the Questions step, and [prefilledTitle] seeds the
         *  title field — both used when arriving from the AI quiz flow. [prefilledTitle] is percent-encoded
         *  since it's arbitrary free text (the AI's own suggested title) that could otherwise break this
         *  hand-built query string (spaces, "&", "#", etc.) — see CreateQuizViewModel's matching Uri.decode. */
        fun createRoute(preselectedIds: List<String> = emptyList(), prefilledTitle: String? = null, live: Boolean = false): String =
            "create_quiz?preselectedIds=${preselectedIds.joinToString(",")}&prefilledTitle=${Uri.encode(prefilledTitle.orEmpty())}&live=$live"
    }

    data object EditQuiz : Screen("edit_quiz/{quizId}") {
        fun createRoute(quizId: String) = "edit_quiz/$quizId"
    }

    data object Leaderboard : Screen("leaderboard/{quizId}") {
        fun createRoute(quizId: String) = "leaderboard/$quizId"
    }

    data object MasterPaper : Screen("master_paper/{quizId}") {
        fun createRoute(quizId: String) = "master_paper/$quizId"
    }

    data object QuizAnalysis : Screen("quiz_analysis/{quizId}") {
        fun createRoute(quizId: String) = "quiz_analysis/$quizId"
    }

    data object ManualMarking : Screen("manual_marking/{quizId}") {
        fun createRoute(quizId: String) = "manual_marking/$quizId"
    }

    data object QuizDetailView : Screen("quiz_detail_view/{quizId}") {
        fun createRoute(quizId: String) = "quiz_detail_view/$quizId"
    }

    data object ResponseDetail : Screen("response_detail/{responseId}") {
        fun createRoute(responseId: String) = "response_detail/$responseId"
    }

    data object Responses : Screen("responses")
    data object ReportedQuestions : Screen("reported_questions")
    data object Revision : Screen("revision")

    data object Classes : Screen("classes")
    data object ClassesIntro : Screen("classes_intro")
    data object Learners : Screen("learners")
    data object LearnersIntro : Screen("learners_intro")

    data object ClassDashboard : Screen("class_dashboard/{classId}?linkQuizzes={linkQuizzes}") {
        fun createRoute(classId: String, linkQuizzes: Boolean = false) = "class_dashboard/$classId?linkQuizzes=$linkQuizzes"
    }

    data object ClassWeakLearners : Screen("class_weak_learners/{classId}") {
        fun createRoute(classId: String) = "class_weak_learners/$classId"
    }

    data object Tools : Screen("tools")
    data object ToolsIntro : Screen("tools_intro")

    /** [template] = index into ONBOARDING_FORM_TEMPLATES to open straight into the create sheet
     *  pre-filled, from ExploreTemplatesScreen — null/absent for a plain visit to this list. */
    data object OnboardingForms : Screen("onboarding_forms?template={template}") {
        fun createRoute(template: Int? = null) = "onboarding_forms?template=${template ?: -1}"
    }

    data object OnboardingSubmissions : Screen("onboarding_submissions/{formId}") {
        fun createRoute(formId: String) = "onboarding_submissions/$formId"
    }

    data object FeedbackForms : Screen("feedback_forms?template={template}") {
        fun createRoute(template: Int? = null) = "feedback_forms?template=${template ?: -1}"
    }

    data object FeedbackSubmissions : Screen("feedback_submissions/{formId}") {
        fun createRoute(formId: String) = "feedback_submissions/$formId"
    }

    data object Polls : Screen("polls?template={template}") {
        fun createRoute(template: Int? = null) = "polls?template=${template ?: -1}"
    }

    data object PollResults : Screen("poll_results/{pollId}") {
        fun createRoute(pollId: String) = "poll_results/$pollId"
    }

    data object Voting : Screen("voting?template={template}") {
        fun createRoute(template: Int? = null) = "voting?template=${template ?: -1}"
    }

    data object VotingResults : Screen("voting_results/{campaignId}") {
        fun createRoute(campaignId: String) = "voting_results/$campaignId"
    }

    data object RsvpEvents : Screen("rsvp_events?template={template}") {
        fun createRoute(template: Int? = null) = "rsvp_events?template=${template ?: -1}"
    }

    data object RsvpRegistrations : Screen("rsvp_registrations/{eventId}") {
        fun createRoute(eventId: String) = "rsvp_registrations/$eventId"
    }

    /** Single combined "browse every tool's templates" screen (replaces 5 separate per-tool
     *  galleries) — sections stack vertically, one per tool, each a horizontally-swipeable row. */
    data object ExploreTemplates : Screen("explore_templates")

    data object Pricing : Screen("pricing")
    data object FeatureTour : Screen("feature_tour")
    data object Faq : Screen("faq")
    data object ImportQuestions : Screen("import_questions")

    /** Pro-only gate screen the Dashboard's "Learner App" quick action opens — no self-serve
     *  learner-facing app yet, so this just explains that and routes to WhatsApp support. */
    data object LearnerApp : Screen("learner_app")

    /** Opens in the app or from the share link at https://yunolms.com/take-quiz/{shareId}. */
    data object TakeQuiz : Screen("take_quiz/{shareId}") {
        fun createRoute(shareId: String) = "take_quiz/${Uri.encode(shareId)}"
    }
}
