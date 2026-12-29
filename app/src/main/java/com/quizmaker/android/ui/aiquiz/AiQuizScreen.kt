package com.quizmaker.android.ui.aiquiz

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.InsertDriveFile
import com.quizmaker.android.util.AiQuizFile
import com.quizmaker.android.util.QuizFileReader
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.AiPromptCategory
import com.quizmaker.android.data.model.AiPromptTemplate
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.TrialPaywallSheet
import com.quizmaker.android.util.AiAttachmentUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiQuizScreen(
    onNavigateToCreateQuiz: (List<String>, String?) -> Unit,
    onNavigateBack: () -> Unit = {},
    onOpenPricing: () -> Unit = {},
    onOpenFullTest: () -> Unit = {},
    guideExpanded: Boolean = false,
    onGuideHint: (String) -> Unit = {},
    viewModel: AiQuizViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    val capturedUris = remember { mutableStateListOf<Uri>() }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var isPreparing by remember { mutableStateOf(false) }
    var showCameraRationale by remember { mutableStateOf(false) }
    var showTemplatesExplorer by remember { mutableStateOf(false) }

    var editingPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isGenerating, uiState.reviewQuestions) {
        editingPrompt = false
    }

    fun clearAttachments() {
        selectedFileUri = null
        capturedUris.clear()
        viewModel.clearAttachment()
    }

    val filePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            capturedUris.clear()
            selectedFileUri = uri
            localError = null
            viewModel.setFileAttachment(AiAttachmentUtils.queryFileName(context, uri))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            selectedFileUri = null
            capturedUris.add(uri)
            localError = null
            viewModel.setImagesAttachment(capturedUris.size)
        }
    }

    fun startCapture() {
        val uri = AiAttachmentUtils.createCaptureUri(context)
        pendingCaptureUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCapture() else localError = "Camera permission is needed to take photos."
    }

    fun onClickPhotoTapped() {
        localError = null
        if (capturedUris.size >= AiAttachmentUtils.MAX_IMAGES) {
            localError = "You can add up to ${AiAttachmentUtils.MAX_IMAGES} photos."
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCapture()
        } else {
            // Explains why we're about to ask, before the system dialog itself appears — same
            // "rationale first" pattern NotificationPermissionScreen already uses, previously
            // missing here even though photo capture is the app's most-marketed AI entry point.
            showCameraRationale = true
        }
    }

    fun onGenerateTapped() {
        localError = null
        when (uiState.attachmentKind) {
            AiAttachmentKind.FILE -> {
                val uri = selectedFileUri
                if (uri == null) {
                    localError = "Please choose a file first."
                } else {
                    scope.launch {
                        isPreparing = true
                        try {
                            when (val file = withContext(Dispatchers.IO) { QuizFileReader.read(context, uri) }) {
                                is AiQuizFile.Pdf -> viewModel.generateFromPdf(file.data)
                                is AiQuizFile.Photo -> viewModel.generateFromImages(listOf(file.data to "image/jpeg"))
                                is AiQuizFile.Document -> viewModel.generateFromDocument(file.text)
                            }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (error: IllegalArgumentException) {
                            localError = error.message ?: "Couldn’t read this file."
                        } catch (_: Exception) {
                            localError = "Couldn’t read this file. Try an unlocked Office document, PDF, image or text file."
                        } finally { isPreparing = false }
                    }
                }
            }
            AiAttachmentKind.IMAGES -> {
                if (capturedUris.isEmpty()) {
                    localError = "Please take at least one photo."
                } else {
                    val urisSnapshot = capturedUris.toList()
                    scope.launch {
                        isPreparing = true
                        val encoded = mutableListOf<Pair<String, String>>()
                        var failure: String? = null
                        for (uri in urisSnapshot) {
                            when (val result = withContext(Dispatchers.IO) { AiAttachmentUtils.compressImageAsBase64(context, uri) }) {
                                is AiAttachmentUtils.AttachmentResult.Success -> encoded.add(result.base64 to "image/jpeg")
                                is AiAttachmentUtils.AttachmentResult.Error -> {
                                    failure = result.message
                                    break
                                }
                            }
                        }
                        isPreparing = false
                        if (failure != null) localError = failure else viewModel.generateFromImages(encoded)
                    }
                }
            }
            null -> viewModel.generate()
        }
    }

    // Fires every time this screen enters composition — including each time the user taps the
    // bottom-nav AI tab back in, even if the ViewModel instance itself was retained — so the
    // carousel always shows a fresh random 10 of the 50 templates per visit, not a fixed set.
    LaunchedEffect(Unit) {
        viewModel.reshuffleTemplates()
    }

    LaunchedEffect(uiState.navigateToCreateQuizWith) {
        uiState.navigateToCreateQuizWith?.let { ids ->
            val title = uiState.navigateToCreateQuizTitle
            clearAttachments()
            viewModel.consumeNavigation()
            onNavigateToCreateQuiz(ids, title)
        }
    }

    LaunchedEffect(uiState.addQuestionsCompleted) {
        if (uiState.addQuestionsCompleted) {
            clearAttachments()
            viewModel.consumeNavigation()
            onNavigateBack()
        }
    }

    var transcribing by remember { mutableStateOf(false) }
    var voiceBusy by remember { mutableStateOf(false) }
    val busy = uiState.isGenerating || isPreparing || voiceBusy
    val displayError = localError ?: uiState.errorMessage
    val guideHint = when {
        voiceBusy || transcribing -> "recording"
        displayError != null -> "error"
        isPreparing -> "upload"
        uiState.isGenerating -> "generate"
        uiState.hasReview && !editingPrompt -> "review"
        selectedFileUri != null || capturedUris.isNotEmpty() || uiState.canGenerate -> "settings"
        else -> "ai"
    }
    fun Modifier.guideOutline(step: String): Modifier =
        if (guideExpanded && guideHint == step) this.border(2.dp, BrandIndigo, RoundedCornerShape(12.dp)) else this
    LaunchedEffect(guideHint) { onGuideHint(guideHint) }

    Box(Modifier.fillMaxSize().background(aiBackground())) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
            .imePadding().padding(horizontal = 18.dp)) {
            if (uiState.hasReview && !editingPrompt && !busy && localError == null) {
                ReviewSection(uiState, viewModel, onEdit = { editingPrompt = true })
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    AiHeading(if (viewModel.isAddQuestionsMode) "Create questions" else "Create with AI",
                        if (viewModel.isAddQuestionsMode) "Add questions to your bank." else "Turn a topic or file into a quiz.")
                    if (!viewModel.showModeStrip) {
                        AiModes(full = false) { if (!busy) onOpenFullTest() }
                        Spacer(Modifier.height(16.dp))
                    }
                    if (uiState.hasReview && !busy) {
                        TextButton(onClick = { localError = null; editingPrompt = false }) { Text("Back to questions") }
                    }
                    if (viewModel.showModeStrip) {
                        ModeStrip(label = viewModel.modeStripLabel, onClose = onNavigateBack)
                        Spacer(Modifier.height(14.dp))
                    }

                    displayError?.let {
                        ErrorBanner(message = it)
                        Spacer(Modifier.height(12.dp))
                    }

                    // ChatGPT-style composer: one card holds attachments, the text field, and the
                    // action row (attach buttons + question count + send) so it reads as a single input.
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                        border = BorderStroke(1.dp, BorderGray),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (uiState.attachmentKind == AiAttachmentKind.FILE && selectedFileUri != null) {
                                FileAttachmentChip(name = uiState.attachmentLabel.orEmpty(), onRemove = { clearAttachments() })
                                Spacer(Modifier.height(10.dp))
                            }
                            if (uiState.attachmentKind == AiAttachmentKind.IMAGES && capturedUris.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(capturedUris.toList()) { uri ->
                                        CapturedPhotoThumb(
                                            uri = uri,
                                            onRemove = {
                                                capturedUris.remove(uri)
                                                if (capturedUris.isEmpty()) viewModel.clearAttachment() else viewModel.setImagesAttachment(capturedUris.size)
                                            }
                                        )
                                    }
                                    if (capturedUris.size < AiAttachmentUtils.MAX_IMAGES) {
                                        item { AddMorePhotoTile(onClick = ::onClickPhotoTapped) }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            Text(if (viewModel.isAddQuestionsMode) "What should the questions cover?" else "What should the quiz cover?",
                                fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 15.sp)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = if (transcribing) "Working…" else uiState.prompt,
                                onValueChange = { viewModel.onPromptChange(it); localError = null },
                                placeholder = {
                                    Text(
                                        when {
                                            uiState.attachmentKind != null -> "Optional instructions, e.g. \"Focus on chapter 3\""
                                            viewModel.isAddQuestionsMode -> "Create questions for 5th class science, biology chapter…"
                                            else -> "Create a quiz for 5th class science, biology chapter…"
                                        },
                                        color = TextSecondary
                                    )
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BrandIndigo,
                                    unfocusedBorderColor = BorderGray,
                                    unfocusedContainerColor = AppBackground,
                                    disabledBorderColor = Color.Transparent
                                ),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = TextPrimary),
                                shape = RoundedCornerShape(12.dp),
                                minLines = 3,
                                maxLines = 6,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().guideOutline("ai")
                            )

                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                ComposerIconButton(icon = Icons.Default.UploadFile, contentDescription = "Upload a file",
                                    enabled = !busy, modifier = Modifier.guideOutline("ai")) {
                                    localError = null
                                    filePickerLauncher.launch(arrayOf("*/*"))
                                }
                                Spacer(Modifier.width(8.dp))
                                ComposerIconButton(icon = Icons.Default.CameraAlt, contentDescription = "Click Photo", enabled = !busy) {
                                    onClickPhotoTapped()
                                }

                                Spacer(Modifier.width(8.dp))
                                com.quizmaker.android.ui.studio.VoicePromptButton(
                                    enabled = !busy,
                                    onSendingChange = { transcribing = it },
                                    onBusyChange = { voiceBusy = it; if (it) localError = null },
                                    onTranscript = { transcript ->
                                        viewModel.onPromptChange(listOf(uiState.prompt.trim(), transcript).filter(String::isNotBlank).joinToString("\n"))
                                    },
                                    onError = { localError = it }
                                ) { recording, enabled, onClick ->
                                    ComposerIconButton(
                                        icon = if (recording) Icons.Default.Stop else Icons.Default.Mic,
                                        contentDescription = if (recording) "Stop recording" else "Record voice prompt",
                                        enabled = enabled,
                                        onClick = onClick
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(BorderGray))
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Questions", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                                Box(Modifier.guideOutline("settings")) { AiCount(uiState.questionCount, MIN_AI_QUESTION_COUNT..MAX_AI_QUIZ_QUESTION_COUNT,
                                    viewModel::onQuestionCountChange, !busy) }
                            }
                            GradientButton(
                                text = if (uiState.hasReview) "Regenerate ${uiState.questionCount} questions" else "Generate ${uiState.questionCount} questions",
                                enabled = uiState.canGenerate && !busy, loading = uiState.isGenerating || isPreparing,
                                leadingIcon = Icons.Default.AutoAwesome, onClick = ::onGenerateTapped,
                                modifier = Modifier.fillMaxWidth().guideOutline("settings")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(when {
                        transcribing -> "Converting voice to text…"
                        voiceBusy -> "Recording… Tap stop to finish."
                        isPreparing -> "Preparing your file…"
                        uiState.isGenerating -> "Generating questions… ${uiState.generatedCount} of ${uiState.questionCount}"
                        else -> "Only selected questions and their figures are saved."
                    }, color = TextSecondary, fontSize = 12.sp)
                    if (!uiState.hasReview && uiState.trendingTemplates.isNotEmpty() && !busy) {
                        Spacer(Modifier.height(20.dp))
                        TrendingTemplatesCarousel(uiState.trendingTemplates, { viewModel.onPromptChange(it.prompt) },
                            { showTemplatesExplorer = true })
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
    if (uiState.showTrialPaywall) {
        TrialPaywallSheet(onDismiss = viewModel::dismissTrialPaywall, onViewPlans = onOpenPricing)
    }

    if (showCameraRationale) {
        CameraPermissionRationaleSheet(
            onDismiss = { showCameraRationale = false },
            onAllow = {
                showCameraRationale = false
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        )
    }

    if (showTemplatesExplorer) {
        AiTemplatesExplorerSheet(
            onDismiss = { showTemplatesExplorer = false },
            onSelectTopic = { topic ->
                viewModel.onPromptChange("Create a quiz on $topic")
                showTemplatesExplorer = false
            },
            onSelectCustom = {
                viewModel.onPromptChange("Create a quiz on ")
                showTemplatesExplorer = false
            }
        )
    }
}

/** Shown once per ask, right before the system camera permission dialog — same "why we want this"
 *  pattern as NotificationPermissionScreen, scoped as a lightweight in-place sheet here since photo
 *  capture is triggered ad hoc from the composer rather than being a forced onboarding step. */
@Composable
private fun CameraPermissionRationaleSheet(
    onDismiss: () -> Unit,
    onAllow: () -> Unit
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
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(BrandIndigoLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = BrandIndigo, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Use your camera to create quizzes",
                        fontFamily = PoppinsFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Snap a photo of any page, worksheet, or textbook chapter and we'll turn it straight into a quiz.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    GradientButton(text = "Allow Camera Access", onClick = onAllow, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onDismiss) {
                        Text("Not now", color = TextSecondary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewSection(state: AiQuizUiState, model: AiQuizViewModel, onEdit: () -> Unit) {
    val count = state.selectedReviewIds.size
    val all = count == state.reviewQuestions.size
    val enabled = !state.isSaving
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onEdit, enabled = enabled) { Text("Edit prompt") }
            TextButton(onClick = model::clearReview, enabled = enabled) { Text("Clear", color = ErrorRed) }
        }
        Text("Review questions", color = TextPrimary, fontFamily = PoppinsFamily, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("$count of ${state.reviewQuestions.size} selected", Modifier.weight(1f), color = TextSecondary, fontSize = 13.sp)
            TextButton(enabled = enabled, onClick = {
                if (all) model.deselectAllReview() else model.selectAllReview()
            }) { Text(if (all) "Deselect all" else "Select all") }
        }
        state.errorMessage?.let { ErrorBanner(message = it) }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.reviewQuestions, key = { it.id }) { question ->
                AiQuestion(question, question.id in state.selectedReviewIds, enabled, state.figures[question.id]) { model.toggleReviewQuestion(question.id) }
            }
        }
        GradientButton(
            text = if (model.isAddQuestionsMode) "Add questions ($count)" else "Create quiz ($count)",
            enabled = enabled && count > 0, loading = state.isSaving, onClick = model::confirmSelection,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
    }
}

@Composable
private fun TrendingTemplatesCarousel(templates: List<AiPromptTemplate>, onSelect: (AiPromptTemplate) -> Unit, onViewAll: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Trending templates",
                fontFamily = PoppinsFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                "View All",
                color = BrandIndigo,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.clickable(onClick = onViewAll)
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(templates, key = { it.label }) { template ->
                TemplateChip(template = template, onClick = { onSelect(template) })
            }
        }
    }
}

@Composable
private fun TemplateChip(template: AiPromptTemplate, onClick: () -> Unit) {
    val cover = when (template.category) {
        AiPromptCategory.MATH -> R.drawable.quiz_cover_geometry
        AiPromptCategory.SCIENCE -> R.drawable.quiz_cover_lab
        AiPromptCategory.TECH, AiPromptCategory.GENERAL -> R.drawable.quiz_cover_orbit
        AiPromptCategory.SOCIAL, AiPromptCategory.HISTORY -> R.drawable.quiz_cover_peaks
        else -> R.drawable.quiz_cover_books
    }
    Column(Modifier.width(156.dp).clip(RoundedCornerShape(15.dp)).background(SurfaceWhite)
        .border(1.dp, BorderGray, RoundedCornerShape(15.dp)).clickable(onClick = onClick)) {
        AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(68.dp))
        Text(template.label, Modifier.padding(10.dp), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
    }
}

@Composable
private fun ModeStrip(label: String, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(BrandIndigoLight)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Text(label, color = BrandIndigo, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(SurfaceWhite)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = BrandIndigo, modifier = Modifier.size(11.dp))
        }
    }
}

@Composable
private fun RowScope.ComposerIconButton(icon: ImageVector, contentDescription: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val label = when (icon) {
        Icons.Default.UploadFile -> "Upload"
        Icons.Default.CameraAlt -> "Camera"
        Icons.Default.Stop -> "Stop"
        else -> "Voice"
    }
    Row(Modifier.weight(1f).then(modifier).clip(RoundedCornerShape(11.dp)).background(BrandIndigoLight)
        .clickable(enabled = enabled, onClickLabel = contentDescription, onClick = onClick)
        .padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = if (enabled) BrandIndigo else TextSecondary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FileAttachmentChip(name: String, onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BrandIndigoLight)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = BrandIndigo, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove, modifier = Modifier.size(20.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Remove", tint = TextSecondary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun CapturedPhotoThumb(uri: Uri, onRemove: () -> Unit) {
    Box(modifier = Modifier.size(64.dp)) {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, BorderGray, RoundedCornerShape(12.dp))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(TextPrimary.copy(alpha = 0.6f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
        }
    }
}

@Composable
private fun AddMorePhotoTile(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, BorderGray, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.CameraAlt, contentDescription = "Add photo", tint = TextSecondary, modifier = Modifier.size(20.dp))
    }
}
