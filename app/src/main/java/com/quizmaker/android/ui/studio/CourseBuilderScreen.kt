package com.quizmaker.android.ui.studio

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.CourseAttachment
import com.quizmaker.android.repository.CourseChoice
import com.quizmaker.android.repository.StudioFailure
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.jsonValue
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import com.quizmaker.android.ui.common.*
import kotlinx.serialization.json.JsonObject

private enum class CoursePage { LIST, CREATE, EDIT, DETAILS, CONTENT, PREVIEW }
private enum class CourseItemType(val label: String) {
    SLIDE("Slide or media"), QUIZ("Quiz"), GAME("Game")
}

private val courseTemplates = mapOf(
    "Blank" to emptyList(),
    "Lesson" to listOf("Learning objectives", "Lesson and worked example", "Practice and recap"),
    "Workshop" to listOf("Workshop brief", "Guided demonstration", "Independent practice and reflection")
)

private fun courseText(caption: String) = fields("block_type" to "slide", "slide_caption" to caption, "slide_media_type" to "image")

@Composable
internal fun CourseBuilderScreen(back: () -> Unit, viewModel: TeachingToolsViewModel = hiltViewModel()) {
    val repo = viewModel.repository
    val context = LocalContext.current
    val task = rememberStudioTask()
    var page by remember { mutableStateOf(CoursePage.LIST) }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var starterTemplate by remember { mutableStateOf("Blank") }
    var courses by remember { mutableStateOf<List<JsonObject>?>(null) }
    var course by remember { mutableStateOf<JsonObject?>(null) }
    var blocks by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var choices by remember { mutableStateOf<List<CourseChoice>>(emptyList()) }
    var editingBlock by remember { mutableStateOf<JsonObject?>(null) }
    var deletingBlock by remember { mutableStateOf<JsonObject?>(null) }
    var previewReturn by remember { mutableStateOf(CoursePage.EDIT) }
    val libraryScroll = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(CourseFilter.ALL) }
    val goBack: () -> Unit = {
        if (!task.busy) when (page) {
            CoursePage.LIST -> back()
            CoursePage.CREATE, CoursePage.EDIT -> page = CoursePage.LIST
            CoursePage.PREVIEW -> page = previewReturn
            CoursePage.DETAILS, CoursePage.CONTENT -> page = CoursePage.EDIT
        }
    }
    fun refresh() = task.run { courses = repo.courses() }
    var deletingCourse by remember { mutableStateOf<JsonObject?>(null) }
    fun open(item: JsonObject, destination: CoursePage = CoursePage.EDIT) = task.run {
        val id = item.text("id")
        course = repo.course(id)
        blocks = repo.blocks(id)
        choices = repo.choices()
        previewReturn = CoursePage.LIST
        page = destination
    }
    BackHandler(page != CoursePage.LIST, goBack)
    LaunchedEffect(Unit) { refresh() }
    if (showGuide) {
        CourseBuilderGuide(
            back = { showGuide = false },
            onCreate = {
                starterTemplate = "Lesson"
                showGuide = false
                page = CoursePage.CREATE
            }
        )
        return
    }
    val current = course
    val title = when (page) {
        CoursePage.LIST -> "Course Builder"
        CoursePage.CREATE -> "Create course"
        CoursePage.DETAILS -> "Course details"
        CoursePage.CONTENT -> if (editingBlock == null) "Add course item" else "Edit course item"
        CoursePage.PREVIEW -> "Course preview"
        CoursePage.EDIT -> "Edit course"
    }
    if (page == CoursePage.LIST) {
        CourseLibrary(
            courses = courses, task = task, scroll = libraryScroll,
            query = query, search = { query = it }, filter = filter, select = { filter = it },
            back = goBack, refresh = ::refresh, demo = { showGuide = true },
            create = { starterTemplate = "Blank"; page = CoursePage.CREATE },
            edit = { open(it) }, preview = { open(it, CoursePage.PREVIEW) },
            share = { shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/coursecertificate/$it") },
            delete = { deletingCourse = it }
        )
    } else StudioScreen(title, goBack, task,
        customBar = { FeatureBar(title, goBack) },
        footer = if (page == CoursePage.EDIT) {
            {
                Button(onClick = { editingBlock = null; page = CoursePage.CONTENT }, enabled = !task.busy,
                    shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                    Icon(Icons.Default.Add, null)
                    Text(" Add item")
                }
            }
        } else null
    ) {
        when (page) {
            CoursePage.LIST -> Unit
            CoursePage.CREATE, CoursePage.DETAILS -> {
                val existing = current.takeIf { page == CoursePage.DETAILS }
                key(page) {
                    CourseDetailsForm(existing, !task.busy, starterTemplate) { name, description, certificates, template ->
                        task.run {
                            val updated = repo.saveCourse(existing, name, description, certificates)
                            val id = updated.text("id")
                            course = updated
                            courses = listOf(updated) + courses.orEmpty().filterNot { it.text("id") == id }
                            page = CoursePage.EDIT
                            if (existing == null) {
                                blocks = emptyList()
                                template.forEach { caption ->
                                    blocks = blocks + repo.saveBlock(id, null, courseText(caption))
                                }
                                choices = repo.choices()
                            } else blocks = repo.blocks(id)
                        }
                    }
                }
            }
            CoursePage.EDIT -> if (current != null) {
                val id = current.text("id")
                val published = current.flag("is_published")
                CourseSummary(current, blocks.size)
                StudioFormPanel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { page = CoursePage.DETAILS }, modifier = Modifier.weight(1f), enabled = !task.busy) { Text("Edit details") }
                        OutlinedButton(onClick = { previewReturn = CoursePage.EDIT; page = CoursePage.PREVIEW }, modifier = Modifier.weight(1f), enabled = !task.busy) { Text("Preview") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            task.run {
                                val updated = repo.publishCourse(current, !published)
                                course = updated
                                courses = courses.orEmpty().map { if (it.text("id") == id) updated else it }
                            }
                        }, enabled = !task.busy && (published || blocks.isNotEmpty()), modifier = Modifier.weight(1f)) {
                            Text(if (published) "Unpublish" else "Publish")
                        }
                        if (published) OutlinedButton(onClick = {
                            shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/coursecertificate/${current.text("slug")}")
                        }, modifier = Modifier.weight(1f), enabled = !task.busy) { Text("Share course") }
                    }
                }
                FeatureSection("Course content")
                if (blocks.isEmpty()) EmptyState(Icons.Default.Layers, "Start your first lesson",
                    "Add a slide, quiz or game before publishing.")
                blocks.forEachIndexed { index, block ->
                    CourseBlock(index, block, choices, enabled = !task.busy,
                        edit = { editingBlock = block; page = CoursePage.CONTENT },
                        remove = { deletingBlock = block })
                }
            }
            CoursePage.CONTENT -> if (current != null) key(editingBlock?.text("id")) {
                CourseItemForm(editingBlock, choices, task, upload = { repo.uploadCourseAttachment(current.text("id"), it) }) { payload ->
                    task.run {
                        repo.saveBlock(current.text("id"), editingBlock, payload)
                        blocks = repo.blocks(current.text("id"))
                        page = CoursePage.EDIT
                    }
                }
            }
            CoursePage.PREVIEW -> if (current != null) {
                CourseSummary(current, blocks.size)
                FeatureSection("Course content")
                if (blocks.isEmpty()) EmptyState(Icons.Default.Layers, "No course items yet")
                blocks.forEachIndexed { index, block ->
                    CourseBlock(index, block, choices)
                }
            }
        }
    }
    deletingCourse?.let { item ->
        ConfirmStudioAction("Delete course?", "Remove “${item.text("title")}” and its course content?", "Delete",
            onDismiss = { deletingCourse = null },
            onConfirm = {
                deletingCourse = null
                task.run {
                    repo.deleteCourse(item.text("id"))
                    courses = courses.orEmpty() - item
                }
            })
    }
    deletingBlock?.let { target ->
        ConfirmStudioAction("Remove course item?", "This removes the item from this course.", "Remove", onDismiss = { deletingBlock = null },
            onConfirm = {
                deletingBlock = null
                if (current != null) task.run {
                    repo.deleteBlock(current.text("id"), target.text("id"))
                    blocks = blocks.filterNot { it.text("id") == target.text("id") }
                }
            })
    }
}

private fun courseItemTitle(block: JsonObject, choices: List<CourseChoice>): String = when (block.text("block_type")) {
    "quiz" -> choices.firstOrNull { it.id == block.text("quiz_id") }?.title ?: "Quiz"
    "game" -> choices.firstOrNull { it.id == block.text("game_id") }?.title ?: "Game"
    else -> block.text("slide_caption").ifBlank { courseItemKind(block) }
}

private fun courseItemKind(block: JsonObject): String = when (block.text("block_type")) {
    "quiz" -> "Quiz"
    "game" -> "Game"
    else -> when (block.text("slide_media_type")) {
        "video" -> "Video"
        "audio" -> "Audio"
        "pptx" -> "PowerPoint"
        else -> if (block.text("slide_image_url").isBlank()) "Text slide" else "Image slide"
    }
}

@Composable
private fun CourseDetailsForm(
    course: JsonObject?,
    enabled: Boolean,
    initialTemplate: String,
    save: (String, String, Boolean, List<String>) -> Unit
) {
    var title by remember { mutableStateOf(course?.text("title").orEmpty()) }
    var description by remember { mutableStateOf(course?.text("description").orEmpty()) }
    var certificates by remember { mutableStateOf(course?.flag("certification") == true) }
    var template by remember { mutableStateOf(initialTemplate) }
    if (course == null) {
        FeatureSection("Choose a starting point")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            courseTemplates.forEach { (name, outline) ->
                val active = template == name
                Surface(modifier = Modifier.fillMaxWidth().selectable(active, enabled, Role.RadioButton) { template = name },
                    shape = RoundedCornerShape(16.dp), color = if (active) BrandIndigoLight else SurfaceWhite,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else BorderGray)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(active, onClick = null, enabled = enabled)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(name, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(if (outline.isEmpty()) "Start with an empty course." else outline.joinToString("  ·  "),
                                fontSize = 13.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
    StudioFormPanel {
        FeatureSection("Course information")
        CourseField("Course title", title, { title = it.take(120) }, enabled = enabled)
        CourseField("Description", description, { description = it.take(2000) }, lines = 3, enabled = enabled)
        HorizontalDivider(color = BorderGray)
        Row(Modifier.fillMaxWidth().toggleable(certificates, enabled, Role.Switch) { certificates = it },
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.WorkspacePremium, null, tint = MaterialTheme.colorScheme.primary)
            Text("Issue course certificates", Modifier.weight(1f).padding(horizontal = 10.dp))
            Switch(checked = certificates, onCheckedChange = null, enabled = enabled)
        }
    }
    Button(enabled = enabled && title.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        onClick = { save(title, description, certificates, courseTemplates.getValue(template)) }) {
        Text(if (course == null) "Create course" else "Save details")
    }
}

@Composable
private fun CourseItemForm(
    original: JsonObject?,
    choices: List<CourseChoice>,
    task: StudioTask,
    upload: suspend (Uri) -> CourseAttachment,
    save: (JsonObject) -> Unit
) {
    var kind by remember { mutableStateOf(when (original?.text("block_type")) {
        "quiz" -> CourseItemType.QUIZ
        "game" -> CourseItemType.GAME
        else -> CourseItemType.SLIDE
    }) }
    var caption by remember { mutableStateOf(original?.text("slide_caption").orEmpty()) }
    var mediaUrl by remember { mutableStateOf(original?.text("slide_image_url").orEmpty()) }
    var mediaType by remember { mutableStateOf(original?.text("slide_media_type")?.ifBlank { "image" } ?: "image") }
    var choiceId by remember { mutableStateOf(original?.text("quiz_id")?.ifBlank { original.text("game_id") }.orEmpty()) }
    var pass by remember { mutableStateOf(original?.text("pass_mark").orEmpty()) }
    var search by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) task.run {
            val media = upload(uri)
            mediaUrl = media.url
            mediaType = media.type
        }
    }
    FeatureSection("Item type")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CourseItemType.entries.forEach { type ->
            FilterChip(selected = kind == type, onClick = { if (kind != type) { kind = type; choiceId = "" } },
                enabled = !task.busy, label = { Text(type.label) },
                shape = RoundedCornerShape(13.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
        }
    }
    val candidates = choices.filter { it.kind == null && kind == CourseItemType.QUIZ || it.kind != null && kind == CourseItemType.GAME }
    val choice = candidates.firstOrNull { it.id == choiceId }
    StudioFormPanel {
        FeatureSection(when (kind) {
            CourseItemType.SLIDE -> "Slide content"
            CourseItemType.QUIZ -> "Choose a quiz"
            CourseItemType.GAME -> "Choose a game"
        })
        if (kind == CourseItemType.SLIDE) {
            CourseField("Slide caption", caption, { caption = it.take(3000) }, lines = 4, enabled = !task.busy)
            CourseField("Media or YouTube link (optional)", mediaUrl, {
                mediaUrl = it.take(600)
                if (it.contains("youtu.be", true) || it.contains("youtube.com", true)) mediaType = "video"
            }, enabled = !task.busy)
            if (mediaUrl.isNotBlank()) FlowRow( horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("image" to "Image", "video" to "Video", "audio" to "Audio", "pptx" to "PowerPoint").forEach { (id, label) ->
                    FilterChip(selected = mediaType == id, onClick = { mediaType = id }, label = { Text(label) }, enabled = !task.busy)
                }
            }
            OutlinedButton(onClick = {
                picker.launch(arrayOf("image/*", "video/*", "audio/*", "application/vnd.ms-powerpoint",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation"))
            }, enabled = !task.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.CloudUpload, null)
                Text(" Upload media")
            }
            Text("Images, video, audio or PowerPoint", color = TextSecondary, fontSize = 13.sp)
        } else {
            CourseField(if (kind == CourseItemType.QUIZ) "Search quizzes" else "Search games", search, { search = it }, enabled = !task.busy)
            val matches = candidates.filter { it.title.contains(search.trim(), ignoreCase = true) }
            if (matches.isEmpty()) Text("No matching items.")
            Column(Modifier.selectableGroup()) {
                matches.take(30).forEach { item ->
                    Row(Modifier.fillMaxWidth().selectable(choiceId == item.id, !task.busy, Role.RadioButton) { choiceId = item.id }
                        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = choiceId == item.id, onClick = null, enabled = !task.busy)
                        Text(item.title, Modifier.padding(start = 10.dp))
                    }
                }
            }
            if (matches.size > 30) Text("Search to find more items.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (kind == CourseItemType.QUIZ) CourseField("Pass mark % (optional)", pass, { pass = it.filter(Char::isDigit).take(3) })
        }
    }
    val valid = if (kind == CourseItemType.SLIDE) caption.isNotBlank() || mediaUrl.isNotBlank() else choice != null
    Button(enabled = !task.busy && valid, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp), onClick = {
        if (kind == CourseItemType.SLIDE && mediaUrl.isNotBlank() && !isCourseUrl(mediaUrl)) {
            task.run { throw StudioFailure("Enter a valid HTTPS media link.") }
            return@Button
        }
        val payload = fields("block_type" to kind.name.lowercase())
            .with("slide_caption", caption.trim().takeIf { kind == CourseItemType.SLIDE && it.isNotEmpty() }.jsonValue())
            .with("slide_image_url", mediaUrl.trim().takeIf { kind == CourseItemType.SLIDE && it.isNotEmpty() }.jsonValue())
            .with("slide_media_type", mediaType.takeIf { kind == CourseItemType.SLIDE }.jsonValue())
            .with("quiz_id", choice?.id.takeIf { kind == CourseItemType.QUIZ }.jsonValue())
            .with("game_id", choice?.id.takeIf { kind == CourseItemType.GAME }.jsonValue())
            .with("game_type", choice?.kind?.key.takeIf { kind == CourseItemType.GAME }.jsonValue())
            .with("pass_mark", if (kind == CourseItemType.QUIZ && pass.isNotEmpty()) kotlinx.serialization.json.JsonPrimitive(pass.toInt().coerceIn(0, 100))
                else kotlinx.serialization.json.JsonNull)
        save(payload)
    }) { Text("Save item") }
}

private fun isCourseUrl(value: String): Boolean = runCatching {
    val uri = java.net.URI(value.trim())
    uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.userInfo == null
}.getOrDefault(false)

@Composable
private fun CourseField(label: String, value: String, change: (String) -> Unit, lines: Int = 1, enabled: Boolean = true) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), enabled = enabled, label = { Text(label) },
        minLines = lines, singleLine = lines == 1, shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = AppBackground, unfocusedBorderColor = BorderGray))
}

@Composable
private fun CourseSummary(course: JsonObject, count: Int) {
    val status = if (course.flag("is_published")) "Published" else "Draft"
    val items = if (count == 1) "1 item" else "$count items"
    val certificate = course.flag("certification")
    FeatureSummary(course.text("title").ifBlank { "Untitled course" },
        listOfNotNull(status, items, "Certificate included".takeIf { certificate }).joinToString("  ·  "),
        if (certificate) Icons.Default.WorkspacePremium else Icons.Default.AutoStories)
    val description = course.text("description")
    if (description.isNotBlank()) Text(description, color = TextSecondary, fontSize = 14.sp)
}

@Composable
private fun CourseBlock(index: Int, block: JsonObject, choices: List<CourseChoice>, enabled: Boolean = true,
    edit: (() -> Unit)? = null, remove: (() -> Unit)? = null) {
    val number = index + 1
    val type = block.text("block_type")
    val media = block.text("slide_media_type")
    val icon = when (type) {
        "quiz" -> Icons.Default.Quiz
        "game" -> Icons.Default.SportsEsports
        else -> when (media) {
            "video" -> Icons.Default.PlayCircleOutline
            "audio" -> Icons.Default.Headphones
            "pptx" -> Icons.Default.Slideshow
            else -> Icons.Default.Article
        }
    }
    Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FeatureIcon(icon)
            Text("$number  ·  ${courseItemKind(block)}", Modifier.weight(1f).padding(start = 10.dp),
                color = TextSecondary, fontSize = 14.sp)
            if (edit != null) IconButton(edit, enabled = enabled) { Icon(Icons.Default.Edit, "Edit item $number") }
            if (remove != null) IconButton(remove, enabled = enabled) {
                Icon(Icons.Default.DeleteOutline, "Remove item $number", tint = ErrorRed)
            }
        }
        val title = courseItemTitle(block, choices)
        if (title != courseItemKind(block) || type != "slide" || block.text("slide_caption").isNotBlank()) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        if (edit == null && media == "image" && block.text("slide_image_url").isNotBlank()) {
            AsyncImage(block.text("slide_image_url"), "Course image", Modifier.fillMaxWidth().heightIn(max = 220.dp))
        }
        val pass = block.text("pass_mark")
        if (type == "quiz" && pass.isNotBlank()) Text("Pass mark $pass%", color = TextSecondary, fontSize = 13.sp)
    }
}
