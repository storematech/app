package com.quizmaker.android.ui.studio

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quizmaker.android.repository.MarkingWorkspaceData
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

private enum class ReviewTab(val label: String, val icon: ImageVector) {
    SHEET("Sheet", Icons.Default.PictureAsPdf),
    ANNOTATE("Annotate", Icons.Default.Edit),
    FEEDBACK("Feedback", Icons.Default.Assessment),
    FILE("File", Icons.Default.FolderOpen)
}

private enum class MarkTool(val kind: String, val label: String, val icon: ImageVector) {
    CORRECT("correct", "Correct", Icons.Default.Check),
    WRONG("wrong", "Wrong", Icons.Default.Close),
    PARTIAL("partial", "Partial", Icons.Default.Remove),
    NOTE("note", "Note", Icons.Default.StickyNote2)
}

@Composable
internal fun MarkingResultWorkspace(
    examId: String,
    result: JsonObject,
    questions: List<JsonObject>,
    maximum: Double,
    api: MarkingWorkspaceData,
    task: StudioTask,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val learner = result.text("id")
    val name = result.text("name").ifBlank { "Learner" }
    val first = result.number("page_start").toInt().coerceAtLeast(1)
    val last = result.number("page_end").toInt().coerceAtLeast(first)
    var page by remember(learner) { mutableIntStateOf(first) }
    var bytes by remember(learner) { mutableStateOf<ByteArray?>(null) }
    var bitmap by remember(learner) { mutableStateOf<Bitmap?>(null) }
    var loadingPdf by remember(learner) { mutableStateOf(true) }
    var loadingPage by remember(learner) { mutableStateOf(false) }
    var pdfRetry by remember(learner) { mutableIntStateOf(0) }
    var annotationRetry by remember(learner) { mutableIntStateOf(0) }
    var annotationError by remember(learner) { mutableStateOf<String?>(null) }
    var marks by remember(learner) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var savedMarks by remember(learner) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var revision by remember(learner) { mutableIntStateOf(0) }
    var annotationsLoaded by remember(learner) { mutableStateOf(false) }
    var edits by remember(learner) { mutableStateOf(result.items("result")) }
    var savedEdits by remember(learner) { mutableStateOf(result.items("result")) }
    var resultRevision by remember(learner) { mutableIntStateOf(result.number("result_revision").toInt()) }
    var canEdit by remember(learner) { mutableStateOf(result.text("status") == "review") }
    var tab by remember(learner) { mutableStateOf(ReviewTab.SHEET) }
    var tool by remember(learner) { mutableStateOf<MarkTool?>(null) }
    var note by remember(learner) { mutableStateOf("") }
    var chooseTool by remember(learner) { mutableStateOf(false) }
    var fileMenu by remember(learner) { mutableStateOf(false) }
    var fullScreen by remember(learner) { mutableStateOf(false) }
    var openMark by remember(learner) { mutableStateOf<String?>(null) }
    var openFeedback by remember(learner) { mutableStateOf<String?>(null) }
    var exitConfirmation by remember(learner) { mutableStateOf(false) }
    var notice by remember(learner) { mutableStateOf<String?>(null) }
    val enabled = !task.busy

    LaunchedEffect(learner, pdfRetry) {
        loadingPdf = true
        try {
            bytes = api.file(examId, result.text("file_id"))
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            bytes = null
        } finally { loadingPdf = false }
    }
    LaunchedEffect(learner, annotationRetry) {
        annotationError = null
        try {
            val annotations = api.request("readAnnotations", examId, fields("id" to learner))
            marks = annotations.items("marks")
            savedMarks = marks
            revision = annotations.number("revision").toInt()
            annotationsLoaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            annotationError = "Couldn’t load saved annotations."
        }
    }
    LaunchedEffect(bytes, page) {
        val current = bytes ?: return@LaunchedEffect
        bitmap = null
        loadingPage = true
        try {
            bitmap = withContext(Dispatchers.IO) { renderPdfPage(context, current, page) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            bitmap = null
        } finally { loadingPage = false }
    }

    val total = edits.sumOf { it.number("mark") }
    val current = bytes
    val export = rememberStudioExport("application/pdf", task) { output ->
        if (current != null) exportMarkedPdf(context, current, first, last, marks, name, total, maximum, output)
    }
    fun saveFeedback(approve: Boolean) = task.run {
        val payload = edits.map { row ->
            fields("questionId" to row.text("questionId"), "feedback" to row.text("feedback")).with("mark", row.number("mark"))
        }
        api.request("saveResult", examId, fields("id" to learner).with("revision", resultRevision)
            .with("approve", approve).with("edits", JsonArray(payload)))
        resultRevision++
        savedEdits = edits
        if (approve) canEdit = false
        notice = if (approve) "Result approved" else "Marks and feedback saved"
    }
    fun saveAnnotations() = task.run {
        val saved = api.request("saveAnnotations", examId, fields("id" to learner).with("revision", revision).with("marks", JsonArray(marks)))
        marks = saved.items("marks")
        savedMarks = marks
        revision = saved.number("revision").toInt()
        notice = "Annotations saved"
    }
    fun back() {
        if (!enabled) return
        if (marks != savedMarks || edits != savedEdits) exitConfirmation = true else onBack()
    }
    BackHandler { back() }

    val pageMarks = marks.filter { it.number("page").toInt() == page }
    MarkingScaffold(
        title = name,
        subtitle = "${total.asMarks()} / ${maximum.asMarks()} marks${if (canEdit) "" else " · Approved"}",
        task = task,
        onBack = ::back,
        notice = notice,
        actions = {
            IconButton(enabled = bitmap != null && enabled, onClick = { fullScreen = true }) {
                Icon(Icons.Default.Fullscreen, "Full-screen answer sheet")
            }
        },
        bottom = {
            Column {
                if (tab == ReviewTab.FEEDBACK && canEdit) {
                    MarkingDockAction("Save marks", enabled && edits.isNotEmpty() && edits != savedEdits) { saveFeedback(false) }
                } else if (tab == ReviewTab.ANNOTATE) {
                    MarkingDockAction("Save annotations", enabled && annotationsLoaded && marks != savedMarks, ::saveAnnotations)
                }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ReviewTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = item == tab || item == ReviewTab.FILE && fileMenu,
                            enabled = enabled && (item != ReviewTab.ANNOTATE || annotationsLoaded),
                            onClick = {
                                when (item) {
                                    ReviewTab.SHEET -> { tab = item; tool = null }
                                    ReviewTab.ANNOTATE -> { tab = item; chooseTool = true }
                                    ReviewTab.FEEDBACK -> tab = item
                                    ReviewTab.FILE -> fileMenu = true
                                }
                            },
                            icon = { Icon(item.icon, null) },
                            label = { Text(item.label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) {
        if (tab == ReviewTab.FEEDBACK) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { MarkingHeading("Question feedback", if (canEdit) "Tap a question to review its marks and feedback." else "Approved result") }
                items(edits, key = { it.text("questionId") }) { row ->
                    val question = questions.find { it.text("id") == row.text("questionId") }
                    MarkingPanel(Modifier.clickable(enabled = enabled, onClickLabel = "Review question ${question?.text("number").orEmpty()}") {
                        openFeedback = row.text("questionId")
                    }) {
                        MarkingLabeledValue("Question ${question?.text("number").orEmpty()}",
                            "${row.number("mark").asMarks()} / ${(question?.number("maxMarks") ?: maximum).asMarks()}")
                        if (question != null) Text(question.text("text"), style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (row.text("confidence") in setOf("uncertain", "missing", "unreadable")) Text(
                            row.text("confidence").replaceFirstChar(Char::uppercase),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                        if (row.text("feedback").isNotBlank()) Text(row.text("feedback"), style = MaterialTheme.typography.bodySmall,
                            maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else {
            val selectedTool = tool
            val annotating = tab == ReviewTab.ANNOTATE && enabled && annotationsLoaded
            MarkingPageView(
                bitmap,
                "Answer sheet page $page",
                Modifier.weight(1f).padding(horizontal = 12.dp),
                pageMarks,
                loading = loadingPdf || loadingPage,
                gestures = if (annotating) MarkingPageGestures(
                    onPlace = { x, y ->
                        if (selectedTool == null) chooseTool = true
                        else if (marks.size >= 200) notice = "This answer sheet already has 200 annotations."
                        else marks = marks + fields("id" to studioId(), "kind" to selectedTool.kind,
                            "text" to if (selectedTool == MarkTool.NOTE) note.trim() else "")
                            .with("page", page).with("x", x).with("y", y)
                    },
                    onSelect = { mark -> openMark = mark.text("id") },
                    onMove = { markId, x, y -> marks = marks.map { if (it.text("id") == markId) it.with("x", x).with("y", y) else it } }
                ) else null
            )
            if (!loadingPdf && !loadingPage && bitmap == null) TextButton(onClick = { pdfRetry++ }) { Text("Retry PDF preview") }
            annotationError?.let { error ->
                Text(error, Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { annotationRetry++ }) { Text("Retry annotations") }
            }
            if (tab == ReviewTab.ANNOTATE) {
                Text(if (selectedTool == null) "Choose an annotation to mark this page."
                else "${selectedTool.label} selected · Tap to place, drag to move", Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            MarkingPageControls(page, first, last) { page = it }
        }
    }

    if (chooseTool) StudioEditorSheet("Annotation tools", { chooseTool = false }) {
        MarkTool.entries.filterNot { it == MarkTool.NOTE }.forEach { item ->
            StudioEditorAction(item.label, item.icon, enabled) { tool = item; chooseTool = false }
        }
        var text by remember { mutableStateOf(note) }
        MarkingField("Short note", text, enabled, lines = 2) { text = it.take(240) }
        StudioEditorAction("Place note", MarkTool.NOTE.icon, enabled && text.isNotBlank()) {
            note = text.trim()
            tool = MarkTool.NOTE
            chooseTool = false
        }
    }
    if (fileMenu) StudioEditorSheet("Save and export", { fileMenu = false }) {
        StudioEditorAction("Save annotations", Icons.Default.Save, enabled && annotationsLoaded && marks != savedMarks) {
            fileMenu = false
            saveAnnotations()
        }
        StudioEditorAction("Download marked PDF", Icons.Default.Download, enabled && current != null && annotationsLoaded,
            description = "Includes the score and annotations") {
            fileMenu = false
            export("Marked $name.pdf")
        }
        if (canEdit) {
            StudioEditorAction("Save marks", Icons.Default.Save, enabled && edits.isNotEmpty() && edits != savedEdits) {
                fileMenu = false
                saveFeedback(false)
            }
            StudioEditorAction("Save and approve", Icons.Default.Check, enabled && edits.isNotEmpty()) {
                fileMenu = false
                saveFeedback(true)
            }
        }
    }
    openMark?.let { markId ->
        val mark = marks.find { it.text("id") == markId }
        if (mark != null) StudioEditorSheet("Page annotation", { openMark = null }) {
            val kind = MarkTool.entries.firstOrNull { it.kind == mark.text("kind") }
            if (kind == MarkTool.NOTE) {
                var updated by remember(markId) { mutableStateOf(mark.text("text")) }
                MarkingField("Note", updated, enabled, lines = 2) { updated = it.take(240) }
                MarkingDockAction("Done", enabled && updated.isNotBlank()) {
                    marks = marks.map { if (it.text("id") == markId) it.with("text", updated.trim()) else it }
                    openMark = null
                }
            } else Text(kind?.label.orEmpty())
            StudioEditorAction("Remove annotation", Icons.Default.DeleteOutline, enabled) {
                marks = marks.filterNot { it.text("id") == markId }
                openMark = null
            }
        }
    }
    openFeedback?.let { questionId ->
        val row = edits.find { it.text("questionId") == questionId }
        val question = questions.find { it.text("id") == questionId }
        if (row != null) MarkingFeedbackSheet(row, question, question?.number("maxMarks") ?: maximum, canEdit && enabled,
            onDismiss = { openFeedback = null }, onSet = { updated ->
                edits = edits.map { if (it.text("questionId") == questionId) updated else it }
                openFeedback = null
            })
    }
    if (fullScreen) MarkingFullSheetPreview(bitmap, page, first, last, pageMarks, loadingPdf || loadingPage,
        onPage = { page = it }, onDismiss = { fullScreen = false })
    if (exitConfirmation) ConfirmStudioAction("Discard review changes?", "Save marks and annotations before leaving to keep your changes.",
        "Discard changes", onDismiss = { exitConfirmation = false }) { exitConfirmation = false; onBack() }
}

@Composable
private fun MarkingFeedbackSheet(row: JsonObject, question: JsonObject?, maximum: Double, editable: Boolean, onDismiss: () -> Unit,
    onSet: (JsonObject) -> Unit) {
    var score by remember(row.text("questionId")) { mutableStateOf(row.text("mark")) }
    var feedback by remember(row.text("questionId")) { mutableStateOf(row.text("feedback")) }
    val validScore = score.toDoubleOrNull()?.takeIf { it in 0.0..maximum }
    StudioEditorSheet("Question ${question?.text("number").orEmpty()} feedback", onDismiss) {
        question?.let { Text(it.text("text"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
        if (row.text("answerText").isNotBlank()) {
            Text("Learner’s answer", style = MaterialTheme.typography.titleSmall)
            Text(row.text("answerText"))
        }
        if (editable) {
            MarkingField("Awarded marks (max ${maximum.asMarks()})", score, true, keyboardType = KeyboardType.Decimal) { score = it.take(16) }
            MarkingField("Feedback", feedback, true, lines = 3) { feedback = it.take(6000) }
            MarkingDockAction("Done", validScore != null) {
                if (validScore != null) onSet(row.with("mark", validScore).with("feedback", feedback.trim()))
            }
        } else {
            MarkingLabeledValue("Awarded marks", "${row.number("mark").asMarks()} / ${maximum.asMarks()}")
            if (feedback.isNotBlank()) Text(feedback)
        }
    }
}
