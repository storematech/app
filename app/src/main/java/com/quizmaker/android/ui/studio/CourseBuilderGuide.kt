package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.ui.common.*

private enum class GuideLesson(val title: String, val icon: ImageVector) {
    PLAN("Plan your course", Icons.Default.Layers),
    TEACH("Add a lesson", Icons.Default.Slideshow),
    PRACTICE("Add a quiz", Icons.Default.FactCheck),
    SHARE("Preview and share", Icons.Default.Share)
}

private val waterCycleAnswers = listOf("Evaporation", "Condensation", "Precipitation")
private const val CLOUDS_ANSWER = 1

@Composable
internal fun CourseBuilderGuideCard(onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().elevatedSurface(elevation = 2.dp)
        .clickable(role = Role.Button, onClickLabel = "Open demo course", onClick = onOpen)
        .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        FeatureIcon(Icons.Default.PlayCircleOutline)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Try the demo course", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text("Explore a sample lesson and quiz.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun CourseBuilderGuide(back: () -> Unit, onCreate: () -> Unit) {
    val task = rememberStudioTask()
    val steps = GuideLesson.entries
    var position by rememberSaveable { mutableIntStateOf(0) }
    var answer by rememberSaveable { mutableIntStateOf(-1) }
    val completed = position == steps.size
    val lesson = steps.getOrNull(position)
    val canContinue = lesson != GuideLesson.PRACTICE || answer == CLOUDS_ANSWER
    val navigateBack: () -> Unit = {
        if (position > 0) position-- else back()
    }
    BackHandler(onBack = navigateBack)
    StudioScreen(
        title = "Course Builder demo",
        back = navigateBack,
        task = task,
        customBar = { FeatureBar("Course demo", navigateBack) },
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (position > 0) {
                    OutlinedButton(onClick = navigateBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Previous")
                    }
                }
                Button(
                    onClick = { if (completed) onCreate() else position++ },
                    enabled = canContinue,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(when {
                        completed -> "Create my course"
                        position == steps.lastIndex -> "Finish demo"
                        else -> "Continue"
                    })
                }
            }
        }
    ) {
        LinearProgressIndicator(progress = { position.toFloat() / steps.size }, modifier = Modifier.fillMaxWidth())
        if (lesson == null) {
            FeatureSummary("Demo complete", "You’ve planned a lesson, tried a quiz and seen how to share a course.", Icons.Default.Check)
            Text(
                "Create a course to start with an editable lesson outline.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FeatureSummary(lesson.title, "Lesson ${position + 1} of ${steps.size}", lesson.icon)
            when (lesson) {
                GuideLesson.PLAN -> {
                    Text("Start with a course title and a short description that tells learners what they’ll be able to do.")
                    StudioFormPanel {
                        Text("The water cycle", style = MaterialTheme.typography.titleLarge)
                        Text("Follow a drop of water and explain how it moves between land, water, and the air.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GuideRow(Icons.Default.PlayCircleOutline, "Lesson", "Follow a drop of water through three stages.")
                        GuideRow(Icons.Default.FactCheck, "Knowledge check", "Identify the stage that forms clouds.")
                    }
                    Text("Tap Create course to start blank or choose an outline you can edit.")
                }
                GuideLesson.TEACH -> {
                    Text("In Course content, tap Add item and choose Slide or media. Attach an image, video, audio file, or PowerPoint.")
                    WaterCycleLesson()
                }
                GuideLesson.PRACTICE -> {
                    Text("Link a quiz you’ve already created to check what learners understood. Try the question below.")
                    CourseGuideQuestion(answer, onAnswer = { answer = it })
                }
                GuideLesson.SHARE -> {
                    Text("Open Preview to review your course before publishing.")
                    StudioFormPanel {
                        GuideRow(Icons.Default.Layers, "Check your materials", "Open each lesson and check that its media, quiz, or game is attached.")
                        GuideRow(Icons.Default.Check, "Publish the course", "Make it available when the lessons are ready.")
                        GuideRow(Icons.Default.Share, "Share the course link", "Send learners one link to open the course.")
                    }
                }
            }
        }
    }
}

@Composable
private fun WaterCycleLesson() {
    StudioFormPanel {
        Text("Sample lesson", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Text("Follow a drop of water", style = MaterialTheme.typography.titleLarge)
        GuideRow(Icons.Default.WbSunny, "Evaporation", "Sunlight warms water, and some of it becomes water vapor.")
        GuideRow(Icons.Default.Cloud, "Condensation", "Water vapor cools into tiny drops that form clouds.")
        GuideRow(Icons.Default.WaterDrop, "Precipitation", "Water falls back to Earth as rain, snow, or hail.")
    }
}

@Composable
private fun GuideRow(icon: ImageVector, title: String, details: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CourseGuideQuestion(answer: Int, onAnswer: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    StudioFormPanel {
        Text("Which stage forms clouds?", style = MaterialTheme.typography.titleLarge)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            waterCycleAnswers.forEachIndexed { index, option ->
                val chosen = answer == index
                Surface(
                    modifier = Modifier.fillMaxWidth().clip(shape).selectable(
                        selected = chosen,
                        role = Role.RadioButton,
                        onClick = { onAnswer(index) }
                    ),
                    shape = shape,
                    border = BorderStroke(1.dp, if (chosen) colors.primary else colors.outlineVariant),
                    color = if (chosen) colors.primaryContainer else colors.surface
                ) {
                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = chosen, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(option, color = if (chosen) colors.onPrimaryContainer else colors.onSurface)
                    }
                }
            }
        }
        if (answer >= 0) {
            val correct = answer == CLOUDS_ANSWER
            Text(
                if (correct) "Correct. Cooling vapor forms droplets during condensation."
                else "Try again. Think about what happens when water vapor cools.",
                color = if (correct) colors.primary else colors.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
