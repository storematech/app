package com.quizmaker.android.ui.dashboard

import androidx.compose.foundation.layout.fillMaxHeight
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.LocalDarkTheme
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.StatRedBg
import com.quizmaker.android.core.theme.SuccessGreen
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.data.model.QuizResponse
import com.quizmaker.android.ui.aiquiz.PaperPlane
import com.quizmaker.android.ui.common.DesktopBanner
import com.quizmaker.android.ui.common.EmptyState
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.FeatureTourBanner
import com.quizmaker.android.ui.common.LoadingCrossfade
import com.quizmaker.android.ui.common.SaleDayBanner
import com.quizmaker.android.ui.common.SkeletonBox
import com.quizmaker.android.ui.common.SkeletonCardRow
import com.quizmaker.android.ui.common.SkeletonLine
import com.quizmaker.android.ui.common.SkeletonStatTiles
import com.quizmaker.android.ui.common.TrialActiveBanner
import com.quizmaker.android.ui.common.TrialEndedBanner
import com.quizmaker.android.ui.common.TrialExtendedBanner
import com.quizmaker.android.ui.common.TrialPaywallSheet
import com.quizmaker.android.util.TrialStatus
import com.quizmaker.android.util.formatShortDate
import java.util.Calendar
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenResponse: (String) -> Unit,
    onOpenQuizzes: () -> Unit,
    onOpenQuiz: (String) -> Unit,
    onCreateQuiz: () -> Unit,
    onOpenPptMaker: () -> Unit,
    onOpenClasses: () -> Unit,
    onLaunchPaidTest: () -> Unit,
    onOpenQuestions: () -> Unit,
    onOpenResponses: () -> Unit,
    onOpenReportedQuestions: () -> Unit,
    onOpenAssignments: () -> Unit,
    onOpenPricing: () -> Unit,
    onOpenFeatureTour: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenAiMarking: () -> Unit,
    onOpenCertificateDesigner: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenLiveQuizzes: () -> Unit,
    onOpenTeachers: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenAiImport: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val centerLink: com.quizmaker.android.ui.learners.CenterLinkModel = hiltViewModel()
    LaunchedEffect(centerLink) { centerLink.update() }
    val uiState by viewModel.uiState.collectAsState()
    var toolsExpanded by rememberSaveable { mutableStateOf(false) }

    // Fires every time this screen (re)enters composition — including navigating back to the
    // Dashboard tab after creating a quiz/question/learner elsewhere — but only actually re-fetches
    // if DashboardStateCache.needsRefresh was flagged dirty by that action; see refreshIfNeeded().
    LaunchedEffect(Unit) { viewModel.refreshIfNeeded() }

    // Notification permission is asked via its own dedicated interstitial right after phone
    // collection / sign-in — see SessionViewModel.resolvePostAuthGate() — rather than here.

    var activityOnly by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = activityOnly && !toolsExpanded) { activityOnly = false }
    val listState = rememberLazyListState()
    val activityList = rememberLazyListState()
    val tools = listOf(
        DashboardTool("Scanner", R.drawable.ic_quick_scanner, open = onOpenScanner),
        DashboardTool("Create Quiz", R.drawable.ic_quick_create_quiz) { viewModel.onCreateQuizClick(onCreateQuiz) },
        DashboardTool("AI PPT Maker", R.drawable.ic_quick_ppt, open = onOpenPptMaker),
        DashboardTool("Launch paid test", icon = Icons.Default.AutoStories, open = onLaunchPaidTest),
        DashboardTool("AI Marking", R.drawable.ic_quick_marking, open = onOpenAiMarking),
        DashboardTool("Certificate Design", R.drawable.ic_quick_certificate, open = onOpenCertificateDesigner),
        DashboardTool("Assignments", R.drawable.ic_quick_assignments, open = onOpenAssignments),
        DashboardTool("Flashcards", R.drawable.ic_quick_flashcards, open = onOpenFlashcards),
        DashboardTool("Classes", R.drawable.ic_quick_classes, open = onOpenClasses),
        DashboardTool("Course Builder", icon = Icons.Default.AutoStories, open = onOpenCourses),
        DashboardTool("Live Quizzes", icon = Icons.Default.Bolt, open = onOpenLiveQuizzes),
        DashboardTool("Add Teacher", icon = Icons.Default.PersonAdd, open = onOpenTeachers),
        DashboardTool("Games", icon = Icons.Default.Gamepad, open = onOpenGames),
        DashboardTool("AI Question Import", icon = Icons.Default.FileUpload, open = onOpenAiImport)
    )
    val bannerVisible by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val trial = uiState.trialStatus
    val promotion = uiState.activeSale != null || trial is TrialStatus.Expired ||
        trial is TrialStatus.Extended || (trial is TrialStatus.Active && uiState.totalQuizzes > 0)

    val view = LocalView.current
    val insetsController = remember(view) {
        (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    DisposableEffect(insetsController) {
        val wasLight = insetsController?.isAppearanceLightStatusBars
        onDispose { if (wasLight != null) insetsController?.isAppearanceLightStatusBars = wasLight }
    }
    val dark = LocalDarkTheme.current
    SideEffect { insetsController?.isAppearanceLightStatusBars = !dark && (activityOnly || !promotion || !bannerVisible) }

    // The bottom nav bar's own Scaffold (NavGraph) already reserves the system nav-bar inset;
    // reserving it again here would leave a redundant empty strip above the tab bar.
    Scaffold(containerColor = AppBackground, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        LoadingCrossfade(
            isLoading = uiState.isLoading,
            modifier = Modifier.padding(padding),
            loadingContent = { DashboardSkeleton() }
        ) {
            LazyColumn(
                state = if (activityOnly) activityList else listState,
                modifier = Modifier.fillMaxSize(),
                // No horizontal/top inset here — the banner item needs to reach the true screen
                // edges and the top of the screen. Every other item pads itself horizontally instead.
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (activityOnly) {
                    item {
                        TextButton(onClick = { activityOnly = false },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 8.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                            Text("Dashboard")
                        }
                    }
                } else {
                    item {
                        val sale = uiState.activeSale
                        when {
                            sale != null -> SaleDayBanner(saleName = sale.name, onClick = onOpenPricing)
                            trial is TrialStatus.Expired -> TrialEndedBanner(onClick = onOpenPricing)
                            trial is TrialStatus.Extended -> TrialExtendedBanner(daysLeft = trial.daysLeft, onClick = onOpenPricing)
                            trial is TrialStatus.Active && uiState.totalQuizzes > 0 ->
                                TrialActiveBanner(daysLeft = trial.daysLeft, onClick = onOpenPricing)
                            else -> WelcomeBanner(uiState.creatorName, uiState.weeklyResponses) {
                                viewModel.onRangeSelected(DashboardDateRange.LAST_7_DAYS)
                                activityOnly = true
                            }
                        }
                    }
                    item {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            DashboardHeading("Quick actions") { toolsExpanded = true }
                            ToolGrid(tools.take(8), compact = true) { it.open() }
                            Spacer(Modifier.height(14.dp))
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF142F55)).clickable(onClick = onLaunchPaidTest).padding(18.dp)) {
                                Text("Launch a paid test and earn money", color = Color.White, fontFamily = PoppinsFamily,
                                    fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                Text("Bundle your quizzes into one test series  →", color = Color(0xFFCFDFF8))
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }

                // "View Feature" playground — an onboarding/upsell nudge, so it's only worth
                // showing to accounts that haven't bought a license yet, and only until its X has
                // been dismissed twice (see DashboardViewModel.onDismissFeatureTourBanner).
                if (!activityOnly && uiState.trialStatus !is TrialStatus.Premium && !uiState.featureTourBannerDismissed) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            FeatureTourBanner(onClick = onOpenFeatureTour, onDismiss = viewModel::onDismissFeatureTourBanner)
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }

                uiState.errorMessage?.let { message ->
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ErrorBanner(message = message, onRetry = viewModel::refresh)
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }

                if (!activityOnly && uiState.recentQuizzes.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) { DashboardHeading("Recent quizzes", onOpenQuizzes) }
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            items(uiState.recentQuizzes, key = { it.id }) { quiz ->
                                RecentQuizCard(quiz, uiState.recentQuizQuestionCounts[quiz.id]) { onOpenQuiz(quiz.id) }
                            }
                        }
                    }
                }

                if (!activityOnly) item {
                    com.quizmaker.android.ui.learners.CenterJoinCard(centerLink, Modifier.padding(horizontal = 16.dp))
                }

                item {
                    var showDateSheet by remember { mutableStateOf(false) }
                    val customStart = uiState.customRangeStart
                    val customEnd = uiState.customRangeEnd
                    val rangeLabel = if (uiState.selectedRange == DashboardDateRange.CUSTOM && customStart != null && customEnd != null) {
                        // customRangeEnd is stored exclusive (see DashboardDateRangeSheet's KDoc) —
                        // step back a day so the label shows the inclusive "To" date the user picked.
                        "${formatShortDate(customStart)} – ${formatShortDate(customEnd - 1.days)}"
                    } else {
                        uiState.selectedRange.label
                    }
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Quiz activity", Modifier.weight(1f), color = TextPrimary, fontFamily = PoppinsFamily,
                                fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showDateSheet = true }, modifier = Modifier.weight(1.25f, fill = false)) {
                                Text(rangeLabel, Modifier.weight(1f, fill = false), fontSize = 12.sp, maxLines = 2)
                                Icon(Icons.Default.KeyboardArrowDown, "Choose dates")
                            }
                        }
                        ActivityCard(uiState, onOpenResponses)
                    }
                    if (showDateSheet) {
                        DashboardDateRangeSheet(
                            selectedRange = uiState.selectedRange,
                            customStart = uiState.customRangeStart,
                            customEnd = uiState.customRangeEnd,
                            onSelectPreset = viewModel::onRangeSelected,
                            onApplyCustomRange = viewModel::onCustomRangeSelected,
                            onDismiss = { showDateSheet = false }
                        )
                    }
                }

                if (!activityOnly) {
                    item {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            DashboardHeading("Your library")
                            Column(Modifier.panel()) {
                                Row {
                                    Metric("Total quizzes", uiState.totalQuizzes.toString(), Modifier.weight(1f).clickable(onClick = onOpenQuizzes))
                                    Metric("Question bank", uiState.totalQuestions.toString(), Modifier.weight(1f).clickable(onClick = onOpenQuestions))
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(StatRedBg)
                                    .clickable(onClick = onOpenReportedQuestions).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Reported questions · ${uiState.reportedQuestionsCount}", Modifier.weight(1f), color = TextPrimary, fontSize = 13.sp)
                                    Icon(Icons.Default.ChevronRight, null, tint = TextSecondary)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            DesktopBanner()
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("Recent submissions", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = { Text("Search by name or email...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }

                if (uiState.recentSubmissions.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Default.CheckCircle,
                            title = if (uiState.searchQuery.isBlank()) "No submissions yet" else "No matches",
                            subtitle = if (uiState.searchQuery.isBlank()) "Completed quiz attempts will show up here." else "Try a different name or email.",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(uiState.recentSubmissions, key = { it.id }) { submission ->
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            RecentSubmissionRow(
                                submission = submission,
                                quizTitle = uiState.quizTitleById[submission.quizId],
                                onClick = { onOpenResponse(submission.id) }
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }

    if (toolsExpanded) {
        ModalBottomSheet(onDismissRequest = { toolsExpanded = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("All tools", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                ToolGrid(tools, compact = false) {
                    toolsExpanded = false
                    it.open()
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
    if (uiState.showTrialPaywall) {
        TrialPaywallSheet(onDismiss = viewModel::dismissTrialPaywall, onViewPlans = onOpenPricing)
    }
}

private data class DashboardTool(
    val label: String,
    @DrawableRes val drawable: Int = 0,
    val icon: ImageVector? = null,
    val open: () -> Unit
)

@Composable
private fun Modifier.panel() = clip(RoundedCornerShape(16.dp)).background(SurfaceWhite)
    .border(1.dp, BorderGray, RoundedCornerShape(16.dp)).padding(14.dp)

@Composable
private fun DashboardHeading(title: String, onAll: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp, color = TextPrimary)
        if (onAll != null) TextButton(onClick = onAll) {
            Text("View all", fontSize = 12.sp)
            Icon(Icons.Default.ChevronRight, null, Modifier.size(17.dp))
        }
    }
}

@Composable
private fun DashboardToolIcon(tool: DashboardTool, compact: Boolean) {
    if (tool.icon != null) {
        Icon(tool.icon, null, Modifier.size(if (compact) 34.dp else 24.dp), tint = BrandIndigo)
    } else {
        Image(painterResource(tool.drawable), null, Modifier.size(if (compact) 34.dp else 26.dp))
    }
}

@Composable
private fun ToolGrid(tools: List<DashboardTool>, compact: Boolean, choose: (DashboardTool) -> Unit) {
    val columns = if (compact) 4 else 2
    val shape = RoundedCornerShape(14.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tools.chunked(columns).forEach { group ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { tool ->
                    val card = Modifier.weight(1f).fillMaxHeight().clip(shape).background(SurfaceWhite)
                        .border(1.dp, BorderGray, shape).clickable { choose(tool) }
                    if (compact) {
                        Column(card.heightIn(min = 88.dp).padding(horizontal = 2.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            DashboardToolIcon(tool, compact = true)
                            Spacer(Modifier.height(6.dp))
                            Text(tool.label, color = TextPrimary, fontSize = 11.sp, lineHeight = 14.sp,
                                textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Row(card.heightIn(min = 56.dp).padding(9.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            DashboardToolIcon(tool, compact = false)
                            Text(tool.label, color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun WelcomeBanner(name: String, weekly: Int, onActivity: () -> Unit) {
    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val first = name.trim().substringBefore(' ')
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(BrandIndigoLight, AppBackground)))
        .windowInsetsPadding(WindowInsets.statusBars).clipToBounds()) {
        Image(painterResource(R.drawable.first_light_book), null,
            Modifier.align(Alignment.BottomEnd).fillMaxWidth(.44f).height(148.dp).offset(x = 24.dp, y = 34.dp),
            contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to BrandIndigoLight, .63f to BrandIndigoLight, .85f to Color.Transparent)))
        PaperPlane(Modifier.align(Alignment.TopEnd).padding(end = 10.dp).width(90.dp).height(68.dp))
        Column(Modifier.fillMaxWidth(.72f).padding(start = 18.dp, top = 16.dp, bottom = 14.dp)) {
            Text("YunoLMS", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text(if (first.isBlank()) greeting else "$greeting, $first", fontWeight = FontWeight.Bold,
                fontFamily = PoppinsFamily, color = TextPrimary, fontSize = 21.sp, lineHeight = 26.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(9.dp))
            Row(Modifier.clip(RoundedCornerShape(20.dp)).background(SurfaceWhite).clickable(onClick = onActivity)
                .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$weekly ${if (weekly == 1) "completion" else "completions"} in 7 days",
                    Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                    color = TextPrimary)
                Icon(Icons.Default.ChevronRight, null, Modifier.size(16.dp), tint = BrandIndigo)
            }
        }
    }
}

@Composable
private fun RecentQuizCard(quiz: Quiz, questionCount: Int?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    val fallback = painterResource(R.drawable.quiz_cover_books)
    Column(Modifier.width(168.dp).clip(shape).background(SurfaceWhite)
        .border(1.dp, BorderGray, shape).clickable(onClick = onClick)) {
        AsyncImage(model = quiz.coverImageUrl, contentDescription = null, placeholder = fallback, error = fallback,
            fallback = fallback, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(65.dp))
        Column(Modifier.padding(11.dp)) {
            Text(quiz.title.ifBlank { "Untitled quiz" }, fontWeight = FontWeight.SemiBold,
                color = TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val timing = if (quiz.timeLimitType == "per_question") quiz.timePerQuestion?.let { "${it}s each" }
                else quiz.timeLimit?.let { "$it min" }
            Text(listOfNotNull(questionCount?.let { "$it questions" }, timing).joinToString(" · "),
                color = TextSecondary, fontSize = 11.sp)
            Text(if (quiz.isClosed) "Closed" else "Published",
                color = if (quiz.isClosed) TextSecondary else SuccessGreen, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(value, color = TextPrimary, fontFamily = PoppinsFamily, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ActivityCard(state: DashboardUiState, openResponses: () -> Unit) {
    val buckets = state.activity
    var selected by remember(buckets) { mutableStateOf<ActivityBucket?>(null) }
    Column(Modifier.fillMaxWidth().panel()) {
        Row {
            Metric("Completions", state.totalResponses.toString(), Modifier.weight(1f).clickable(onClick = openResponses))
            Metric("Average score", if (state.totalResponses == 0) "—" else "${state.averageScorePercent}%", Modifier.weight(1f))
        }
        if (buckets.isNotEmpty()) {
            val max = buckets.maxOf { it.count }.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                buckets.forEach { bucket ->
                    val highlight = bucket == (selected ?: buckets.last())
                    Column(Modifier.weight(1f).clickable { selected = if (selected == bucket) null else bucket }
                        .semantics { contentDescription = "${bucket.first} to ${bucket.last}, ${bucket.count} completions" },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(72.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth().height((72f * bucket.count / max).dp.coerceAtLeast(2.dp))
                                .background(if (highlight) BrandIndigo else BrandIndigo.copy(alpha = .28f), RoundedCornerShape(5.dp)))
                        }
                        Text(if (bucket.first == bucket.last) bucket.first.dayOfWeek.name.take(1) else bucket.count.toString(),
                            color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
            val from = selected?.first ?: buckets.first().first
            val to = selected?.last ?: buckets.last().last
            val dates = if (from == to) "$from" else "$from – $to"
            Text(dates + (selected?.let { " · ${it.count} completed" } ?: ""), color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RecentSubmissionRow(submission: QuizResponse, quizTitle: String?, onClick: () -> Unit) {
    val name = submission.userName?.takeIf { it.isNotBlank() } ?: submission.userEmail
    val initials = name.trim().split(" ").take(2).joinToString("") { it.take(1) }.uppercase()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).panel(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(38.dp).background(BrandIndigoLight, CircleShape), contentAlignment = Alignment.Center) {
            Text(initials, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.weight(1f)) {
            Text(name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (name != submission.userEmail) Text(submission.userEmail, color = TextSecondary, fontSize = 12.sp)
            val time = submission.timeTakenSeconds?.let { "${it / 60}m ${it % 60}s" }
            Text(listOfNotNull(quizTitle, time).joinToString(" · "), color = TextSecondary, fontSize = 12.sp)
        }
        Text("${submission.score}%", Modifier.background(Color(0xFFE7FAF1), RoundedCornerShape(8.dp)).padding(7.dp),
            color = Color(0xFF087460), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DashboardSkeleton() {
    Column(modifier = Modifier.fillMaxSize()) {
        // Rough stand-in for the welcome/sale banner — full-bleed and behind the status bar,
        // same as the real thing, so there's no layout jump once it loads in.
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().height(190.dp),
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
        )
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            SkeletonBox(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(50.dp))
            Spacer(Modifier.height(20.dp))
            SkeletonStatTiles(count = 2)
            Spacer(Modifier.height(14.dp))
            SkeletonStatTiles(count = 2)
            Spacer(Modifier.height(14.dp))
            SkeletonStatTiles(count = 2)
            Spacer(Modifier.height(24.dp))
            SkeletonLine(width = 160.dp, height = 18.dp)
            Spacer(Modifier.height(10.dp))
            SkeletonBox(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(12.dp))
            repeat(3) {
                SkeletonCardRow(lineWidths = listOf(140.dp, 180.dp, 100.dp))
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
