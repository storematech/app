package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.repository.MarkingRepository
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.obj
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

@HiltViewModel
internal class AiMarkingViewModel @Inject constructor(val repository: MarkingRepository) : ViewModel()


@Composable
internal fun AiMarkingScreen(back: () -> Unit, viewModel: AiMarkingViewModel = hiltViewModel()) {
    val task = rememberStudioTask()
    val repo = viewModel.repository
    var index by remember { mutableStateOf(obj()) }
    var loaded by remember { mutableStateOf(false) }
    var archivedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var archiveAvailable by remember { mutableStateOf(false) }
    var archivedOnly by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var pendingArchive by remember { mutableStateOf<JsonObject?>(null) }
    var exportId by remember { mutableStateOf<String?>(null) }
    val exportCsv = rememberStudioExport("text/csv", task) { output ->
        val data = repo.request("read", requireNotNull(exportId))
        writeMarksCsv(output, data.items("learners"), data.child("exam").number("max_marks"))
    }
    var detail by remember { mutableStateOf<JsonObject?>(null) }
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("") }
    val setup = index.text("setupRequired")
    fun list() = task.run {
        index = repo.request("list")
        loaded = true
        val ids = repo.archivedIds()
        archiveAvailable = ids != null
        archivedIds = ids.orEmpty()
        if (archivedIds.isEmpty()) archivedOnly = false
    }
    fun open(examId: String) = task.run { detail = repo.request("read", examId) }
    val goBack = {
        if (creating) creating = false else back()
    }
    BackHandler(creating && detail == null) { if (!task.busy) goBack() }
    LaunchedEffect(Unit) { list() }
    val workspace = detail
    if (workspace != null) {
        MarkingWorkspace(workspace, repo, task) {
            detail = null
            list()
        }
        return
    }
    val intro = rememberStudioIntroduction(StudioFeature.MARKING, loaded, index.items("exams").size)
    StudioScreen("AI Marking", goBack, task, intro = intro.takeUnless { creating }) {
        if (!creating) {
            if (setup.isNotBlank()) Text(setup, color = MaterialTheme.colorScheme.error)
            val exams = index.items("exams")
            StudioLibrary(
                feature = StudioFeature.MARKING,
                task = task,
                loaded = loaded,
                itemCount = exams.size,
                onCreate = { name = ""; subject = ""; className = ""; creating = true },
                onRefresh = ::list,
                previewCount = 3,
                createEnabled = setup.isBlank(),
                preview = { index -> MarkingExample(index) }
            ) {
                if (archivedIds.isNotEmpty()) StudioActions {
                    OutlinedButton(onClick = { archivedOnly = false }, enabled = archivedOnly) { Text("Active") }
                    OutlinedButton(onClick = { archivedOnly = true }, enabled = !archivedOnly) { Text("Archived") }
                }
                StudioField("Search exams", search, { search = it })
                val matches = exams.filter { entry ->
                    (entry.text("id") in archivedIds) == archivedOnly &&
                        listOf(entry.text("name"), entry.text("subject"), entry.text("class_name"))
                            .any { it.contains(search.trim(), ignoreCase = true) }
                }
                if (matches.isEmpty()) Text(
                    if (search.isBlank()) "No ${if (archivedOnly) "archived" else "active"} exams." else "No exams match your search.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                matches.forEach { entry ->
                    val examId = entry.text("id")
                    val archived = examId in archivedIds
                    val start = entry.flag("started")
                    val openExam = { open(examId) }
                    val status = when {
                        archived -> "Archived"
                        start -> "Marking results"
                        entry.flag("questions_saved") -> "Questions saved"
                        else -> "Draft"
                    }
                    StudioSavedCard(
                        title = entry.text("name"),
                        detail = listOf(entry.text("subject"), entry.text("class_name")).filter(String::isNotBlank).joinToString(" · "),
                        status = status,
                        updatedAt = entry.text("updated_at"),
                        supportingText = "${entry.number("learner_count").toInt()} learners · ${entry.number("max_marks").asMarks()} marks",
                        enabled = !task.busy,
                        actions = buildList {
                            add(StudioCardAction(if (start) "View results" else "Edit",
                                if (start) Icons.Default.Assessment else Icons.Default.Edit, onClick = openExam))
                            if (start && entry.number("learner_count") > 0) {
                                add(StudioCardAction("Download marks CSV", Icons.Default.Download) {
                                    exportId = examId
                                    exportCsv("${entry.text("name")}.csv")
                                })
                            }
                            if (archived) add(StudioCardAction("Restore", Icons.Default.Unarchive) {
                                task.run {
                                    repo.setArchived(examId, false)
                                    archivedIds = archivedIds - examId
                                    if (archivedIds.isEmpty()) archivedOnly = false
                                }
                            }) else if (archiveAvailable) {
                                add(StudioCardAction("Archive", Icons.Default.Archive) { pendingArchive = entry })
                            }
                        },
                        onOpen = openExam
                    )
                }
            }
        } else {
            StudioFormPanel {
                Text("New exam", style = MaterialTheme.typography.titleLarge)
                StudioField("Exam name", name, { name = it.take(160) }, enabled = !task.busy)
                StudioField("Subject", subject, { subject = it.take(120) }, enabled = !task.busy)
                StudioField("Class", className, { className = it.take(100) }, enabled = !task.busy)
            }
            Button(enabled = name.isNotBlank() && subject.isNotBlank() && className.isNotBlank() && !task.busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    task.run {
                        val draft = repo.request("create", studioId(), fields("name" to name, "subject" to subject, "className" to className))
                        detail = repo.request("read", draft.text("id"))
                        creating = false
                    }
                }
            ) { Text("Continue to question paper") }
        }
    }
    pendingArchive?.let { entry ->
        ConfirmStudioAction(
            title = "Archive exam?",
            message = "“${entry.text("name")}” will move to Archived. You can still review its results and restore it later.",
            action = "Archive",
            warning = false,
            onDismiss = { pendingArchive = null },
            onConfirm = {
                pendingArchive = null
                task.run {
                    val examId = entry.text("id")
                    repo.setArchived(examId, true)
                    archivedIds = archivedIds + examId
                }
            }
        )
    }
}

@Composable
private fun MarkingExample(index: Int) {
    val feature = StudioFeature.MARKING
    val title = when (index) { 0 -> "Upload a question paper"; 1 -> "Match PDFs to learners"; else -> "Review marks and feedback" }
    val description = when (index) {
        0 -> "Extract questions and check the maximum marks before saving."
        1 -> "Check learner names and page ranges before starting AI marking."
        else -> "Compare answers with the paper, adjust marks, and approve results."
    }
    val rows = when (index) {
        0 -> listOf("1. Explain evaporation" to "2 marks", "2. Name two water sources" to "4 marks")
        1 -> listOf("Sample learner A" to "Pages 1–2", "Sample learner B" to "Pages 3–4")
        else -> listOf("1. Explains the process" to "2 / 2", "2. Gives one water source" to "2 / 4")
    }
    StudioExampleCard(feature, title, description) {
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(11.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                when (index) { 0 -> "Science · Sample paper"; 1 -> "Science · Sample answer sheets"; else -> "Science · Sample result" },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            rows.forEach { (label, value) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

