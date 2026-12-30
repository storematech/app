package com.quizmaker.android.ui.quizcreate

import com.quizmaker.android.ui.common.VideoQuestionFields
import com.quizmaker.android.ui.common.PassageFields
import com.quizmaker.android.ui.common.AddPassageQuestionButton
import com.quizmaker.android.data.model.questionSummary
import com.quizmaker.android.ui.common.YunoAlertDialog
import android.net.Uri
import androidx.activity.compose.BackHandler
import com.quizmaker.android.ui.studio.LiveHero
import com.quizmaker.android.ui.studio.LivePrimary
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.key
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip as DurationChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.StatGreenIcon
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.Group
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.ui.common.playInteractionFeedback
import com.quizmaker.android.util.formatPoints
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.model.youtubeVideoId
import com.quizmaker.android.data.model.QuizNameSuggestion
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.DateTimePickerField
import com.quizmaker.android.ui.common.EmptyState
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.FilledPill
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.MathPreview
import com.quizmaker.android.ui.common.MathText
import com.quizmaker.android.ui.common.OutlinedPill
import com.quizmaker.android.ui.common.QuestionTypeOption
import com.quizmaker.android.ui.common.SettingsRow
import com.quizmaker.android.ui.common.TrialPaywallSheet
import com.quizmaker.android.ui.common.elevatedSurface
import kotlin.math.roundToInt

private val STEP_LABELS = listOf("Details", "Questions", "Settings", "Review")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateQuizScreen(
    onNavigateBack: () -> Unit,
    onQuizCreated: (String) -> Unit,
    onOpenPricing: () -> Unit = {},
    viewModel: CreateQuizViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val feedbackView = LocalView.current
    var confirmedQuizId by rememberSaveable { mutableStateOf<String?>(null) }

    // Both new-quiz and edit-quiz completion just hand off to the caller — for a new quiz, that's
    // NavGraph navigating to the dedicated Screen.QuizCreated route, not
    // an inline screen here (there used to be one; removed so only one "quiz created" screen shows).
    LaunchedEffect(uiState.resultQuizId) {
        uiState.resultQuizId?.let { quizId ->
            if (confirmedQuizId != quizId) {
                confirmedQuizId = quizId
                feedbackView.playInteractionFeedback(confirmation = true, sound = true)
            }
            if (uiState.savedLiveDraft) onNavigateBack() else onQuizCreated(quizId)
        }
    }

    BackHandler(uiState.isLiveQuiz && (uiState.isSubmitting || uiState.step != CreateQuizStep.DETAILS)) {
        if (!uiState.isSubmitting) viewModel.goBack()
    }

    if (uiState.isLoadingForEdit) {
        Scaffold(containerColor = AppBackground) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandIndigo)
            }
        }
        return
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            // Scaffold's topBar slot gets no automatic system-bar inset padding on its own (only
            // material3's own TopAppBar composable applies that internally) — since the app runs
            // edge-to-edge, without this the back button rendered partly under the status bar.
            Column(modifier = Modifier.background(if (uiState.isLiveQuiz) BrandIndigoLight else SurfaceWhite).statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(if (uiState.isLiveQuiz) 12.dp else 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (uiState.isLiveQuiz) 12.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(enabled = !uiState.isSubmitting,
                        modifier = if (uiState.isLiveQuiz) Modifier.background(SurfaceWhite, RoundedCornerShape(15.dp)) else Modifier,
                        onClick = {
                            if (uiState.step == CreateQuizStep.DETAILS) onNavigateBack() else viewModel.goBack()
                        }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        when {
                            uiState.isLiveQuiz -> "Create live quiz"
                            uiState.isEditMode -> "Edit quiz"
                            else -> "Create quiz"
                        },
                        modifier = Modifier.weight(1f),
                        fontFamily = PoppinsFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    if (uiState.isLiveQuiz) {
                        IconButton(onClick = { viewModel.openAiQuestionSheet(generateQuizDetails = true) },
                            enabled = !uiState.isSubmitting) {
                            Icon(Icons.Default.AutoAwesome, "Draft with AI", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else if (!uiState.isEditMode) TextButton(
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.textButtonColors(containerColor = BrandIndigoLight, contentColor = BrandIndigo),
                        onClick = { viewModel.openAiQuestionSheet(generateQuizDetails = true) },
                        enabled = !uiState.isSubmitting
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Draft with AI", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                StepIndicator(currentIndex = uiState.step.ordinal, live = uiState.isLiveQuiz)
                Spacer(Modifier.height(12.dp))
            }
        },
        bottomBar = {
            if (uiState.isLiveQuiz) {
                LiveCreationActions(uiState, viewModel)
            } else Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceWhite)
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.step != CreateQuizStep.DETAILS) {
                    IconButton(
                        onClick = viewModel::goBack, enabled = !uiState.isSubmitting,
                        modifier = Modifier.size(52.dp).border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous step", tint = TextPrimary) }
                }
                val canProceed = when (uiState.step) {
                    CreateQuizStep.DETAILS -> uiState.canGoNextFromDetails
                    CreateQuizStep.QUESTIONS -> uiState.canGoNextFromQuestions
                    CreateQuizStep.SETTINGS -> true
                    CreateQuizStep.REVIEW -> !uiState.isSubmitting
                }
                val reviewLabel = when {
                    uiState.isEditMode -> "Save Changes"
                    else -> "Create Quiz"
                }
                val showQuickPublish = uiState.step == CreateQuizStep.DETAILS && viewModel.isQuickPublishAvailable
                if (showQuickPublish) {
                    // Secondary-styled "Next" (same visual weight as the "Back" button elsewhere in
                    // this row) so "Publish Now" reads as the primary action here, mirroring how a
                    // GradientButton is the emphasized choice on every other step.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, BorderGray, RoundedCornerShape(50))
                            .clickable(enabled = !uiState.isSubmitting && canProceed, onClick = viewModel::goNext),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Next", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                val finalAction = uiState.step == CreateQuizStep.REVIEW || showQuickPublish
                Button(
                    onClick = { if (finalAction) viewModel.submit() else viewModel.goNext() },
                    enabled = canProceed && !uiState.isSubmitting,
                    modifier = Modifier.weight(1.4f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo, contentColor = Color.White)
                ) {
                    if (uiState.isSubmitting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else {
                        Text(when {
                            showQuickPublish -> "Publish now"
                            uiState.step == CreateQuizStep.DETAILS -> "Choose questions"
                            uiState.step == CreateQuizStep.QUESTIONS -> "Quiz settings"
                            uiState.step == CreateQuizStep.SETTINGS -> "Review quiz"
                            else -> reviewLabel
                        }, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
                        if (!finalAction) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    ) { padding ->
        // The Questions step renders its list in a LazyColumn (can be hundreds of questions —
        // a plain Column+forEach here was composing/laying out every row synchronously and
        // froze the UI for a second or two right after tapping Next). A LazyColumn needs bounded
        // height, so unlike the other steps it isn't nested inside the outer verticalScroll.
        if (uiState.step == CreateQuizStep.QUESTIONS) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).padding(top = 14.dp)) {
                uiState.errorMessage?.let {
                    ErrorBanner(message = it)
                    Spacer(Modifier.height(16.dp))
                }
                QuestionsStep(uiState, viewModel, modifier = Modifier.weight(1f))
            }
        } else key(uiState.step) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState()).padding(top = 14.dp)
            ) {
                uiState.errorMessage?.let {
                    ErrorBanner(message = it)
                    Spacer(Modifier.height(16.dp))
                }

                when (uiState.step) {
                    CreateQuizStep.DETAILS -> DetailsStep(uiState, viewModel)
                    CreateQuizStep.SETTINGS -> if (uiState.isLiveQuiz) LiveQuizSettings(uiState, viewModel) else SettingsStep(uiState, viewModel)
                    CreateQuizStep.REVIEW -> ReviewStep(uiState, viewModel::goToStep)
                    CreateQuizStep.QUESTIONS -> Unit
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (uiState.showTrialPaywall) {
        TrialPaywallSheet(onDismiss = viewModel::dismissTrialPaywall, onViewPlans = onOpenPricing)
    }

    if (uiState.showAiQuestionSheet) {
        QuizAiDraftSheet(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
internal fun StepIndicator(currentIndex: Int, live: Boolean = false, labels: List<String> = STEP_LABELS,
    onPreviousStep: ((Int) -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { index, original ->
            val label = if (live && index == STEP_LABELS.lastIndex) "Share" else original
            val active = index == currentIndex
            val tab = if (index < currentIndex && onPreviousStep != null) {
                Modifier.clickable(onClickLabel = "Back to $label", role = androidx.compose.ui.semantics.Role.Tab) {
                    onPreviousStep(index)
                }
            } else Modifier
            Column(Modifier.weight(1f).then(tab).then(if (onPreviousStep != null) Modifier.heightIn(min = 48.dp) else Modifier),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                val color = when {
                    active || (live && index < currentIndex) -> BrandIndigo
                    index < currentIndex -> BrandIndigo.copy(alpha = .4f)
                    else -> BorderGray
                }
                Box(Modifier.fillMaxWidth().height(4.dp).background(color, CircleShape))
                Spacer(Modifier.height(6.dp))
                Text(label, color = if (active) BrandIndigo else TextSecondary, fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector? = null,
    collapsible: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(!collapsible) }
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(SurfaceWhite).border(1.dp, BorderGray, shape)) {
        if (title.isNotEmpty()) {
            Row(Modifier.fillMaxWidth()
                .then(if (collapsible) Modifier.clickable { expanded = !expanded } else Modifier)
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                icon?.let { Icon(it, null, Modifier.size(20.dp), tint = BrandIndigo) }
                Text(title, Modifier.weight(1f), fontFamily = PoppinsFamily,
                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
                if (collapsible) Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    if (expanded) "Collapse" else "Expand", tint = TextSecondary)
            }
        }
        if (expanded || !collapsible) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .padding(top = if (title.isEmpty()) 16.dp else 0.dp, bottom = 16.dp), content = content)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun SegmentedToggle(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppBackground)
            .padding(4.dp)
    ) {
        options.forEach { (label, value) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) SurfaceWhite else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (isSelected) MaterialTheme.colorScheme.primary else TextSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun DetailsStep(uiState: CreateQuizUiState, viewModel: CreateQuizViewModel) {
    if (uiState.isLiveQuiz) {
        LiveHero("Quiz details", "Give your live quiz a name players will recognise.")
        Spacer(Modifier.height(16.dp))
    }
    var ideas by rememberSaveable { mutableStateOf(false) }
    SectionCard(title = "") {
        if (!uiState.isLiveQuiz) {
            QuizCover(uiState.coverImageUri ?: uiState.coverImageUrl, enabled = !uiState.isSubmitting, onChange = viewModel::onCoverImageChange)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Quiz title", Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (!uiState.isEditMode && uiState.quizNameSuggestions.isNotEmpty()) {
                TextButton(onClick = { ideas = !ideas }) { Text("Title ideas", fontSize = 12.sp) }
            }
        }
        OutlinedTextField(
            value = uiState.title,
            onValueChange = viewModel::onTitleChange,
            placeholder = { Text("Enter a quiz title") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = uiState.description,
            onValueChange = viewModel::onDescriptionChange,
            label = { Text("Description (optional)") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (ideas) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Need ideas? Tap one to fill it in", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = viewModel::reshuffleQuizNameSuggestions, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Shuffle suggestions", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.quizNameSuggestions, key = { it.title }) { suggestion ->
                    QuizNameSuggestionChip(suggestion = suggestion, onClick = { viewModel.applyQuizNameSuggestion(suggestion); ideas = false })
                }
            }
        }
    }

    if (uiState.isLiveQuiz) return

    SectionCard("Timing", Icons.Default.Schedule) {
        SegmentedToggle(
            options = listOf("Full quiz" to "overall", "Per question" to "per_question"),
            selected = uiState.timeLimitType,
            onSelect = viewModel::onTimeLimitTypeChange
        )
        Spacer(Modifier.height(16.dp))
        if (uiState.timeLimitType == "overall") {
            QuizDurationSlider(
                label = "Total quiz time",
                value = uiState.timeLimitMinutes,
                onValueChange = viewModel::onTimeLimitMinutesChange,
                range = 1..MAX_TIME_LIMIT_MINUTES,
                unit = "min",
                presets = listOf(10, 30, 60, 120)
            )
        } else {
            QuestionDurationSlider(uiState.timePerQuestionSeconds, viewModel::onTimePerQuestionChange)
        }
    }

    SectionCard("Question order & scoring", Icons.Default.Tune, collapsible = true) {
        SettingsRow(label = "Shuffle question order per participant") {
            Switch(
                checked = uiState.shuffleQuestions,
                onCheckedChange = viewModel::onShuffleChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandIndigo)
            )
        }

        SettingsRow(label = "Enable negative marking") {
            Switch(
                checked = uiState.negativeMarkingMode != "none",
                onCheckedChange = viewModel::onNegativeMarkingEnabledChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandIndigo)
            )
        }
        if (uiState.negativeMarkingMode != "none") {
            Spacer(Modifier.height(14.dp))
            SegmentedToggle(
                options = listOf("Same for all questions" to "uniform", "Set per question" to "per_question"),
                selected = uiState.negativeMarkingMode,
                onSelect = viewModel::onNegativeMarkingModeChange
            )
            Spacer(Modifier.height(14.dp))
            if (uiState.negativeMarkingMode == "uniform") {
                Text("Deduct on every wrong answer", color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                PointsStepper(
                    label = "Negative points",
                    value = uiState.negativeMarkingValue,
                    onValueChange = viewModel::onNegativeMarkingValueChange,
                    minValue = 0.25
                )
            } else {
                InfoAlert("You'll set how many points to deduct for each question individually when adding it.")
            }
        }
    }
    SectionCard("Certificate", Icons.Default.WorkspacePremium, collapsible = true) {
        SwitchSettingsRow("Issue certificate", uiState.issueCertificate, viewModel::onIssueCertificateChange, isLast = true)
        if (uiState.issueCertificate) {
            LaunchedEffect(Unit) { viewModel.loadCertificateTemplates() }
            Spacer(Modifier.height(12.dp))
            CertificateTemplatePicker(uiState, viewModel)
            Spacer(Modifier.height(12.dp))
            Text("Minimum score to issue (%)", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            IntStepper(
                value = uiState.certificatePassScore,
                onValueChange = viewModel::onCertificatePassScoreChange,
                minValue = 0,
                maxValue = 100
            )
        }
    }
}

@Composable
private fun CertificateTemplatePicker(uiState: CreateQuizUiState, viewModel: CreateQuizViewModel) {
    var expanded by remember { mutableStateOf(false) }
    val defaultName = "Default certificate"
    val selectedName = if (uiState.certificateTemplateId == null) {
        defaultName
    } else {
        uiState.certificateTemplates.firstOrNull { it.id == uiState.certificateTemplateId }?.name ?: "Linked certificate template"
    }
    Text("Certificate template", color = TextSecondary, fontSize = 13.sp)
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
                expanded = true
                viewModel.loadCertificateTemplates()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(selectedName, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(defaultName) }, onClick = {
                expanded = false
                viewModel.onCertificateTemplateChange(null)
            })
            uiState.certificateTemplates.forEach { template ->
                DropdownMenuItem(text = { Text(template.name) }, onClick = {
                    expanded = false
                    viewModel.onCertificateTemplateChange(template.id)
                })
            }
            if (uiState.isLoadingCertificateTemplates) {
                DropdownMenuItem(text = { Text("Loading templates…") }, onClick = {}, enabled = false)
            }
            if (uiState.certificateTemplatesUnavailable) {
                DropdownMenuItem(text = { Text("Retry loading templates") }, onClick = viewModel::loadCertificateTemplates)
            }
        }
    }
}

/** Small "tab"-style chip showing just the suggestion's title (its description fills in
 *  alongside on tap — see CreateQuizViewModel.applyQuizNameSuggestion) — deliberately compact
 *  since several sit side by side in one scrollable row. */
@Composable
private fun QuizNameSuggestionChip(suggestion: QuizNameSuggestion, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(BrandIndigoLight)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            suggestion.title,
            color = BrandIndigo,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/** Light-indigo info banner — same "you need to do something" nudge used for the per-question
 *  negative marking reminder, kept generic enough to reuse elsewhere in this screen if needed. */
@Composable
private fun InfoAlert(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BrandIndigoLight)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Default.Info, contentDescription = null, tint = BrandIndigo, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(message, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun QuestionsStep(uiState: CreateQuizUiState, viewModel: CreateQuizViewModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (uiState.isLiveQuiz) "Select questions" else "Question bank", color = TextPrimary, fontFamily = PoppinsFamily,
                    fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("${uiState.selectedQuestionIds.size} selected", color = BrandIndigo, fontSize = 12.sp)
            }
            IconButton(onClick = { viewModel.openAiQuestionSheet() }) {
                Icon(Icons.Default.AutoAwesome, "Generate questions with AI", tint = BrandIndigo)
            }
            TextButton(onClick = viewModel::startNewQuestionDraft, shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.textButtonColors(containerColor = BrandIndigoLight)) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Text("New question", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = uiState.questionSearchQuery,
            onValueChange = viewModel::onQuestionSearchChange,
            placeholder = { Text("Search questions or tags") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (uiState.questionSearchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onQuestionSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(label = "All", selected = uiState.questionDifficultyFilter == null) {
                    viewModel.onQuestionDifficultyFilterChange(null)
                }
            }
            items(QuestionDifficulty.entries) { difficulty ->
                FilterChip(label = difficulty.name.lowercase().replaceFirstChar { it.uppercase() }, selected = uiState.questionDifficultyFilter == difficulty) {
                    viewModel.onQuestionDifficultyFilterChange(if (uiState.questionDifficultyFilter == difficulty) null else difficulty)
                }
            }
            if (uiState.availableTags.isNotEmpty()) {
                item {
                    Box(modifier = Modifier.width(1.dp).height(20.dp).background(BorderGray))
                }
                items(uiState.availableTags) { tag ->
                    FilterChip(label = tag, selected = uiState.questionTagFilter == tag) {
                        viewModel.onQuestionTagFilterChange(if (uiState.questionTagFilter == tag) null else tag)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        val filtered = uiState.filteredQuestionBank
        if (uiState.isLiveQuiz && filtered.isNotEmpty() && !uiState.isLoadingQuestionBank) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tap in quiz order", Modifier.weight(1f), color = TextSecondary, fontSize = 12.sp)
                TextButton(onClick = viewModel::toggleFilteredLiveQuestions) {
                    Text(if (filtered.all { it.id in uiState.selectedQuestionIds }) "Clear selection" else "Select all")
                }
            }
        }
        when {
            uiState.isLoadingQuestionBank -> Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandIndigo)
            }
            uiState.questionBank.isEmpty() -> Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                EmptyState(
                    icon = Icons.Default.Add,
                    title = "No questions yet",
                    subtitle = "Tap New question to add your first question."
                )
            }
            filtered.isEmpty() -> Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                EmptyState(
                    icon = Icons.Default.Search,
                    title = "No matching questions",
                    subtitle = "Try a different search or clear the filters."
                )
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.id }) { question ->
                    QuestionSelectRow(
                        question = question,
                        isSelected = question.id in uiState.selectedQuestionIds,
                        order = if (uiState.isLiveQuiz) uiState.selectedQuestionIds.indexOf(question.id) + 1 else 0,
                        onToggle = { viewModel.toggleQuestionSelected(question.id) }
                    )
                }
            }
        }
    }

    uiState.questionDraft?.let {
        NewQuestionSheet(
            draft = it,
            liveQuiz = uiState.isLiveQuiz,
            negativeMarkingMode = uiState.negativeMarkingMode,
            isSaving = uiState.isSavingQuestion,
            errorMessage = uiState.errorMessage,
            onUpdate = viewModel::updateDraft,
            onDismiss = viewModel::cancelNewQuestionDraft,
            onSave = { viewModel.saveNewQuestion() },
            onAddAnother = { viewModel.saveNewQuestion(addAnother = true) }
        )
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

@Composable
private fun QuestionSelectRow(question: Question, isSelected: Boolean, order: Int, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(if (isSelected) BrandIndigoLight else SurfaceWhite)
            .border(1.dp, if (isSelected) BrandIndigo else BorderGray, RoundedCornerShape(15.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (order > 0) {
            Box(Modifier.size(28.dp).background(BrandIndigo, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                Text("$order", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
            }
        } else SelectionTick(isSelected = isSelected)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            MathText(text = questionSummary(question.text), color = TextPrimary, fontSize = 14.sp, maxLines = 2)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                question.difficulty?.let {
                    val (background, foreground) = when (it) {
                        QuestionDifficulty.EASY -> Color(0xFFDDF6EB) to Color(0xFF116448)
                        QuestionDifficulty.MEDIUM -> Color(0xFFFFF0D6) to Color(0xFF915214)
                        QuestionDifficulty.HARD -> Color(0xFFF6E9FF) to Color(0xFF7334A8)
                    }
                    FilledPill(text = it.value.replaceFirstChar { c -> c.uppercase() },
                        containerColor = background, contentColor = foreground)
                }
                Text(typeLabel(question.type), color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Text("${question.points.formatPoints()} pt", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun SelectionTick(isSelected: Boolean) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (isSelected) StatGreenIcon else Color.Transparent)
            .border(1.5.dp, if (isSelected) StatGreenIcon else BorderGray, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewQuestionSheet(
    draft: NewQuestionDraft,
    liveQuiz: Boolean,
    negativeMarkingMode: String,
    isSaving: Boolean,
    errorMessage: String?,
    onUpdate: ((NewQuestionDraft) -> NewQuestionDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onAddAnother: () -> Unit
) {
    val questionScroll = rememberScrollState()
    LaunchedEffect(isSaving) {
        if (!isSaving && (draft.passage != null || draft.videoUrl != null) && draft.text.isEmpty()) questionScroll.scrollTo(0)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SurfaceWhite) {
        BlurBehindDialog()
        Column(
            modifier = Modifier
                .verticalScroll(questionScroll)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("New Question", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextPrimary)
                    Text("Add it to your bank and this quiz", color = TextSecondary, fontSize = 13.sp)
                }
                IconButton(onClick = onDismiss, enabled = !isSaving) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
            Spacer(Modifier.height(16.dp))

            if (!draft.flashcard && draft.passage == null) VideoQuestionFields(draft.videoUrl, !isSaving) { url -> onUpdate { it.copy(videoUrl = url) } }
            if (!draft.flashcard && draft.videoUrl == null) PassageFields(draft.passage, !isSaving) { passage -> onUpdate { it.copy(passage = passage) } }
            Text(if (draft.passage == null && draft.videoUrl == null) "QUESTION TYPE" else "ANSWER TYPE", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuestionTypeOption(
                    label = "Single Choice",
                    subtitle = "One correct answer",
                    selected = !draft.flashcard && draft.type == QuestionType.SINGLE_CHOICE,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdate { it.copy(flashcard = false, type = QuestionType.SINGLE_CHOICE) } }
                )
                QuestionTypeOption(
                    label = "Multiple Choice",
                    subtitle = "Many correct answers",
                    selected = !draft.flashcard && draft.type == QuestionType.MULTI_CHOICE,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdate { it.copy(flashcard = false, type = QuestionType.MULTI_CHOICE) } }
                )
            }
            if (!liveQuiz) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuestionTypeOption(
                        label = "Free Text",
                        subtitle = "Open written response",
                        selected = !draft.flashcard && draft.type == QuestionType.FREE_TEXT,
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdate { it.copy(flashcard = false, type = QuestionType.FREE_TEXT) } }
                    )
                    QuestionTypeOption(
                        label = "Fill in the Blanks",
                        subtitle = "Auto-graded text",
                        selected = !draft.flashcard && draft.type == QuestionType.FILL_IN_BLANK,
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdate { it.copy(flashcard = false, type = QuestionType.FILL_IN_BLANK) } }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            if (!liveQuiz && draft.passage == null && draft.videoUrl == null) {
                QuestionTypeOption("Flashcard", "Reveal the answer · Ungraded", draft.flashcard, Modifier.fillMaxWidth()) {
                    onUpdate { it.copy(type = QuestionType.FREE_TEXT, flashcard = true) }
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(if (draft.flashcard) "FRONT · QUESTION" else "QUESTION TEXT", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.text,
                onValueChange = { text -> onUpdate { it.copy(text = text) } },
                placeholder = { Text("Type question here") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
            MathPreview(draft.text)
            Spacer(Modifier.height(12.dp))
            AssessmentImagePicker(label = "Question image", image = draft.imageUri, enabled = !isSaving) { uri ->
                onUpdate { it.copy(imageUri = uri) }
            }
            if (errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorMessage, color = ErrorRed, fontSize = 13.sp)
            }

            if (draft.type == QuestionType.SINGLE_CHOICE || draft.type == QuestionType.MULTI_CHOICE) {
                Spacer(Modifier.height(20.dp))
                Text("OPTIONS", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(8.dp))
                draft.options.forEachIndexed { index, optionText ->
                    Row(
                        modifier = Modifier.padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (draft.type == QuestionType.SINGLE_CHOICE) {
                            androidx.compose.material3.RadioButton(
                                selected = draft.correctOptionIndex == index,
                                onClick = { onUpdate { it.copy(correctOptionIndex = index) } }
                            )
                        } else {
                            Checkbox(
                                checked = index in draft.correctOptionIndices,
                                onCheckedChange = { checked ->
                                    onUpdate {
                                        val updated = if (checked) it.correctOptionIndices + index else it.correctOptionIndices - index
                                        it.copy(correctOptionIndices = updated)
                                    }
                                }
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = optionText,
                                onValueChange = { text ->
                                    onUpdate { d -> d.copy(options = d.options.toMutableList().also { it[index] = text }) }
                                },
                                placeholder = { Text("Option ${index + 1}") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            MathPreview(optionText)
                        }
                    }
                }
                AddRemoveOptionsRow(draft, onUpdate)
            } else {
                Spacer(Modifier.height(16.dp))
                Text(if (draft.flashcard) "BACK · ANSWER" else "ANSWER", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.freeTextAnswer,
                    onValueChange = { text -> onUpdate { it.copy(freeTextAnswer = text) } },
                    placeholder = { Text(if (draft.flashcard) "Answer learners can reveal" else "Model answer (optional, for your reference)") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(20.dp))
            Text("DIFFICULTY", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuestionDifficulty.entries.forEach { difficulty ->
                    FilterChip(
                        label = difficulty.value.replaceFirstChar { c -> c.uppercase() },
                        selected = draft.difficulty == difficulty
                    ) {
                        onUpdate { it.copy(difficulty = difficulty) }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            if (!draft.flashcard) {
                Text("Points", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                PointsStepper(
                    label = "Points",
                    value = draft.points,
                    onValueChange = { onUpdate { d -> d.copy(points = it) } }
                )
                if (!liveQuiz) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onUpdate { d -> d.copy(isUngraded = !d.isUngraded) } }
                    ) {
                        Checkbox(
                            checked = draft.isUngraded,
                            onCheckedChange = { checked -> onUpdate { d -> d.copy(isUngraded = checked) } }
                        )
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text("Ungraded", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            if (draft.type == QuestionType.FREE_TEXT) {
                                Text(
                                    "Unchecked = you'll manually award points after each submission",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Enable Negative Marking",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = draft.negativePoints > 0,
                            onCheckedChange = { enabled ->
                                onUpdate { d -> d.copy(negativePoints = if (enabled) d.points else 0.0) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandIndigo)
                        )
                    }
                    // The quiz is set to "Set per question" — nudge that this specific question still
                    // needs its own value, since there's no quiz-wide default to fall back on here.
                    if (negativeMarkingMode == "per_question" && draft.negativePoints <= 0) {
                        Spacer(Modifier.height(10.dp))
                        InfoAlert("This quiz uses per-question negative marking — set how many points to deduct for this question.")
                    }
                    if (draft.negativePoints > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text("Deduct on wrong answer", color = TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        PointsStepper(
                            label = "Negative points",
                            value = draft.negativePoints,
                            onValueChange = { onUpdate { d -> d.copy(negativePoints = it) } },
                            minValue = 0.25
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("TAGS", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(8.dp))
            var tagsText by remember { mutableStateOf(draft.tags.joinToString(", ")) }
            OutlinedTextField(
                value = tagsText,
                onValueChange = { text ->
                    tagsText = text
                    onUpdate { it.copy(tags = text.split(",").map { tag -> tag.trim() }.filter { tag -> tag.isNotBlank() }) }
                },
                placeholder = { Text("e.g. algebra, geometry") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))
            Text("EXPLANATION (OPTIONAL)", color = BrandIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.explanation.orEmpty(),
                onValueChange = { text -> onUpdate { it.copy(explanation = text.ifBlank { null }) } },
                placeholder = { Text("Explain why this answer is correct...") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(90.dp)
            )

            Spacer(Modifier.height(16.dp))
            if (draft.passage != null || draft.videoUrl != null) {
                AddPassageQuestionButton(!isSaving && (draft.passage?.isNotBlank() == true || youtubeVideoId(draft.videoUrl.orEmpty()) != null), video = draft.videoUrl != null, onClick = onAddAnother)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, BorderGray, RoundedCornerShape(50))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("Cancel", color = TextPrimary, fontWeight = FontWeight.Bold) }

                Box(modifier = Modifier.weight(1f)) {
                    GradientButton(text = "Save Question", onClick = onSave, loading = isSaving, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun AssessmentImagePicker(label: String, image: Any?, enabled: Boolean, onChange: (Uri?) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onChange(uri)
    }
    Text(label, color = TextSecondary, fontSize = 13.sp)
    if (image != null) {
        AsyncImage(
            model = image,
            contentDescription = label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(144.dp).clip(RoundedCornerShape(12.dp))
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = enabled
        ) { Text(if (image == null) "Add image" else "Replace image") }
        if (image != null) {
            OutlinedButton(enabled = enabled, onClick = { onChange(null) }) { Text("Remove") }
        }
    }
}

/** +/- always moves by exactly 1 regardless of the current decimal value; the field in the middle
 *  can also be typed into directly, including decimals like "1.2". Mirrors QuestionEditSheet.kt's
 *  own copy — this screen already keeps its own duplicate NewQuestionDraft/sheet, so matching that
 *  existing duplication is more consistent here than a one-off shared extraction. */
@Composable
private fun PointsStepper(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    minValue: Double = 0.25,
    maxValue: Double = 100.0
) {
    var text by remember(value) { mutableStateOf(value.formatPoints()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onValueChange((value - 1.0).coerceIn(minValue, maxValue)) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = BrandIndigo)
        }
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                text = input
                input.toDoubleOrNull()?.let { onValueChange(it.coerceIn(minValue, maxValue)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.width(84.dp)
        )
        IconButton(
            onClick = { onValueChange((value + 1.0).coerceIn(minValue, maxValue)) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = BrandIndigo)
        }
    }
}

@Composable
private fun QuestionDurationSlider(value: Int, onValueChange: (Int) -> Unit) {
    QuizDurationSlider(
        label = "Time per question",
        value = value,
        onValueChange = onValueChange,
        range = 5..120,
        unit = "sec",
        presets = listOf(15, 30, 45, 60)
    )
}

@Composable
private fun QuizDurationSlider(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    unit: String,
    presets: List<Int>
) {
    val colors = MaterialTheme.colorScheme
    val duration = "$value $unit"
    var expanded by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { onValueChange(value - 1) }, enabled = value > range.first) {
            Icon(Icons.Default.Remove, "Decrease time")
        }
        TextButton(onClick = { expanded = !expanded }) {
            Text(duration, fontWeight = FontWeight.SemiBold)
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, "Time presets")
        }
        IconButton(onClick = { onValueChange(value + 1) }, enabled = value < range.last) {
            Icon(Icons.Default.Add, "Increase time")
        }
    }
    if (expanded) Column {
        Slider(
            value = value.coerceIn(range).toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = label
                stateDescription = duration
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${range.first} $unit", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text("${range.last} $unit", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            presets.forEach { preset ->
                DurationChip(
                    selected = preset == value,
                    onClick = { onValueChange(preset) },
                    label = { Text("$preset $unit") }
                )
            }
        }
    }
}

@Composable
private fun IntStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    minValue: Int,
    maxValue: Int
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onValueChange((value - 1).coerceIn(minValue, maxValue)) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = BrandIndigo)
        }
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                text = input
                input.toIntOrNull()?.let { onValueChange(it.coerceIn(minValue, maxValue)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.width(84.dp)
        )
        IconButton(
            onClick = { onValueChange((value + 1).coerceIn(minValue, maxValue)) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase", tint = BrandIndigo)
        }
    }
}

@Composable
private fun AddRemoveOptionsRow(draft: NewQuestionDraft, onUpdate: ((NewQuestionDraft) -> NewQuestionDraft) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (draft.options.size < 6) {
            Text(
                "+ Add option",
                color = BrandIndigo,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.clickable { onUpdate { it.copy(options = it.options + "") } }
            )
        }
        if (draft.options.size > 2) {
            Text(
                "− Remove option",
                color = TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.clickable {
                    onUpdate {
                        val newOptions = it.options.dropLast(1)
                        it.copy(
                            options = newOptions,
                            correctOptionIndex = it.correctOptionIndex.coerceAtMost(newOptions.size - 1),
                            correctOptionIndices = it.correctOptionIndices.filter { i -> i < newOptions.size }.toSet()
                        )
                    }
                }
            )
        }
    }
}

private fun typeLabel(type: QuestionType) = when (type) {
    QuestionType.SINGLE_CHOICE -> "Single Choice"
    QuestionType.MULTI_CHOICE -> "Multi Choice"
    QuestionType.FREE_TEXT -> "Free Text"
    QuestionType.FILL_IN_BLANK -> "Fill in Blank"
}

@Composable
private fun LiveCreationActions(state: CreateQuizUiState, viewModel: CreateQuizViewModel) {
    val settings = state.step == CreateQuizStep.SETTINGS || state.step == CreateQuizStep.REVIEW
    val ready = !state.isSubmitting && state.resultQuizId == null && state.canGoNextFromDetails &&
        (state.step == CreateQuizStep.DETAILS || state.canGoNextFromQuestions)
    Column(Modifier.fillMaxWidth().background(SurfaceWhite).navigationBarsPadding().padding(16.dp)) {
        val label = when {
            state.isSubmitting -> "Creating live quiz…"
            settings -> "Create & open lobby"
            state.step == CreateQuizStep.QUESTIONS -> "Settings · ${state.selectedQuestionIds.size} selected"
            else -> "Select questions"
        }
        LivePrimary(label, ready) { if (settings) viewModel.submit() else viewModel.goNext() }
        if (settings) {
            TextButton(onClick = { viewModel.submit(saveLiveDraft = true) }, enabled = ready,
                modifier = Modifier.fillMaxWidth()) { Text("Save as draft") }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun LiveQuizSettings(uiState: CreateQuizUiState, viewModel: CreateQuizViewModel) {
    var review by rememberSaveable { mutableStateOf(false) }
    if (review) {
        ModalBottomSheet(onDismissRequest = { review = false }, containerColor = SurfaceWhite,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                ReviewStep(uiState) { step ->
                    review = false
                    viewModel.goToStep(step)
                }
                LivePrimary("Done", true) { review = false }
            }
        }
    }
    Text("Live settings", fontFamily = PoppinsFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
    Text("Choose what players see during the quiz.", color = TextSecondary, fontSize = 13.sp)
    Spacer(Modifier.height(16.dp))
    SectionCard(title = "") {
        SwitchSettingsRow("Answer timer", uiState.liveAnswerTimer, viewModel::onLiveAnswerTimerChange)
        if (uiState.liveAnswerTimer) {
            QuestionDurationSlider(uiState.timePerQuestionSeconds, viewModel::onTimePerQuestionChange)
        }
        SwitchSettingsRow("Show leaderboard", uiState.showLeaderboard, viewModel::onShowLeaderboardChange)
        SwitchSettingsRow("Show correct answers", uiState.liveShowCorrectAnswer, viewModel::onLiveShowCorrectAnswerChange, isLast = true)
    }
    Spacer(Modifier.height(16.dp))
    SectionCard(title = "") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(uiState.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = TextPrimary)
            TextButton(enabled = !uiState.isSubmitting, onClick = { viewModel.goToStep(CreateQuizStep.DETAILS) }) { Text("Edit") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val timing = if (uiState.liveAnswerTimer) "${uiState.timePerQuestionSeconds} sec each" else "No timer"
            Text("${uiState.selectedQuestionIds.size} selected · $timing", Modifier.weight(1f), color = TextSecondary, fontSize = 13.sp)
            TextButton(enabled = !uiState.isSubmitting, onClick = { review = true }) { Text("Review") }
        }
    }
    Spacer(Modifier.height(14.dp))
    Text("Opening the lobby lets players join. You decide when to start.", color = TextSecondary, fontSize = 13.sp)

}

@Composable
private fun SettingsStep(uiState: CreateQuizUiState, viewModel: CreateQuizViewModel) {
    var showColorPicker by remember { mutableStateOf(false) }

    SectionCard("Who can take this quiz?", Icons.Default.Person) {
        var expanded by remember { mutableStateOf(false) }
        Box {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .border(1.dp, BorderGray, RoundedCornerShape(12.dp))
                .clickable { expanded = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(audienceLabel(uiState.visibilityType), Modifier.weight(1f), color = TextPrimary, fontSize = 14.sp)
                Icon(Icons.Default.KeyboardArrowDown, "Change audience", tint = TextSecondary)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf("public", "all_learners", "group").forEach { type ->
                    DropdownMenuItem(text = { Text(audienceLabel(type)) }, onClick = {
                        expanded = false
                        viewModel.onVisibilityTypeChange(type)
                    })
                }
            }
        }
        if (uiState.visibilityType == "group") {
            Spacer(Modifier.height(10.dp))
            if (uiState.groups.isEmpty() && !uiState.isLoadingGroups) {
                Text(
                    "Create groups in the Learners section to restrict access.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            } else {
                GroupDropdown(
                    groups = uiState.groups,
                    selectedGroupId = uiState.selectedGroupId,
                    onSelect = viewModel::onSelectedGroupIdChange
                )
            }
        }
    }

    SectionCard("Results", Icons.Default.Assessment) {
        SwitchSettingsRow("Show results after submission", uiState.showResults, viewModel::onShowResultsChange)
        SwitchSettingsRow("Email results to participant", uiState.sendResultEmail, viewModel::onSendResultEmailChange)
        SwitchSettingsRow("Allow downloading result as PDF", uiState.allowResultPdf, viewModel::onAllowResultPdfChange)
        SwitchSettingsRow("Show leaderboard", uiState.showLeaderboard, viewModel::onShowLeaderboardChange, isLast = true)
    }

    SectionCard("Schedule", Icons.Default.CalendarToday, collapsible = uiState.scheduleError == null) {
        Text(
            "Leave either date blank for no restriction.",
            color = TextSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))
        DateTimePickerField(label = "Opens at", value = uiState.startsAt, onChange = viewModel::onStartsAtChange)
        Spacer(Modifier.height(16.dp))
        DateTimePickerField(label = "Closes at", value = uiState.endsAt, onChange = viewModel::onEndsAtChange)
        uiState.scheduleError?.let { error ->
            Spacer(Modifier.height(10.dp))
            Text(error, color = ErrorRed, fontSize = 12.sp)
        }
    }

    SectionCard("Participant Details", Icons.Default.Person, collapsible = true) {
        SwitchSettingsRow("Collect email", uiState.collectEmail, viewModel::onCollectEmailChange)
        SwitchSettingsRow("Collect phone number", uiState.collectPhone, viewModel::onCollectPhoneChange)
        SwitchSettingsRow("Collect address", uiState.collectAddress, viewModel::onCollectAddressChange)
        SwitchSettingsRow("Show my contact details to participants", uiState.showContactDetails, viewModel::onShowContactDetailsChange)
        SwitchSettingsRow("Require email OTP verification", uiState.requireOtpVerification, viewModel::onRequireOtpChange)
        SwitchSettingsRow("Allow multiple attempts", uiState.allowMultipleAttempts, viewModel::onAllowMultipleAttemptsChange, isLast = true)
    }

    SectionCard("Instructions", Icons.AutoMirrored.Filled.MenuBook, collapsible = true) {
        OutlinedTextField(
            value = uiState.instructions,
            onValueChange = viewModel::onInstructionsChange,
            placeholder = { Text("Shown to participants before the quiz starts") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }

    SectionCard("Accent Color", Icons.Default.Tune, collapsible = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            QUIZ_COLOR_SWATCHES.forEach { hex ->
                val color = Color(android.graphics.Color.parseColor(hex))
                val isSelected = uiState.quizColor == hex
                // A halo ring in the swatch's own color, offset from the swatch itself, reads as
                // "selected" more clearly at a glance than a border drawn directly on the color —
                // and the 48dp outer box is a proper touch target regardless of the swatch's own size.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(width = if (isSelected) 2.dp else 0.dp, color = color, shape = CircleShape)
                        .clickable { viewModel.onQuizColorChange(hex) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(color),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // A 6th "custom" swatch — same halo-ring treatment as the presets. Shows the actually
            // picked custom color (with its own check mark) once one is active; otherwise a
            // rainbow ring around a "+" is what invites tapping it in the first place.
            val isCustomActive = uiState.quizColor !in QUIZ_COLOR_SWATCHES
            val customColor = if (isCustomActive) runCatching { Color(android.graphics.Color.parseColor(uiState.quizColor)) }.getOrNull() else null
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = if (customColor != null) Brush.horizontalGradient(listOf(customColor, customColor)) else Brush.sweepGradient(RAINBOW_HUES),
                        shape = CircleShape
                    )
                    .clickable { showColorPicker = true }
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (customColor != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(customColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Custom color selected", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(Brush.sweepGradient(RAINBOW_HUES)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Pick a custom color", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    if (showColorPicker) {
        ColorPickerDialog(
            initialHex = uiState.quizColor,
            onConfirm = { hex ->
                viewModel.onQuizColorChange(hex)
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        )
    }
}

/** Full-spectrum stops for the "pick a custom color" ring/swatch and the hue slider below — red
 *  back to red so a [Brush.sweepGradient]/[Brush.horizontalGradient] built from it wraps cleanly. */
private val RAINBOW_HUES = listOf(
    Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
)

/**
 * A dependency-free HSV color picker: a saturation/brightness square (drag or tap anywhere) plus a
 * hue bar below it, with a hex field wired both ways so precise values can be typed directly too.
 * No color-picker library exists in this project yet, and this is the only place one's needed.
 */
@Composable
private fun ColorPickerDialog(initialHex: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val initialHsv = remember {
        val argb = runCatching { android.graphics.Color.parseColor(initialHex) }
            .getOrDefault(android.graphics.Color.parseColor(QUIZ_COLOR_SWATCHES.first()))
        FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }
    }
    var hue by remember { mutableStateOf(initialHsv[0]) }
    var saturation by remember { mutableStateOf(initialHsv[1]) }
    var brightness by remember { mutableStateOf(initialHsv[2]) }

    val selectedColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness)))
    val selectedHex = "#%06X".format(selectedColor.toArgb() and 0xFFFFFF)

    // Only follows the picker's own hue/sat/brightness changes — typing into the field updates
    // hue/sat/brightness directly (see its onValueChange below) rather than the other way round,
    // so an in-progress, not-yet-valid hex string typed by the user is never stomped mid-edit.
    var hexInput by remember { mutableStateOf(selectedHex) }
    LaunchedEffect(selectedHex) { hexInput = selectedHex }

    YunoAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            BlurBehindDialog()
            Text("Custom Color", color = TextPrimary, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(1.dp, BorderGray, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { input ->
                            hexInput = input
                            val normalized = if (input.startsWith("#")) input else "#$input"
                            if (Regex("^#[0-9A-Fa-f]{6}$").matches(normalized)) {
                                runCatching { android.graphics.Color.parseColor(normalized) }.getOrNull()?.let { argb ->
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(argb, hsv)
                                    hue = hsv[0]; saturation = hsv[1]; brightness = hsv[2]
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(18.dp))
                SaturationBrightnessBox(
                    hue = hue,
                    saturation = saturation,
                    brightness = brightness,
                    onChange = { s, b -> saturation = s; brightness = b }
                )
                Spacer(Modifier.height(14.dp))
                HueSliderBar(hue = hue, onHueChange = { hue = it })
            }
        },
        confirmButton = {
            androidx.compose.material3.Button(
                onClick = { onConfirm(selectedHex) },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = BrandIndigo)
            ) {
                Text("Use Color", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun SaturationBrightnessBox(hue: Float, saturation: Float, brightness: Float, onChange: (Float, Float) -> Unit) {
    val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    var boxSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(hueColor)
            .background(Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                fun updateFrom(offset: androidx.compose.ui.geometry.Offset) {
                    if (boxSize.width == 0 || boxSize.height == 0) return
                    val s = (offset.x / boxSize.width).coerceIn(0f, 1f)
                    val v = 1f - (offset.y / boxSize.height).coerceIn(0f, 1f)
                    onChange(s, v)
                }
                detectDragGestures(
                    onDragStart = { offset -> updateFrom(offset) },
                    onDrag = { change, _ -> change.consume(); updateFrom(change.position) }
                )
            }
    ) {
        if (boxSize.width > 0 && boxSize.height > 0) {
            val thumbX = with(density) { (saturation * boxSize.width).toDp() } - 10.dp
            val thumbY = with(density) { ((1f - brightness) * boxSize.height).toDp() } - 10.dp
            Box(
                modifier = Modifier
                    .offset(x = thumbX, y = thumbY)
                    .size(20.dp)
                    .border(2.dp, Color.White, CircleShape)
                    .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
            )
        }
    }
}

@Composable
private fun HueSliderBar(hue: Float, onHueChange: (Float) -> Unit) {
    var barSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(RAINBOW_HUES))
            .onSizeChanged { barSize = it }
            .pointerInput(Unit) {
                fun updateFrom(x: Float) {
                    if (barSize.width == 0) return
                    onHueChange(((x / barSize.width).coerceIn(0f, 1f) * 360f).coerceAtMost(359.99f))
                }
                detectDragGestures(
                    onDragStart = { offset -> updateFrom(offset.x) },
                    onDrag = { change, _ -> change.consume(); updateFrom(change.position.x) }
                )
            }
    ) {
        if (barSize.width > 0) {
            val thumbX = with(density) { ((hue / 360f) * barSize.width).toDp() } - 4.dp
            Box(
                modifier = Modifier
                    .offset(x = thumbX)
                    .width(8.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun SwitchSettingsRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, isLast: Boolean = false) {
    Column {
        SettingsRow(label = label) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandIndigo)
            )
        }
        if (!isLast) {
            androidx.compose.material3.HorizontalDivider(color = BorderGray, thickness = 1.dp)
        }
    }
}

/** A card-style radio row — mirrors the web app's CreateQuiz.tsx visibility picker (same three
 *  options/copy), used instead of SegmentedToggle since these labels are too long for a 3-way
 *  segmented control to read well. */
private fun audienceLabel(type: String) = when (type) {
    "group" -> "Specific group"
    "all_learners" -> "All my learners"
    else -> "Anyone with the link"
}

/** Plain Box + DropdownMenu (not ExposedDropdownMenuBox) — same pattern as LearnerFormDialog's own
 *  GroupDropdown, minus the "No group" sentinel entry (that case is the "Anyone"/"All learners"
 *  radio options above, not a choice inside this dropdown). */
@Composable
private fun GroupDropdown(groups: List<Group>, selectedGroupId: String?, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = groups.find { it.id == selectedGroupId }?.name ?: "Choose a group..."

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(selectedLabel, color = TextPrimary, fontSize = 14.sp)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = TextSecondary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            groups.forEach { group ->
                DropdownMenuItem(text = { Text(group.name) }, onClick = { onSelect(group.id); expanded = false })
            }
        }
    }
}

@Composable
private fun ReviewStep(uiState: CreateQuizUiState, onEdit: (CreateQuizStep) -> Unit) {
    val questions = remember(uiState.questionBank, uiState.selectedQuestionIds) {
        val byId = uiState.questionBank.associateBy { it.id }
        uiState.selectedQuestionIds.mapNotNull { byId[it] }
    }
    SectionCard("") {
        if (!uiState.isLiveQuiz) QuizCover(uiState.coverImageUri ?: uiState.coverImageUrl)
        ReviewHeading(uiState.title, uiState.isSubmitting) { onEdit(CreateQuizStep.DETAILS) }
        if (uiState.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(uiState.description, color = TextSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))

        ReviewRow("Questions", "${uiState.selectedQuestionIds.size} selected")
        if (questions.size == uiState.selectedQuestionIds.size) {
            ReviewRow("Total points", questions.filterNot { it.isUngraded }.sumOf { it.points }.formatPoints())
        }
        if (uiState.isLiveQuiz) {
            ReviewRow("Answer timer", if (uiState.liveAnswerTimer) "${uiState.timePerQuestionSeconds}s per question" else "Off")
            ReviewRow("Correct answers", if (uiState.liveShowCorrectAnswer) "Shown" else "Hidden")
        } else {
            ReviewRow(
                "Timing",
                if (uiState.timeLimitType == "overall") "${uiState.timeLimitMinutes} min overall" else "${uiState.timePerQuestionSeconds}s per question"
            )
        }
    }
    SectionCard("") {
        ReviewHeading(if (uiState.isLiveQuiz) "Live settings" else "Access & results", uiState.isSubmitting) {
            onEdit(CreateQuizStep.SETTINGS)
        }
        ReviewRow("Leaderboard", if (uiState.showLeaderboard) "Enabled" else "Disabled")
        if (!uiState.isLiveQuiz) {
            ReviewRow("Audience", audienceLabel(uiState.visibilityType))
            ReviewRow("Results", if (uiState.showResults) "After submission" else "Hidden")
            ReviewRow("OTP verification", if (uiState.requireOtpVerification) "Required" else "Not required")
            ReviewRow("Attempts", if (uiState.allowMultipleAttempts) "Multiple allowed" else "Single attempt only")
        }
    }
    SectionCard("") {
        ReviewHeading("Questions", uiState.isSubmitting) { onEdit(CreateQuizStep.QUESTIONS) }
        var showAll by rememberSaveable { mutableStateOf(false) }
        questions.take(if (showAll) questions.size else 5).forEachIndexed { index, question ->
            Row(Modifier.padding(vertical = 8.dp)) {
                Text("${index + 1}. ", color = TextSecondary, fontSize = 14.sp)
                MathText(text = questionSummary(question.text), color = TextPrimary, fontSize = 14.sp, maxLines = 3)
            }
        }
        if (questions.size > 5) TextButton(onClick = { showAll = !showAll }) {
            Text(if (showAll) "Show fewer" else "Show all ${questions.size} questions")
        }
    }
}

@Composable
private fun ReviewHeading(title: String, busy: Boolean, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = TextPrimary, fontFamily = PoppinsFamily,
            fontSize = 17.sp, fontWeight = FontWeight.Bold)
        TextButton(onClick = onEdit, enabled = !busy) { Text("Edit") }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextSecondary, fontSize = 14.sp)
        OutlinedPill(text = value)
    }
}

