package com.quizmaker.android.ui.quizlist

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.data.model.QuizAiSummary
import com.quizmaker.android.ui.common.AiSummaryCard
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.EmptyState
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.ListScreenSkeleton
import com.quizmaker.android.ui.common.LoadingCrossfade
import com.quizmaker.android.ui.common.ShareQuizSheet
import com.quizmaker.android.ui.common.TrialPaywallSheet
import com.quizmaker.android.ui.common.elevatedSurface
import com.quizmaker.android.util.QuizDetailCsvExporter
import com.quizmaker.android.util.QuizDetailPdfExporter
import com.quizmaker.android.util.QuizResultsExcelExporter
import com.quizmaker.android.util.formatShortDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizListScreen(
    onOpenQuiz: (String) -> Unit,
    onCreateQuiz: () -> Unit,
    onOpenAi: () -> Unit,
    onViewLeaderboard: (String) -> Unit,
    onOpenMasterPaper: (String) -> Unit,
    onOpenQuizAnalysis: (String) -> Unit,
    onOpenQuizDetailView: (String) -> Unit,
    onEditQuiz: (String) -> Unit,
    onOpenPricing: () -> Unit,
    viewModel: QuizListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var quizPendingClose by remember { mutableStateOf<Quiz?>(null) }
    var quizPendingDelete by remember { mutableStateOf<Quiz?>(null) }
    var quizPendingShare by remember { mutableStateOf<Quiz?>(null) }
    var quizPendingMenu by remember { mutableStateOf<Quiz?>(null) }
    var quizPendingLinkToClass by remember { mutableStateOf<Quiz?>(null) }

    // A newly-created quiz (QuizCreatedScreen's Done button) or an edit made elsewhere pops back
    // to this same screen instance — hiltViewModel() keeps the same ViewModel alive across that
    // round trip, so its one-shot init{} load never sees the change on its own. Reload on every
    // resume after the first (which already happened via init{}), same fix as Question Bank's.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var isFirstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
                if (isFirstResume) isFirstResume = false else viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var filter by rememberSaveable { mutableStateOf(QuizFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(QuizSort.NEWEST) }
    val source = remember(uiState.filteredQuizzes) { uiState.filteredQuizzes.distinctBy { it.id } }
    LaunchedEffect(uiState.allQuizzes, uiState.searchResults, now) {
        val next = (uiState.allQuizzes.asSequence() + uiState.searchResults.orEmpty().asSequence()).flatMap { sequenceOf(it.startsAt?.toEpochMilliseconds(), it.endsAt?.toEpochMilliseconds()?.plus(1)) }
            .filterNotNull().filter { it > now }.minOrNull()
        if (next != null) {
            delay((next - System.currentTimeMillis()).coerceAtLeast(1))
            now = System.currentTimeMillis()
        }
    }
    val rows = remember(source, filter, sort, uiState.responseCounts, now) {
        source.libraryRows(filter, sort, uiState.responseCounts, now)
    }
    val more = !uiState.endReached && uiState.searchQuery.isBlank()
    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            layout.totalItemsCount > 0 && (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - 4
        }
    }
    LaunchedEffect(shouldLoadMore, uiState.allQuizzes.size, more, filter, sort, uiState.isLoading, uiState.errorMessage) {
        if ((shouldLoadMore || sort != QuizSort.NEWEST) && more && uiState.errorMessage == null) viewModel.loadMore()
    }
    Scaffold(containerColor = AppBackground, contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top)) { padding ->
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to BrandIndigoLight, .4f to AppBackground)).padding(padding)) {
            LoadingCrossfade(isLoading = uiState.isLoading && uiState.allQuizzes.isEmpty(),
                loadingContent = { ListScreenSkeleton(rowCount = 5, rowLineWidths = listOf(160.dp, 110.dp, 200.dp)) }) {
                LazyColumn(state = listState, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        val loaded = uiState.allQuizzes
                        val subtitle = when {
                            !uiState.endReached -> "Manage quizzes and results"
                            loaded.isEmpty() -> "Create your first quiz"
                            else -> "${loaded.count { it.libraryStatus(now) == QuizFilter.OPEN }} open · ${loaded.count { it.libraryStatus(now) == QuizFilter.SCHEDULED }} scheduled"
                        }
                        QuizLibraryHero(subtitle, { viewModel.onCreateQuizClick(onCreateQuiz) }, onOpenAi)
                    }
                    item {
                        QuizSearch(uiState.searchQuery, viewModel::onSearchQueryChange, sort) { sort = it }
                        Spacer(Modifier.height(6.dp))
                        QuizFilters(filter, source.size.toString() + if (more) "+" else "") { filter = it }
                    }
                    uiState.errorMessage?.let { item { ErrorBanner(message = it, onRetry = viewModel::refresh) } }
                    if (rows.isEmpty() && !more && !uiState.isLoading && uiState.errorMessage == null) {
                        val empty = uiState.allQuizzes.isEmpty() && uiState.searchQuery.isBlank()
                        item {
                            EmptyState(icon = Icons.AutoMirrored.Filled.NoteAdd,
                                title = if (empty) "No quizzes yet" else "No matches",
                                subtitle = if (empty) "Create your first quiz to get started." else "Try another search or filter.")
                        }
                        if (empty) item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                OutlinedButton(onClick = onOpenAi) {
                                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                                    Text(" Explore Templates")
                                }
                            }
                        }
                    }
                    items(rows, key = { it.id }) { quiz ->
                        QuizListRow(quiz = quiz, status = quiz.libraryStatus(now),
                            questionCount = uiState.questionCounts[quiz.id],
                            responseCount = uiState.responseCounts[quiz.id],
                            aiSummary = uiState.aiSummaries[quiz.id],
                            isAiSummaryExpanded = quiz.id in uiState.expandedAiSummaryQuizIds,
                            isAiSummaryLoading = quiz.id in uiState.loadingAiSummaryQuizIds,
                            isDeleting = quiz.id == uiState.deletingQuizId,
                            onToggleAiSummary = { viewModel.onToggleAiSummary(quiz.id) },
                            onClick = { onOpenQuiz(quiz.id) },
                            onViewLeaderboard = { onViewLeaderboard(quiz.id) },
                            onShare = { quizPendingShare = quiz },
                            onMenuClick = { quizPendingMenu = quiz },
                            onEditQuiz = { onEditQuiz(quiz.id) })
                    }
                    if (uiState.isLoadingMore) item {
                        Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(24.dp), color = BrandIndigo, strokeWidth = 2.dp)
                        }
                    }
                }
            }
            if (uiState.isLoading && uiState.allQuizzes.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }

    if (uiState.showTrialPaywall) {
        TrialPaywallSheet(onDismiss = viewModel::dismissTrialPaywall, onViewPlans = onOpenPricing)
    }

    quizPendingShare?.let { quiz ->
        ShareQuizSheet(
            quizTitle = quiz.title,
            shareUrl = quiz.shareUrl,
            onDismiss = { quizPendingShare = null },
            onOpenMasterPaper = {
                quizPendingShare = null
                onOpenMasterPaper(quiz.id)
            },
            getPdfBranding = viewModel::getPdfBranding
        )
    }

    quizPendingClose?.let { quiz ->
        YunoAlertDialog(
            onDismissRequest = { quizPendingClose = null },
            title = { Text("Close quiz?") },
            text = { Text("“${quiz.title}” will stop accepting submissions.") },
            confirmButton = {
                YunoAlertButton(onClick = {
                    quizPendingClose = null
                    viewModel.closeQuiz(quiz.id)
                }) { Text("Close quiz") }
            },
            dismissButton = { TextButton({ quizPendingClose = null }) { Text("Cancel") } }
        )
    }

    quizPendingDelete?.let { quiz ->
        YunoAlertDialog(
            warning = true,
            onDismissRequest = { quizPendingDelete = null },
            title = { BlurBehindDialog(); Text("Delete \"${quiz.title}\"?") },
            text = { Text("This permanently deletes the quiz and all of its responses.") },
            confirmButton = {
                YunoAlertButton(onClick = {
                    viewModel.deleteQuiz(quiz.id)
                    quizPendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { quizPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    quizPendingMenu?.let { quiz ->
        QuizActionsSheet(
            viewModel = viewModel,
            quiz = quiz,
            onDismiss = { quizPendingMenu = null },
            onDuplicate = { viewModel.duplicateQuiz(quiz.id) },
            onOpenMasterPaper = { onOpenMasterPaper(quiz.id) },
            onOpenQuizAnalysis = { onOpenQuizAnalysis(quiz.id) },
            onOpenQuizDetailView = { onOpenQuizDetailView(quiz.id) },
            onLinkToClass = { quizPendingLinkToClass = quiz },
            onClose = { quizPendingClose = quiz },
            onRequestDelete = { quizPendingDelete = quiz }
        )
    }

    quizPendingLinkToClass?.let { quiz ->
        LinkToClassSheet(quiz = quiz, onDismiss = { quizPendingLinkToClass = null })
    }
}

@Composable
private fun QuizListRow(
    status: QuizFilter,
    quiz: Quiz,
    questionCount: Int?,
    responseCount: Int?,
    aiSummary: QuizAiSummary?,
    isAiSummaryExpanded: Boolean,
    isAiSummaryLoading: Boolean,
    isDeleting: Boolean,
    onToggleAiSummary: () -> Unit,
    onClick: () -> Unit,
    onViewLeaderboard: () -> Unit,
    onShare: () -> Unit,
    onMenuClick: () -> Unit,
    onEditQuiz: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(Modifier.fillMaxWidth().alpha(if (isDeleting) .4f else 1f),
            shape = RoundedCornerShape(21.dp), color = SurfaceWhite, border = BorderStroke(1.dp, BorderGray)) {
            Column(Modifier.padding(13.dp)) {
                Row(Modifier.fillMaxWidth().clickable(enabled = !isDeleting, onClickLabel = "View quiz", onClick = onClick),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuizThumbnail(quiz, Modifier.size(70.dp, 76.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            QuizStatusBadge(status)
                            Text(formatShortDate(quiz.createdAt), color = TextSecondary, fontSize = 11.sp)
                        }
                        Text(quiz.title, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                            lineHeight = 21.sp, color = TextPrimary)
                        val questions = if (questionCount == 1) "1 question" else "${questionCount ?: "–"} questions"
                        val responses = if (responseCount == 1) "1 submission" else "${responseCount ?: "–"} submissions"
                        Text("$questions · $responses", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Icon(Icons.Default.ChevronRight, null, Modifier.size(17.dp), tint = TextSecondary)
                }
                HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 9.dp), color = BorderGray)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    QuizShortcut("AI recap", if (isAiSummaryExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.AutoAwesome,
                        !isDeleting, 1.1f, Color(0xFFF5F0FF), Color(0xFF7041BF), onToggleAiSummary)
                    QuizShortcut("Edit", Icons.Default.Edit, !isDeleting, click = onEditQuiz)
                    QuizShortcut("Leaderboard", Icons.Default.EmojiEvents, !isDeleting, 1.55f, click = onViewLeaderboard)
                    QuizShortcut("Share", Icons.Default.Share, !isDeleting, 1f, BrandIndigoLight,
                        MaterialTheme.colorScheme.primary, onShare)
                    QuizShortcut("More", Icons.Default.MoreHoriz, !isDeleting, click = onMenuClick)
                }
                AnimatedVisibility(isAiSummaryExpanded, enter = expandVertically(), exit = shrinkVertically()) {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        AiSummaryCard(summary = aiSummary, isLoading = isAiSummaryLoading)
                    }
                }
            }
        }
        if (isDeleting) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceWhite)
                    .border(1.dp, ErrorRed, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ErrorRed, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Deleting…", color = ErrorRed, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
        }
    }
}

/** The "AI" icon that toggles a quiz card's AI Summary open/closed — same light tint as the
 *  AiSummaryCard it opens (see its KDoc: this is branded as AI but is just cached SQL stats),
 *  not a bold fill, so it reads as a subtle toggle rather than competing with the row's other icons. */
/**
 * A screen-covering, bottom-anchored actions panel — deliberately built on [Dialog] instead of
 * Material3's ModalBottomSheet so it can slide up without also picking up ModalBottomSheet's
 * drag-to-dismiss/drag-to-resize gesture, which the user explicitly didn't want here.
 */
@Composable
private fun QuizActionsSheet(
    viewModel: QuizListViewModel,
    quiz: Quiz,
    onDismiss: () -> Unit,
    onDuplicate: () -> Unit,
    onOpenMasterPaper: () -> Unit,
    onOpenQuizAnalysis: () -> Unit,
    onOpenQuizDetailView: () -> Unit,
    onLinkToClass: () -> Unit,
    onClose: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BlurBehindDialog()
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        val noRipple = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(indication = null, interactionSource = noRipple, onClick = onDismiss)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(SurfaceWhite)
                        .clickable(indication = null, interactionSource = noRipple, onClick = {})
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 8.dp)
                ) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(BorderGray)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuizThumbnail(quiz, Modifier.size(50.dp))
                        Text(quiz.title, Modifier.weight(1f), fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                            fontSize = 17.sp, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton(onDismiss) { Icon(Icons.Default.Close, "Dismiss quiz actions") }
                    }
                    SheetHeading("Quiz & results")
                    SheetActionRow("View quiz", Icons.Default.Visibility) { onDismiss(); onOpenQuizDetailView() }
                    SheetActionRow("Question performance", Icons.Default.BarChart) { onDismiss(); onOpenQuizAnalysis() }
                    SheetActionRow("Master paper (PDF)", Icons.Default.Description) { onDismiss(); onOpenMasterPaper() }
                    SheetHeading("Export results")
                    ResultExports(quiz, viewModel, onDismiss)
                    SheetHeading("Manage")
                    SheetActionRow("Link to class", Icons.Default.GroupAdd) { onDismiss(); onLinkToClass() }
                    SheetActionRow("Duplicate quiz", Icons.Default.ContentCopy) { onDismiss(); onDuplicate() }
                    HorizontalDivider(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = BorderGray)
                    if (!quiz.isClosed) SheetActionRow("Close quiz", Icons.Default.Lock) { onDismiss(); onClose() }
                    SheetActionRow("Delete quiz", Icons.Default.Delete, tint = MaterialTheme.colorScheme.error) { onDismiss(); onRequestDelete() }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkToClassSheet(quiz: Quiz, onDismiss: () -> Unit, viewModel: LinkToClassViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(quiz.id) { viewModel.load(quiz.id) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SurfaceWhite) {
        BlurBehindDialog()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("Link to Class", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Add \"${quiz.title}\" to one or more classes", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            when {
                uiState.isLoading -> Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BrandIndigo)
                }
                uiState.classes.isEmpty() -> Text(
                    "You don't have any classes yet — create one below.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.classes.forEach { quizClass ->
                        val isLinked = quizClass.id in uiState.linkedClassIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .elevatedSurface(shape = RoundedCornerShape(14.dp), elevation = 2.dp, color = if (isLinked) BrandIndigoLight else SurfaceWhite)
                                .clickable { viewModel.toggleClass(quizClass.id) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(quizClass.name, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (isLinked) {
                                Icon(Icons.Default.Check, contentDescription = "Linked", tint = BrandIndigo)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "+ New Class",
                color = BrandIndigo,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.clickable(onClick = viewModel::openCreateDialog)
            )
        }
    }

    if (uiState.isCreateDialogOpen) {
        CreateAndLinkClassDialog(
            isCreating = uiState.isCreating,
            onDismiss = viewModel::dismissCreateDialog,
            onCreate = viewModel::createAndLinkClass
        )
    }
}

@Composable
private fun CreateAndLinkClassDialog(isCreating: Boolean, onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    YunoAlertDialog(
        onDismissRequest = onDismiss,
        title = { BlurBehindDialog(); Text("New Class") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Class name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            YunoAlertButton(enabled = !isCreating, onClick = { onCreate(name) }) {
                Text(if (isCreating) "Creating…" else "Create & Link", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SheetActionRow(label: String, icon: ImageVector, tint: Color = TextPrimary, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val accent = when (icon) {
            Icons.Default.Delete -> MaterialTheme.colorScheme.error
            Icons.Default.Lock -> TextSecondary
            Icons.Default.BarChart -> Color(0xFF9565EB)
            Icons.Default.GroupAdd -> Color(0xFF079977)
            else -> MaterialTheme.colorScheme.primary
        }
        Box(Modifier.size(38.dp).background(accent.copy(alpha = .11f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = accent)
        }
        Text(label, Modifier.weight(1f), color = tint, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        Icon(Icons.Default.ChevronRight, null, Modifier.size(17.dp), tint = TextSecondary)
    }
}

@Composable
private fun SheetHeading(title: String) {
    Text(title.uppercase(), Modifier.padding(start = 18.dp, top = 13.dp, bottom = 5.dp),
        fontWeight = FontWeight.SemiBold, color = TextSecondary, letterSpacing = 1.sp, fontSize = 11.sp)
}

private enum class ReportFormat(val label: String) { PDF("PDF"), EXCEL("Excel"), CSV("CSV") }

@Composable
private fun ResultExports(quiz: Quiz, viewModel: QuizListViewModel, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember(quiz.id) { mutableStateOf<ReportFormat?>(null) }
    var message by remember(quiz.id) { mutableStateOf<String?>(null) }
    fun export(format: ReportFormat) {
        if (running != null) return
        running = format
        message = null
        scope.launch {
            try {
                val result = viewModel.resultsForExport(quiz.id)
                val data = when (result) {
                    is AppResult.Success -> result.data
                    is AppResult.Error -> {
                        message = result.message
                        return@launch
                    }
                }
                if (data.rows.isEmpty()) {
                    message = "No completed submissions to export yet."
                    return@launch
                }
                val intent = withContext(Dispatchers.IO) {
                    when (format) {
                        ReportFormat.PDF -> QuizDetailPdfExporter.export(context, data, viewModel.getPdfBranding())
                        ReportFormat.EXCEL -> QuizResultsExcelExporter.export(context, data)
                        ReportFormat.CSV -> QuizDetailCsvExporter.export(context, data)
                    }
                }
                context.startActivity(Intent.createChooser(intent, "Export results (${format.label})"))
                dismiss()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "Couldn’t export results. Please try again."
            } finally {
                running = null
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportFormat.entries.forEach { format ->
            OutlinedButton({ export(format) }, Modifier.weight(1f).heightIn(min = 48.dp), enabled = running == null,
                shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(4.dp)) {
                if (running == format) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(when (format) {
                    ReportFormat.PDF -> Icons.Default.PictureAsPdf
                    ReportFormat.EXCEL -> Icons.Default.TableChart
                    ReportFormat.CSV -> Icons.Default.Download
                }, null, Modifier.size(17.dp))
                Text(" ${format.label}", fontSize = 13.sp)
            }
        }
    }
    message?.let { Text(it, Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.error) }
}
