package com.quizmaker.android.ui.studio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MarkingFileCard(
    file: JsonObject,
    enabled: Boolean,
    allowChanges: Boolean,
    onPreview: () -> Unit,
    onAction: (String) -> Unit
) {
    val status = file.text("status")
    MarkingPanel {
        Text(file.text("name"), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            if (status == "processing" || status == "queued") "Processing file" else markingStatus(status),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary
        )
        if (status == "failed") Text(file.text("error"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (status == "ready") TextButton(enabled = enabled, onClick = onPreview) { Text("Preview file") }
            if (allowChanges && status == "failed") TextButton(enabled = enabled, onClick = { onAction("retryFile") }) { Text("Retry") }
            if (allowChanges && status in setOf("failed", "uploading")) TextButton(enabled = enabled, onClick = { onAction("discard") }) {
                Text("Remove file")
            }
        }
    }
}

@Composable
internal fun MarkingQuestionCard(
    question: JsonObject,
    active: Boolean,
    onOpen: () -> Unit,
    handle: (@Composable () -> Unit)?
) {
    val number = question.text("number")
    MarkingPanel(active = active) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.weight(1f).clickable(onClickLabel = "Open question $number", onClick = onOpen).padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MarkingLabeledValue("Question $number", question.text("maxMarks").takeIf(String::isNotBlank)?.let {
                    "${question.number("maxMarks").asMarks()} marks"
                } ?: "Enter marks")
                Text(question.text("text").ifBlank { "Add question text" }, style = MaterialTheme.typography.bodyLarge,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            handle?.invoke()
        }
    }
}

@Composable
internal fun MarkingQuestionSheet(
    question: JsonObject,
    editable: Boolean,
    onDismiss: () -> Unit,
    onSave: (JsonObject) -> Unit,
    onDelete: () -> Unit
) {
    val key = question.text("id")
    var number by remember(key) { mutableStateOf(question.text("number")) }
    var text by remember(key) { mutableStateOf(question.text("text")) }
    var maximum by remember(key) { mutableStateOf(question.text("maxMarks")) }
    var answer by remember(key) { mutableStateOf(question.text("expected")) }
    var instructions by remember(key) { mutableStateOf(question.text("instructions")) }
    val marks = maximum.toDoubleOrNull()?.takeIf { it in 0.0..100_000.0 }
    StudioEditorSheet(if (editable) "Edit question" else "Question $number", onDismiss) {
        if (editable) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkingField("Question number", number, true, Modifier.weight(1f)) { number = it.take(80) }
                MarkingField("Max marks", maximum, true, Modifier.weight(1f), keyboardType = KeyboardType.Decimal) {
                    maximum = it.take(16)
                }
            }
            MarkingField("Question text", text, true, lines = 2) { text = it.take(6000) }
            MarkingField("Expected answer", answer, true, lines = 2) { answer = it.take(4000) }
            MarkingField("Marking instructions", instructions, true, lines = 2) { instructions = it.take(4000) }
            MarkingDockAction("Done", number.isNotBlank() && text.isNotBlank() && marks != null) {
                if (marks != null) onSave(question.with("number", number.trim()).with("text", text.trim())
                    .with("maxMarks", marks).with("expected", answer.trim()).with("instructions", instructions.trim()))
            }
            StudioEditorAction("Remove question", Icons.Default.DeleteOutline, true, onClick = onDelete)
        } else {
            MarkingLabeledValue("Maximum marks", question.number("maxMarks").asMarks())
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (answer.isNotBlank()) { Text("Expected answer", fontWeight = FontWeight.SemiBold); Text(answer) }
            if (instructions.isNotBlank()) { Text("Marking instructions", fontWeight = FontWeight.SemiBold); Text(instructions) }
        }
    }
}

@Composable
internal fun MarkingMappingCard(row: JsonObject, onOpen: () -> Unit) {
    MarkingPanel(Modifier.clickable(onClickLabel = "Edit learner mapping", onClick = onOpen)) {
        MarkingLabeledValue(row.text("name").ifBlank { "Unnamed learner" }, "Pages ${row.text("pageStart")}–${row.text("pageEnd")}")
        val detail = listOf(row.text("studentId"), row.text("email")).filter(String::isNotBlank).joinToString(" · ")
        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MarkingMappingSheet(
    file: JsonObject,
    row: JsonObject,
    fileRows: List<JsonObject>,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onChange: (List<JsonObject>) -> Unit
) {
    val key = row.text("key")
    val fileId = file.text("id")
    var name by remember(key) { mutableStateOf(row.text("name")) }
    var studentId by remember(key) { mutableStateOf(row.text("studentId")) }
    var email by remember(key) { mutableStateOf(row.text("email")) }
    var start by remember(key) { mutableStateOf(row.text("pageStart")) }
    var end by remember(key) { mutableStateOf(row.text("pageEnd")) }
    val max = file.number("pages").toInt()
    val first = start.toIntOrNull() ?: 0
    val last = end.toIntOrNull() ?: 0
    val valid = first in 1..max && last in first..max
    val sorted = fileRows.sortedBy { it.number("pageStart") }
    val after = sorted.getOrNull(sorted.indexOf(row) + 1)?.takeIf { it.number("pageStart").toInt() == last + 1 }
    fun changes(finish: Int) = row.with("name", name.trim()).with("studentId", studentId.trim()).with("email", email.trim())
        .with("pageStart", first).with("pageEnd", finish)
    fun replace(edited: JsonObject) = fileRows.map { if (it.text("key") == key) edited else it }

    StudioEditorSheet("Edit learner mapping", onDismiss) {
        Text("${file.text("name")} · $max pages", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MarkingField("Learner name", name, enabled) { name = it.take(200) }
        MarkingField("Student ID / Roll number", studentId, enabled) { studentId = it.take(150) }
        MarkingField("Learner email", email, enabled, keyboardType = KeyboardType.Email) { email = it.take(254) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MarkingField("First page", start, enabled, Modifier.weight(1f), keyboardType = KeyboardType.Number) { start = it.take(6) }
            MarkingField("Last page", end, enabled, Modifier.weight(1f), keyboardType = KeyboardType.Number) { end = it.take(6) }
        }
        if (!valid) Text("Choose a range within pages 1–$max.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        MarkingDockAction("Done", enabled && valid) { onChange(replace(changes(last))) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = enabled && valid && last > first, onClick = {
                val middle = (first + last) / 2
                onChange(replace(changes(middle)) + markingMappingRow(fileId, middle + 1, last))
            }) { Text("Split range") }
            if (after != null) TextButton(enabled = enabled && valid, onClick = {
                onChange(replace(changes(after.number("pageEnd").toInt())).filterNot { it.text("key") == after.text("key") })
            }) { Text("Merge next") }
            TextButton(enabled = enabled, onClick = { onChange(fileRows.filterNot { it.text("key") == key }) }) { Text("Remove learner") }
        }
    }
}

@Composable
internal fun MarkingLearnerCard(
    learner: JsonObject,
    maximum: Double,
    enabled: Boolean,
    selected: Boolean,
    onSelect: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onRetry: () -> Unit
) {
    val name = learner.text("name").ifBlank { "Learner" }
    val status = learner.text("status")
    val canOpen = status in markingResultStatuses
    val content = if (canOpen) Modifier.clickable(enabled = enabled, onClickLabel = "View result for $name", onClick = onOpen) else Modifier
    MarkingPanel(content, active = selected) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val detail = listOf(learner.text("student_id"), learner.text("email")).filter(String::isNotBlank).joinToString(" · ")
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(markingStatus(status), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (status == "review") Checkbox(selected, onSelect, enabled = enabled,
                modifier = Modifier.semantics { contentDescription = "Select $name for approval" })
        }
        val score = learner.number("marks")
        if (learner.text("marks").isNotBlank()) MarkingLabeledValue("Score",
            "${score.asMarks()} / ${maximum.asMarks()} · ${(if (maximum > 0) score * 100 / maximum else 0.0).asMarks()}%")
        if (status == "failed") {
            Text(learner.text("error").ifBlank { "Evaluation failed." }, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = enabled, onClick = onRetry) { Text("Retry") }
        } else if (canOpen) TextButton(enabled = enabled, onClick = onOpen) { Text("View result") }
    }
}
