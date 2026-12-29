package com.quizmaker.android.ui.quizanalysis

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.QuestionStat
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.QuizAnalysisPdfExporter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizAnalysisScreen(
    onNavigateBack: () -> Unit,
    viewModel: QuizAnalysisViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Question performance", onNavigateBack) {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                val data = uiState.data
                if (data != null && data.questions.isNotEmpty()) {
                    IconButton(onClick = {
                        scope.launch {
                            val branding = viewModel.getPdfBranding()
                            val intent = QuizAnalysisPdfExporter.export(context, data, branding)
                            context.startActivity(Intent.createChooser(intent, "Export question performance (PDF)"))
                        }
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = PdfRed)
                    }
                }
            }
        }
    ) { padding ->
        LoadingCrossfade(
            isLoading = uiState.isLoading,
            modifier = Modifier.padding(padding),
            loadingContent = { ListScreenSkeleton(statTileCount = 3, rowCount = 5, rowLineWidths = listOf(220.dp, 180.dp)) }
        ) {
            when {
                uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
                }
                uiState.data != null -> {
                    val data = uiState.data!!
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        item {
                            QuizReportHeader(data.quizTitle,
                                "Responses" to (data.totalResponses.toString()),
                                "Avg Score" to ("${data.averageScore}%"),
                                "Avg Time" to (data.averageTimeSeconds?.let { "${it / 60}m ${it % 60}s" } ?: "-"))
                            Spacer(Modifier.height(20.dp))
                            Text(
                                "Question breakdown",
                                fontFamily = PoppinsFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        if (data.questions.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.BarChart,
                                    title = "No questions in this quiz yet",
                                    subtitle = "Analysis appears once the quiz has questions and responses."
                                )
                            }
                        } else if (data.totalResponses == 0) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.BarChart,
                                    title = "No completed attempts yet",
                                    subtitle = "Once people take this quiz, per-question analysis shows up here."
                                )
                            }
                        } else {
                            items(data.questions, key = { it.questionId }) { stat ->
                                QuestionStatRow(
                                    stat = stat,
                                    isBookmarked = stat.questionId in uiState.bookmarkedQuestionIds,
                                    onToggleRevision = { viewModel.toggleRevision(stat.questionId) }
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionStatRow(stat: QuestionStat, isBookmarked: Boolean, onToggleRevision: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(16.dp), elevation = 3.dp)
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Question ${stat.order}", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (!stat.isUngraded && stat.attempted > 0) {
                Text("${stat.correctPercent}% correct", color = scoreBandColor(stat.correctPercent),
                    fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            IconButton(onClick = onToggleRevision) {
                Icon(
                    if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isBookmarked) "Remove from revision" else "Add for revision",
                    tint = BrandIndigo
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        MathText(stat.text, fontSize = 16.sp, bold = true)
        Spacer(Modifier.height(14.dp))
        if (stat.isUngraded) {
            Text("Ungraded — ${stat.attempted} attempted, ${stat.skippedCount} skipped", color = TextSecondary, fontSize = 12.sp)
        } else {
            val parts = listOf(
                Triple("Correct", stat.correctCount, SuccessGreen),
                Triple("Wrong", stat.wrongCount, ErrorRed),
                Triple("Skipped", stat.skippedCount, TextSecondary)
            )
            Row(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)).background(BorderGray)) {
                parts.forEach { (_, count, color) ->
                    if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                parts.forEach { (label, count, color) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(50)))
                        Text(" $label $count", color = TextPrimary, fontSize = 13.sp)
                    }
                }
            }
            Text(if (stat.attempted == 0) "No attempts" else "Accuracy based on ${stat.attempted} attempted answers",
                Modifier.padding(top = 6.dp), color = TextSecondary, fontSize = 12.sp)
        }
    }
}
