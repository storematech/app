package com.quizmaker.android.ui.responses

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.QuizResponse
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.ResponsesCsvExporter
import com.quizmaker.android.util.ResponsesPdfExporter
import com.quizmaker.android.util.formatDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResponsesScreen(
    onNavigateBack: () -> Unit,
    onOpenResponse: (String) -> Unit,
    viewModel: ResponsesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Responses", onNavigateBack) {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                if (uiState.filteredResponses.isNotEmpty()) {
                    IconButton(onClick = {
                        scope.launch {
                            val branding = viewModel.getPdfBranding()
                            val intent = ResponsesPdfExporter.export(context, uiState.filteredResponses, uiState.quizTitleById, branding)
                            context.startActivity(Intent.createChooser(intent, "Export responses (PDF)"))
                        }
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = PdfRed)
                    }
                    IconButton(onClick = {
                        val intent = ResponsesCsvExporter.export(context, uiState.filteredResponses, uiState.quizTitleById)
                        context.startActivity(Intent.createChooser(intent, "Export responses (CSV)"))
                    }) {
                        CsvFileIcon(contentDescription = "Export CSV")
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                DirectorySearch(uiState.searchEmail, "Search by name or email", viewModel::onSearchEmailChange)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuizFilterPill(
                        selectedQuizId = uiState.selectedQuizId,
                        quizzes = uiState.quizzes,
                        onSelect = viewModel::onQuizSelected
                    )
                    StatusFilterPill(selected = uiState.statusFilter, onSelect = viewModel::onStatusSelected)
                    TimeFrameFilterPill(selected = uiState.timeFrame, onSelect = viewModel::onTimeFrameSelected)
                }
            }

            LoadingCrossfade(
                isLoading = uiState.isLoading,
                loadingContent = {
                    ListScreenSkeleton(rowCount = 6, rowLineWidths = listOf(150.dp, 180.dp, 120.dp))
                }
            ) {
                when {
                    uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                        ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
                    }
                    uiState.filteredResponses.isEmpty() -> EmptyState(
                        icon = Icons.Default.Description,
                        title = "No responses found",
                        subtitle = "Try adjusting your filters."
                    )
                    else -> LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                        item {
                            val results = uiState.filteredResponses
                            val (completed, cancelled) = remember(results) {
                                results.count { it.completed && !it.cancelled } to results.count { it.cancelled }
                            }
                            FeatureSummary(if (results.size == 1) "1 response" else "${results.size} responses",
                                "$completed completed  ·  ${results.size - completed - cancelled} in progress  ·  $cancelled cancelled",
                                Icons.Default.BarChart)
                            Spacer(Modifier.height(14.dp))
                        }
                        items(uiState.filteredResponses, key = { it.id }) { response ->
                            ResponseCard(
                                response = response,
                                quizTitle = uiState.quizTitleById[response.quizId] ?: "Unknown Quiz",
                                onClick = { if (response.completed) onOpenResponse(response.id) }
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
private fun FilterPill(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceWhite)
                .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, Modifier.widthIn(max = 170.dp), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
        content()
    }
}

@Composable
private fun QuizFilterPill(selectedQuizId: String, quizzes: List<com.quizmaker.android.data.model.Quiz>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = if (selectedQuizId == "all") "All Quizzes" else quizzes.firstOrNull { it.id == selectedQuizId }?.title ?: "All Quizzes"
    FilterPill(label = label, onClick = { expanded = true }) {
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("All Quizzes") }, onClick = { expanded = false; onSelect("all") })
            quizzes.forEach { quiz ->
                DropdownMenuItem(text = { Text(quiz.title) }, onClick = { expanded = false; onSelect(quiz.id) })
            }
        }
    }
}

@Composable
private fun StatusFilterPill(selected: ResponseStatusFilter, onSelect: (ResponseStatusFilter) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    FilterPill(label = selected.label, onClick = { expanded = true }) {
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ResponseStatusFilter.entries.forEach { status ->
                DropdownMenuItem(text = { Text(status.label) }, onClick = { expanded = false; onSelect(status) })
            }
        }
    }
}

@Composable
private fun TimeFrameFilterPill(selected: ResponseTimeFrame, onSelect: (ResponseTimeFrame) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    FilterPill(label = selected.label, onClick = { expanded = true }) {
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ResponseTimeFrame.entries.forEach { timeFrame ->
                DropdownMenuItem(text = { Text(timeFrame.label) }, onClick = { expanded = false; onSelect(timeFrame) })
            }
        }
    }
}

@Composable
private fun ResponseCard(response: QuizResponse, quizTitle: String, onClick: () -> Unit) {
    val status = if (response.cancelled) "Cancelled" else if (response.completed) "Completed" else "In Progress"
    val statusColor = if (response.cancelled) ErrorRed else if (response.completed) SuccessGreen else WarningAmber

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(16.dp), elevation = 3.dp)
            .clickable(enabled = response.completed, onClick = onClick)
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(response.userName?.ifBlank { null } ?: response.userEmail, color = TextPrimary,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(quizTitle, color = TextSecondary, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusColor.copy(alpha = .12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(status, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = BorderGray)
        Spacer(Modifier.height(10.dp))
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Score: ${response.score}%", color = scoreBandColor(response.score), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                "Time: ${response.timeTakenSeconds?.let { "${it / 60}m ${it % 60}s" } ?: "-"}",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Started ${formatDateTime(response.startedAt)}", Modifier.weight(1f), color = TextSecondary, fontSize = 12.sp)
            if (response.completed) {
                Text("View details", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
