package com.quizmaker.android.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.quizmaker.android.repository.assignmentTasks
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import kotlinx.serialization.json.JsonObject

internal enum class AssignmentLandingField(val key: String, val label: String, val multiline: Boolean = false) {
    COVER("cover", "Cover image"),
    TITLE("title", "Title"),
    BRAND("brand", "Organization"),
    SUBJECT("subject", "Subject"),
    LEVEL("level", "Class or level"),
    MINUTES("minutes", "Estimated minutes"),
    DESCRIPTION("description", "Overview", true),
    OBJECTIVES("objectives", "Learning objectives", true),
    INSTRUCTIONS("instructions", "Instructions", true),
    PREREQUISITES("prerequisites", "Prerequisites", true)
}

private val htmlTags = Regex("""</?[a-zA-Z][^>]*>""")

@Composable
private fun AssignmentPreviewText(value: String, style: androidx.compose.ui.text.TextStyle) {
    val text = remember(value) {
        if (htmlTags.containsMatchIn(value)) {
            // Use the text and formatting spans only. The learner links open in the shared assignment.
            val parsed = AnnotatedString.fromHtml(value)
            AnnotatedString(parsed.text, parsed.spanStyles)
        } else AnnotatedString(value)
    }
    Text(text, style = style)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssignmentLandingPreview(document: JsonObject, onEdit: ((AssignmentLandingField) -> Unit)? = null) {
    val color = document.text("color").ifBlank { "4338CA" }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column {
            val cover = document.text("cover")
            val editCover = onEdit?.let { edit -> { edit(AssignmentLandingField.COVER) } }
            BoxWithConstraints {
                val split = document.text("layout") == "split" && maxWidth >= 320.dp && (cover.isNotBlank() || editCover != null)
                val hero: @Composable () -> Unit = {
                    if (cover.isNotBlank()) {
                        AsyncImage(assignmentImage(cover), "Assignment cover",
                            Modifier.fillMaxWidth().aspectRatio(if (split) 0.85f else 2.05f).then(editableField("Edit cover image", editCover)),
                            contentScale = ContentScale.Crop)
                    } else if (editCover != null) {
                        Surface(
                            Modifier.fillMaxWidth().height(124.dp).then(editableField("Add cover image", editCover)),
                            color = studioTint(StudioFeature.ASSIGNMENTS)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                                Icon(Icons.Default.Image, null)
                                Text("Add cover image", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                val content: @Composable () -> Unit = {
                    Column {
                        Box(Modifier.fillMaxWidth().height(4.dp).background(hex(color)))
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val organization = document.text("brand")
                            if (organization.isNotBlank() || onEdit != null) LandingFieldText(AssignmentLandingField.BRAND,
                                organization, onEdit) { value -> Text(value, style = MaterialTheme.typography.labelLarge) }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf(AssignmentLandingField.SUBJECT, AssignmentLandingField.LEVEL, AssignmentLandingField.MINUTES).forEach { field ->
                                    val value = document.text(field.key)
                                    val display = if (field == AssignmentLandingField.MINUTES && value.toIntOrNull()?.let { it > 0 } == true)
                                        "$value min" else if (field == AssignmentLandingField.MINUTES) "" else value
                                    if (display.isNotBlank() || onEdit != null) {
                                        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                            LandingFieldText(field, display, onEdit) { text ->
                                                Text(text, Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                    style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                            LandingFieldText(AssignmentLandingField.TITLE, document.text("title").ifBlank { "Untitled assignment" }, onEdit) { value ->
                                Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                                    fontFamily = if (document.text("font") == "serif") FontFamily.Serif else null)
                            }
                            val overview = document.text("description")
                            if (overview.isNotBlank() || onEdit != null) LandingFieldText(AssignmentLandingField.DESCRIPTION,
                                overview, onEdit) { value -> AssignmentPreviewText(value, MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
                if (split) Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(.64f)) { content() }
                    Box(Modifier.weight(.36f).padding(end = 12.dp)) { hero() }
                } else Column { hero(); content() }
            }
            val details = listOf(AssignmentLandingField.OBJECTIVES, AssignmentLandingField.INSTRUCTIONS, AssignmentLandingField.PREREQUISITES)
                .filter { onEdit != null || document.text(it.key).isNotBlank() }
            if (details.isNotEmpty()) {
                HorizontalDivider()
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    details.forEach { field ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(field.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            LandingFieldText(field, document.text(field.key), onEdit) { value ->
                                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandingFieldText(
    field: AssignmentLandingField,
    value: String,
    onEdit: ((AssignmentLandingField) -> Unit)?,
    render: @Composable (String) -> Unit
) {
    val edit = onEdit?.let { callback -> { callback(field) } }
    Row(
        modifier = editableField("Edit ${field.label.lowercase()}", edit),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (edit == null) render(value) else {
            Box(Modifier.weight(1f, fill = false).padding(vertical = 3.dp)) {
                if (value.isBlank() && field.multiline) Text("Add ${field.label.lowercase()}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                else render(value.ifBlank { field.label })
            }
            Icon(Icons.Default.Edit, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun editableField(label: String, edit: (() -> Unit)?): Modifier =
    if (edit == null) Modifier else Modifier.clickable(onClickLabel = label, onClick = edit)

@Composable
internal fun AssignmentSectionHeader(section: JsonObject, edit: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).then(editableField("Edit section title", edit)).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(section.text("title").ifBlank { "Untitled section" }, Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (section.flag("optional")) Text("Optional", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (edit != null) Icon(Icons.Default.Edit, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun AssignmentVisualBlock(
    block: JsonObject,
    labels: JsonObject,
    dropTarget: Boolean = false,
    edit: (() -> Unit)? = null,
    dragHandle: (@Composable () -> Unit)? = null
) {
    val type = block.text("type")
    val title = block.text("title")
    val label = labels.text(type).ifBlank { "Block" }
    val heading = when (assignmentTextSize(block)) {
        AssignmentTextSize.SMALL -> MaterialTheme.typography.titleSmall
        AssignmentTextSize.STANDARD -> MaterialTheme.typography.titleMedium
        AssignmentTextSize.LARGE -> MaterialTheme.typography.titleLarge
    }
    val bodyStyle = when (assignmentTextSize(block)) {
        AssignmentTextSize.SMALL -> MaterialTheme.typography.bodySmall
        AssignmentTextSize.STANDARD -> MaterialTheme.typography.bodyMedium
        AssignmentTextSize.LARGE -> MaterialTheme.typography.bodyLarge
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.fillMaxWidth(assignmentWidth(block).fraction),
            shape = RoundedCornerShape(16.dp),
            color = if (dropTarget) studioTint(StudioFeature.ASSIGNMENTS) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (dropTarget) 2.dp else 1.dp,
                if (dropTarget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row {
                Column(
                    Modifier.weight(1f).then(editableField("Edit ${title.ifBlank { label }}", edit)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (edit != null || block.number("marks") > 0) {
                        val marks = block.text("marks")
                        Text(if (block.number("marks") > 0) "$label · $marks marks" else label, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    if (type == "divider") HorizontalDivider()
                    if (title.isNotBlank() || (edit == null && (type in assignmentTasks || block.items("questions").isNotEmpty()))) {
                        Text(title.ifBlank { label }, style = heading, fontWeight = FontWeight.SemiBold)
                    }
                    if (type == "image" && block.text("url").isNotBlank()) AsyncImage(assignmentImage(block.text("url")),
                        title.ifBlank { "Assignment image" }, Modifier.fillMaxWidth().aspectRatio(2f), contentScale = ContentScale.Fit)
                    val content = block.text("body")
                    if (content.isNotBlank()) AssignmentPreviewText(content, bodyStyle)
                    if (type in assignmentTasks && type != "checklist") Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(when (type) {
                            "file", "audio" -> "Learner attachment"
                            "url", "videoLink" -> "Learner link"
                            else -> "Learner response"
                        }, Modifier.padding(9.dp), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (edit != null || dragHandle != null) Column {
                    if (edit != null) {
                        Box(Modifier.size(40.dp).then(editableField("Edit block", edit)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Edit, "Edit block", Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    dragHandle?.invoke()
                }
            }
        }
    }
}
