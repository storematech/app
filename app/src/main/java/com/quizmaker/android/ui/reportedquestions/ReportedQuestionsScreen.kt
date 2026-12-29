package com.quizmaker.android.ui.reportedquestions

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.StatRedIcon
import com.quizmaker.android.core.theme.SuccessGreen
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.ReportedQuestion
import com.quizmaker.android.data.model.ReportedQuestionStatus
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.formatDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportedQuestionsScreen(
    onNavigateBack: () -> Unit,
    viewModel: ReportedQuestionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Reported questions", onNavigateBack) {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportedQuestionStatusFilter.entries.forEach { filter ->
                    FilterChip(selected = filter == uiState.statusFilter,
                        onClick = { viewModel.onStatusFilterSelected(filter) },
                        label = { Text(if (filter == ReportedQuestionStatusFilter.ALL) "All" else filter.label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(14.dp))
                }
            }

            LoadingCrossfade(
                isLoading = uiState.isLoading,
                loadingContent = { ListScreenSkeleton(rowCount = 6, rowLineWidths = listOf(150.dp, 180.dp, 120.dp)) }
            ) {
                when {
                    uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                        ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
                    }
                    else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                        item {
                            val count = uiState.filteredReports.size
                            FeatureSummary("$count " + if (count == 1) "report" else "reports",
                                when (uiState.statusFilter) {
                                    ReportedQuestionStatusFilter.PENDING -> "Review questions flagged by learners."
                                    ReportedQuestionStatusFilter.RESOLVED -> "Reopen a report if it needs another look."
                                    ReportedQuestionStatusFilter.ALL -> "Pending and resolved learner reports."
                                }, Icons.Default.Flag)
                            Spacer(Modifier.height(16.dp))
                        }
                        if (uiState.filteredReports.isEmpty()) item {
                            EmptyState(Icons.Default.Flag, when (uiState.statusFilter) {
                                ReportedQuestionStatusFilter.PENDING -> "No pending reports"
                                ReportedQuestionStatusFilter.RESOLVED -> "No resolved reports"
                                ReportedQuestionStatusFilter.ALL -> "No reported questions"
                            }, "Questions learners flag during a quiz appear here.")
                        }
                        items(uiState.filteredReports, key = { it.id }) { report ->
                            ReportedQuestionCard(
                                report = report,
                                isUpdating = report.id in uiState.updatingIds,
                                onToggleStatus = { viewModel.toggleStatus(report) }
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        item { Spacer(Modifier.height(60.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportedQuestionCard(report: ReportedQuestion, isUpdating: Boolean, onToggleStatus: () -> Unit) {
    val isPending = report.status == ReportedQuestionStatus.PENDING
    val statusColor = if (isPending) StatRedIcon else SuccessGreen
    val statusLabel = if (isPending) "Pending" else "Resolved"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(16.dp), elevation = 3.dp)
            .padding(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(report.quizTitle, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(statusColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(statusLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        MathText(text = report.questionText, color = TextPrimary, fontSize = 16.sp, bold = true)
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)
            .background(statusColor.copy(alpha = .08f), RoundedCornerShape(12.dp)).padding(12.dp)) {
            Text("Reason", color = TextSecondary, fontSize = 12.sp)
            Text(report.reason, color = TextPrimary, fontSize = 14.sp)
        }
        Text("Reported by ${report.reportedBy}", color = TextSecondary, fontSize = 13.sp)
        Text(formatDateTime(report.reportDate), color = TextSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Button(onClick = onToggleStatus, enabled = !isUpdating, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp)) {
            if (isUpdating) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Text(if (isPending) "Mark Resolved" else "Reopen")
            }
        }
    }
}
