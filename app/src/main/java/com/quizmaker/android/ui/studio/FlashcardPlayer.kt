package com.quizmaker.android.ui.studio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.Flashcard
import com.quizmaker.android.ui.common.*
import kotlin.math.abs

internal fun flashcardBackground(answer: Boolean) = androidx.compose.ui.graphics.Brush.linearGradient(
    if (answer) listOf(Color(0xFF075451), Color(0xFF08776F))
    else listOf(Color(0xFF102D82), Color(0xFF1956DF))
)

internal enum class FlashcardSide(val label: String) {
    QUESTION("Question"), ANSWER("Answer");

    fun content(card: Flashcard) = if (this == QUESTION) card.front else card.back
}

internal enum class FlashcardTextSize(val label: String) {
    SMALL("Small"), STANDARD("Standard"), LARGE("Large")
}

internal enum class FlashcardPreviewWidth(val label: String, val fraction: Float) {
    COMPACT("Compact", .82f), FULL("Full width", 1f)
}

@Composable
internal fun FlashcardFace(
    text: String,
    side: FlashcardSide,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    textSize: FlashcardTextSize = FlashcardTextSize.STANDARD,
    contentModifier: Modifier = Modifier
) {
    val question = side == FlashcardSide.QUESTION
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        contentColor = Color.White,
        shadowElevation = 3.dp
    ) {
        val scroll = rememberScrollState()
        Box(Modifier.fillMaxSize().background(flashcardBackground(!question)).then(contentModifier).padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(scroll),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(side.label, Modifier.background(Color.White.copy(alpha = .16f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(text.ifBlank { placeholder }, textAlign = TextAlign.Center,
                    style = when (textSize) {
                        FlashcardTextSize.SMALL -> MaterialTheme.typography.bodyMedium
                        FlashcardTextSize.STANDARD -> if (text.length > 150) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleLarge
                        FlashcardTextSize.LARGE -> MaterialTheme.typography.headlineSmall
                    })
            }
        }
    }
}

@Composable
internal fun FlashcardPlayer(
    source: List<Flashcard>,
    startIndex: Int = 0,
    textSize: FlashcardTextSize = FlashcardTextSize.STANDARD,
    previewWidth: FlashcardPreviewWidth = FlashcardPreviewWidth.FULL
) {
    if (source.isEmpty()) {
        EmptyState(Icons.Default.Style, "No cards yet", "This deck has no cards to study.")
        return
    }
    val feedbackView = LocalView.current
    var cards by remember(source) { mutableStateOf(source) }
    var index by remember(source, startIndex) { mutableIntStateOf(startIndex.coerceIn(source.indices)) }
    var back by remember(source, startIndex) { mutableStateOf(false) }
    val rotation by androidx.compose.runtime.key(cards, index) {
        animateFloatAsState(if (back) 180f else 0f, androidx.compose.animation.core.tween(360), label = "Flashcard flip")
    }
    val visibleSide = if (rotation < 90f) FlashcardSide.QUESTION else FlashcardSide.ANSWER

    fun flip() {
        back = !back
        feedbackView.playInteractionFeedback()
    }

    fun step(delta: Int) {
        val next = (index + delta).coerceIn(cards.indices)
        if (next != index) {
            index = next
            back = false
            feedbackView.playInteractionFeedback()
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth, 550.dp) * previewWidth.fraction
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Card ${index + 1} of ${cards.size}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = TextPrimary)
                TextButton(enabled = cards.size > 1, onClick = { cards = source.shuffled(); index = 0; back = false }) {
                    Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp))
                    Text(" Shuffle")
                }
            }
            LinearProgressIndicator(progress = { (index + 1f) / cards.size }, modifier = Modifier.fillMaxWidth(), trackColor = BorderGray)
            Spacer(Modifier.height(6.dp))
            AnimatedContent(index, label = "Flashcard page") { visible ->
                val card = cards.getOrNull(visible) ?: return@AnimatedContent
                FlashcardFace(
                    text = visibleSide.content(card),
                    side = visibleSide,
                    textSize = textSize,
                    modifier = Modifier.width(width).aspectRatio(1.2f).pointerInput(visible, cards.size) {
                        var drag = 0f
                        detectHorizontalDragGestures(onDragStart = { drag = 0f }, onDragEnd = {
                            if (abs(drag) > 42.dp.toPx()) step(if (drag < 0) 1 else -1)
                        }) { change, amount -> change.consume(); drag += amount }
                    }.clickable(onClickLabel = "Flip card", onClick = ::flip)
                        .graphicsLayer { rotationY = rotation; cameraDistance = 16 * density },
                    contentModifier = Modifier.graphicsLayer { rotationY = if (rotation >= 90f) 180f else 0f }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { step(-1) }, enabled = index > 0) {
                    Icon(Icons.Default.KeyboardArrowLeft, "Previous card")
                }
                Button(onClick = ::flip, modifier = Modifier.weight(1f).heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                    Text(if (back) "Show question" else "Show answer")
                }
                FilledTonalIconButton(onClick = { step(1) }, enabled = index < cards.lastIndex) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next card")
                }
            }
            Text(if (cards.size > 1) "Tap to flip · Swipe to change cards" else "Tap to flip",
                color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            if (index == cards.lastIndex && back) {
                TextButton({ index = 0; back = false }) { Text("Study again") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FlashcardStudyPreview(
    source: List<Flashcard>,
    startIndex: Int,
    textSize: FlashcardTextSize,
    width: FlashcardPreviewWidth,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = AppBackground,
            topBar = {
                TopAppBar(title = { Text("Study preview") }, navigationIcon = {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close preview") }
                })
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), contentAlignment = Alignment.Center) {
                FlashcardPlayer(source, startIndex, textSize, width)
            }
        }
    }
}
