package com.quizmaker.android.ui.questionbank

import com.quizmaker.android.data.model.questionSummary
import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.model.readFlashcard
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.EmptyState
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.LibraryHero
import com.quizmaker.android.ui.common.ListScreenSkeleton
import com.quizmaker.android.ui.common.LoadingCrossfade
import com.quizmaker.android.ui.common.MathText
import com.quizmaker.android.ui.common.QuestionEditSheet
import com.quizmaker.android.ui.common.QuestionImagePreview
import com.quizmaker.android.ui.common.TrialPaywallSheet
import com.quizmaker.android.ui.common.editorIcon
import com.quizmaker.android.util.formatPoints
import com.quizmaker.android.util.formatShortDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionBankScreen(
    onOpenAi: () -> Unit = {},
    onCreateQuizFromSelection: (List<String>) -> Unit = {},
    onOpenPricing: () -> Unit = {},
    viewModel: QuestionBankViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var questionPendingDelete by remember { mutableStateOf<Question?>(null) }

    // The AI "Add Questions" flow (and manual add/edit elsewhere) writes straight to Supabase and
    // pops back to this same screen instance — hiltViewModel() keeps the same ViewModel alive
    // across that round trip, so its one-shot init{} load never sees the new rows on its own.
    // Returning from the photo picker should leave the draft and the list alone.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var isFirstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!isFirstResume && viewModel.uiState.value.draft == null) viewModel.loadQuestions()
                isFirstResume = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val visible = remember(uiState.questions, uiState.searchQuery, uiState.tagFilter, uiState.difficultyFilter) {
        uiState.filtered
    }
    val listState = rememberLazyListState()
    val selection = uiState.isSelectionMode
    val count = uiState.selectedQuestionIds.size
    BackHandler(selection && !uiState.isFilterSheetOpen && uiState.draft == null) { viewModel.exitSelectionMode() }
    Scaffold(containerColor = AppBackground, contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
        bottomBar = {
            if (selection && count > 0) {
                Box(Modifier.fillMaxWidth().background(SurfaceWhite).padding(12.dp)) {
                    GradientButton(text = "Create quiz ($count)",
                        onClick = { onCreateQuizFromSelection(uiState.selectedQuestionIds.toList()) },
                        leadingIcon = Icons.AutoMirrored.Filled.NoteAdd, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to BrandIndigoLight, .4f to AppBackground)).padding(padding)) {
            LoadingCrossfade(isLoading = uiState.isLoading && uiState.questions.isEmpty(),
                loadingContent = { ListScreenSkeleton(rowCount = 6, rowLineWidths = listOf(240.dp, 140.dp)) }) {
                LazyColumn(state = listState, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        LibraryHero("Question bank", "Build your next quiz.", "Add question", viewModel::onAddQuestionClick,
                            { viewModel.onOpenAiClick(onOpenAi) }) { BankIllustration() }
                    }
                    item {
                        val filters = listOfNotNull(uiState.tagFilter, uiState.difficultyFilter).size
                        OutlinedTextField(uiState.searchQuery, viewModel::onSearchQueryChange,
                            placeholder = { Text("Search questions", fontSize = 14.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = {
                                TextButton(viewModel::openFilterSheet) {
                                    Icon(Icons.Default.FilterList, null, Modifier.size(18.dp))
                                    Text(if (filters == 0) " Filter" else " Filter ($filters)", fontSize = 12.sp)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = SurfaceWhite,
                                unfocusedContainerColor = SurfaceWhite, unfocusedBorderColor = BorderGray),
                            singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (selection) "$count of ${QuestionBankViewModel.MAX_SELECTABLE_QUESTIONS} selected"
                                else "${visible.size} of ${uiState.questions.size} questions",
                                Modifier.weight(1f), color = TextSecondary, fontSize = 13.sp)
                            IconButton(viewModel::loadQuestions, enabled = !uiState.isLoading) {
                                Icon(Icons.Default.Refresh, "Refresh questions", tint = MaterialTheme.colorScheme.primary)
                            }
                            TextButton(viewModel::toggleSelectionMode) {
                                Icon(if (selection) Icons.Default.Close else Icons.Default.CheckBox, null, Modifier.size(18.dp))
                                Text(if (selection) " Cancel" else " Select", fontSize = 13.sp)
                            }
                        }
                    }
                    if (uiState.draft == null) uiState.errorMessage?.let { error ->
                        item { ErrorBanner(message = error, onRetry = viewModel::loadQuestions) }
                    }
                    if (visible.isEmpty() && uiState.errorMessage == null) {
                        item {
                            EmptyState(icon = Icons.Default.Info,
                                title = if (uiState.questions.isEmpty()) "No questions yet" else "No matches",
                                subtitle = if (uiState.questions.isEmpty()) "Tap Add question to get started." else "Try another search or filter.")
                        }
                        if (uiState.questions.isEmpty()) item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                OutlinedButton({ viewModel.onOpenAiClick(onOpenAi) }) {
                                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                                    Text(" Explore Templates")
                                }
                            }
                        }
                    }
                    items(visible, key = { it.id }) { question ->
                        QuestionCard(question, selection, question.id in uiState.selectedQuestionIds,
                            question.id == uiState.deletingQuestionId,
                            onToggleSelect = { viewModel.toggleQuestionSelection(question.id) },
                            onEditClick = { viewModel.startEditQuestion(question) },
                            onDeleteClick = { questionPendingDelete = question })
                    }
                }
            }
            if (uiState.isLoading && uiState.questions.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }

    if (uiState.isFilterSheetOpen) {
        FilterSheet(uiState = uiState, viewModel = viewModel)
    }

    questionPendingDelete?.let { question ->
        YunoAlertDialog(
            warning = true,
            onDismissRequest = { questionPendingDelete = null },
            title = { BlurBehindDialog(); Text("Delete this question?") },
            text = { Text("This permanently removes it from your question bank and any quizzes using it.") },
            confirmButton = {
                YunoAlertButton(onClick = {
                    viewModel.deleteQuestion(question.id)
                    questionPendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { questionPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    uiState.draft?.let { draft ->
        QuestionEditSheet(
            draft = draft,
            isSaving = uiState.isSaving,
            error = uiState.errorMessage,
            onUpdateDraft = viewModel::updateDraft,
            onSave = { viewModel.saveDraft(keepEditing = false) },
            onAddAnother = { viewModel.saveDraft(keepEditing = true) },
            onDismiss = viewModel::dismissDraft
        )
    }

    if (uiState.showTrialPaywall) {
        TrialPaywallSheet(onDismiss = viewModel::dismissTrialPaywall, onViewPlans = onOpenPricing)
    }
}

@Composable
private fun QuestionCard(
    question: Question,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isDeleting: Boolean,
    onToggleSelect: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        val shape = RoundedCornerShape(20.dp)
        Column(Modifier.fillMaxWidth().clip(shape)
            .background(if (isSelected) BrandIndigoLight else SurfaceWhite)
            .border(1.dp, if (isSelected) BrandIndigo else BorderGray, shape)
            .then(if (isSelectionMode) Modifier.toggleable(isSelected, enabled = !isDeleting, role = Role.Checkbox) { onToggleSelect() } else Modifier)
            .padding(start = 15.dp, end = 15.dp, top = 14.dp, bottom = 5.dp)
            .alpha(if (isDeleting) .4f else 1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val purple = question.type == QuestionType.MULTI_CHOICE || question.type == QuestionType.FILL_IN_BLANK
                    BankBadge(if (question.isUngraded && readFlashcard(question.text) != null) "Flashcard" else questionTypeLabel(question.type),
                        if (purple) Color(0xFFF0EAFE) else Color(0xFFE7F0FF),
                        if (purple) Color(0xFF6944B7) else Color(0xFF1555CC), question.type)
                    question.difficulty?.let {
                        val colors = when (it) {
                            QuestionDifficulty.EASY -> Color(0xFFDBF8EE) to Color(0xFF047456)
                            QuestionDifficulty.MEDIUM -> Color(0xFFFFF2D7) to Color(0xFF915211)
                            QuestionDifficulty.HARD -> Color(0xFFFFEBEF) to Color(0xFFAE2944)
                        }
                        BankBadge(it.value.replaceFirstChar(Char::uppercase), colors.first, colors.second)
                    }
                }
                Text(when {
                    question.isUngraded -> "Ungraded"
                    question.points == 1.0 -> "1 pt"
                    else -> "${question.points.formatPoints()} pts"
                }, fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(10.dp))
            MathText(text = questionSummary(question.text), bold = true, fontSize = 16.sp, color = TextPrimary, modifier = Modifier.fillMaxWidth())
            question.imageUrl?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(8.dp))
                QuestionImagePreview(it)
            }
            HorizontalDivider(Modifier.padding(top = 10.dp), color = BorderGray)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                val meta = question.tags + formatShortDate(question.createdAt)
                Text(meta.filter(String::isNotBlank).joinToString(" · "), Modifier.weight(1f),
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                if (isSelectionMode) Checkbox(isSelected, null)
                else {
                    TextButton(onEditClick, enabled = !isDeleting, contentPadding = PaddingValues(6.dp)) {
                        Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                        Text(" Edit", fontSize = 12.sp)
                    }
                    TextButton(onDeleteClick, enabled = !isDeleting, contentPadding = PaddingValues(6.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Icon(Icons.Default.Delete, null, Modifier.size(16.dp))
                        Text(" Delete", fontSize = 12.sp)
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

@Composable
private fun BankBadge(label: String, background: Color, ink: Color, type: QuestionType? = null) {
    Row(Modifier.background(background, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (type != null) Icon(type.editorIcon(), null, Modifier.size(14.dp), tint = ink)
        Text(label, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun BankIllustration() {
    Canvas(Modifier.fillMaxSize()) {
        val u = size.minDimension / 120f
        fun pt(x: Int, y: Int) = Offset(x * u, y * u)
        fun rect(x: Int, y: Int, w: Int, h: Int, radius: Int, color: Color) =
            drawRoundRect(color, pt(x, y), Size(w * u, h * u), CornerRadius(radius * u))
        val blue = Color(0xFF99C4FF)
        rotate(13f) { rect(33, 14, 68, 90, 12, blue) }
        rotate(-10f) {
            rect(18, 16, 69, 89, 12, Color.White)
            rect(30, 29, 40, 6, 3, blue)
            rect(30, 42, 26, 6, 3, blue)
            drawCircle(BrandIndigo, 5*u, pt(35, 65))
            drawCircle(blue, 5*u, pt(35, 83))
            rect(48, 63, 21, 5, 3, blue)
            rect(48, 81, 16, 5, 3, blue)
        }
        drawCircle(Color(0xFFFFCE5C), 26*u, pt(83, 83))
        val ink = Color(0xFF643B09)
        val mark = Path().apply {
            moveTo(74*u, 76*u)
            cubicTo(74*u, 64*u, 93*u, 64*u, 93*u, 76*u)
            cubicTo(93*u, 83*u, 83*u, 82*u, 83*u, 89*u)
        }
        drawPath(mark, ink, style = Stroke(5*u, cap = StrokeCap.Round))
        drawCircle(ink, 2.5f*u, pt(83, 97))
        rect(106, 23, 3, 14, 2, Color.White)
        rect(101, 28, 14, 3, 2, Color.White)
    }
}

private fun questionTypeLabel(type: QuestionType): String = when (type) {
    QuestionType.SINGLE_CHOICE -> "Single Choice"
    QuestionType.MULTI_CHOICE -> "Multiple Choice"
    QuestionType.FREE_TEXT -> "Free Text"
    QuestionType.FILL_IN_BLANK -> "Fill in the Blanks"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(uiState: QuestionBankUiState, viewModel: QuestionBankViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTag by remember { mutableStateOf(uiState.tagFilter) }
    var selectedDifficulty by remember { mutableStateOf(uiState.difficultyFilter) }

    ModalBottomSheet(onDismissRequest = viewModel::closeFilterSheet, sheetState = sheetState, containerColor = SurfaceWhite) {
        BlurBehindDialog()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("Filter Questions", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Narrow down your question bank", color = TextSecondary, fontSize = 13.sp)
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
            Text("DIFFICULTY", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuestionDifficulty.entries.forEach { difficulty ->
                    FilterChip(
                        label = difficulty.value.replaceFirstChar { c -> c.uppercase() },
                        selected = selectedDifficulty == difficulty
                    ) {
                        selectedDifficulty = if (selectedDifficulty == difficulty) null else difficulty
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            GradientButton(
                text = "Apply Filter",
                onClick = { viewModel.applyFilter(selectedTag, selectedDifficulty) },
                modifier = Modifier.fillMaxWidth()
            )
            if (selectedTag != null || selectedDifficulty != null) {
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
                            selectedDifficulty = null
                            viewModel.applyFilter(null, null)
                        },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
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

// "New/Edit Question" sheet extracted to ui/common/QuestionEditSheet.kt — shared with the
// Revision screen, which also needs to open it (edit-only) for a bookmarked question.
