package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.AssessmentImageRepository
import com.quizmaker.android.repository.AssignmentRepository
import com.quizmaker.android.repository.StudioApi
import com.quizmaker.android.repository.StudioFailure
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.newAssignmentFrom
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.studioJson
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@HiltViewModel
internal class AssignmentViewModel @Inject constructor(
    val repository: AssignmentRepository, private val api: StudioApi, private val images: AssessmentImageRepository
) : ViewModel() {
    suspend fun upload(uri: android.net.Uri): String = when (val result = images.upload(api.owner(), uri)) {
        is AppResult.Success -> result.data
        is AppResult.Error -> throw StudioFailure(result.message)
    }
}

@Composable
internal fun AssignmentStudioScreen(back: () -> Unit, viewModel: AssignmentViewModel = hiltViewModel()) {
    val repo = viewModel.repository
    val task = rememberStudioTask()
    val context = LocalContext.current
    val templates = remember { studioJson.parseToJsonElement(context.assets.open("assignment-templates.json").bufferedReader().use { it.readText() }) as JsonObject }
    val blank = templates.child("blank")
    val labels = templates.child("labels")
    var list by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var archivedOnly by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var pendingRemove by remember { mutableStateOf<JsonObject?>(null) }
    val featured = remember(templates) {
        val examples = templates.items("templates")
        listOf("reasons-for-seasons", "fractions-food-stall", "light-and-growth", "library-queue").mapNotNull { id ->
            examples.firstOrNull { it.text("id") == id }
        }
    }
    var page by remember { mutableStateOf("list") }
    var doc by remember { mutableStateOf<JsonObject?>(null) }
    var record by remember { mutableStateOf<JsonObject?>(null) }
    var previewDocument by remember { mutableStateOf<JsonObject?>(null) }
    var sample by remember { mutableStateOf<JsonObject?>(null) }
    var prompt by remember { mutableStateOf("") }
    var templateSearch by remember { mutableStateOf("") }
    var savedDocument by remember { mutableStateOf<JsonObject?>(null) }
    var notice by remember { mutableStateOf("") }
    var reviewFilter by remember { mutableStateOf(0) }
    var rows by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var submission by remember { mutableStateOf<JsonObject?>(null) }
    val libraryState = rememberLazyListState()
    val reviewState = rememberLazyListState()
    val templateState = rememberLazyListState()
    fun refresh() = task.run { list = repo.list(); loaded = true }
    fun open(next: JsonObject, source: JsonObject? = null) {
        doc = next
        record = source
        savedDocument = next.takeIf { source != null }
        sample = null
        page = "editor"
        notice = ""
    }
    val navigateBack: () -> Unit = {
        when {
            page == "list" -> back()
            task.busy -> Unit
            submission != null -> {
                task.error = null
                submission = null
            }
            page in listOf("templates", "generate") -> {
                task.error = null
                page = "create"
            }
            else -> { page = "list"; refresh() }
        }
    }
    LaunchedEffect(Unit) { refresh() }
    BackHandler(page != "list" && page != "editor", navigateBack)

    val current = doc
    fun save(action: String) = task.run {
        if (current == null) return@run
        val saved = repo.save(record, current, action)
        if (action != "template" || record?.text("status") == "template") {
            record = saved
            savedDocument = current
        }
        notice = when (action) { "publish" -> "Assignment published"; "template" -> "Template saved"; else -> "Draft saved" }
    }
    if (page == "editor" && current != null) {
        AssignmentEditor(
            document = current,
            hasUnsavedChanges = current != savedDocument,
            record = record,
            blockLabels = labels,
            task = task,
            notice = notice,
            onBack = navigateBack,
            onChange = { doc = it; notice = "" },
            onSave = ::save,
            onShare = { id -> shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/take-assignment/$id") },
            onClose = {
                val existing = record
                if (existing != null) task.run {
                    record = repo.teacher("status", existing.text("id"), fields("status" to "closed"))
                    notice = "Assignment closed"
                }
            },
            findChoices = repo::choices,
            uploadImage = viewModel::upload
        )
        return
    }
    val activeSubmission = submission
    if (page == "review" && activeSubmission != null) {
        AssignmentSubmission(activeSubmission, task, repo, record?.text("id").orEmpty(),
            onBack = navigateBack, onUpdate = { updated ->
                submission = updated
                rows = rows.map { row ->
                    if (row.text("id") == activeSubmission.text("id") && updated.text("status").isNotBlank())
                        row.with("status", updated.text("status")) else row
                }
            })
        return
    }
    val intro = rememberStudioIntroduction(StudioFeature.ASSIGNMENTS, loaded, list.size)
    val allTemplates = remember(templates) { templates.items("templates") }
    fun useSample(template: JsonObject) { sample = template.child("document") }
    fun loadRows(item: JsonObject) = task.run { rows = repo.submissions(item.text("id")) }
    fun showSubmissions(item: JsonObject) {
        record = item
        doc = item.child("document")
        submission = null
        rows = emptyList()
        reviewFilter = 0
        reviewState.requestScrollToItem(0)
        page = "review"
        loadRows(item)
    }
    when (page) {
        "list" -> if (intro != null) {
            AssignmentPage("Assignments", navigateBack, task, footer = {
                AssignmentPrimary("Next", true, intro.onNext)
            }) {
                item { StudioIntroContent(StudioFeature.ASSIGNMENTS) }
                featured.firstOrNull()?.let { template ->
                    item { AssignmentTemplateCard(template, true) { useSample(template) } }
                }
            }
        } else {
            val matches = remember(list, archivedOnly, search) {
                list.filter { assignment ->
                    val document = assignment.child("document")
                    (assignment.text("status") == "archived") == archivedOnly &&
                        listOf("title", "subject", "level").any { document.text(it).contains(search.trim(), ignoreCase = true) }
                }
            }
            AssignmentPage("Assignments", navigateBack, task, libraryState, ::refresh) {
                item {
                    AssignmentHero("Assignment studio", "Build activities and review learner work.") {
                        Button(onClick = { page = "create" }, enabled = loaded && !task.busy,
                            shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark)) {
                            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                            Text(" Create assignment", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item { AssignmentSearch(search, "Search assignments") { search = it } }
                item { AssignmentTabs(listOf("Active", "Archived"), if (archivedOnly) 1 else 0) { archivedOnly = it == 1 } }
                if (loaded && matches.isEmpty()) item {
                    AssignmentPanel {
                        Text(when {
                            search.isNotBlank() -> "No assignments match your search."
                            archivedOnly -> "No archived assignments."
                            else -> "No active assignments yet. Create one or try a template."
                        }, color = TextSecondary)
                    }
                }
                if (loaded && list.isEmpty() && !archivedOnly && search.isBlank()) {
                    items(featured) { template ->
                        AssignmentTemplateCard(template, !task.busy) { useSample(template) }
                    }
                }
                items(matches, key = { it.text("id") }) { assignment ->
                    val document = assignment.child("document")
                    val edit = { open(document, assignment) }
                    val actions = assignmentActions(assignment, edit,
                        preview = { previewDocument = document },
                        use = { open(newAssignmentFrom(document)) },
                        review = { showSubmissions(assignment) },
                        share = { shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/take-assignment/${assignment.text("share_id")}") },
                        remove = { pendingRemove = assignment })
                    AssignmentCard(assignment, !task.busy, actions, edit)
                }
            }
        }
        "create" -> AssignmentPage("New assignment", navigateBack, task) {
            item { AssignmentHero("How will you start?", "Pick a starting point. You can edit every activity.") }
            item {
                AssignmentStartCard("Create with AI", "Describe a topic to draft instructions and activities.",
                    Icons.Default.AutoAwesome, Color(0xFF9061E4), !task.busy) { page = "generate" }
            }
            item {
                AssignmentStartCard("Browse templates", "Explore ${allTemplates.size} ready-to-use assignments.",
                    Icons.AutoMirrored.Filled.LibraryBooks, BrandIndigo, !task.busy) { page = "templates" }
            }
            item {
                AssignmentStartCard("Start blank", "Build your own page and add sections.",
                    Icons.Default.Add, Color(0xFF079977), !task.busy) { open(newAssignmentFrom(blank)) }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured templates", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    TextButton({ page = "templates" }) { Text("View all") }
                }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    featured.take(2).forEach { template ->
                        val document = template.child("document")
                        Surface(onClick = { useSample(template) }, modifier = Modifier.weight(1f).fillMaxHeight(),
                            color = SurfaceWhite, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, BorderGray)) {
                            Column {
                                AssignmentCover(document, Modifier.fillMaxWidth().height(100.dp))
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(document.text("subject"), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                    Text(document.text("title"), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        "templates" -> AssignmentPage("Assignment templates", navigateBack, task, templateState) {
            item { AssignmentSearch(templateSearch, "Search templates") { templateSearch = it } }
            val matches = allTemplates.filter { template ->
                val query = templateSearch.trim()
                template.text("category").contains(query, ignoreCase = true) ||
                    listOf("title", "subject", "level").any { template.child("document").text(it).contains(query, ignoreCase = true) }
            }
            if (matches.isEmpty()) item { Text("No templates match your search.", color = TextSecondary) }
            items(matches, key = { it.text("id") }) { template ->
                AssignmentTemplateCard(template, !task.busy) { useSample(template) }
            }
        }
        "generate" -> AssignmentPage("Create with AI", navigateBack, task) {
            item { AssignmentHero("Draft with AI", "Include the subject, class level, and what learners should hand in.") }
            item {
                AssignmentPanel {
                    StudioField("Describe your assignment", prompt, { prompt = it.take(3000) }, 4, !task.busy)
                    if (prompt.isBlank()) TextButton(enabled = !task.busy, onClick = {
                        prompt = "Create a Grade 7 science assignment on plant growth with an observation table, a photo upload, and a short reflection."
                    }) { Text("Use a sample prompt") }
                    AssignmentPrimary(if (task.busy) "Generating assignment…" else "Generate assignment",
                        prompt.isNotBlank() && !task.busy) { task.run { open(repo.generate(prompt.trim(), blank)) } }
                }
            }
        }
        "review" -> {
            val id = record?.text("id").orEmpty()
            val reviewed = rows.count { it.isReviewedSubmission() }
            val visible = rows.filter { reviewFilter == 0 || it.isReviewedSubmission() == (reviewFilter == 2) }
            AssignmentPage("Submissions", navigateBack, task, reviewState, { record?.let(::loadRows) }) {
                item { SubmissionHeader(doc, rows.size, reviewed) }
                item {
                    AssignmentTabs(listOf("All · ${rows.size}", "To review · ${rows.size - reviewed}", "Reviewed"), reviewFilter) {
                        reviewFilter = it
                    }
                }
                if (visible.isEmpty() && !task.busy && task.error == null) item {
                    AssignmentPanel {
                        Text(when {
                            rows.isEmpty() -> "Submissions will appear here when learners hand in their work."
                            reviewFilter == 1 -> "All submissions reviewed."
                            else -> "No reviewed submissions yet."
                        }, color = TextSecondary)
                    }
                }
                items(visible, key = { it.text("id") }) { row ->
                    LearnerRow(row, !task.busy) {
                        task.run { submission = repo.review(id, "detail", fields("id" to row.text("id"))) as JsonObject }
                    }
                }
            }
        }
    }
    previewDocument?.let { document ->
        AssignmentLearnerPreview(document, labels, startPage = 0, onDismiss = { previewDocument = null })
    }
    sample?.let { example ->
        AssignmentLearnerPreview(example, labels, startPage = 0, onDismiss = { sample = null }) {
            open(newAssignmentFrom(example))
        }
    }
    pendingRemove?.let { item ->
        val title = item.child("document").text("title")
        val delete = item.canDeleteAssignment()
        ConfirmStudioAction(
            title = if (delete) "Delete assignment?" else "Archive assignment?",
            message = if (delete) "“$title” will be removed from your library."
            else "“$title” will move to Archived. Existing submissions will remain available.",
            action = if (delete) "Delete" else "Archive",
            warning = delete,
            onDismiss = { pendingRemove = null },
            onConfirm = {
                pendingRemove = null
                task.run {
                    if (delete) repo.deleteDraft(item.text("id"), item.text("updated_at"))
                    else repo.teacher("status", item.text("id"), fields("status" to "archived"))
                    list = repo.list()
                }
            }
        )
    }
}

private val assignmentSampleImage = Regex("/assignment-samples/(science|seasons|reading|design|coding)\\.webp")
internal fun assignmentImage(path: String) =
    if (assignmentSampleImage.matches(path)) "file:///android_asset$path" else path

@Composable
private fun AssignmentSubmission(
    active: JsonObject,
    task: StudioTask,
    repo: AssignmentRepository,
    id: String,
    onBack: () -> Unit,
    onUpdate: (JsonObject) -> Unit
) {
    var grades by remember(active) { mutableStateOf(active.child("grades")) }
    var feedback by remember(active) { mutableStateOf(active.text("feedback")) }
    var attachment by remember { mutableStateOf<JsonObject?>(null) }
    val saveFile = rememberStudioExport("application/octet-stream", task) { output ->
        attachment?.let { output.write(repo.attachment(it.text("path"))) }
    }
    val answers = active.child("answers")
    val document = active.child("document")
    val blocks = document.items("sections").flatMap { it.items("blocks") }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf("") }
    fun submit(action: String, release: Boolean = false) = task.run {
        notice = ""
        val updated = repo.review(id, action, fields("id" to active.text("id"), "expected" to active.text("updated_at"), "feedback" to feedback)
            .with("grades", grades).with("release", release)) as JsonObject
        onUpdate(updated)
        notice = when {
            release -> "Result published"
            action == "return" -> "Returned to learner"
            else -> "Marks saved"
        }
    }
    confirmation?.let { action ->
        val publish = action == "publish"
        val label = if (publish) "Publish result" else "Return to learner"
        ConfirmStudioAction("$label?", if (publish) "The learner will be able to see their result."
            else "Send this submission back to the learner for revision.", label,
            warning = false, onDismiss = { confirmation = null }, onConfirm = {
                confirmation = null
                if (publish) submit("grade", true) else submit("return")
            })
    }
    AssignmentPage("Review submission", onBack, task, footer = {
        if (notice.isNotBlank()) Text(notice, Modifier.padding(bottom = 6.dp), color = MaterialTheme.colorScheme.primary)
        AssignmentPrimary("Save marks", !task.busy) { submit("grade") }
        Row(Modifier.fillMaxWidth()) {
            TextButton({ confirmation = "publish" }, Modifier.weight(1f), enabled = !task.busy) { Text("Publish result") }
            TextButton({ confirmation = "return" }, Modifier.weight(1f), enabled = !task.busy) { Text("Return to learner") }
        }
    }) {
        item { LearnerRow(active, false) }
        if (answers.isEmpty()) item { Text("No responses were recorded for this submission.") }
        itemsIndexed(answers.entries.toList(), key = { _, entry -> entry.key }) { index, (key, value) ->
            val block = blocks.find { it.text("id") == key.substringBefore(':') }
            val question = block?.items("questions")?.find { it.text("id") == key.substringAfter(':') }
            val grade = grades.child(key)
            AssignmentPanel {
                AssignmentBadge(if (question == null) "Response ${index + 1}" else "Question ${index + 1}")
                Text(question?.text("text") ?: block?.text("title").orEmpty().ifBlank { "Learner response" },
                    color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Column(Modifier.fillMaxWidth().background(BrandIndigoLight, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    when (value) {
                        is JsonPrimitive -> Text(value.content, color = TextPrimary)
                        is JsonArray -> value.forEach { entry ->
                            when (entry) {
                                is JsonPrimitive -> Text(entry.content, color = TextPrimary)
                                is JsonObject -> TextButton(enabled = !task.busy, onClick = {
                                    attachment = entry
                                    saveFile(entry.text("name").ifBlank { "answer" })
                                }) { Text(entry.text("name").ifBlank { "Download answer" }) }
                                else -> Unit
                            }
                        }
                        else -> Unit
                    }
                }
                fun gradeValue(change: JsonObject) {
                    notice = ""
                    grades = grades.with(key, change)
                }
                StudioField("Awarded marks", grade.text("marks"), {
                    gradeValue(grade.with("marks", it.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0).with("feedback", grade.text("feedback")))
                }, enabled = !task.busy)
                StudioField("Feedback", grade.text("feedback"), {
                    gradeValue(grade.with("marks", grade.number("marks")).with("feedback", it))
                }, 2, !task.busy)
            }
        }
        item {
            AssignmentPanel {
                StudioField("Overall feedback", feedback, { notice = ""; feedback = it.take(4000) }, 3, !task.busy)
            }
        }
    }
}
