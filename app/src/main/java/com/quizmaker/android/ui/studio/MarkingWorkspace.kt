package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.quizmaker.android.repository.MarkingWorkspaceData
import com.quizmaker.android.repository.StudioFailure
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.obj
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.dhatim.fastexcel.Workbook

private enum class MarkingTab(val label: String, val icon: ImageVector) {
    PAPER("Paper", Icons.Default.Description),
    SHEETS("Sheets", Icons.Default.PictureAsPdf),
    RESULTS("Results", Icons.Default.Assessment),
    EXPORT("Export", Icons.Default.Download)
}

private val answerModes = listOf("auto" to "Detect automatically", "single" to "One learner", "multiple" to "Multiple learners")

@Composable
internal fun MarkingWorkspace(initial: JsonObject, api: MarkingWorkspaceData, task: StudioTask, onBack: () -> Unit) {
    val id = initial.child("exam").text("id")
    var data by remember(id) { mutableStateOf(initial) }
    val exam = data.child("exam")
    val examName = exam.text("name").ifBlank { "AI Marking" }
    val questionsSaved = exam.flag("questions_saved")
    val started = exam.flag("started")
    val remoteQuestions = exam.items("questions")
    var questionDraft by remember(id) { mutableStateOf<List<JsonObject>?>(null) }
    val questions = questionDraft ?: remoteQuestions
    val files = data.items("files").filterNot { it.text("status") == "discarded" }
    val paperFiles = files.filter { it.text("kind") == "paper" }
    val answerFiles = files.filter { it.text("kind") == "answers" }
    val learners = data.items("learners")
    val assessedFiles = learners.filter { it.text("status") != "mapped" }.map { it.text("file_id") }.toSet()
    val pendingFiles = answerFiles.filterNot { it.text("id") in assessedFiles }
    val readyFiles = pendingFiles.filter { it.text("status") in setOf("ready", "failed") && it.number("pages") > 0 }
    var tab by remember(id) {
        val initialExam = initial.child("exam")
        mutableStateOf(when {
            initialExam.flag("started") -> MarkingTab.RESULTS
            initialExam.flag("questions_saved") -> MarkingTab.SHEETS
            else -> MarkingTab.PAPER
        })
    }
    var mode by remember(id) { mutableStateOf("auto") }
    var showExport by remember(id) { mutableStateOf(false) }
    var previewFile by remember(id) { mutableStateOf<JsonObject?>(null) }
    var openQuestion by remember(id) { mutableStateOf<String?>(null) }
    var askSaveQuestions by remember(id) { mutableStateOf(false) }
    var pendingQuestionDeletion by remember(id) { mutableStateOf<String?>(null) }
    var result by remember(id) { mutableStateOf<JsonObject?>(null) }
    var selected by remember(id) { mutableStateOf<Set<String>>(emptySet()) }
    var uploadProgress by remember(id) { mutableFloatStateOf(0f) }
    var notice by remember(id) { mutableStateOf<String?>(null) }
    var refreshRequest by remember(id) { mutableIntStateOf(0) }
    val enabled = !task.busy
    val maximum = exam.number("max_marks")
    val activeJobs = files.any { it.text("status") in markingRunningFiles } ||
        learners.any { it.text("status") in markingRunningLearners }
    val defaultRows = remember(readyFiles, learners) {
        readyFiles.associate { file ->
            val fileId = file.text("id")
            val mapped = learners.filter { it.text("file_id") == fileId && it.text("status") == "mapped" }
            fileId to mapped.map { row ->
                markingMappingRow(fileId, row.number("page_start").toInt(), row.number("page_end").toInt(), row.text("id"))
                    .with("name", row.text("name")).with("studentId", row.text("student_id")).with("email", row.text("email"))
            }.ifEmpty { listOf(markingMappingRow(fileId, 1, file.number("pages").toInt(), fileId)) }
        }
    }
    var mappingDrafts by remember(id) { mutableStateOf<Map<String, List<JsonObject>>>(emptyMap()) }
    var mappingEdit by remember(id) { mutableStateOf<MappingSelection?>(null) }
    val mappingRows = readyFiles.flatMap { file ->
        val fileId = file.text("id")
        mappingDrafts[fileId] ?: defaultRows[fileId].orEmpty()
    }
    val mappingDirty = readyFiles.any { it.text("id") in mappingDrafts }
    val mappingConfirmed = exam.flag("mapping_confirmed") && !mappingDirty && readyFiles.isNotEmpty()
    val mappingError = markingMappingError(pendingFiles, mappingRows)
    val questionError = questionSubmissionError(questions)
    val paperProcessed = paperFiles.any { it.text("status") in setOf("ready", "failed") }

    suspend fun refresh(polling: Boolean = false) {
        val request = ++refreshRequest
        val latest = api.request("read", id)
        if (request == refreshRequest && (!polling || !task.busy)) data = latest
    }
    LaunchedEffect(id, activeJobs, result == null) {
        if (activeJobs && result == null) while (true) {
            delay(4000)
            if (!task.busy) try {
                refresh(polling = true)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                notice = "Progress will refresh when the connection is available."
            }
        }
    }
    fun addQuestion() {
        if (!enabled || questionsSaved || questions.size >= 200) return
        val used = questions.map { it.text("number").trim() }.toSet()
        val number = (1..201).first { it.toString() !in used }.toString()
        val question = fields("id" to studioId(), "number" to number, "text" to "", "expected" to "", "instructions" to "")
        questionDraft = questions + question
        openQuestion = question.text("id")
    }
    fun fileAction(action: String, file: JsonObject) = task.run {
        api.request(action, id, fields("id" to file.text("id")))
        if (action == "discard") mappingDrafts = mappingDrafts - file.text("id")
        refresh()
    }
    fun changeMapping(file: String, rows: List<JsonObject>) {
        mappingDrafts = mappingDrafts + (file to rows)
    }
    fun addLearner(file: String) {
        val current = mappingRows.filter { it.text("fileId") == file }
        val row = markingMappingRow(file, 1, 1)
        changeMapping(file, current + row)
        mappingEdit = MappingSelection(file, row.text("key"))
    }
    val questionUpload = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) task.run {
            uploadProgress = 0f
            try {
                api.upload(id, uri, "paper", "auto") { uploadProgress = it }
                refresh()
            } finally { uploadProgress = 0f }
        }
    }
    val answerUpload = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) task.run {
            val errors = mutableListOf<String>()
            try {
                for (uri in uris) {
                    uploadProgress = 0f
                    try {
                        api.upload(id, uri, "answers", mode) { uploadProgress = it }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        errors.add((error as? StudioFailure)?.message ?: "An answer sheet couldn’t be uploaded.")
                    }
                }
                refresh()
                if (errors.isNotEmpty()) throw StudioFailure(errors.distinct().joinToString("\n"))
            } finally { uploadProgress = 0f }
        }
    }
    val csv = rememberStudioExport("text/csv", task) { output -> writeMarksCsv(output, learners, maximum) }
    val excel = rememberStudioExport("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", task) { output ->
        Workbook(output, "YunoLMS", "1.0").use { workbook ->
            val sheet = workbook.newWorksheet("AI Marking")
            resultRows(learners, maximum).forEachIndexed { row, values ->
                values.forEachIndexed { column, value ->
                    if (value is Number) sheet.value(row, column, value) else sheet.value(row, column, value.toString())
                }
            }
        }
    }

    val activeResult = result
    if (activeResult != null) {
        MarkingResultWorkspace(id, activeResult, remoteQuestions, maximum, api, task,
            onBack = { result = null; task.run { refresh() } })
        return
    }

    BackHandler { if (enabled) onBack() }
    MarkingScaffold(
        title = examName,
        subtitle = listOf(exam.text("subject"), exam.text("class_name")).filter(String::isNotBlank).joinToString(" · "),
        task = task,
        onBack = onBack,
        notice = notice,
        progress = uploadProgress,
        actions = {
            IconButton(enabled = enabled, onClick = { task.run { notice = null; refresh() } }) { Icon(Icons.Default.Refresh, "Refresh exam") }
        },
        bottom = {
            Column {
                when (tab) {
                    MarkingTab.PAPER -> if (!questionsSaved) {
                        MarkingDockAction("Save questions", enabled && paperProcessed && questionError == null) { askSaveQuestions = true }
                    }
                    MarkingTab.SHEETS -> if (pendingFiles.isNotEmpty()) {
                        if (mappingConfirmed) MarkingDockAction("Start AI marking", enabled && mappingError == null) {
                            task.run {
                                api.request("start", id)
                                refresh()
                                mappingDrafts = emptyMap()
                                selected = emptySet()
                                tab = MarkingTab.RESULTS
                            }
                        } else MarkingDockAction("Confirm learner mapping", enabled && mappingError == null) {
                            task.run {
                                api.request("confirmMapping", id, obj("learners" to JsonArray(mappingRows.map { it.with("key", null) })))
                                refresh()
                                mappingDrafts = emptyMap()
                            }
                        }
                    }
                    MarkingTab.RESULTS -> if (selected.isNotEmpty()) MarkingDockAction("Approve selected (${selected.size})", enabled) {
                        task.run {
                            api.request("approve", id, obj("ids" to JsonArray(selected.map(::JsonPrimitive))))
                            selected = emptySet()
                            refresh()
                        }
                    }
                    MarkingTab.EXPORT -> Unit
                }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    MarkingTab.entries.forEach { item ->
                        val available = when (item) {
                            MarkingTab.PAPER -> true
                            MarkingTab.SHEETS -> questionsSaved
                            MarkingTab.RESULTS -> started
                            MarkingTab.EXPORT -> started && learners.isNotEmpty()
                        }
                        NavigationBarItem(
                            selected = tab == item || item == MarkingTab.EXPORT && showExport,
                            enabled = available && enabled,
                            onClick = { if (item == MarkingTab.EXPORT) showExport = true else tab = item },
                            icon = { Icon(item.icon, null) },
                            label = { Text(item.label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) {
        when (tab) {
            MarkingTab.PAPER -> {
                val list = rememberLazyListState()
                val reorder = remember(list) { StudioReorderState(list) }
                LazyColumn(state = list, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        MarkingHeading("Question paper", if (questionsSaved) "${questions.size} questions · ${maximum.asMarks()} marks"
                            else "Upload a PDF or image, then review and save the questions.")
                    }
                    if (!questionsSaved) item {
                        StudioEditorAction("Upload question paper", Icons.Default.UploadFile,
                            enabled && paperFiles.none { it.text("status") in markingRunningFiles + "ready" }) {
                            questionUpload.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp"))
                        }
                    }
                    items(paperFiles) { file ->
                        MarkingFileCard(file, enabled, allowChanges = !questionsSaved,
                            onPreview = { previewFile = file }, onAction = { fileAction(it, file) })
                    }
                    if (questions.isNotEmpty()) item {
                        MarkingHeading("Questions", if (questionsSaved) "Saved questions are locked." else "${questions.sumOf { it.number("maxMarks") }.asMarks()} marks · Tap to edit")
                    }
                    items(questions, key = { it.text("id") }) { question ->
                        val questionId = question.text("id")
                        MarkingQuestionCard(question, reorder.targetKey == questionId,
                            onOpen = { if (enabled) openQuestion = questionId },
                            handle = if (!questionsSaved && enabled && questions.size > 1) {
                                {
                                    StudioReorderHandle(questionId, "Reorder question ${question.text("number")}", reorder) { from, to ->
                                        questionDraft = moveStudioItem(questions,
                                            questions.indexOfFirst { it.text("id") == from }, questions.indexOfFirst { it.text("id") == to })
                                    }
                                }
                            } else null)
                    }
                    if (!questionsSaved) item {
                        StudioEditorAction("Add question", Icons.Default.Add, enabled && questions.size < 200, onClick = ::addQuestion)
                        if (paperProcessed && questionError != null) Text(questionError, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            MarkingTab.SHEETS -> LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    MarkingHeading("Learner answer sheets", "Upload PDFs and check each learner’s page range.")
                    StudioSelect("PDF contains", mode, answerModes, enabled) { mode = it }
                    StudioEditorAction("Upload learner PDFs", Icons.Default.UploadFile, enabled) {
                        answerUpload.launch(arrayOf("application/pdf"))
                    }
                }
                items(answerFiles, key = { it.text("id") }) { file ->
                    MarkingFileCard(file, enabled, allowChanges = file.text("id") !in assessedFiles,
                        onPreview = { previewFile = file }, onAction = { fileAction(it, file) })
                }
                if (readyFiles.isNotEmpty()) item {
                    MarkingHeading("Learner mapping", if (mappingConfirmed) "Mapping confirmed. Ready to start marking."
                        else "Tap a learner to check or change their details.")
                }
                readyFiles.forEach { file ->
                    val fileId = file.text("id")
                    val rows = mappingRows.filter { it.text("fileId") == fileId }.sortedBy { it.number("pageStart") }
                    item { Text(file.text("name"), style = MaterialTheme.typography.titleSmall) }
                    items(rows, key = { "learner-${it.text("key")}" }) { row ->
                        MarkingMappingCard(row) { if (enabled) mappingEdit = MappingSelection(fileId, row.text("key")) }
                    }
                    item { StudioEditorAction("Add learner", Icons.Default.Add, enabled && mappingRows.size < 3000) { addLearner(fileId) } }
                }
                if (pendingFiles.isNotEmpty() && mappingError != null) item {
                    Text(mappingError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            MarkingTab.RESULTS, MarkingTab.EXPORT -> LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val results = learners.filterNot { it.text("status") == "mapped" }
                val evaluated = results.count { it.text("status") in markingResultStatuses }
                val failed = results.count { it.text("status") == "failed" }
                item {
                    MarkingPanel {
                        MarkingHeading("Evaluation results", "$evaluated of ${results.size} evaluated · $failed failed")
                        if (results.isNotEmpty()) androidx.compose.material3.LinearProgressIndicator(
                            { evaluated.toFloat() / results.size }, Modifier.fillMaxWidth()
                        )
                    }
                }
                items(results, key = { it.text("id") }) { learner ->
                    val learnerId = learner.text("id")
                    MarkingLearnerCard(learner, maximum, enabled, learnerId in selected,
                        onSelect = { selected = if (it) selected + learnerId else selected - learnerId },
                        onOpen = { task.run { result = api.request("result", id, fields("id" to learnerId)) } },
                        onRetry = { task.run { api.request("retry", id, fields("id" to learnerId)); refresh() } })
                }
            }
        }
    }

    openQuestion?.let { questionId ->
        questions.find { it.text("id") == questionId }?.let { question ->
            MarkingQuestionSheet(question, editable = !questionsSaved && enabled, onDismiss = { openQuestion = null },
                onSave = { edited -> questionDraft = questions.map { if (it.text("id") == questionId) edited else it }; openQuestion = null },
                onDelete = { openQuestion = null; pendingQuestionDeletion = questionId })
        }
    }
    pendingQuestionDeletion?.let { questionId ->
        ConfirmStudioAction("Remove question?", "This removes the question from the marking draft.", "Remove",
            onDismiss = { pendingQuestionDeletion = null }) {
            questionDraft = questions.filterNot { it.text("id") == questionId }
            pendingQuestionDeletion = null
        }
    }
    if (askSaveQuestions) ConfirmStudioAction("Lock these questions?", "Once saved, these questions and maximum marks are locked for this exam.",
        "Save questions", warning = false, onDismiss = { askSaveQuestions = false }) {
        askSaveQuestions = false
        task.run {
            api.request("saveQuestions", id, obj("questions" to JsonArray(questions)))
            refresh()
            questionDraft = null
            tab = MarkingTab.SHEETS
        }
    }
    mappingEdit?.let { selectedMapping ->
        val file = readyFiles.firstOrNull { it.text("id") == selectedMapping.fileId }
        val fileRows = mappingRows.filter { it.text("fileId") == selectedMapping.fileId }.sortedBy { it.number("pageStart") }
        val row = fileRows.find { it.text("key") == selectedMapping.key }
        if (file != null && row != null) MarkingMappingSheet(
            file, row, fileRows, enabled,
            onDismiss = { mappingEdit = null },
            onChange = { changeMapping(selectedMapping.fileId, it); mappingEdit = null }
        )
    }
    if (showExport) StudioEditorSheet("Export results", { showExport = false }) {
        StudioEditorAction("Download Excel", Icons.Default.Download, enabled && learners.isNotEmpty(), description = "Editable .xlsx file") {
            showExport = false
            excel("$examName.xlsx")
        }
        StudioEditorAction("Download CSV", Icons.Default.Download, enabled && learners.isNotEmpty()) {
            showExport = false
            csv("$examName.csv")
        }
    }
    previewFile?.let { file ->
        MarkingSourcePreview(file, load = { api.file(id, file.text("id")) }, onDismiss = { previewFile = null })
    }
}

private data class MappingSelection(val fileId: String, val key: String)
