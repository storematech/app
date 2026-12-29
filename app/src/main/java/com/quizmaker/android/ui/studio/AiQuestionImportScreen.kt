package com.quizmaker.android.ui.studio

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.repository.ImportedQuestion
import com.quizmaker.android.repository.QUESTION_IMPORT_TEXT_LIMIT
import com.quizmaker.android.repository.QuestionPaperImportRepository
import com.quizmaker.android.ui.common.playInteractionFeedback
import com.quizmaker.android.ui.dashboard.DashboardStateCache
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
internal class QuestionPaperImportViewModel @Inject constructor(
    val repository: QuestionPaperImportRepository,
    val dashboard: DashboardStateCache
) : ViewModel()

@Composable
internal fun AiQuestionImportScreen(
    back: () -> Unit,
    onExcel: () -> Unit,
    initialScans: List<Uri> = emptyList(),
    viewModel: QuestionPaperImportViewModel = hiltViewModel()
) {
    val task = rememberStudioTask()
    val context = LocalContext.current
    val feedbackView = LocalView.current
    var source by rememberSaveable { mutableStateOf<Uri?>(null) }
    var sourceName by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var scans by rememberSaveable { mutableStateOf(ArrayList(initialScans)) }
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<ImportedQuestion>>(emptyList()) }
    var review by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    val selected = entries.count(ImportedQuestion::selected)
    val current = entries.firstOrNull { it.id == editing }
    val close: () -> Unit = {
        if (!task.busy) when {
            editing != null -> editing = null
            review -> review = false
            else -> back()
        }
    }
    BackHandler(review || editing != null, close)
    val document = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            source = uri
            scans = arrayListOf()
            sourceName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull() ?: "Question paper"
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val selectedId = editing
        if (uri != null && selectedId != null) {
            entries = entries.map { if (it.id == selectedId) it.copy(replacement = uri, error = null) else it }
        }
    }
    fun update(entry: ImportedQuestion) {
        entries = entries.map { if (it.id == entry.id) entry.copy(error = null) else it }
    }
    val footer: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = if (review && current == null && entries.isNotEmpty()) {
        {
            Button(modifier = Modifier.fillMaxWidth(), enabled = !task.busy && selected > 0, onClick = {
                task.run {
                    saving = true
                    try {
                        var saved = 0
                        entries.filter { it.selected }.forEach { entry ->
                            val error = viewModel.repository.save(entry)
                            if (error == null) {
                                saved++
                                viewModel.dashboard.needsRefresh = true
                                entries = entries.filterNot { it.id == entry.id }
                            } else entries = entries.map { if (it.id == entry.id) it.copy(error = error) else it }
                        }
                        if (saved == selected) feedbackView.playInteractionFeedback(confirmation = true, sound = true)
                        page = page.coerceAtMost(((entries.size - 1) / 16).coerceAtLeast(0))
                        notice = if (saved == 1) "1 question saved to Question Bank." else "$saved questions saved to Question Bank."
                    } finally { saving = false }
                }
            }) { Text(if (saving) "Saving questions…" else "Save $selected selected") }
        }
    } else null

    StudioScreen(if (current != null) "Review question" else "AI Question Import", close, task, footer = footer) {
        when {
            current != null -> key(current.id) {
                QuestionDraftEditor(current, !task.busy, ::update, onPhoto = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                Button(onClick = { editing = null }, modifier = Modifier.fillMaxWidth(), enabled = !task.busy) { Text("Done") }
            }
            review -> {
                if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (entries.isEmpty()) {
                    OutlinedButton(onClick = { review = false; source = null; scans = arrayListOf(); text = "" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Import another paper")
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("$selected of ${entries.size} selected", Modifier.weight(1f))
                        TextButton(onClick = {
                            val selectAll = selected != entries.size
                            entries = entries.map { it.copy(selected = selectAll) }
                        }, enabled = !task.busy) { Text(if (selected == entries.size) "Clear all" else "Select all") }
                    }
                    entries.drop(page * 16).take(16).forEach { item ->
                        val summary = item.error ?: when {
                            item.figure != null && item.image == null && item.replacement == null -> "Figure needs review"
                            item.image != null || item.replacement != null -> "Question with image"
                            item.choices.isEmpty() && item.expectedAnswer.isBlank() || item.choices.isNotEmpty() && item.correct.isEmpty() ->
                                "No answer key"
                            else -> "${item.points} points"
                        }
                        ListItem(headlineContent = { Text(item.text, maxLines = 3) },
                            supportingContent = { Text(summary) },
                            leadingContent = { Checkbox(checked = item.selected, enabled = !task.busy,
                                onCheckedChange = { update(item.copy(selected = it)) }) },
                            trailingContent = {
                                TextButton(onClick = { editing = item.id }, enabled = !task.busy) { Text("Review") }
                            })
                    }
                    if (entries.size > 16) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { page-- }, enabled = page > 0 && !task.busy) { Text("Previous") }
                        TextButton(onClick = { page++ }, enabled = (page + 1) * 16 < entries.size && !task.busy) { Text("Next") }
                    }
                }
            }
            else -> {
                Text("Import existing questions from scanned pages, a file, or pasted text. Review the answers before adding them to your bank.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !task.busy, onClick = { showScanner = true }) {
                    Text(if (scans.isEmpty()) "Scan question paper" else "Review scanned pages (${scans.size})")
                }
                if (scans.isNotEmpty()) {
                    Text(if (scans.size == 1) "1 scanned page ready" else "${scans.size} scanned pages ready")
                    TextButton(onClick = { scans = arrayListOf() }, enabled = !task.busy) { Text("Remove scanned pages") }
                }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !task.busy, onClick = {
                    document.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp", "text/plain"))
                }) { Text(if (source == null) "Choose PDF, photo, or text file" else sourceName) }
                if (source != null) TextButton(onClick = { source = null }, enabled = !task.busy) { Text("Remove file") }
                if (source == null && scans.isEmpty()) StudioField("Paste your questions", text, { text = it.take(QUESTION_IMPORT_TEXT_LIMIT) },
                    lines = 5, enabled = !task.busy)
                Button(enabled = !task.busy && (source != null || scans.isNotEmpty() || text.isNotBlank()), modifier = Modifier.fillMaxWidth(), onClick = {
                    task.run {
                        val result = viewModel.repository.extract(text, source, scans)
                        entries = result.questions
                        page = 0
                        notice = listOfNotNull("More questions were found. Import the remaining pages separately.".takeIf { result.moreAvailable },
                            "Review any figure the app could not crop.".takeIf { entries.any { it.figure != null && it.image == null } })
                            .joinToString(" ")
                        review = true
                    }
                }) { Text(if (task.busy) "Reading questions…" else "Extract questions") }
                TextButton(onClick = onExcel, enabled = !task.busy) { Text("Import with Excel template") }
            }
        }
    }
    if (showScanner) {
        QuestionPaperScannerSheet(
            initialPages = scans,
            onDismiss = { showScanner = false },
            onImport = { pages ->
                scans = ArrayList(pages)
                source = null
                showScanner = false
            }
        )
    }
}

@Composable
private fun QuestionDraftEditor(item: ImportedQuestion, enabled: Boolean, update: (ImportedQuestion) -> Unit, onPhoto: () -> Unit) {
    StudioField("Question", item.text, { update(item.copy(text = it.take(4000))) }, lines = 3, enabled = enabled)
    StudioField("Points", item.points.takeIf { it > 0 }?.toString().orEmpty(),
        { update(item.copy(points = it.filter(Char::isDigit).take(4).toIntOrNull() ?: 0)) }, enabled = enabled)
    if (item.choices.isEmpty()) StudioField("Expected answer (optional)", item.expectedAnswer,
        { update(item.copy(expectedAnswer = it.take(4000))) }, lines = 3, enabled = enabled)
    else {
        Text("Mark each correct choice. Leave all unchecked for an ungraded question.")
        item.choices.forEachIndexed { index, choice ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = index in item.correct, enabled = enabled,
                    onCheckedChange = { update(item.copy(correct = if (it) item.correct + index else item.correct - index)) })
                androidx.compose.material3.OutlinedTextField(value = choice, onValueChange = { value ->
                    update(item.copy(choices = item.choices.mapIndexed { position, text -> if (index == position) value.take(1500) else text }))
                }, label = { Text("Choice ${index + 1}") }, enabled = enabled, modifier = Modifier.weight(1f))
                IconButton(enabled = enabled, onClick = {
                    update(item.copy(choices = item.choices.filterIndexed { position, _ -> index != position },
                        correct = item.correct.filter { it != index }.map { if (it > index) it - 1 else it }.toSet()))
                }) { Icon(Icons.Default.Close, "Remove choice ${index + 1}") }
            }
        }
    }
    if (item.choices.size < 16) TextButton(enabled = enabled, onClick = {
        update(item.copy(choices = item.choices + if (item.choices.isEmpty()) listOf("", "") else listOf("")))
    }) { Text("Add answer choice") }
    val image = item.replacement ?: item.image
    if (image != null) {
        AsyncImage(image, "Question figure", Modifier.fillMaxWidth().heightIn(max = 240.dp))
        TextButton(onClick = { update(item.copy(image = null, replacement = null, figure = null)) }, enabled = enabled) { Text("Remove image") }
    }
    OutlinedButton(onClick = onPhoto, enabled = enabled) { Text(if (image == null) "Attach image" else "Replace image") }
}
