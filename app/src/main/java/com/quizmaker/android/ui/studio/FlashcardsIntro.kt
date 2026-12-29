package com.quizmaker.android.ui.studio

import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.ui.common.*
import kotlinx.coroutines.delay

private data class PlanetCard(val question: String, val answer: String, val color: Color)

private val planets = listOf(
    PlanetCard("Which planet is known as the Red Planet?", "Mars", Color(0xFFFF9066)),
    PlanetCard("Which planet is famous for its rings?", "Saturn", Color(0xFFFFCE70)),
    PlanetCard("Which planet do we call home?", "Earth", Color(0xFF55DCD4))
)

@Composable
internal fun FlashcardsIntro() {
    val pager = rememberPagerState(pageCount = { planets.size })
    val dragging by pager.interactionSource.collectIsDraggedAsState()
    val context = LocalContext.current
    val motion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    var automatic by remember { mutableStateOf(motion && pager.currentPage == 0) }
    var revealed by remember { mutableIntStateOf(-1) }
    val touchExploration = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    LaunchedEffect(dragging, touchExploration) {
        if (dragging || touchExploration) automatic = false
    }
    LaunchedEffect(automatic) {
        if (!automatic) return@LaunchedEffect
        delay(2300)
        revealed = 0
        delay(1900)
        pager.animateScrollToPage(1, animationSpec = tween(500))
        revealed = -1
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Text("Try a flashcard", fontFamily = PoppinsFamily, fontSize = 24.sp, color = TextPrimary, fontWeight = FontWeight.Bold)
        Text("Tap to flip. Swipe to change cards.", color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp))
        HorizontalPager(state = pager, contentPadding = PaddingValues(horizontal = 28.dp), pageSpacing = 12.dp) { page ->
            val card = planets[page]
            val turned = revealed == page
            val angle by animateFloatAsState(if (turned) 180f else 0f, tween(if (motion) 480 else 0), label = "Sample flip")
            val answer = angle >= 90f
            Box(
                Modifier.fillMaxWidth().graphicsLayer {
                    rotationY = if (answer) angle - 180f else angle
                    cameraDistance = density * 16
                }.clip(RoundedCornerShape(24.dp))
                    .background(flashcardBackground(answer))
                    .clickable(onClickLabel = if (turned) "Show question" else "Reveal answer") {
                        automatic = false
                        revealed = if (turned) -1 else page
                    }.heightIn(min = 280.dp).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(if (answer) "Answer" else "Question", color = Color.White,
                        style = MaterialTheme.typography.labelLarge)
                    PlanetIllustration(card)
                    Text(if (answer) card.answer else card.question, color = Color.White,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(planets.size) { page ->
                val active = pager.currentPage == page
                Box(Modifier.size(if (active) 24.dp else 8.dp, 8.dp)
                    .background(if (active) MaterialTheme.colorScheme.primary else BorderGray, RoundedCornerShape(8.dp)))
            }
        }
        Text("Solar system  ·  ${pager.currentPage + 1} of ${planets.size}",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("Write your own cards or create a deck with AI. Preview it, then publish and share the link with learners.",
            modifier = Modifier.widthIn(max = 440.dp).padding(horizontal = 24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PlanetIllustration(card: PlanetCard) {
    Canvas(Modifier.size(96.dp)) {
        val u = size.width / 100f
        drawCircle(card.color, 32*u)
        if (card.answer == "Saturn") {
            rotate(-22f) {
                drawOval(Color.White, Offset(1*u, 40*u), Size(98*u, 20*u), style = Stroke(3*u))
                drawArc(card.color, 180f, 180f, true, Offset(18*u, 18*u), Size(64*u, 64*u))
            }
        } else {
            val shade = Color(0xFF123973).copy(alpha = 0.32f)
            drawCircle(shade, 9*u, Offset(38*u, 39*u))
            drawCircle(shade, 5*u, Offset(60*u, 57*u))
            drawCircle(shade, 4*u, Offset(43*u, 68*u))
        }
        drawCircle(Color.White, 2*u, Offset(12*u, 25*u))
        drawCircle(Color.White, 2*u, Offset(85*u, 72*u))
    }
}
