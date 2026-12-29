package com.quizmaker.android.ui.quizdetail

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.ui.common.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizDetailScreen(
    onNavigateBack: () -> Unit,
    onViewLeaderboard: (String) -> Unit,
    onEditQuiz: (String) -> Unit,
    onOpenMasterPaper: (String) -> Unit,
    onOpenManualMarking: (String) -> Unit,
    viewModel: QuizDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onNavigateBack()
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Quiz details", onNavigateBack) {
                uiState.quiz?.let { quiz ->
                    IconButton(onClick = { onEditQuiz(quiz.id) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { showShareSheet = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                }
            }
        }
    ) { padding ->
        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
            }
            uiState.quiz != null -> QuizDetailContent(
                quiz = uiState.quiz!!,
                questionCount = uiState.questionCount,
                responseCount = uiState.responseCount,
                actionInProgress = uiState.actionInProgress,
                hasGradedFreeTextQuestions = uiState.hasGradedFreeTextQuestions,
                pendingMarkingCount = uiState.pendingMarkingCount,
                modifier = Modifier.padding(padding),
                onViewLeaderboard = { onViewLeaderboard(uiState.quiz!!.id) },
                onCloseQuiz = viewModel::closeQuiz,
                onRequestDelete = { showDeleteConfirm = true },
                onOpenManualMarking = { onOpenManualMarking(uiState.quiz!!.id) }
            )
        }
    }

    if (showShareSheet && uiState.quiz != null) {
        ShareQuizSheet(
            quizTitle = uiState.quiz!!.title,
            shareUrl = uiState.quiz!!.shareUrl,
            onDismiss = { showShareSheet = false },
            onOpenMasterPaper = {
                showShareSheet = false
                onOpenMasterPaper(uiState.quiz!!.id)
            },
            getPdfBranding = viewModel::getPdfBranding
        )
    }

    if (showDeleteConfirm) {
        YunoAlertDialog(
            warning = true,
            onDismissRequest = { showDeleteConfirm = false },
            title = { BlurBehindDialog(); Text("Delete this quiz?") },
            text = { Text("This permanently deletes the quiz and all of its responses.") },
            confirmButton = {
                YunoAlertButton(onClick = { showDeleteConfirm = false; viewModel.deleteQuiz() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun QuizDetailContent(
    quiz: Quiz,
    questionCount: Int,
    responseCount: Int,
    actionInProgress: Boolean,
    hasGradedFreeTextQuestions: Boolean,
    pendingMarkingCount: Int,
    modifier: Modifier = Modifier,
    onViewLeaderboard: () -> Unit,
    onCloseQuiz: () -> Unit,
    onRequestDelete: () -> Unit,
    onOpenManualMarking: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        QuizReportHeader(quiz.title, "Questions" to questionCount.toString(), "Responses" to responseCount.toString(),
            "Status" to if (quiz.isClosed) "Closed" else "Active")
        if (quiz.description.isNotBlank()) {
            Text(quiz.description, Modifier.padding(top = 16.dp), color = TextSecondary, fontSize = 14.sp)
        }
        Spacer(Modifier.height(12.dp))
        FeatureSection("Quiz settings")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingRow("Time limit", if (quiz.timeLimitType == "overall") "${quiz.timeLimit ?: 0} min overall" else "${quiz.timePerQuestion ?: 0}s per question")
                SettingRow("Shuffle questions", if (quiz.shuffleQuestions) "Yes" else "No")
                SettingRow("Leaderboard", if (quiz.showLeaderboard) "Enabled" else "Disabled")
                SettingRow("Multiple attempts", if (quiz.allowMultipleAttempts) "Allowed" else "Single attempt")
                SettingRow("OTP verification", if (quiz.requireOtpVerification) "Required" else "Not required")
            }
        }

        if (hasGradedFreeTextQuestions) {
            Spacer(Modifier.height(24.dp))
            ManualMarkingCard(pendingCount = pendingMarkingCount, onClick = onOpenManualMarking)
        }

        Spacer(Modifier.height(24.dp))
        if (quiz.showLeaderboard) {
            GradientButton(
                text = "View Leaderboard",
                onClick = onViewLeaderboard,
                leadingIcon = Icons.Default.EmojiEvents,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
        if (!quiz.isClosed) {
            OutlinedButton(onClick = onCloseQuiz, enabled = !actionInProgress, modifier = Modifier.fillMaxWidth()) {
                Text("Close quiz")
            }
            Spacer(Modifier.height(12.dp))
        }
        TextButton(
            onClick = onRequestDelete,
            enabled = !actionInProgress,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Delete quiz", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Only ever shown when the quiz has a Free Text question that isn't marked "Ungraded" (see
 *  QuizDetailViewModel.refresh) — free text can't be auto-graded, so those need a human to award
 *  points after each submission. [pendingCount] is the number of answers still awaiting a mark. */
@Composable
private fun ManualMarkingCard(pendingCount: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(WarningAmber.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = WarningAmber)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Manual Marking", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                Text(
                    if (pendingCount > 0) "Marking pending — $pendingCount to review" else "All free-text answers marked",
                    color = if (pendingCount > 0) WarningAmber else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (pendingCount > 0) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = BrandIndigo)
        }
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, Modifier.weight(1f), color = TextSecondary)
        Text(value, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}
