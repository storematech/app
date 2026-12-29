package com.quizmaker.android.ui.studio

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.repository.newPresentationSlide
import com.quizmaker.android.repository.with
import com.quizmaker.android.ui.common.FeatureSummary
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

private const val samplePrompt = "Create a presentation on Environmental Science for Class 7."

private val sampleSlides = listOf(
    presentationThemeCover("evergreen"),
    newPresentationSlide("bullets").with("title", "Inside an ecosystem")
        .with("body", "Living things interact with water, air, and soil.\nProducers capture energy from sunlight.\nDecomposers return nutrients to the soil."),
    newPresentationSlide("comparison").with("title", "Small actions, real impact")
        .with("body", "Use fewer resources\nCarry a refillable bottle.\nSwitch off unused lights.")
        .with("secondary", "Protect habitats\nGrow native plants.\nKeep waterways free of litter.")
)

private enum class DemoStage(val explanation: String) {
    PROMPT("Describe the topic and who you’re teaching."),
    SUBMIT("Tap Generate slides to draft the lesson."),
    SLIDES("Edit each slide, add visuals, and download a PowerPoint.")
}

@Composable
internal fun PptMakerIntro(definitions: JsonObject, theme: JsonObject) {
    val motion = remember { Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled() }
    var replay by remember { mutableIntStateOf(0) }
    var characters by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var stage by remember { mutableStateOf(if (motion) DemoStage.PROMPT else DemoStage.SLIDES) }
    var pressed by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(replay, motion) {
        if (!motion) return@LaunchedEffect
        page = 0
        characters = 0
        pressed = false
        stage = DemoStage.PROMPT
        progress.snapTo(0f)
        delay(280)
        for (index in samplePrompt.indices step 2) {
            characters = (index + 2).coerceAtMost(samplePrompt.length)
            delay(52)
        }
        delay(500)
        stage = DemoStage.SUBMIT
        pressed = true
        delay(180)
        pressed = false
        progress.animateTo(1f, tween(1100))
        stage = DemoStage.SLIDES
        repeat(sampleSlides.lastIndex) {
            delay(1700)
            page++
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val pageHeight = maxHeight
        val demoHeight = (pageHeight * .40f).coerceIn(190.dp, 340.dp)
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight()
                .verticalScroll(rememberScrollState()).heightIn(min = pageHeight).padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
        ) {
            FeatureSummary("From topic to slides", "Watch a lesson prompt become an editable presentation.", Icons.Default.AutoAwesome)
            Surface(
                modifier = Modifier.fillMaxWidth().height(demoHeight).clearAndSetSemantics {
                    contentDescription = "Example. Enter an Environmental Science prompt, generate, then preview the slides."
                },
                shape = RoundedCornerShape(24.dp),
                color = BrandIndigoLight
            ) {
                Crossfade(stage == DemoStage.SLIDES, label = "Slide generation") { showSlides ->
                    if (showSlides) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                        ) {
                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Box(Modifier.widthIn(max = maxHeight * (16f / 9f)).fillMaxWidth().clip(RoundedCornerShape(10.dp))) {
                                    Crossfade(page, label = "Example slides") { index ->
                                        SlidePreview(sampleSlides[index], theme, definitions, null)
                                    }
                                }
                            }
                            Text("Editable slides · ${page + 1} of ${sampleSlides.size}",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                        ) {
                            Text("Topic and instructions", style = MaterialTheme.typography.titleSmall)
                            Surface(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(samplePrompt.take(characters), Modifier.padding(10.dp), maxLines = 3,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            val buttonScale by animateFloatAsState(if (pressed) .96f else 1f, label = "Generate button press")
                            Surface(Modifier.fillMaxWidth().scale(buttonScale), shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                                Row(Modifier.padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(if (stage == DemoStage.SUBMIT && !pressed) "Generating slides…" else "Generate slides",
                                        style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { progress.value },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            Text(stage.explanation, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (motion) TextButton(onClick = { replay++ }) {
                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Replay demo", Modifier.padding(start = 6.dp))
            }
        }
    }
}
