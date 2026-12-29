package com.quizmaker.android.ui.quizdetailview

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.QuizDetailViewData
import com.quizmaker.android.data.model.StudentAnswerRow
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.QuizDetailCsvExporter
import com.quizmaker.android.util.QuizDetailPdfExporter
import com.quizmaker.android.util.formatDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizDetailViewScreen(
    onNavigateBack: () -> Unit,
    onOpenResponse: (String) -> Unit,
    viewModel: QuizDetailViewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var isExporting by remember { mutableStateOf(false) }
    var isAiSummaryExpanded by remember { mutableStateOf(true) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisible >= totalItems - 4
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    fun exportWith(action: suspend (QuizDetailViewData) -> Unit) {
        if (isExporting) return
        scope.launch {
            isExporting = true
            val data = viewModel.loadAllForExport()
            if (data != null) action(data)
            isExporting = false
        }
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Quiz results", onNavigateBack) {
                if (isExporting) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BrandIndigo, strokeWidth = 2.dp)
                    }
                } else {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    if ((uiState.summary?.totalResponses ?: 0) > 0) {
                        IconButton(onClick = {
                            exportWith { data ->
                                val intent = QuizDetailCsvExporter.export(context, data)
                                context.startActivity(Intent.createChooser(intent, "Export detail view (CSV)"))
                            }
                        }) {
                            CsvFileIcon(contentDescription = "Export CSV")
                        }
                        IconButton(onClick = {
                            exportWith { data ->
                                val branding = viewModel.getPdfBranding()
                                val intent = QuizDetailPdfExporter.export(context, data, branding)
                                context.startActivity(Intent.createChooser(intent, "Export detail view (PDF)"))
                            }
                        }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = PdfRed)
                        }
                    }
                }
            }
        }
    ) { padding ->
        LoadingCrossfade(
            isLoading = uiState.isLoading,
            modifier = Modifier.padding(padding),
            loadingContent = { ListScreenSkeleton(statTileCount = 3, rowCount = 5, rowLineWidths = listOf(150.dp, 200.dp, 120.dp)) }
        ) {
            when {
                uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
                }
                uiState.summary != null -> {
                    val summary = uiState.summary!!
                    LazyColumn(state = listState, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        item {
                            QuizReportHeader(summary.quizTitle,
                                "Responses" to (summary.totalResponses.toString()),
                                "Avg Score" to ("${summary.averageScore}%"),
                                "Avg Time" to (summary.averageTimeSeconds?.let { "${it / 60}m ${it % 60}s" } ?: "-"))
                            Spacer(Modifier.height(20.dp))
                            AiSummaryCard(
                                summary = uiState.aiSummary,
                                isLoading = uiState.isLoadingAiSummary,
                                isExpanded = isAiSummaryExpanded,
                                onToggleExpanded = { isAiSummaryExpanded = !isAiSummaryExpanded }
                            )
                            if (uiState.rows.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                FeatureSection("Completed attempts")
                            }
                        }

                        if (uiState.rows.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.Description,
                                    title = "No completed attempts yet",
                                    subtitle = "Once people take this quiz, their results show up here."
                                )
                            }
                        } else {
                            items(uiState.rows, key = { it.responseId }) { row ->
                                StudentRowCard(
                                    row = row,
                                    gradedCount = summary.gradedCount,
                                    showAttempt = summary.allowMultipleAttempts,
                                    onClick = { onOpenResponse(row.responseId) }
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            if (uiState.isLoadingMore) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = BrandIndigo)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentRowCard(row: StudentAnswerRow, gradedCount: Int, showAttempt: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(16.dp), elevation = 3.dp)
            .clickable(onClickLabel = "View response", onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(row.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(row.email, color = TextSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            ScorePill(percent = row.scorePercent)
            Icon(Icons.Default.ChevronRight, null, tint = TextSecondary)
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = BorderGray)
        Spacer(Modifier.height(10.dp))
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Correct: ${row.correctCount}/$gradedCount", color = TextSecondary, fontSize = 13.sp)
            Text("Time: ${row.timeSeconds?.let { "${it / 60}m ${it % 60}s" } ?: "-"}", color = TextSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(formatDateTime(row.completedAt), Modifier.weight(1f), color = TextSecondary, fontSize = 13.sp)
            if (showAttempt) {
                OutlinedPill(text = "Attempt ${row.attemptNumber}")
            }
        }
    }
}
