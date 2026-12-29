package com.quizmaker.android.ui.studio

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import com.quizmaker.android.ui.common.ListCardAction
import com.quizmaker.android.ui.common.ListCard
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.core.theme.TextPrimary
import androidx.compose.ui.unit.sp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.repository.AuthRepository
import com.quizmaker.android.ui.common.elevatedSurface
import com.quizmaker.android.util.formatShortDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

internal enum class StudioFeature(
    val icon: ImageVector,
    val accent: Color,
    val description: String,
    val welcome: String,
    val steps: List<String>,
    val empty: String,
    val recent: String,
    val create: String
) {
    PRESENTATIONS(
        Icons.Default.Slideshow, Color(0xFF6A52C5),
        "Turn a lesson idea into editable slides and download a PowerPoint.",
        "Take a lesson from idea to slides",
        listOf("Describe the lesson and choose a theme.", "Generate slides, then edit the text and images.", "Download an editable PowerPoint file."),
        "No presentations yet", "Recent presentations", "Create AI"
    ),
    FLASHCARDS(
        Icons.Default.Layers, Color(0xFF136E78),
        "Create question-and-answer decks learners can flip and swipe through.",
        "Make revision easier to practice",
        listOf("Give your deck a title and write each question and answer.", "Flip through the deck to check it.", "Publish and share the study link with learners."),
        "No flashcard decks yet", "Recent decks", "Create deck"
    ),
    ASSIGNMENTS(
        Icons.AutoMirrored.Filled.Assignment, Color(0xFF3561AC),
        "Build a landing page, add activities, and review learner submissions.",
        "Build an assignment learners can follow",
        listOf("Start with a template or a blank assignment.", "Add activities and preview what learners will see.", "Publish and review submissions in one place."),
        "No assignments yet", "Recent assignments", "New assignment"
    ),
    MARKING(
        Icons.Default.EditNote, Color(0xFF347854),
        "Upload answer sheets, let AI draft marks, and review the feedback.",
        "Review handwritten answers on your phone",
        listOf("Upload the question paper and confirm the marking guide.", "Add answer sheets and match pages to learners.", "Review AI marks and feedback before you approve results."),
        "No exams yet", "Recent exams", "New exam"
    )
}

@HiltViewModel
internal class StudioLibraryViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    fun accountId() = auth.currentUserId()
}

internal fun showStudioIntro(listLoaded: Boolean, itemCount: Int, seen: Boolean) =
    listLoaded && itemCount == 0 && !seen

internal data class StudioIntroduction(val feature: StudioFeature, val onNext: () -> Unit)

@Composable
internal fun rememberStudioIntroduction(
    feature: StudioFeature,
    listLoaded: Boolean,
    itemCount: Int,
    revision: Int = 1
): StudioIntroduction? {
    val context = LocalContext.current
    val model: StudioLibraryViewModel = hiltViewModel()
    val account = model.accountId() ?: return null
    val key = "$account.${feature.name}" + if (revision > 1) ".$revision" else ""
    val prefs = remember(context) { context.getSharedPreferences("studio_intro_completed", Context.MODE_PRIVATE) }
    var completed by remember(key) { mutableStateOf(prefs.getBoolean(key, false)) }
    if (!showStudioIntro(listLoaded, itemCount, completed)) return null
    return StudioIntroduction(feature) {
        prefs.edit().putBoolean(key, true).apply()
        completed = true
    }
}

@Composable
internal fun StudioIntroContent(feature: StudioFeature) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = studioTint(feature)
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudioFeatureIcon(feature)
            Text(feature.welcome, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                fontFamily = PoppinsFamily)
            Text(feature.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text("How it works", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold)
    feature.steps.forEachIndexed { index, step ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = studioTint(feature), contentColor = studioAccent(feature)) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    Text((index + 1).toString(), fontWeight = FontWeight.SemiBold)
                }
            }
            Text(step, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
internal fun StudioLibrary(
    feature: StudioFeature,
    task: StudioTask,
    loaded: Boolean,
    itemCount: Int,
    onCreate: () -> Unit,
    onRefresh: () -> Unit,
    previewCount: Int,
    createEnabled: Boolean = true,
    preview: @Composable (Int) -> Unit,
    additionalAction: (@Composable () -> Unit)? = null,
    exampleTopSpacing: Dp = 0.dp,
    header: (@Composable () -> Unit)? = null,
    entries: @Composable ColumnScope.() -> Unit
) {
    if (header == null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioFeatureIcon(feature)
            Text(
                feature.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh, enabled = !task.busy) {
                Icon(Icons.Default.Refresh, "Refresh saved items")
            }
        }
    } else header()

    Button(
        onClick = onCreate,
        enabled = createEnabled && loaded && !task.busy,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(feature.create)
    }

    additionalAction?.invoke()

    if (loaded && itemCount == 0) {
        Text(feature.empty, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        StudioExamples(previewCount, headingModifier = Modifier.padding(top = exampleTopSpacing), preview = preview)
    } else if (loaded) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(feature.recent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(itemCount.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = entries)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun StudioExamples(
    count: Int,
    title: String = "Explore examples",
    itemLabel: String = "example",
    headingModifier: Modifier = Modifier,
    preview: @Composable (Int) -> Unit
) {
    if (count == 0) return
    val pager = rememberPagerState(pageCount = { count })
    val scope = rememberCoroutineScope()
    Text(title, modifier = headingModifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(end = if (count > 1) 24.dp else 0.dp),
        pageSpacing = 10.dp,
        verticalAlignment = Alignment.Top
    ) { page -> preview(page) }
    if (count > 1) Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        IconButton(enabled = pager.currentPage > 0, onClick = {
            scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
        }) { Icon(Icons.Default.KeyboardArrowLeft, "Previous $itemLabel") }
        repeat(count) { page ->
            val color by animateColorAsState(
                if (page == pager.currentPage) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                label = "Example indicator"
            )
            Box(Modifier.padding(horizontal = 3.dp).size(if (page == pager.currentPage) 8.dp else 6.dp)
                .clip(CircleShape).background(color))
        }
        IconButton(enabled = pager.currentPage < count - 1, onClick = {
            scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next $itemLabel") }
    }
}

@Composable
internal fun StudioExampleCard(
    feature: StudioFeature,
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = studioTint(feature),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun StudioFeatureIcon(feature: StudioFeature) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(studioTint(feature)),
        contentAlignment = Alignment.Center) {
        Icon(feature.icon, contentDescription = null, tint = studioAccent(feature), modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun studioTint(feature: StudioFeature): Color {
    return androidx.compose.ui.graphics.lerp(
        MaterialTheme.colorScheme.surface,
        studioAccent(feature),
        0.12f
    )
}

@Composable
private fun studioAccent(feature: StudioFeature): Color {
    return if (com.quizmaker.android.core.theme.LocalDarkTheme.current) {
        androidx.compose.ui.graphics.lerp(feature.accent, Color.White, 0.34f)
    } else feature.accent
}

internal data class StudioCardAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
internal fun StudioSavedCard(
    title: String,
    detail: String,
    updatedAt: String,
    actions: List<StudioCardAction>,
    enabled: Boolean,
    status: String? = null,
    supportingText: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onOpen: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val primaryActions = actions.filterNot(StudioCardAction::destructive).take(4)
    val moreActions = actions.filterNot { it in primaryActions }
    ListCard {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onOpen),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title.ifBlank { "Untitled" }, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                val date = formatShortDate(updatedAt)
                if (date.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, null, Modifier.size(14.dp), tint = TextSecondary)
                    Spacer(Modifier.width(6.dp))
                    Text(date, color = TextSecondary, fontSize = 13.sp)
                }
                if (!supportingText.isNullOrBlank()) {
                    Text(supportingText, color = TextSecondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            leading?.invoke()
        }
        if (detail.isNotBlank() || !status.isNullOrBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(detail, Modifier.weight(1f), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (!status.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(status, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        if (actions.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                primaryActions.forEach { action ->
                    ListCardAction(action.icon, action.label, enabled, onClick = action.onClick)
                }
                if (moreActions.isNotEmpty()) Box {
                    ListCardAction(Icons.Default.MoreVert, "More actions for $title", enabled) { expanded = true }
                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                        moreActions.forEach { action ->
                            val tint = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            DropdownMenuItem(
                                text = { Text(action.label, color = tint) },
                                leadingIcon = { Icon(action.icon, null, tint = tint) },
                                onClick = { expanded = false; action.onClick() },
                                enabled = enabled
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConfirmStudioAction(
    title: String,
    message: String,
    action: String,
    onDismiss: () -> Unit,
    warning: Boolean = true,
    onConfirm: () -> Unit
) {
    YunoAlertDialog(
        warning = warning,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            YunoAlertButton(onClick = onConfirm) { Text(action) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
