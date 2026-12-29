package com.quizmaker.android.core.navigation

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.quizmaker.android.core.analytics.AnalyticsViewModel
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoDark
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.ui.aiquiz.AiQuizScreen
import com.quizmaker.android.ui.appintro.AppIntroScreen
import com.quizmaker.android.ui.businesscard.BusinessCardScreen
import com.quizmaker.android.ui.studio.CertificateTemplatesScreen
import com.quizmaker.android.ui.fulltest.FullTestScreen
import com.quizmaker.android.ui.auth.CollectPhoneScreen
import com.quizmaker.android.ui.auth.ForgotPasswordScreen
import com.quizmaker.android.ui.auth.LoginScreen
import com.quizmaker.android.ui.classdashboard.ClassDashboardScreen
import com.quizmaker.android.ui.classlist.ClassListScreen
import com.quizmaker.android.ui.classlist.ClassesIntroScreen
import com.quizmaker.android.ui.classlist.ClassesIntroViewModel
import com.quizmaker.android.ui.classweaklearners.ClassWeakLearnersScreen
import com.quizmaker.android.ui.learners.LearnersIntroScreen
import com.quizmaker.android.ui.learners.LearnersIntroViewModel
import com.quizmaker.android.ui.learners.LearnersScreen
import com.quizmaker.android.ui.tools.ExploreTemplatesScreen
import com.quizmaker.android.ui.tools.ToolsIntroScreen
import com.quizmaker.android.ui.tools.ToolsIntroViewModel
import com.quizmaker.android.ui.tools.ToolsScreen
import com.quizmaker.android.data.model.FEEDBACK_FORM_TEMPLATES
import com.quizmaker.android.data.model.ONBOARDING_FORM_TEMPLATES
import com.quizmaker.android.data.model.POLL_TEMPLATES
import com.quizmaker.android.data.model.RSVP_EVENT_TEMPLATES
import com.quizmaker.android.data.model.VOTING_TEMPLATES
import com.quizmaker.android.ui.tools.feedback.FeedbackFormListScreen
import com.quizmaker.android.ui.tools.feedback.FeedbackSubmissionsScreen
import com.quizmaker.android.ui.tools.onboarding.OnboardingFormListScreen
import com.quizmaker.android.ui.tools.onboarding.OnboardingSubmissionsScreen
import com.quizmaker.android.ui.tools.poll.PollListScreen
import com.quizmaker.android.ui.tools.poll.PollResultsScreen
import com.quizmaker.android.ui.tools.rsvp.RsvpEventListScreen
import com.quizmaker.android.ui.tools.rsvp.RsvpRegistrationsScreen
import com.quizmaker.android.ui.tools.voting.VotingListScreen
import com.quizmaker.android.ui.tools.voting.VotingResultsScreen
import com.quizmaker.android.ui.common.AlertHost
import com.quizmaker.android.ui.common.AppLoadingScreen
import com.quizmaker.android.ui.dashboard.DashboardScreen
import com.quizmaker.android.ui.featuretour.FeatureTourScreen
import com.quizmaker.android.ui.faq.FaqScreen
import com.quizmaker.android.ui.importquestions.ImportQuestionsScreen
import com.quizmaker.android.ui.leaderboard.LeaderboardScreen
import com.quizmaker.android.ui.learnerapp.LearnerAppScreen
import com.quizmaker.android.ui.manualmarking.ManualMarkingScreen
import com.quizmaker.android.ui.masterpaper.MasterPaperScreen
import com.quizmaker.android.ui.more.MoreScreen
import com.quizmaker.android.ui.studio.AiMarkingScreen
import com.quizmaker.android.ui.studio.AssignmentStudioScreen
import com.quizmaker.android.ui.studio.CourseBuilderScreen
import com.quizmaker.android.ui.studio.LiveQuizzesScreen
import com.quizmaker.android.ui.studio.TeacherInvitationsScreen
import com.quizmaker.android.ui.studio.GamesScreen
import com.quizmaker.android.ui.studio.AiQuestionImportScreen
import com.quizmaker.android.ui.studio.QuestionPaperScannerSheet
import com.quizmaker.android.ui.studio.FlashcardsScreen
import com.quizmaker.android.ui.studio.PptMakerScreen
import com.quizmaker.android.ui.notifications.NotificationPermissionScreen
import com.quizmaker.android.ui.offlineexam.CreateOfflineExamScreen
import com.quizmaker.android.ui.offlineexam.OfflineExamListScreen
import com.quizmaker.android.ui.offlineexam.OfflineExamPaperPreviewScreen
import com.quizmaker.android.ui.pricing.PricingScreen
import com.quizmaker.android.ui.profile.ProfileScreen
import com.quizmaker.android.ui.questionbank.QuestionBankScreen
import com.quizmaker.android.ui.quizanalysis.QuizAnalysisScreen
import com.quizmaker.android.ui.quizcreate.CreateQuizScreen
import com.quizmaker.android.ui.quizcreated.QuizCreatedScreen
import com.quizmaker.android.ui.quizdetail.QuizDetailScreen
import com.quizmaker.android.ui.quizdetailview.QuizDetailViewScreen
import com.quizmaker.android.ui.quizlist.QuizListScreen
import com.quizmaker.android.ui.revision.RevisionScreen
import com.quizmaker.android.ui.responsedetail.ResponseDetailScreen
import com.quizmaker.android.ui.reportedquestions.ReportedQuestionsScreen
import com.quizmaker.android.ui.responses.ResponsesScreen
import com.quizmaker.android.ui.settings.ReportDesignScreen
import com.quizmaker.android.ui.settings.SettingsScreen
import com.quizmaker.android.ui.takequiz.TakeQuizScreen
import com.quizmaker.android.ui.trial.TrialEndedScreen
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch

private val authRoutes = setOf(Screen.Login.route, Screen.ForgotPassword.route)

/** Where a resolved post-auth gate lands. Only ever called with LOGGED_IN/NEEDS_PHONE/
 *  NEEDS_NOTIFICATION_PERMISSION/NEEDS_APP_INTRO/TRIAL_JUST_STARTED/TRIAL_ENDED in practice —
 *  LOADING/LOGGED_OUT are handled separately by their callers. */
private fun SessionGate.toRoute(): String = when (this) {
    SessionGate.NEEDS_PHONE -> Screen.CollectPhone.route
    SessionGate.NEEDS_NOTIFICATION_PERMISSION -> Screen.NotificationPermission.route
    SessionGate.NEEDS_APP_INTRO -> Screen.AppIntro.route
    // No more standalone congrats screen — routes straight into the app on AiQuiz, same
    // destination that screen's "Start Journey" button used to send a brand-new user to.
    SessionGate.TRIAL_JUST_STARTED -> Screen.AiQuiz.createRoute()
    SessionGate.TRIAL_ENDED -> Screen.TrialEnded.route
    SessionGate.LOGGED_IN, SessionGate.LOGGED_OUT, SessionGate.LOADING, SessionGate.CONNECTING -> Screen.Dashboard.route
}

// [route] is the destination's route *pattern* (used to detect the active tab); [navigateRoute]
// is what actually gets passed to navigate() — for AiQuiz that must be a resolved route since its
// pattern carries an unfilled {source} placeholder.
private data class BottomTab(
    val route: String,
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector,
    val navigateRoute: String = route
)

private val bottomTabs = listOf(
    BottomTab(Screen.Dashboard.route, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    BottomTab(Screen.AiQuiz.route, "AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, navigateRoute = Screen.AiQuiz.createRoute()),
    BottomTab(Screen.QuizList.route, "Quizzes", Icons.AutoMirrored.Filled.Article, Icons.AutoMirrored.Outlined.Article),
    BottomTab(Screen.Questions.route, "Questions", Icons.Filled.Quiz, Icons.Outlined.Quiz),
    BottomTab(Screen.More.route, "More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz)
)

@Composable
fun QuizMakerNavGraph(
    navController: NavHostController = rememberNavController(),
    pendingResponseId: String? = null,
    onConsumedPendingResponse: () -> Unit = {},
    pendingQuizShareId: String? = null,
    onConsumedQuizShareLink: () -> Unit = {},
    pendingFlashcardShareId: String? = null,
    onConsumedFlashcardShareLink: () -> Unit = {}
) {
    val sessionViewModel: SessionViewModel = hiltViewModel()
    val analyticsViewModel: AnalyticsViewModel = hiltViewModel()
    val gate by sessionViewModel.gate.collectAsState()
    val sessionStatus by sessionViewModel.sessionStatus.collectAsState()

    val online by sessionViewModel.online.collectAsState()
    val connectionMessage = when {
        !online -> "No internet connection"
        sessionStatus is SessionStatus.RefreshFailure -> "Unable to connect. Retrying…"
        else -> null
    }
    if (gate == SessionGate.CONNECTING) {
        AppLoadingScreen(connectionMessage ?: "Slow connection. Checking your session…")
        return
    }
    if (gate == SessionGate.LOADING) {
        AppLoadingScreen()
        return
    }

    // A quiz-submission notification tap while the app was backgrounded/killed — only once we're
    // actually past every onboarding gate, so it can't jump ahead of phone collection / trial screens.
    LaunchedEffect(pendingResponseId, gate) {
        if (pendingResponseId != null && gate == SessionGate.LOGGED_IN) {
            navController.navigate(Screen.ResponseDetail.createRoute(pendingResponseId))
            onConsumedPendingResponse()
        }
    }

    // Keep navigation in sync with sign-in/sign-out that happens after first composition
    // (e.g. the user taps "Sign out" on Profile, or a login call succeeds).
    LaunchedEffect(sessionStatus) {
        val onAuthScreen = navController.currentDestination?.route in authRoutes
        when (sessionStatus) {
            is SessionStatus.Authenticated -> if (onAuthScreen) {
                // A fresh sign-in/sign-up — same gate check the cold-start gate below does, so a
                // brand-new or pre-existing account never reaches Dashboard without first passing
                // through phone collection / trial-started / trial-ended as appropriate.
                navController.navigate(sessionViewModel.resolvePostAuthGate().toRoute()) {
                    popUpTo(0) { inclusive = true }
                }
            }
            is SessionStatus.NotAuthenticated -> if (!onAuthScreen) {
                navController.navigate(Screen.Login.route) {
                    popUpTo(0) { inclusive = true }
                }
                // popUpTo(0) only clears the *live* back stack — bottom-tab destinations parked via
                // saveState=true (see YunoBottomBar below) keep their saved NavBackStackEntry, and
                // with it the Hilt ViewModelStore for e.g. DashboardViewModel/MoreViewModel, alive in
                // NavController's internal saved-state map. Without this, signing in as a different
                // account and tapping back to that tab reattaches the *previous* account's ViewModel
                // instance verbatim (still showing data from its one-time init-block fetch) until the
                // process is killed and restarted. clearBackStack discards that saved state so every
                // tab starts fresh — this is the documented fix for multi-account sign-out with saved
                // bottom-nav state.
                bottomTabs.forEach { navController.clearBackStack(it.route) }
            }
            else -> Unit
        }
    }

    LaunchedEffect(pendingQuizShareId) {
        if (pendingQuizShareId != null) {
            navController.navigate(Screen.TakeQuiz.createRoute(pendingQuizShareId))
            onConsumedQuizShareLink()
        }
    }

    // gate was decided atomically (in the same coroutine step as the sessionStatus read below),
    // so this can't disagree with sessionStatus the way two independently-updating StateFlows could.
    LaunchedEffect(pendingFlashcardShareId) {
        if (pendingFlashcardShareId != null) {
            navController.navigate(Screen.StudyFlashcards.createRoute(pendingFlashcardShareId))
            onConsumedFlashcardShareLink()
        }
    }

    val startDestination = if (gate == SessionGate.LOGGED_OUT) Screen.Login.route else gate.toRoute()

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }
    val guideOwner = if (gate == SessionGate.LOGGED_IN) sessionViewModel.guideOwner() else null
    var guideExpanded by androidx.compose.runtime.saveable.rememberSaveable(guideOwner) { mutableStateOf(false) }
    var guideCreateHint by remember { mutableStateOf("create") }
    var guideAiHint by remember { mutableStateOf("ai") }
    val isDashboard = currentRoute == Screen.Dashboard.route

    // One spot covers every screen's screen_view instead of each screen self-reporting — the raw
    // route pattern (e.g. "quiz_detail/{quizId}") is used as the screen name rather than a filled-in
    // route, so Firebase groups all instances of the same screen together regardless of which quiz/
    // response/etc. was open.
    LaunchedEffect(currentRoute) {
        currentRoute?.let { analyticsViewModel.logScreenView(it) }
    }

    // Dashboard manages its own status bar icon color dynamically (see DashboardScreen.kt — it
    // tracks its own banner's scroll position). Every other screen gets a single, centrally-owned
    // rule here instead: white icons over a solid brand-blue strip painted behind the status bar.
    // Previously this was set ad hoc per-screen (Login/CollectPhone each toggled it locally and
    // restored whatever the previous screen had left it as on dispose), which could drift out of
    // sync depending on navigation history — e.g. leaving a screen that never set it at all left
    // the status bar in whatever state an earlier screen happened to set.
    val view = LocalView.current
    val insetsController = remember(view) {
        (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    LaunchedEffect(isDashboard) {
        if (!isDashboard) insetsController?.isAppearanceLightStatusBars = false
    }

    Scaffold(
        bottomBar = {
            Column {
                if (connectionMessage != null) {
                    Text(
                        text = connectionMessage,
                        color = Color.White,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().background(BrandIndigoDark)
                            .then(if (showBottomBar) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars))
                            .padding(8.dp)
                    )
                }
                if (showBottomBar) {
                    YunoBottomBar(navController = navController, currentRoute = currentRoute)
                }
            }
        },
        // Deliberately excludes the top inset: reserving it here would push every screen's
        // content below the status bar before it even renders, so a screen like Dashboard that
        // wants its own content to bleed behind the status bar never could, no matter what it
        // does internally. Screens with their own TopAppBar+Scaffold already reserve the top
        // inset correctly on their own; this only needs to keep content clear of the bottom
        // nav bar / system gesture bar.
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        val contentModifier = when {
            showBottomBar -> Modifier.padding(innerPadding)
            connectionMessage != null -> Modifier.padding(bottom = innerPadding.calculateBottomPadding())
            else -> Modifier
        }

        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = startDestination, modifier = contentModifier) {
            // Shared by both the Tools hub's own embedded template sections and ExploreTemplatesScreen:
            // collapses the back stack down to Tools (dropping ExploreTemplates/whatever list screen was
            // on top, if either is present) and pushes the picked template's own tool screen fresh, with
            // its index embedded in the route — see the ?template= args on those 5 Screen routes.
            fun navigateWithTemplate(route: String) {
                navController.navigate(route) { popUpTo(Screen.Tools.route) }
            }
            composable(Screen.Login.route) {
                LoginScreen(
                    onNavigateToForgotPassword = { navController.navigate(Screen.ForgotPassword.route) }
                )
            }
            composable(Screen.ForgotPassword.route) {
                ForgotPasswordScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.CollectPhone.route) {
                val scope = rememberCoroutineScope()
                CollectPhoneScreen(
                    onSaved = {
                        // Re-run the same post-auth gate check used at cold start, rather than
                        // jumping straight to Dashboard — a brand-new account's trial starts the
                        // moment the phone number is saved, so this is what actually routes
                        // straight into the app (AiQuiz) immediately instead of only on the next
                        // app launch.
                        scope.launch {
                            navController.navigate(sessionViewModel.resolvePostAuthGate().toRoute()) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                )
            }
            composable(Screen.NotificationPermission.route) {
                val scope = rememberCoroutineScope()
                NotificationPermissionScreen(
                    onContinue = {
                        // Same "re-run the gate check" pattern as CollectPhone — lands on
                        // AiQuiz/TrialEnded/Dashboard, whichever actually applies next.
                        scope.launch {
                            navController.navigate(sessionViewModel.resolvePostAuthGate().toRoute()) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                )
            }
            composable(Screen.AppIntro.route) {
                val scope = rememberCoroutineScope()
                AppIntroScreen(
                    onFinished = {
                        // Same "re-run the gate check" pattern as CollectPhone/NotificationPermission
                        // — lands on TrialEnded/AiQuiz/Dashboard, whichever actually applies next.
                        scope.launch {
                            navController.navigate(sessionViewModel.resolvePostAuthGate().toRoute()) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                )
            }
            composable(Screen.TrialEnded.route) {
                TrialEndedScreen(
                    onViewPlans = { navController.navigate(Screen.Pricing.route) },
                    onDismiss = {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Screen.AiQuiz.route,
                arguments = listOf(navArgument("source") { type = NavType.StringType; defaultValue = "" })
            ) {
                AiQuizScreen(
                    guideExpanded = guideExpanded,
                    onGuideHint = { guideAiHint = it },
                    onNavigateToCreateQuiz = { ids, title ->
                        navController.navigate(Screen.CreateQuiz.createRoute(ids, title))
                    },
                    onNavigateBack = { navController.popBackStack() },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) },
                    onOpenFullTest = { navController.navigate(Screen.FullTest.route) }
                )
            }
            composable(Screen.FullTest.route) {
                FullTestScreen(
                    onNavigateToCreateQuiz = { ids, title ->
                        navController.navigate(Screen.CreateQuiz.createRoute(ids, title))
                    },
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToQuizList = { navController.navigate(Screen.QuizList.route) },
                    onOpenQuiz = { quizId -> navController.navigate(Screen.QuizDetailView.createRoute(quizId)) }
                )
            }
            composable(Screen.Dashboard.route) {
                val classesIntroViewModel: ClassesIntroViewModel = hiltViewModel()
                val scope = rememberCoroutineScope()
                var showScanner by rememberSaveable { mutableStateOf(false) }
                DashboardScreen(
                    onOpenResponse = { responseId -> navController.navigate(Screen.ResponseDetail.createRoute(responseId)) },
                    onOpenQuizzes = {
                        navController.navigate(Screen.QuizList.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenQuiz = { quizId -> navController.navigate(Screen.QuizDetailView.createRoute(quizId)) },
                    onCreateQuiz = { navController.navigate(Screen.CreateQuiz.createRoute()) },
                    onOpenPptMaker = { navController.navigate(Screen.PptMaker.route) },
                    onLaunchPaidTest = { navController.navigate(Screen.PaidTests.route) },
                    onOpenClasses = {
                        scope.launch {
                            val destination = if (classesIntroViewModel.shouldShowIntro()) Screen.ClassesIntro.route else Screen.Classes.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenQuestions = {
                        navController.navigate(Screen.Questions.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenResponses = { navController.navigate(Screen.Responses.route) },
                    onOpenReportedQuestions = { navController.navigate(Screen.ReportedQuestions.route) },
                    onOpenAssignments = { navController.navigate(Screen.Assignments.route) },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) },
                    onOpenFeatureTour = { navController.navigate(Screen.FeatureTour.route) },
                    onOpenScanner = { showScanner = true },
                    onOpenAiMarking = { navController.navigate(Screen.AiMarking.route) },
                    onOpenCertificateDesigner = { navController.navigate(Screen.CertificateDesigner.route) },
                    onOpenFlashcards = { navController.navigate(Screen.Flashcards.route) },
                    onOpenCourses = { navController.navigate(Screen.CourseBuilder.route) },
                    onOpenLiveQuizzes = { navController.navigate(Screen.LiveQuizzes.route) },
                    onOpenTeachers = { navController.navigate(Screen.TeacherInvitations.route) },
                    onOpenGames = { navController.navigate(Screen.Games.route) },
                    onOpenAiImport = { navController.navigate(Screen.AiQuestionImport.route) }
                )
                if (showScanner) {
                    QuestionPaperScannerSheet(
                        onDismiss = { showScanner = false },
                        onImport = { pages ->
                            showScanner = false
                            navController.navigate(Screen.AiQuestionImport.route)
                            navController.currentBackStackEntry?.savedStateHandle?.set("scannedPages", ArrayList(pages))
                        }
                    )
                }
            }
            composable(Screen.Responses.route) {
                ResponsesScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenResponse = { responseId -> navController.navigate(Screen.ResponseDetail.createRoute(responseId)) }
                )
            }
            composable(Screen.ReportedQuestions.route) {
                ReportedQuestionsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.QuizList.route) {
                QuizListScreen(
                    onOpenQuiz = { quizId -> navController.navigate(Screen.QuizDetailView.createRoute(quizId)) },
                    onCreateQuiz = { navController.navigate(Screen.CreateQuiz.createRoute()) },
                    onOpenAi = { navController.navigate(Screen.AiQuiz.createRoute(source = "quiz_list")) },
                    onViewLeaderboard = { quizId -> navController.navigate(Screen.Leaderboard.createRoute(quizId)) },
                    onOpenMasterPaper = { quizId -> navController.navigate(Screen.MasterPaper.createRoute(quizId)) },
                    onOpenQuizAnalysis = { quizId -> navController.navigate(Screen.QuizAnalysis.createRoute(quizId)) },
                    onOpenQuizDetailView = { quizId -> navController.navigate(Screen.QuizDetailView.createRoute(quizId)) },
                    onEditQuiz = { quizId -> navController.navigate(Screen.EditQuiz.createRoute(quizId)) },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) }
                )
            }
            composable(Screen.Questions.route) {
                QuestionBankScreen(
                    onOpenAi = { navController.navigate(Screen.AiQuiz.createRoute(source = "questions")) },
                    onCreateQuizFromSelection = { ids -> navController.navigate(Screen.CreateQuiz.createRoute(ids)) },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) }
                )
            }
            composable(Screen.PptMaker.route) { PptMakerScreen(back = { navController.popBackStack() }) }
            composable(Screen.AiMarking.route) { AiMarkingScreen(back = { navController.popBackStack() }) }
            composable(Screen.Assignments.route) { AssignmentStudioScreen(back = { navController.popBackStack() }) }
            composable(Screen.CourseBuilder.route) { CourseBuilderScreen(back = { navController.popBackStack() }) }
            composable(Screen.LiveQuizzes.route) {
                LiveQuizzesScreen(
                    back = { navController.popBackStack() },
                    onCreate = { navController.navigate(Screen.CreateQuiz.createRoute(live = true)) }
                )
            }
            composable(
                route = Screen.LiveQuizHost.route,
                arguments = listOf(navArgument("liveQuizId") { type = NavType.StringType })
            ) { entry ->
                LiveQuizzesScreen(
                    back = { navController.popBackStack() },
                    initialQuizId = checkNotNull(entry.arguments?.getString("liveQuizId"))
                )
            }
            composable(Screen.TeacherInvitations.route) { TeacherInvitationsScreen(back = { navController.popBackStack() }) }
            composable(Screen.PaidTests.route) { entry ->
                val createdQuiz by entry.savedStateHandle.getStateFlow<String?>("createdSeriesQuiz", null).collectAsState()
                com.quizmaker.android.ui.studio.PaidTestsScreen(
                    createdQuizId = createdQuiz,
                    onQuizHandled = { entry.savedStateHandle["createdSeriesQuiz"] = null as String? },
                    onCreateQuiz = { navController.navigate(Screen.CreateQuiz.createRoute()) },
                    onCreateWithAi = { navController.navigate(Screen.AiQuiz.createRoute(source = "paid_tests")) },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) },
                    back = { navController.popBackStack() }
                )
            }
            composable(Screen.Games.route) { GamesScreen(back = { navController.popBackStack() }) }
            composable(Screen.AiQuestionImport.route) { entry ->
                AiQuestionImportScreen(
                    back = { navController.popBackStack() },
                    initialScans = entry.savedStateHandle.get<ArrayList<Uri>>("scannedPages").orEmpty(),
                    onExcel = { navController.navigate(Screen.ImportQuestions.route) })
            }
            composable(Screen.Flashcards.route) { FlashcardsScreen(back = { navController.popBackStack() }) }
            composable(Screen.StudyFlashcards.route, listOf(navArgument("shareId") { type = NavType.StringType })) { entry ->
                FlashcardsScreen(back = { navController.popBackStack() }, shareId = entry.arguments?.getString("shareId"))
            }
            composable(Screen.More.route) {
                val toolsIntroViewModel: ToolsIntroViewModel = hiltViewModel()
                val learnersIntroViewModel: LearnersIntroViewModel = hiltViewModel()
                val classesIntroViewModel: ClassesIntroViewModel = hiltViewModel()
                val scope = rememberCoroutineScope()
                MoreScreen(
                    onOpenProfile = { navController.navigate(Screen.Profile.route) },
                    onOpenResponses = { navController.navigate(Screen.Responses.route) },
                    onOpenReportedQuestions = { navController.navigate(Screen.ReportedQuestions.route) },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) },
                    onOpenFaq = { navController.navigate(Screen.Faq.route) },
                    onOpenImportQuestions = { navController.navigate(Screen.ImportQuestions.route) },
                    onOpenRevision = { navController.navigate(Screen.Revision.route) },
                    onOpenClasses = {
                        scope.launch {
                            val destination = if (classesIntroViewModel.shouldShowIntro()) Screen.ClassesIntro.route else Screen.Classes.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenLearners = {
                        scope.launch {
                            val destination = if (learnersIntroViewModel.shouldShowIntro()) Screen.LearnersIntro.route else Screen.Learners.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenTools = {
                        scope.launch {
                            val destination = if (toolsIntroViewModel.shouldShowIntro()) Screen.ToolsIntro.route else Screen.Tools.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) },
                    onOpenCertificateDesigner = { navController.navigate(Screen.CertificateDesigner.route) }
                )
            }
            composable(Screen.Revision.route) {
                RevisionScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onCreateRetest = { ids -> navController.navigate(Screen.CreateQuiz.createRoute(ids)) }
                )
            }
            composable(Screen.ClassesIntro.route) {
                ClassesIntroScreen(
                    onAddClasses = {
                        navController.navigate(Screen.Classes.route) {
                            popUpTo(Screen.ClassesIntro.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Classes.route) {
                ClassListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenClass = { classId -> navController.navigate(Screen.ClassDashboard.createRoute(classId)) },
                    onLinkQuizzes = { classId -> navController.navigate(Screen.ClassDashboard.createRoute(classId, linkQuizzes = true)) }
                )
            }
            composable(Screen.LearnersIntro.route) {
                LearnersIntroScreen(
                    onAddLearners = {
                        navController.navigate(Screen.Learners.route) {
                            popUpTo(Screen.LearnersIntro.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Learners.route) {
                LearnersScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.ClassDashboard.route) {
                ClassDashboardScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenWeakLearners = { classId -> navController.navigate(Screen.ClassWeakLearners.createRoute(classId)) }
                )
            }
            composable(Screen.ClassWeakLearners.route) {
                ClassWeakLearnersScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.ToolsIntro.route) {
                ToolsIntroScreen(
                    onUseTools = {
                        navController.navigate(Screen.Tools.route) {
                            popUpTo(Screen.ToolsIntro.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Tools.route) {
                ToolsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenOnboardingForms = { navController.navigate(Screen.OnboardingForms.createRoute()) },
                    onOpenFeedbackForms = { navController.navigate(Screen.FeedbackForms.createRoute()) },
                    onOpenPolls = { navController.navigate(Screen.Polls.createRoute()) },
                    onOpenVoting = { navController.navigate(Screen.Voting.createRoute()) },
                    onOpenRsvpEvents = { navController.navigate(Screen.RsvpEvents.createRoute()) },
                    onSelectOnboardingTemplate = { template ->
                        navigateWithTemplate(Screen.OnboardingForms.createRoute(ONBOARDING_FORM_TEMPLATES.indexOf(template)))
                    },
                    onSelectFeedbackTemplate = { template ->
                        navigateWithTemplate(Screen.FeedbackForms.createRoute(FEEDBACK_FORM_TEMPLATES.indexOf(template)))
                    },
                    onSelectPollTemplate = { template ->
                        navigateWithTemplate(Screen.Polls.createRoute(POLL_TEMPLATES.indexOf(template)))
                    },
                    onSelectVotingTemplate = { template ->
                        navigateWithTemplate(Screen.Voting.createRoute(VOTING_TEMPLATES.indexOf(template)))
                    },
                    onSelectRsvpTemplate = { template ->
                        navigateWithTemplate(Screen.RsvpEvents.createRoute(RSVP_EVENT_TEMPLATES.indexOf(template)))
                    }
                )
            }
            composable(
                route = Screen.OnboardingForms.route,
                arguments = listOf(navArgument("template") { type = NavType.IntType; defaultValue = -1 })
            ) {
                OnboardingFormListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewSubmissions = { formId -> navController.navigate(Screen.OnboardingSubmissions.createRoute(formId)) },
                    onOpenTemplates = { navController.navigate(Screen.ExploreTemplates.route) }
                )
            }
            composable(Screen.OnboardingSubmissions.route) {
                OnboardingSubmissionsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.FeedbackForms.route,
                arguments = listOf(navArgument("template") { type = NavType.IntType; defaultValue = -1 })
            ) {
                FeedbackFormListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewSubmissions = { formId -> navController.navigate(Screen.FeedbackSubmissions.createRoute(formId)) },
                    onOpenTemplates = { navController.navigate(Screen.ExploreTemplates.route) }
                )
            }
            composable(Screen.FeedbackSubmissions.route) {
                FeedbackSubmissionsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.Polls.route,
                arguments = listOf(navArgument("template") { type = NavType.IntType; defaultValue = -1 })
            ) {
                PollListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewResults = { pollId -> navController.navigate(Screen.PollResults.createRoute(pollId)) },
                    onOpenTemplates = { navController.navigate(Screen.ExploreTemplates.route) }
                )
            }
            composable(Screen.PollResults.route) {
                PollResultsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.Voting.route,
                arguments = listOf(navArgument("template") { type = NavType.IntType; defaultValue = -1 })
            ) {
                VotingListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewResults = { campaignId -> navController.navigate(Screen.VotingResults.createRoute(campaignId)) },
                    onOpenTemplates = { navController.navigate(Screen.ExploreTemplates.route) }
                )
            }
            composable(Screen.VotingResults.route) {
                VotingResultsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.RsvpEvents.route,
                arguments = listOf(navArgument("template") { type = NavType.IntType; defaultValue = -1 })
            ) {
                RsvpEventListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewRegistrations = { eventId -> navController.navigate(Screen.RsvpRegistrations.createRoute(eventId)) },
                    onOpenTemplates = { navController.navigate(Screen.ExploreTemplates.route) }
                )
            }
            composable(Screen.RsvpRegistrations.route) {
                RsvpRegistrationsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.ExploreTemplates.route) {
                ExploreTemplatesScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onSelectOnboarding = { template ->
                        navigateWithTemplate(Screen.OnboardingForms.createRoute(ONBOARDING_FORM_TEMPLATES.indexOf(template)))
                    },
                    onSelectFeedback = { template ->
                        navigateWithTemplate(Screen.FeedbackForms.createRoute(FEEDBACK_FORM_TEMPLATES.indexOf(template)))
                    },
                    onSelectPoll = { template ->
                        navigateWithTemplate(Screen.Polls.createRoute(POLL_TEMPLATES.indexOf(template)))
                    },
                    onSelectVoting = { template ->
                        navigateWithTemplate(Screen.Voting.createRoute(VOTING_TEMPLATES.indexOf(template)))
                    },
                    onSelectRsvp = { template ->
                        navigateWithTemplate(Screen.RsvpEvents.createRoute(RSVP_EVENT_TEMPLATES.indexOf(template)))
                    }
                )
            }
            composable(Screen.Faq.route) {
                FaqScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.ImportQuestions.route) {
                ImportQuestionsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.LearnerApp.route) {
                LearnerAppScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.Pricing.route) {
                PricingScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.FeatureTour.route) {
                val classesIntroViewModel: ClassesIntroViewModel = hiltViewModel()
                val toolsIntroViewModel: ToolsIntroViewModel = hiltViewModel()
                val learnersIntroViewModel: LearnersIntroViewModel = hiltViewModel()
                val scope = rememberCoroutineScope()
                FeatureTourScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) },
                    onOpenAi = { navController.navigate(Screen.AiQuiz.createRoute(source = "feature_tour")) },
                    onCreateQuiz = { navController.navigate(Screen.CreateQuiz.createRoute()) },
                    onOpenRevision = { navController.navigate(Screen.Revision.route) },
                    onOpenClasses = {
                        scope.launch {
                            val destination = if (classesIntroViewModel.shouldShowIntro()) Screen.ClassesIntro.route else Screen.Classes.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenTools = {
                        scope.launch {
                            val destination = if (toolsIntroViewModel.shouldShowIntro()) Screen.ToolsIntro.route else Screen.Tools.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenLearners = {
                        scope.launch {
                            val destination = if (learnersIntroViewModel.shouldShowIntro()) Screen.LearnersIntro.route else Screen.Learners.route
                            navController.navigate(destination)
                        }
                    },
                    onOpenReportedQuestions = { navController.navigate(Screen.ReportedQuestions.route) }
                )
            }
            composable(
                route = Screen.CreateQuiz.route,
                arguments = listOf(
                    navArgument("preselectedIds") { type = NavType.StringType; defaultValue = "" },
                    navArgument("prefilledTitle") { type = NavType.StringType; defaultValue = "" },
                    navArgument("live") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                CreateQuizScreen(
                    onGuideStep = { guideCreateHint = it },
                    onNavigateBack = { navController.popBackStack() },
                    onQuizCreated = { quizId ->
                        val previous = navController.previousBackStackEntry
                        val fromSeries = previous?.destination?.route == Screen.PaidTests.route ||
                            (previous?.destination?.route == Screen.AiQuiz.route && previous.arguments?.getString("source") == "paid_tests")
                        if (fromSeries) {
                            navController.getBackStackEntry(Screen.PaidTests.route).savedStateHandle["createdSeriesQuiz"] = quizId
                            navController.popBackStack(Screen.PaidTests.route, inclusive = false)
                        } else if (entry.arguments?.getBoolean("live") == true) {
                            navController.navigate(Screen.LiveQuizHost.createRoute(quizId)) {
                                popUpTo(Screen.CreateQuiz.route) { inclusive = true }
                            }
                        } else {
                            navController.navigate(Screen.QuizCreated.createRoute(quizId)) {
                                popUpTo(Screen.Dashboard.route)
                            }
                        }
                    },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) }
                )
            }
            composable(
                route = Screen.QuizCreated.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                QuizCreatedScreen(
                    onDashboard = {
                        if (!navController.popBackStack(Screen.Dashboard.route, inclusive = false)) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.QuizCreated.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
            composable(
                route = Screen.EditQuiz.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                CreateQuizScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onQuizCreated = { navController.popBackStack() },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) }
                )
            }
            composable(Screen.Profile.route) {
                ProfileScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenBusinessCard = { navController.navigate(Screen.BusinessCard.route) }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenReportDesign = { navController.navigate(Screen.ReportDesign.route) }
                )
            }
            composable(Screen.ReportDesign.route) {
                ReportDesignScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.CertificateDesigner.route) {
                CertificateTemplatesScreen(back = { navController.popBackStack() })
            }
            composable(Screen.OfflineExamList.route) {
                OfflineExamListScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onCreateNew = { navController.navigate(Screen.CreateOfflineExam.createRoute()) },
                    onOpenExam = { quizId -> navController.navigate(Screen.CreateOfflineExam.createRoute(quizId)) },
                    onOpenPaperPreview = { quizId -> navController.navigate(Screen.OfflineExamPaperPreview.createRoute(quizId)) }
                )
            }
            composable(
                route = Screen.CreateOfflineExam.route,
                arguments = listOf(navArgument("editQuizId") { type = NavType.StringType; defaultValue = "" })
            ) {
                CreateOfflineExamScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenPricing = { navController.navigate(Screen.Pricing.route) },
                    onOpenPaperPreview = { quizId -> navController.navigate(Screen.OfflineExamPaperPreview.createRoute(quizId)) }
                )
            }
            composable(
                route = Screen.OfflineExamPaperPreview.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                OfflineExamPaperPreviewScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.BusinessCard.route) {
                BusinessCardScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.QuizDetail.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                QuizDetailScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewLeaderboard = { quizId -> navController.navigate(Screen.Leaderboard.createRoute(quizId)) },
                    onEditQuiz = { quizId -> navController.navigate(Screen.EditQuiz.createRoute(quizId)) },
                    onOpenMasterPaper = { quizId -> navController.navigate(Screen.MasterPaper.createRoute(quizId)) },
                    onOpenManualMarking = { quizId -> navController.navigate(Screen.ManualMarking.createRoute(quizId)) }
                )
            }
            composable(
                route = Screen.Leaderboard.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                LeaderboardScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.ManualMarking.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                ManualMarkingScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.MasterPaper.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                MasterPaperScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.QuizAnalysis.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                QuizAnalysisScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.QuizDetailView.route,
                arguments = listOf(navArgument("quizId") { type = NavType.StringType })
            ) {
                QuizDetailViewScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenResponse = { responseId -> navController.navigate(Screen.ResponseDetail.createRoute(responseId)) }
                )
            }
            composable(
                route = Screen.ResponseDetail.route,
                arguments = listOf(navArgument("responseId") { type = NavType.StringType })
            ) {
                ResponseDetailScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.TakeQuiz.route,
                arguments = listOf(navArgument("shareId") { type = NavType.StringType })
            ) {
                TakeQuizScreen(
                    onViewLeaderboard = { quizId ->
                        navController.navigate(Screen.Leaderboard.createRoute(quizId))
                    },
                    onFinished = {
                        // Reached either from a deep link (no back stack in our app) or from within
                        // the app (Quiz Detail's preview). Popping falls back to Dashboard either way.
                        if (!navController.popBackStack()) {
                            navController.navigate(Screen.Dashboard.route)
                        }
                    }
                )
            }
        }

        // Paints the status bar area itself brand-blue on every screen except Dashboard (which
        // paints its own banner full-bleed behind the status bar instead) — drawn on top of the
        // NavHost content since most screens' own TopAppBar/background don't reach up that far.
        if (!isDashboard) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(BrandIndigoDark)
            )
        }

        guideOwner?.let { owner ->
            TeacherGuide(owner, sessionViewModel.guideCountry?.takeIf { it.first == owner }?.second, currentRoute, guideAiHint, guideCreateHint, guideExpanded, { guideExpanded = it },
                Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBars).padding(top = 52.dp, end = 8.dp, start = 8.dp))
        }

        // Only needs its own bottom-inset padding when there's no YunoBottomBar below to already
        // clear the system nav bar / gesture area — on tab screens the content Box already sits
        // above that bar, so adding this too would push the alert needlessly high.
        AlertHost(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .let { if (!showBottomBar) it.windowInsetsPadding(WindowInsets.navigationBars) else it }
        )
        }
    }
}

@Composable
private fun YunoBottomBar(navController: NavHostController, currentRoute: String?) {
    NavigationBar(
        modifier = Modifier.shadow(elevation = 8.dp),
        containerColor = SurfaceWhite,
        tonalElevation = 0.dp
    ) {
        bottomTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            YunoBottomBarItem(
                tab = tab,
                selected = selected,
                onClick = {
                    navController.navigate(tab.navigateRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

/** Rounded-square badge behind the selected icon instead of NavigationBarItem's own built-in
 *  stadium-shaped indicator — Material3 doesn't expose a shape override for that indicator, so
 *  this is a small hand-rolled item instead. Matches the Dashboard Quick Action tiles' own
 *  rounded-square icon badges, one consistent "selected" shape language across the app rather
 *  than a pill here and squares there. */
@Composable
private fun RowScope.YunoBottomBarItem(tab: BottomTab, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 30.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (selected) BrandIndigoLight else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (selected) tab.filledIcon else tab.outlinedIcon,
                contentDescription = tab.label,
                tint = if (selected) BrandIndigo else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            tab.label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) BrandIndigo else TextSecondary
        )
    }
}
