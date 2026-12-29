package com.quizmaker.android.ui.learners

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.Learner
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.GenericCsvExporter
import com.quizmaker.android.util.GenericTablePdfExporter
import com.quizmaker.android.util.formatShortDate
import kotlin.time.Instant
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnersScreen(
    onNavigateBack: () -> Unit,
    viewModel: LearnersViewModel = hiltViewModel()
) {
    val centerLink: com.quizmaker.android.ui.learners.CenterLinkModel = hiltViewModel()
    LaunchedEffect(centerLink) { centerLink.update() }
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = AppBackground,
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
        topBar = {
            FeatureBar("Learners", onNavigateBack)
        }
    ) { padding ->
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        LoadingCrossfade(isLoading = uiState.isLoading, modifier = Modifier.padding(padding),
            loadingContent = { ListScreenSkeleton(rowCount = 6, rowLineWidths = listOf(160.dp, 110.dp)) }) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { CenterJoinCard(centerLink) }
                item {
                    FeatureBackdrop {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("${uiState.learners.size} learners", color = Color.White, fontFamily = PoppinsFamily,
                                fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("${uiState.groups.size} groups", color = Color.White, fontSize = 14.sp)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = viewModel::openCreateLearnerDialog, shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark),
                                    contentPadding = PaddingValues(12.dp)) {
                                    Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp))
                                    Text(" Add learner")
                                }
                                OutlinedButton(onClick = viewModel::openCreateGroupDialog, shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    contentPadding = PaddingValues(12.dp)) {
                                    Icon(Icons.Default.GroupAdd, null, Modifier.size(18.dp))
                                    Text(" Create group")
                                }
                            }
                        }
                    }
                }
                item {
                    var showAutoCreateInfo by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .elevatedSurface(shape = RoundedCornerShape(14.dp), elevation = 2.dp)
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-create learners", Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        IconButton(onClick = { showAutoCreateInfo = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Info, contentDescription = "What is Auto Create?", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        Switch(
                            checked = uiState.autoCreateEnabled,
                            onCheckedChange = viewModel::onAutoCreateToggle,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandIndigo)
                        )
                    }
                    if (showAutoCreateInfo) {
                        YunoAlertDialog(
                            onDismissRequest = { showAutoCreateInfo = false },
                            title = { BlurBehindDialog(); Text("Auto Create Learners") },
                            text = { Text("When learners submit a quiz, we'll automatically create a learner profile for them using their name and email.") },
                            confirmButton = {
                                YunoAlertButton(onClick = { showAutoCreateInfo = false }) { Text("Got it") }
                            }
                        )
                    }
                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${uiState.filteredLearners.size} of ${uiState.learners.size} learners",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        if (uiState.searchQuery.isNotBlank() || uiState.groupFilter != "all") {
                            Text(
                                "Clear filters",
                                color = BrandIndigo,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.clickable(onClick = viewModel::clearFilters)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    DirectorySearch(uiState.searchQuery, "Search by name, ID or email", viewModel::onSearchQueryChange)
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            GroupFilterChip(label = "All Groups", selected = uiState.groupFilter == "all") {
                                viewModel.onGroupFilterChange("all")
                            }
                        }
                        item {
                            GroupFilterChip(label = "No Group", selected = uiState.groupFilter == "no-group") {
                                viewModel.onGroupFilterChange("no-group")
                            }
                        }
                        items(uiState.groups, key = { it.id }) { group ->
                            GroupFilterChip(label = group.name, selected = uiState.groupFilter == group.id) {
                                viewModel.onGroupFilterChange(group.id)
                            }
                        }
                    }
                }
                uiState.errorMessage?.let { message ->
                    item { ErrorBanner(message = message, onRetry = viewModel::refresh) }
                }
                if (uiState.filteredLearners.isEmpty() && uiState.errorMessage == null) {
                    item {
                        EmptyState(Icons.Default.Group,
                            if (uiState.learners.isEmpty()) "No learners yet" else "No matches",
                            if (uiState.learners.isEmpty()) "Add a learner to start tracking progress." else "Try another search or group.")
                    }
                }
                items(uiState.paginatedLearners, key = { it.id }) { learner ->
                    LearnerCard(
                        learner = learner,
                        onView = { viewModel.openStudentProfile(learner) },
                        onEdit = { viewModel.openEditLearnerDialog(learner) },
                        onDeleteRequest = { viewModel.requestDeleteLearner(learner) }
                    )
                }
                if (uiState.totalPages > 1) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        PaginationControls(
                            currentPage = uiState.currentPage,
                            totalPages = uiState.totalPages,
                            onPageChange = { page ->
                                viewModel.setPage(page)
                                scope.launch { listState.scrollToItem(0) }
                            }
                        )
                    }
                }
                item { Spacer(Modifier.height(60.dp)) }
            }
        }
    }

    uiState.learnerToDelete?.let { learner ->
        YunoAlertDialog(
            warning = true,
            onDismissRequest = viewModel::cancelDeleteLearner,
            title = { BlurBehindDialog(); Text("Delete Learner") },
            text = { Text("Are you sure you want to delete ${learner.name}? This action cannot be undone.") },
            confirmButton = {
                YunoAlertButton(onClick = viewModel::confirmDeleteLearner, enabled = !uiState.isDeletingLearner) {
                    Text(if (uiState.isDeletingLearner) "Deleting…" else "Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDeleteLearner) { Text("Cancel") }
            }
        )
    }

    if (uiState.isLearnerFormOpen) {
        LearnerFormDialog(
            editingLearner = uiState.editingLearner,
            groups = uiState.groups,
            isSaving = uiState.isSavingLearner,
            onDismiss = viewModel::dismissLearnerForm,
            onSave = viewModel::saveLearner,
            onQuickCreateGroup = viewModel::quickCreateGroup
        )
    }

    if (uiState.isCreateGroupDialogOpen) {
        CreateGroupDialog(
            isSaving = uiState.isSavingGroup,
            onDismiss = viewModel::dismissCreateGroupDialog,
            onCreate = viewModel::createGroup
        )
    }

    val profileLearner = uiState.profileLearner
    if (uiState.isStudentProfileOpen && profileLearner != null) {
        StudentProfileDialog(
            learner = profileLearner,
            attempts = uiState.profileAttempts,
            isLoadingAttempts = uiState.isLoadingProfileAttempts,
            onExportRequest = viewModel::requestExport,
            onDismiss = viewModel::dismissStudentProfile
        )
    }

    val pendingFormat = uiState.pendingExportFormat
    if (pendingFormat != null && profileLearner != null) {
        ExportDateRangeDialog(
            format = pendingFormat,
            onDismiss = viewModel::dismissExportDialog,
            onExport = { fromMillis, toMillis ->
                scope.launch {
                    val filtered = uiState.profileAttempts.filter { attempt ->
                        val completedMillis = attempt.completedAt
                            ?.let { runCatching { Instant.parse(it) }.getOrNull() }
                            ?.toEpochMilliseconds()
                        completedMillis != null && completedMillis in fromMillis..toMillis
                    }
                    val columns = listOf("Quiz" to 180f, "Score" to 60f, "Time Taken" to 80f, "Completed" to 120f)
                    val rows = filtered.map { attempt ->
                        listOf(
                            attempt.quizTitle,
                            attempt.score?.let { "$it%" } ?: "-",
                            attempt.timeTaken?.let { "${it / 60}m ${it % 60}s" } ?: "-",
                            formatShortDate(attempt.completedAt)
                        )
                    }
                    val safeName = profileLearner.name.ifBlank { "learner" }.replace(Regex("[^A-Za-z0-9]+"), "_")
                    val intent = when (pendingFormat) {
                        ExportFormat.CSV -> GenericCsvExporter.export(context, "${safeName}_attempts.csv", columns.map { it.first }, rows)
                        ExportFormat.PDF -> GenericTablePdfExporter.export(
                            context = context,
                            fileName = "${safeName}_attempts.pdf",
                            title = "${profileLearner.name} — Quiz Attempts",
                            columns = columns,
                            rows = rows,
                            branding = viewModel.getPdfBranding()
                        )
                    }
                    context.startActivity(Intent.createChooser(intent, "Export"))
                    viewModel.dismissExportDialog()
                }
            }
        )
    }
}

@Composable
private fun LearnerCard(
    learner: Learner,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "View profile", onClick = onView),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(BrandIndigoLight, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center) {
                Text(learner.name.trim().take(1).uppercase(), fontSize = 19.sp,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(learner.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                Text("ID: ${learner.studentId}", color = TextSecondary, fontSize = 13.sp)
                if (!learner.email.isNullOrBlank()) Text(learner.email, color = TextSecondary, fontSize = 13.sp)
                learner.groupName?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = BorderGray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onView) {
                Icon(Icons.Default.Visibility, null, Modifier.size(18.dp))
                Text(" View profile")
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Edit", tint = TextSecondary) }
            IconButton(onClick = onDeleteRequest) { Icon(Icons.Default.Delete, "Delete", tint = ErrorRed) }
        }
    }
}

@Composable
private fun GroupFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) BrandIndigo else AppBackground)
            .border(1.dp, if (selected) BrandIndigo else BorderGray, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PaginationControls(currentPage: Int, totalPages: Int, onPageChange: (Int) -> Unit) {
    val windowSize = 5
    val pages = when {
        totalPages <= windowSize -> 1..totalPages
        currentPage <= 3 -> 1..windowSize
        currentPage >= totalPages - 2 -> (totalPages - windowSize + 1)..totalPages
        else -> (currentPage - 2)..(currentPage + 2)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { onPageChange(currentPage - 1) }, enabled = currentPage > 1) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous page")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            pages.forEach { page ->
                val selected = page == currentPage
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) BrandIndigo else Color.Transparent)
                        .border(1.dp, if (selected) BrandIndigo else BorderGray, RoundedCornerShape(10.dp))
                        .clickable { onPageChange(page) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$page",
                        color = if (selected) Color.White else TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        IconButton(onClick = { onPageChange(currentPage + 1) }, enabled = currentPage < totalPages) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Next page")
        }
    }
}
