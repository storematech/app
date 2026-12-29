package com.quizmaker.android.ui.revision

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SuccessGreen
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.RevisionItem
import com.quizmaker.android.data.model.RevisionStatus
import com.quizmaker.android.ui.common.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionScreen(
    onNavigateBack: () -> Unit,
    onCreateRetest: (List<String>) -> Unit,
    viewModel: RevisionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Revision", onNavigateBack) {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                IconButton(onClick = viewModel::openFilterSheet) {
                    Icon(Icons.Default.FilterList, contentDescription = "Filter")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        placeholder = { Text("Search saved questions") },
                        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = SurfaceWhite, unfocusedBorderColor = BorderGray),
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) IconButton({ viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, "Clear search")
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (uiState.isSelectionMode) "${uiState.selectedIds.size} of ${RevisionViewModel.MAX_SELECTABLE} selected"
                            else "${uiState.filtered.size} of ${uiState.items.size} saved",
                            Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                        )
                        if (uiState.isSelectionMode) {
                            TextButton(onClick = viewModel::selectAll) { Text("Select all") }
                            TextButton(onClick = viewModel::exitSelectionMode) { Text("Cancel") }
                        } else {
                            FilledTonalButton(onClick = viewModel::toggleSelectionMode) {
                                Icon(Icons.Default.Checklist, null, Modifier.size(18.dp))
                                Text(" Select")
                            }
                        }
                    }
                    uiState.errorMessage?.let {
                        ErrorBanner(message = it, onRetry = viewModel::refresh)
                        Spacer(Modifier.height(12.dp))
                    }
                }

                LoadingCrossfade(
                    isLoading = uiState.isLoading,
                    loadingContent = { ListScreenSkeleton(rowCount = 6, rowLineWidths = listOf(220.dp, 140.dp)) }
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (uiState.items.isNotEmpty() && !uiState.isSelectionMode && uiState.searchQuery.isBlank()) {
                            item(key = "revision-summary") {
                                val done = uiState.items.count { it.status == RevisionStatus.DONE }
                                FeatureSummary("$done of ${uiState.items.size} done", "Select questions to create a re-test.", Icons.Default.Bookmarks) {
                                    LinearProgressIndicator(progress = { done.toFloat() / uiState.items.size },
                                        modifier = Modifier.fillMaxWidth(), color = Color.White, trackColor = Color.White.copy(alpha = .25f))
                                }
                            }
                        }
                        if (uiState.filtered.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.Bookmark,
                                    title = if (uiState.items.isEmpty()) "Nothing bookmarked yet" else "No matches",
                                    subtitle = if (uiState.items.isEmpty()) {
                                        "Add questions for revision from a quiz's Question Performance screen."
                                    } else {
                                        "Try a different search or filter."
                                    }
                                )
                            }
                        } else {
                            items(uiState.filtered, key = { it.id }) { item ->
                                RevisionCard(
                                    item = item,
                                    isSelectionMode = uiState.isSelectionMode,
                                    isSelected = item.id in uiState.selectedIds,
                                    onToggleSelect = { viewModel.toggleSelection(item.id) },
                                    onEditQuestion = { viewModel.startEditQuestion(item.question) }
                                )
                            }
                            item { Spacer(Modifier.height(if (uiState.isSelectionMode) 150.dp else 80.dp)) }
                        }
                    }
                }
            }

            if (uiState.isSelectionMode && uiState.selectedIds.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(SurfaceWhite)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedActionButton(
                            text = if (uiState.isDeleting) "Deleting…" else "Delete",
                            icon = Icons.Default.Delete,
                            tint = ErrorRed,
                            onClick = viewModel::deleteSelected,
                            loading = uiState.isDeleting,
                            enabled = !uiState.isMarkingDone,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedActionButton(
                            text = if (uiState.isMarkingDone) "Marking…" else "Mark Done",
                            icon = Icons.Default.CheckCircle,
                            tint = SuccessGreen,
                            onClick = viewModel::markSelectedDone,
                            loading = uiState.isMarkingDone,
                            enabled = !uiState.isDeleting,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    GradientButton(
                        text = "Create re-test (${uiState.selectedIds.size})",
                        onClick = { onCreateRetest(viewModel.createRetest()) },
                        leadingIcon = Icons.Default.NoteAdd,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (uiState.isFilterSheetOpen) {
        RevisionFilterSheet(uiState = uiState, viewModel = viewModel)
    }

    uiState.draft?.let { draft ->
        QuestionEditSheet(
            draft = draft,
            isSaving = uiState.isSavingDraft,
            error = uiState.errorMessage,
            onUpdateDraft = viewModel::updateDraft,
            onSave = viewModel::saveDraft,
            onDismiss = viewModel::dismissDraft
        )
    }
}

@Composable
private fun OutlinedActionButton(
    text: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, tint, RoundedCornerShape(50))
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = tint, strokeWidth = 2.dp)
            } else {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(text, color = tint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

private const val QUESTION_TEXT_MAX_CHARS = 200

@Composable
private fun RevisionCard(
    item: RevisionItem,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEditQuestion: () -> Unit
) {
    val displayText = if (item.question.text.length > QUESTION_TEXT_MAX_CHARS) {
        item.question.text.take(QUESTION_TEXT_MAX_CHARS) + "…"
    } else {
        item.question.text
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(20.dp), elevation = 3.dp)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) BrandIndigo else BorderGray, RoundedCornerShape(20.dp))
            .then(if (isSelectionMode) Modifier.clickable(onClick = onToggleSelect) else Modifier.clickable(onClick = onEditQuestion))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSelectionMode) Checkbox(checked = isSelected, onCheckedChange = null)
            else Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(item.quizTitle.orEmpty(), Modifier.weight(1f).padding(horizontal = 8.dp), color = TextSecondary, fontSize = 13.sp)
            if (item.status == RevisionStatus.DONE) FilledPill(text = "Done", containerColor = SuccessGreen)
            else OutlinedPill(text = "Pending")
        }
        MathText(displayText, Modifier.padding(vertical = 12.dp), fontSize = 16.sp, bold = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item.question.tags.forEach { OutlinedPill(text = it) }
        }
        if (!isSelectionMode) {
            HorizontalDivider(color = BorderGray)
            TextButton(onClick = onEditQuestion) {
                Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                Text(" Edit question")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevisionFilterSheet(uiState: RevisionUiState, viewModel: RevisionViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTag by remember { mutableStateOf(uiState.tagFilter) }
    var selectedQuiz by remember { mutableStateOf(uiState.quizFilter) }

    ModalBottomSheet(onDismissRequest = viewModel::closeFilterSheet, sheetState = sheetState, containerColor = SurfaceWhite) {
        BlurBehindDialog()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("Filter Revision", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Narrow down your bookmarked questions", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))

            Text("TAG", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(10.dp))
            if (uiState.availableTags.isEmpty()) {
                Text("No tags yet", color = TextSecondary, fontSize = 13.sp)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.availableTags) { tag ->
                        FilterChip(label = tag, selected = selectedTag == tag) {
                            selectedTag = if (selectedTag == tag) null else tag
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("QUIZ", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(10.dp))
            if (uiState.availableQuizzes.isEmpty()) {
                Text("No quizzes yet", color = TextSecondary, fontSize = 13.sp)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.availableQuizzes) { quiz ->
                        FilterChip(label = quiz, selected = selectedQuiz == quiz) {
                            selectedQuiz = if (selectedQuiz == quiz) null else quiz
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            GradientButton(
                text = "Apply Filter",
                onClick = { viewModel.applyFilter(selectedTag, selectedQuiz) },
                modifier = Modifier.fillMaxWidth()
            )
            if (selectedTag != null || selectedQuiz != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "Clear filters",
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedTag = null
                            selectedQuiz = null
                            viewModel.applyFilter(null, null)
                        },
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) BrandIndigo else AppBackground)
            .border(1.dp, if (selected) BrandIndigo else BorderGray, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(label, color = if (selected) Color.White else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
