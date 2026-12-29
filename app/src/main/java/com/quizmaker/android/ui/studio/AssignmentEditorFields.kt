package com.quizmaker.android.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quizmaker.android.repository.assignmentLinks
import com.quizmaker.android.repository.assignmentSources
import com.quizmaker.android.repository.assignmentTasks
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonObject

@Composable
internal fun AssignmentEditorDone(enabled: Boolean, onDone: () -> Unit) {
    Button(onClick = onDone, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp)) { Text("Done") }
}

@Composable
internal fun AssignmentLandingFieldEditor(
    document: JsonObject,
    field: AssignmentLandingField,
    enabled: Boolean,
    update: (JsonObject) -> Unit,
    onUpload: () -> Unit,
    onDone: () -> Unit
) {
    when (field) {
        AssignmentLandingField.COVER -> {
            StudioEditorAction("Upload cover image", Icons.Default.Image, enabled, onClick = onUpload)
            AssignmentInput("Image URL", document.text("cover"), enabled, keyboardType = KeyboardType.Uri) {
                update(document.with("cover", it.take(2048)))
            }
            if (document.text("cover").isNotBlank()) StudioEditorAction("Remove cover image", Icons.Default.DeleteOutline, enabled) {
                update(document.with("cover", ""))
            }
        }
        AssignmentLandingField.MINUTES -> AssignmentInput(field.label, document.text(field.key), enabled, keyboardType = KeyboardType.Number) {
            update(document.with(field.key, it.toIntOrNull()?.coerceIn(0, 1440) ?: 0))
        }
        else -> AssignmentInput(field.label, document.text(field.key), enabled, multiline = field.multiline) {
            update(document.with(field.key, it.take(if (field == AssignmentLandingField.TITLE) 150 else 6000)))
        }
    }
    AssignmentEditorDone(enabled, onDone)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssignmentLandingDesign(document: JsonObject, enabled: Boolean, update: (JsonObject) -> Unit) {
    Text("Cover layout", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("banner" to "Banner", "split" to "Split").forEach { (value, label) ->
            FilterChip(document.text("layout") == value, { update(document.with("layout", value)) }, { Text(label) }, enabled = enabled)
        }
    }
    Text("Title font", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("sans" to "Sans serif", "serif" to "Serif").forEach { (value, label) ->
            FilterChip(document.text("font") == value, { update(document.with("font", value)) }, { Text(label) }, enabled = enabled)
        }
    }
    AssignmentLandingPreview(document)
}

@Composable
internal fun AssignmentSectionFields(section: JsonObject, enabled: Boolean, update: (JsonObject) -> Unit) {
    AssignmentInput("Section title", section.text("title"), enabled) { update(section.with("title", it.take(150))) }
    AssignmentToggle("Optional section", section.flag("optional"), enabled) { update(section.with("optional", it)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssignmentBlockFields(
    block: JsonObject,
    enabled: Boolean,
    task: StudioTask,
    findChoices: suspend (String) -> List<Pair<String, String>>,
    onUpload: () -> Unit,
    update: ((JsonObject) -> JsonObject) -> Unit
) {
    val type = block.text("type")
    fun set(key: String, value: String) = update { it.with(key, value) }
    fun appearance(key: String, value: String) = update { it.with("appearance", it.child("appearance").with(key, value)) }
    if (type != "divider") {
        AssignmentInput("Block title", block.text("title"), enabled) { set("title", it.take(150)) }
        if (type != "heading" && type != "subheading") {
            AssignmentInput("Content or directions", block.text("body"), enabled, multiline = true) { set("body", it.take(16_000)) }
        }
        if (type in assignmentLinks) {
            AssignmentInput("Resource URL", block.text("url"), enabled, keyboardType = KeyboardType.Uri) { set("url", it.take(2048)) }
            if (type == "image") {
                StudioEditorAction("Upload image", Icons.Default.Image, enabled, onClick = onUpload)
                if (block.text("url").isNotBlank()) StudioEditorAction("Remove image", Icons.Default.DeleteOutline, enabled) { set("url", "") }
            }
        }
        if (type in assignmentSources) {
            var choices by remember(block.text("id")) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
            LaunchedEffect(block.text("id")) { task.run { choices = findChoices(type) } }
            StudioSelect("Source", block.text("ref"), choices, enabled && choices.isNotEmpty()) { set("ref", it) }
        }
        if (type in assignmentTasks || type == "question") {
            AssignmentInput("Marks", block.text("marks"), enabled, keyboardType = KeyboardType.Decimal) {
                update { entry -> entry.with("marks", it.toDoubleOrNull()?.coerceIn(0.0, 1000.0) ?: 0.0) }
            }
            AssignmentInput("Rubric", block.text("rubric"), enabled, multiline = true) { set("rubric", it.take(6000)) }
            AssignmentInput("Model answer", block.text("modelAnswer"), enabled, multiline = true) { set("modelAnswer", it.take(6000)) }
            AssignmentToggle("Required", block.flag("required"), enabled) { value -> update { it.with("required", value) } }
        }
    }
    Text("Block width", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssignmentWidth.entries.forEach { width ->
            FilterChip(assignmentWidth(block) == width, { appearance("width", width.value) }, { Text(width.label) }, enabled = enabled)
        }
    }
    if (type != "divider") {
        Text("Text size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssignmentTextSize.entries.forEach { size ->
                FilterChip(assignmentTextSize(block) == size, { appearance("textSize", size.value) }, { Text(size.label) }, enabled = enabled)
            }
        }
    }
}

@Composable
private fun AssignmentInput(
    label: String,
    value: String,
    enabled: Boolean,
    multiline: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit
) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), enabled = enabled, label = { Text(label) },
        shape = RoundedCornerShape(14.dp), singleLine = !multiline, minLines = if (multiline) 3 else 1,
        maxLines = if (multiline) 7 else 1, keyboardOptions = KeyboardOptions(keyboardType = keyboardType))
}
@Composable
private fun AssignmentToggle(title: String, checked: Boolean, enabled: Boolean = true, update: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f))
        Switch(checked, update, enabled = enabled)
    }
}

@Composable
internal fun AssignmentSettings(settings: JsonObject, findChoices: suspend (String) -> List<Pair<String, String>>, task: StudioTask, update: (JsonObject) -> Unit) {
    val access = settings.text("access")
    StudioSelect("Access", access, listOf("public", "verified", "password", "selected", "group", "class", "institution", "invite")
        .map { it to it.replaceFirstChar(Char::uppercase) }) { update(settings.with("access", it)) }
    if (access == "password") StudioField("Access password", settings.text("passcode"), { update(settings.with("passcode", it)) })
    if (access == "selected" || access == "invite") StudioField("Learner email addresses", settings.text("emails"), { update(settings.with("emails", it)) }, 2)
    if (access == "group" || access == "class") {
        var choices by remember(access) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
        LaunchedEffect(access) { task.run { choices = findChoices(access) } }
        StudioSelect("Audience", settings.text("group"), choices) { update(settings.with("group", it)) }
    }
    listOf("start" to "Opening time (ISO 8601)", "deadline" to "Deadline (ISO 8601)", "evaluateBy" to "Grading deadline (ISO 8601)").forEach { (key, label) ->
        StudioField(label, settings.text(key), { update(settings.with(key, it)) })
    }
    listOf("timed" to "Time limit (minutes)", "attempts" to "Attempts", "pass" to "Passing score (%)").forEach { (key, label) ->
        StudioField(label, settings.text(key), { update(settings.with(key, it.toIntOrNull() ?: 0)) })
    }
    StudioSelect("Feedback", settings.text("feedback"), listOf("after-submit" to "After submission", "after-grading" to "After grading", "hidden" to "Hidden")) { update(settings.with("feedback", it)) }
    listOf("late" to "Allow late submissions", "sequential" to "Sequential sections", "pause" to "Allow pausing", "immediate" to "Show immediate results",
        "shuffleQuestions" to "Shuffle questions", "shuffleOptions" to "Shuffle options", "penalty" to "Negative marking", "certificate" to "Issue certificates")
        .forEach { (key, label) -> AssignmentToggle(label, settings.flag(key)) { update(settings.with(key, it)) } }
}

