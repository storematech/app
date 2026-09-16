package com.quizmaker.android.ui.aiquiz

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SuccessGreen
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.AiPromptCategory
import com.quizmaker.android.data.model.AiPromptTemplate
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.MathText
import com.quizmaker.android.ui.common.TrialPaywallSheet
import com.quizmaker.android.util.AiAttachmentUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiQuizScreen(
    onNavigateToCreateQuiz: (List<String>, String?) -> Unit,
    onNavigateBack: () -> Unit = {},
    onOpenPricing: () -> Unit = {},
    onOpenFullTest: () -> Unit = {},
    viewModel: AiQuizViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPdfUri by remember { mutableStateOf<Uri?>(null) }
    val capturedUris = remember { mutableStateListOf<Uri>() }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var isPreparing by remember { mutableStateOf(false) }
    var showCameraRationale by remember { mutableStateOf(false) }
    var showTemplatesExplorer by remember { mutableStateOf(false) }

    // Full Test's entry transition: tapping the tab scales/dims this whole screen back while a
    // colorful gradient wave and a plain panel rise up from the bottom to cover it — the wave
    // rises faster than the panel so it's briefly visible leading the panel's edge, and the panel
    // itself carries a soft glowing rim of the same gradient the whole way up. The real navigation
    // only fires once fully covered, so the screen swap underneath is invisible. riseTriggered is
    // false (no overlay at all) until the user actually taps it.
    var riseTriggered by remember { mutableStateOf(false) }
    val riseProgress = remember { Animatable(0f) }
    var rootHeightPx by remember { mutableStateOf(0) }

    fun clearAttachments() {
        selectedPdfUri = null
        capturedUris.clear()
        viewModel.clearAttachment()
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            capturedUris.clear()
            selectedPdfUri = uri
            localError = null
            viewModel.setPdfAttachment(AiAttachmentUtils.queryFileName(context, uri))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            selectedPdfUri = null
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
            AiAttachmentKind.PDF -> {
                val uri = selectedPdfUri
                if (uri == null) {
                    localError = "Please choose a PDF first."
                } else {
                    scope.launch {
                        isPreparing = true
                        val result = withContext(Dispatchers.IO) { AiAttachmentUtils.readPdfAsBase64(context, uri) }
                        isPreparing = false
                        when (result) {
                            is AiAttachmentUtils.AttachmentResult.Success -> viewModel.generateFromPdf(result.base64)
                            is AiAttachmentUtils.AttachmentResult.Error -> localError = result.message
                        }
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

    val busy = uiState.isGenerating || isPreparing
    val displayError = localError ?: uiState.errorMessage

    // Nothing generated yet: center the composer in the available space, ChatGPT-style, instead
    // of it sitting pinned near the top with a lot of dead space below. Once a review list exists
    // the layout switches to normal top-aligned + scrollable so the generated questions have room.
    val isEmptyState = !uiState.hasReview

    // The bottom nav bar's own Scaffold (NavGraph) already reserves the system nav-bar inset, so
    // this only adds the top one — unlike Dashboard, this screen has no full-bleed banner to
    // manually paint behind the status bar, so without this the title rendered right against it
    // with no clearance.
    Box(
        modifier = Modifier.fillMaxSize().onGloballyPositioned { rootHeightPx = it.size.height }
    ) {
    Scaffold(
        containerColor = AppBackground,
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
        modifier = Modifier.graphicsLayer {
            // Settles back slightly (never more than 8%) and drifts up a touch as the rise
            // progresses — a static screen sitting directly behind the rising panel read as
            // inert; this keeps it feeling like part of the same motion.
            val settle = 1f - (riseProgress.value * 0.08f)
            scaleX = settle
            scaleY = settle
            translationY = -10.dp.toPx() * riseProgress.value
        }
    ) { padding ->
            // BoxWithConstraints so the scrollable column below can be told the viewport's actual
            // height — that's what lets Arrangement.Center genuinely center the title+composer as
            // one block when their content is shorter than the screen, while still scrolling
            // normally (top-aligned) once the review list makes it taller than the viewport.
            BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(padding)) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = 20.dp)
                        .defaultMinSize(minHeight = viewportHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (isEmptyState) Arrangement.Center else Arrangement.Top
                ) {
            Spacer(Modifier.height(16.dp))

            // Only offered from the main bottom-nav entry point — not shown when arriving via
            // Question Bank/Quiz List's own "AI" button (showModeStrip == true), where jumping
            // into an entirely different multi-step feature would be an odd detour mid-flow.
            if (!viewModel.showModeStrip) {
                QuickFullTestTabs(
                    onFullTestTap = {
                        riseTriggered = true
                        scope.launch {
                            riseProgress.snapTo(0f)
                            riseProgress.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
                            onOpenFullTest()
                        }
                    }
                )
                Spacer(Modifier.height(20.dp))
            }

            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(BrandIndigoLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BrandIndigo, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (viewModel.isAddQuestionsMode) "Create Questions with AI" else "Create Quiz with AI",
                textAlign = TextAlign.Center,
                fontFamily = PoppinsFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text("Prompt it, or attach a PDF / photos", textAlign = TextAlign.Center, color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))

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
                    if (uiState.attachmentKind == AiAttachmentKind.PDF && selectedPdfUri != null) {
                        PdfAttachmentChip(name = uiState.attachmentLabel.orEmpty(), onRemove = { clearAttachments() })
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

                    OutlinedTextField(
                        value = uiState.prompt,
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
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            disabledBorderColor = Color.Transparent
                        ),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = TextPrimary),
                        minLines = 2,
                        maxLines = 6,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 0.dp)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        ComposerIconButton(icon = Icons.Default.UploadFile, contentDescription = "Upload PDF", enabled = !busy) {
                            localError = null
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        }
                        Spacer(Modifier.width(8.dp))
                        ComposerIconButton(icon = Icons.Default.CameraAlt, contentDescription = "Click Photo", enabled = !busy) {
                            onClickPhotoTapped()
                        }

                        Spacer(Modifier.weight(1f))

                        Text("Questions", color = TextSecondary, fontSize = 11.sp)
                        Spacer(Modifier.width(6.dp))
                        QuestionCountStepper(
                            count = uiState.questionCount,
                            enabled = !busy,
                            onDecrement = { viewModel.onQuestionCountChange(uiState.questionCount - 1) },
                            onIncrement = { viewModel.onQuestionCountChange(uiState.questionCount + 1) }
                        )
                        Spacer(Modifier.width(10.dp))

                        SendButton(
                            enabled = uiState.canGenerate && !busy,
                            loading = busy,
                            icon = if (uiState.hasReview) Icons.Default.Refresh else Icons.Default.ArrowUpward,
                            onClick = ::onGenerateTapped
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    isPreparing -> "Preparing your file…"
                    uiState.isGenerating -> "Generating your quiz…"
                    uiState.hasReview -> "Uncheck any questions you don't want, then create the quiz."
                    else -> "Questions are saved to your question bank. Files aren't stored."
                },
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            if (isEmptyState && uiState.trendingTemplates.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                TrendingTemplatesCarousel(
                    templates = uiState.trendingTemplates,
                    onSelect = { template -> viewModel.onPromptChange(template.prompt) },
                    onViewAll = { showTemplatesExplorer = true }
                )
            }

            if (uiState.hasReview && !busy) {
                Spacer(Modifier.height(20.dp))
                ReviewSection(
                    questions = uiState.reviewQuestions,
                    selectedIds = uiState.selectedReviewIds,
                    isAddQuestionsMode = viewModel.isAddQuestionsMode,
                    isSaving = uiState.isSaving,
                    onToggle = viewModel::toggleReviewQuestion,
                    onToggleAll = {
                        if (uiState.selectedReviewIds.size == uiState.reviewQuestions.size) viewModel.deselectAllReview() else viewModel.selectAllReview()
                    },
                    onClear = viewModel::clearReview,
                    onConfirm = viewModel::confirmSelection
                )
            }

                    Spacer(Modifier.height(32.dp))
                }
            }
    }

        // Rise-up overlay — only present once a tap has set riseTriggered, and removed once this
        // whole screen is disposed by the navigation it triggers above.
        if (riseTriggered) {
            // Dim scrim behind the rising panel, deepening as it climbs — pairs with the Scaffold's
            // own scale/drift above so the outgoing screen reads as settling back, not just static.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = riseProgress.value * 0.28f))
            )

            // Colorful wave — reaches full height at 0.72x of the panel's own progress, so for a
            // stretch of the animation it's visibly ahead of (and peeking above) the plain panel
            // rising behind it, before that panel catches up and covers it.
            val waveProgress = (riseProgress.value / 0.72f).coerceAtMost(1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, ((1f - waveProgress) * rootHeightPx).roundToInt()) }
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF4C8DF6), Color(0xFF9C6ADE), Color(0xFFF76CA6), Color(0xFFFDB750)))
                    )
            )

            // The actual cover panel, with a soft glowing rim of the same gradient riding its top
            // edge for the whole rise — keeps a thread of color visible even once the wave above
            // is fully covered, instead of the rise turning plain white partway through.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, ((1f - riseProgress.value) * rootHeightPx).roundToInt()) }
            ) {
                Box(modifier = Modifier.fillMaxSize().background(AppBackground))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = (-13).dp)
                        .blur(11.dp)
                        .alpha(riseProgress.value)
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFF4C8DF6), Color(0xFF9C6ADE), Color(0xFFF76CA6), Color(0xFFFDB750)))
                        )
                )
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
private fun ReviewSection(
    questions: List<Question>,
    selectedIds: Set<String>,
    isAddQuestionsMode: Boolean,
    isSaving: Boolean,
    onToggle: (String) -> Unit,
    onToggleAll: () -> Unit,
    onClear: () -> Unit,
    onConfirm: () -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Generated Questions", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                Text("${selectedIds.size} of ${questions.size} selected", color = TextSecondary, fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Don't want any of these? Discard the whole batch (nothing's saved yet — see
                // AiQuizViewModel.clearReview) and go rewrite the prompt, instead of unchecking
                // questions one by one just to end up regenerating anyway.
                Text(
                    "Clear",
                    color = ErrorRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(enabled = !isSaving, onClick = onClear)
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    if (selectedIds.size == questions.size) "Deselect all" else "Select all",
                    color = BrandIndigo,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(enabled = !isSaving, onClick = onToggleAll)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            questions.forEachIndexed { index, question ->
                ReviewQuestionTicket(
                    question = question,
                    index = index,
                    isSelected = question.id in selectedIds,
                    onToggle = { onToggle(question.id) }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        GradientButton(
            text = if (isAddQuestionsMode) "Add Questions (${selectedIds.size})" else "Create Quiz (${selectedIds.size})",
            onClick = onConfirm,
            leadingIcon = if (isAddQuestionsMode) Icons.Default.Add else Icons.Default.AutoAwesome,
            enabled = selectedIds.isNotEmpty() && !isSaving,
            loading = isSaving,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Half-width cards with the next one peeking off the trailing edge — that partial crop is the
 *  "scroll for more" hint, no separate text needed. Only shown before anything's been generated. */
@Composable
private fun TrendingTemplatesCarousel(templates: List<AiPromptTemplate>, onSelect: (AiPromptTemplate) -> Unit, onViewAll: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Trending Templates",
                fontFamily = PoppinsFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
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

/** Per-category icon + gradient — same "colored card, watermark icon, white text" recipe as
 *  Dashboard's WelcomeBanner, just scaled down to card size instead of a full-width banner. */
private data class CategoryTheme(val icon: ImageVector, val start: Color, val end: Color)

private fun themeFor(category: AiPromptCategory): CategoryTheme = when (category) {
    AiPromptCategory.HISTORY -> CategoryTheme(Icons.Default.AccountBalance, Color(0xFFB45309), Color(0xFF78350F))
    AiPromptCategory.SCIENCE -> CategoryTheme(Icons.Default.Science, Color(0xFF16A34A), Color(0xFF15803D))
    AiPromptCategory.MATH -> CategoryTheme(Icons.Default.Calculate, Color(0xFF2563EB), Color(0xFF1D4ED8))
    AiPromptCategory.LANGUAGE -> CategoryTheme(Icons.AutoMirrored.Filled.MenuBook, Color(0xFF9333EA), Color(0xFF6B21A8))
    AiPromptCategory.EXAM -> CategoryTheme(Icons.Default.EmojiEvents, Color(0xFFDC2626), Color(0xFF991B1B))
    AiPromptCategory.SOCIAL -> CategoryTheme(Icons.Default.Public, Color(0xFF0D9488), Color(0xFF115E59))
    AiPromptCategory.GENERAL -> CategoryTheme(Icons.Default.Lightbulb, Color(0xFFD97706), Color(0xFF92400E))
    AiPromptCategory.TECH -> CategoryTheme(Icons.Default.Computer, Color(0xFF4F46E5), Color(0xFF3730A3))
}

@Composable
private fun TemplateChip(template: AiPromptTemplate, onClick: () -> Unit) {
    val theme = themeFor(template.category)
    Box(
        modifier = Modifier
            .width(150.dp)
            .height(100.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(theme.start, theme.end)))
            .clickable(onClick = onClick)
    ) {
        Icon(
            theme.icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 16.dp, y = 16.dp)
                .size(64.dp)
                .rotate(-15f)
        )
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(theme.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                template.label,
                color = Color.White,
                fontFamily = PoppinsFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Top-of-screen "Quick | Full Test · PRO" switcher. Both tabs sit neutral at rest — this screen
 *  IS Quick, so neither tab should look "selected" all the time. Tapping Full Test doesn't
 *  navigate directly: [onFullTestTap] just kicks off the caller's (AiQuizScreen) rise-up
 *  transition — the actual navigation happens once that animation finishes, not on this tap. */
@Composable
private fun QuickFullTestTabs(onFullTestTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(AppBackground)
            .border(1.dp, BorderGray, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(50))
                .background(SurfaceWhite)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Quick", color = TextPrimary, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(50))
                .background(AppBackground)
                .clickable(onClick = onFullTestTap)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.School, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("Full Test", color = TextSecondary, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFBBF24))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text("PRO", color = Color(0xFF1E1B4B), fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                }
            }
        }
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
private fun ReviewQuestionTicket(question: Question, index: Int, isSelected: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) BrandIndigoLight.copy(alpha = 0.45f) else SurfaceWhite)
            .border(1.dp, if (isSelected) BrandIndigo.copy(alpha = 0.35f) else BorderGray, RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = BrandIndigo)
        )
        Spacer(Modifier.width(2.dp))
        Column(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
            MathText(
                text = "Q${index + 1}. ${question.text}",
                color = TextPrimary,
                fontSize = 13.sp,
                maxLines = 3
            )
            question.options.firstOrNull { it.isCorrect }?.let { correct ->
                Spacer(Modifier.height(4.dp))
                MathText(text = "✓ ${correct.text}", color = SuccessGreen, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ComposerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(AppBackground)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = TextSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun QuestionCountStepper(count: Int, enabled: Boolean, onDecrement: () -> Unit, onIncrement: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AppBackground)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        StepperButton(icon = Icons.Default.Remove, enabled = enabled && count > MIN_AI_QUESTION_COUNT, onClick = onDecrement)
        Text(
            "$count",
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        StepperButton(icon = Icons.Default.Add, enabled = enabled && count < MAX_AI_QUESTION_COUNT, onClick = onIncrement)
    }
}

@Composable
private fun StepperButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.4f), modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun SendButton(enabled: Boolean, loading: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (enabled || loading) BrandIndigo else BorderGray)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = SurfaceWhite, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        } else {
            Icon(
                icon,
                contentDescription = "Generate",
                tint = if (enabled) SurfaceWhite else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PdfAttachmentChip(name: String, onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BrandIndigoLight)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = BrandIndigo, modifier = Modifier.size(18.dp))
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
