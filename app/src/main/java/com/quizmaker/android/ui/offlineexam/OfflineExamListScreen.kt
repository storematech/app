package com.quizmaker.android.ui.offlineexam

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.EmptyState
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.ListScreenSkeleton
import com.quizmaker.android.ui.common.LoadingCrossfade
import com.quizmaker.android.ui.common.elevatedSurface
import com.quizmaker.android.util.formatShortDate

/**
 * "Offline Exams" list — real `quizzes` rows flagged `is_offline_exam = true` (see
 * OfflineExamListViewModel/QuizRepository.getOfflineExams), listed separately from the main Quiz
 * List. Each row's Download button opens the same live paper preview CreateOfflineExamScreen's
 * "Preview Paper" button does (see OfflineExamPaperPreviewScreen) rather than exporting straight
 * from here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineExamListScreen(
    onNavigateBack: () -> Unit,
    onCreateNew: () -> Unit,
    onOpenExam: (String) -> Unit,
    onOpenPaperPreview: (String) -> Unit,
    viewModel: OfflineExamListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var quizPendingDelete by remember { mutableStateOf<Quiz?>(null) }
    var quizPendingMenu by remember { mutableStateOf<Quiz?>(null) }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = { Text("Offline Exams", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateNew, containerColor = BrandIndigo) {
                Icon(Icons.Default.Add, contentDescription = "New Offline Exam", tint = androidx.compose.ui.graphics.Color.White)
            }
        }
    ) { padding ->
        LoadingCrossfade(
            isLoading = uiState.isLoading,
            modifier = Modifier.padding(padding),
            loadingContent = { ListScreenSkeleton(rowCount = 4, rowLineWidths = listOf(200.dp, 160.dp, 120.dp)) }
        ) {
            Column(Modifier.fillMaxSize()) {
                uiState.errorMessage?.let {
                    Box(Modifier.fillMaxWidth().padding(20.dp)) {
                        ErrorBanner(message = it, onRetry = viewModel::refresh)
                    }
                }
                if (uiState.exams.isEmpty() && uiState.errorMessage == null) {
                    EmptyState(
                        icon = Icons.Default.Description,
                        title = "No offline exams yet",
                        subtitle = "Create one to get started."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.exams, key = { it.id }) { quiz ->
                            OfflineExamRow(
                                quiz = quiz,
                                questionCount = uiState.questionCounts[quiz.id],
                                isDeleting = quiz.id == uiState.deletingQuizId,
                                onClick = { onOpenExam(quiz.id) },
                                onMenuClick = { quizPendingMenu = quiz }
                            )
                        }
                        item { Spacer(Modifier.size(72.dp)) }
                    }
                }
            }
        }
    }

    quizPendingMenu?.let { quiz ->
        OfflineExamActionsSheet(
            quiz = quiz,
            onDismiss = { quizPendingMenu = null },
            onDownload = { onOpenPaperPreview(quiz.id) },
            onRequestDelete = { quizPendingDelete = quiz }
        )
    }

    quizPendingDelete?.let { quiz ->
        YunoAlertDialog(
            warning = true,
            onDismissRequest = { quizPendingDelete = null },
            title = { BlurBehindDialog(); Text("Delete \"${quiz.title}\"?") },
            text = { Text("This permanently deletes this offline exam and its saved questions link — the questions themselves stay in your question bank.") },
            confirmButton = {
                YunoAlertButton(onClick = {
                    viewModel.deleteExam(quiz.id)
                    quizPendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { quizPendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OfflineExamRow(
    quiz: Quiz,
    questionCount: Int?,
    isDeleting: Boolean,
    onClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(20.dp))
            .clickable(enabled = !isDeleting, onClick = onClick)
            .padding(18.dp)
            .then(if (isDeleting) Modifier.alpha(0.5f) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(quiz.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(formatShortDate(quiz.createdAt), color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.width(12.dp))
                Text(if (isDeleting) "Deleting…" else "${questionCount ?: "-"} questions", color = TextSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        IconButton(onClick = onMenuClick, enabled = !isDeleting) {
            Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = TextSecondary)
        }
    }
}

/** Replaces the three-dot DropdownMenu this used to open — a bottom sheet that slides up from
 *  under the tapped row instead, same Dialog-based slide-up pattern QuizListScreen's own
 *  QuizActionsSheet already uses for exactly this kind of "row overflow menu" (a plain anchored
 *  dropdown reads as disconnected from what was tapped, especially this close to the screen edge;
 *  a sheet always slides up from the same place regardless). */
@Composable
private fun OfflineExamActionsSheet(
    quiz: Quiz,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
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
                    Text(
                        quiz.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(8.dp))

                    OfflineExamSheetActionRow("Download", Icons.Default.Download) { onDismiss(); onDownload() }
                    OfflineExamSheetActionRow("Delete", Icons.Default.Delete, tint = ErrorRed) { onDismiss(); onRequestDelete() }
                }
            }
        }
    }
}

@Composable
private fun OfflineExamSheetActionRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color = TextPrimary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = tint, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    }
}
