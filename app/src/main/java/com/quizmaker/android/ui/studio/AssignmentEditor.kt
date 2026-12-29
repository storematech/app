package com.quizmaker.android.ui.studio

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.repository.assignmentBlock
import com.quizmaker.android.repository.assignmentSection
import com.quizmaker.android.repository.assignmentTasks
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

private const val MAX_SECTIONS = 30
private const val MAX_BLOCKS = 40

private enum class AssignmentTab(val label: String, val icon: ImageVector) {
    PAGES("Pages", Icons.Default.LibraryBooks),
    ADD("Add", Icons.Default.Add),
    DESIGN("Design", Icons.Default.GridView),
    PUBLISH("Publish", Icons.Default.Publish)
}

private sealed interface AssignmentPanel {
    data class Menu(val tab: AssignmentTab) : AssignmentPanel
    data class Landing(val field: AssignmentLandingField) : AssignmentPanel
    data class Section(val id: String) : AssignmentPanel
    data class Block(val sectionId: String, val blockId: String) : AssignmentPanel
    data object Settings : AssignmentPanel
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssignmentEditor(
    document: JsonObject,
    hasUnsavedChanges: Boolean,
    record: JsonObject?,
    blockLabels: JsonObject,
    task: StudioTask,
    notice: String,
    onBack: () -> Unit,
    onChange: (JsonObject) -> Unit,
    onSave: (String) -> Unit,
    onShare: (String) -> Unit,
    onClose: () -> Unit,
    findChoices: suspend (String) -> List<Pair<String, String>>,
    uploadImage: suspend (Uri) -> String
) {
    val sections = document.items("sections")
    var sectionId by remember { mutableStateOf<String?>(null) }
    val section = sections.find { it.text("id") == sectionId }
    val enabled = !task.busy
    var panel by remember { mutableStateOf<AssignmentPanel?>(null) }
    var previewing by remember { mutableStateOf(false) }
    var pendingImage by remember { mutableStateOf<AssignmentPanel?>(null) }
    var pendingDelete by remember { mutableStateOf<AssignmentPanel?>(null) }
    var closing by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val pageNumber = sections.indexOf(section) + 1
    val pageTitle = section?.text("title")?.ifBlank { "Section $pageNumber" } ?: "Landing page"
    val feedback = remember { SnackbarHostState() }
    val message = task.error ?: notice
    LaunchedEffect(message) { if (message.isNotBlank()) feedback.showSnackbar(message) }

    fun amendSection(id: String, change: (JsonObject) -> JsonObject) =
        onChange(changeAssignmentSection(document, id, change))
    fun amendBlock(sectionId: String, blockId: String, change: (JsonObject) -> JsonObject) =
        amendSection(sectionId) { changeAssignmentBlock(it, blockId, change) }
    fun selectPage(id: String?) { sectionId = id; panel = null }
    fun addSection() {
        if (!enabled || sections.size >= MAX_SECTIONS) return
        val next = assignmentSection("Section ${sections.size + 1}")
        onChange(document.with("sections", JsonArray(sections + next)))
        sectionId = next.text("id")
        panel = AssignmentPanel.Section(next.text("id"))
    }
    fun addBlock(type: String) {
        val destination = section ?: sections.firstOrNull() ?: return
        if (!enabled || destination.items("blocks").size >= MAX_BLOCKS) return
        val block = assignmentBlock(type)
        val id = destination.text("id")
        amendSection(id) { it.with("blocks", JsonArray(it.items("blocks") + block)) }
        sectionId = id
        panel = AssignmentPanel.Block(id, block.text("id"))
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val destination = pendingImage
        pendingImage = null
        if (uri != null && destination != null) task.run {
            val url = uploadImage(uri)
            when (destination) {
                is AssignmentPanel.Block -> amendBlock(destination.sectionId, destination.blockId) { it.with("url", url) }
                is AssignmentPanel.Landing -> onChange(document.with("cover", url))
                else -> Unit
            }
        }
    }
    fun chooseImage(destination: AssignmentPanel) {
        pendingImage = destination
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun leaveEditor() {
        if (!enabled) return
        if (hasUnsavedChanges) confirmLeave = true else onBack()
    }
    BackHandler(onBack = ::leaveEditor)
    Scaffold(
        snackbarHost = { SnackbarHost(feedback) },
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        Modifier.clickable(enabled = enabled, onClickLabel = "Rename assignment") {
                            panel = AssignmentPanel.Landing(AssignmentLandingField.TITLE)
                        },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(document.text("title").ifBlank { "Untitled assignment" }, Modifier.weight(1f, fill = false),
                            fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Default.Edit, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = ::leaveEditor, enabled = enabled) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(
                        enabled = enabled && hasUnsavedChanges && document.text("title").isNotBlank(),
                        onClick = { onSave("save") }
                    ) { Icon(Icons.Default.Save, "Save draft") }
                    IconButton(enabled = enabled, onClick = { previewing = true }) { Icon(Icons.Default.Visibility, "Preview assignment") }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                AssignmentTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = when (panel) {
                            is AssignmentPanel.Landing -> tab == AssignmentTab.DESIGN
                            is AssignmentPanel.Section -> tab == AssignmentTab.PAGES
                            is AssignmentPanel.Block -> tab == AssignmentTab.ADD
                            AssignmentPanel.Settings -> tab == AssignmentTab.PUBLISH
                            else -> (panel as? AssignmentPanel.Menu)?.tab == tab
                        },
                        onClick = { panel = AssignmentPanel.Menu(tab) },
                        enabled = enabled,
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Box(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                AssignmentPageNavigator(pageTitle, pageNumber, sections.size + 1, enabled) { page ->
                    selectPage(sections.getOrNull(page - 1)?.text("id"))
                }
            }
            if (section == null) {
                LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(14.dp)) {
                    item {
                        AssignmentLandingPreview(document, onEdit = if (enabled) {
                            { field -> panel = AssignmentPanel.Landing(field) }
                        } else null)
                        Text(
                            if (hasUnsavedChanges) "Unsaved changes" else "Changes saved",
                            Modifier.padding(top = 9.dp, start = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                key(section.text("id")) {
                    AssignmentSectionEditorPreview(
                        section = section,
                        blockLabels = blockLabels,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        onEditTitle = { panel = AssignmentPanel.Section(section.text("id")) },
                        onEdit = { panel = AssignmentPanel.Block(section.text("id"), it) },
                        onMove = { from, target ->
                            amendSection(section.text("id")) {
                                it.with("blocks", JsonArray(moveAssignmentItem(it.items("blocks"), from, target)))
                            }
                        },
                        onAdd = { panel = AssignmentPanel.Menu(AssignmentTab.ADD) }
                    )
                }
            }
            AssignmentPageStrip(sections, section?.text("id"), enabled, ::selectPage)
        }
    }

    when (val active = panel) {
        is AssignmentPanel.Menu -> StudioEditorSheet(
            title = when (active.tab) {
                AssignmentTab.PAGES -> "Assignment pages"
                AssignmentTab.ADD -> "Add to assignment"
                AssignmentTab.DESIGN -> "Landing page design"
                AssignmentTab.PUBLISH -> "Save and publish"
            },
            onDismiss = { panel = null }
        ) {
            when (active.tab) {
                AssignmentTab.PAGES -> {
                    StudioEditorAction("Landing page", Icons.Default.LibraryBooks, enabled) { selectPage(null) }
                    sections.forEachIndexed { index, entry ->
                        StudioEditorAction(entry.text("title").ifBlank { "Section ${index + 1}" }, Icons.Default.LibraryBooks, enabled,
                            description = "${entry.items("blocks").size} blocks") { selectPage(entry.text("id")) }
                    }
                    StudioEditorAction("Add section", Icons.Default.Add, enabled && sections.size < MAX_SECTIONS, onClick = ::addSection)
                    if (section != null) StudioEditorAction("Manage this section", Icons.Default.Settings, enabled) {
                        panel = AssignmentPanel.Section(section.text("id"))
                    }
                }
                AssignmentTab.ADD -> {
                    StudioEditorAction("Add section", Icons.Default.LibraryBooks, enabled && sections.size < MAX_SECTIONS, onClick = ::addSection)
                    val count = (section ?: sections.firstOrNull())?.items("blocks")?.size ?: MAX_BLOCKS
                    val linkedItems = setOf("quiz", "question", "flashcards")
                    val options = blockLabels.keys
                    val groups = listOf(
                        "Learner responses" to options.filter { it in assignmentTasks },
                        "Linked learning activities" to options.filter { it in linkedItems },
                        "Content and resources" to options.filterNot { it in assignmentTasks || it in linkedItems }
                    )
                    groups.forEach { (label, types) ->
                        if (types.isNotEmpty()) {
                            Text(label, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary)
                            types.forEach { type ->
                                StudioEditorAction(blockLabels.text(type), Icons.Default.ListAlt, enabled && count < MAX_BLOCKS) { addBlock(type) }
                            }
                        }
                    }
                }
                AssignmentTab.DESIGN -> AssignmentLandingDesign(document, enabled, onChange)
                AssignmentTab.PUBLISH -> {
                    val hasTitle = document.text("title").isNotBlank()
                    val status = record?.text("status")
                    StudioEditorAction(
                        if (status in listOf("published", "scheduled")) "Publish changes" else "Publish assignment",
                        Icons.Default.Publish, enabled && status != "template" && hasTitle
                    ) {
                        panel = null
                        onSave("publish")
                    }
                    StudioEditorAction("Save draft", Icons.Default.Save, enabled && hasTitle) { panel = null; onSave("save") }
                    StudioEditorAction("Save as template", Icons.Default.ContentCopy, enabled && hasTitle) { panel = null; onSave("template") }
                    StudioEditorAction("Access and grading settings", Icons.Default.Settings, enabled) { panel = AssignmentPanel.Settings }
                    if (status == "published" || status == "scheduled") {
                        StudioEditorAction("Share assignment", Icons.Default.Share, enabled) { onShare(record?.text("share_id").orEmpty()) }
                        StudioEditorAction("Close assignment", Icons.Default.Close, enabled) { panel = null; closing = true }
                    }
                }
            }
        }
        is AssignmentPanel.Landing -> {
            StudioEditorSheet(active.field.label, onDismiss = { panel = null }) {
                AssignmentLandingFieldEditor(
                    document, active.field, enabled, onChange,
                    onUpload = { chooseImage(active) }, onDone = { panel = null }
                )
            }
        }
        is AssignmentPanel.Section -> {
            val entry = sections.find { it.text("id") == active.id }
            if (entry != null) StudioEditorSheet("Edit section", onDismiss = { panel = null }) {
                AssignmentSectionFields(entry, enabled, update = { next ->
                    amendSection(active.id) { next }
                })
                val index = sections.indexOf(entry)
                fun move(to: Int) {
                    val id = sections[to].text("id")
                    onChange(document.with("sections", JsonArray(moveAssignmentItem(sections, active.id, id))))
                }
                StudioEditorAction("Move section up", Icons.Default.ArrowUpward, enabled && index > 0) { move(index - 1) }
                StudioEditorAction("Move section down", Icons.Default.ArrowDownward, enabled && index < sections.lastIndex) { move(index + 1) }
                StudioEditorAction("Delete section", Icons.Default.DeleteOutline, enabled && sections.size > 1) {
                    panel = null
                    pendingDelete = active
                }
                AssignmentEditorDone(enabled) { panel = null }
            }
        }
        is AssignmentPanel.Block -> {
            val entry = sections.find { it.text("id") == active.sectionId }
            val blocks = entry?.items("blocks").orEmpty()
            val block = blocks.find { it.text("id") == active.blockId }
            if (block != null) StudioEditorSheet(blockLabels.text(block.text("type")).ifBlank { "Edit block" }, { panel = null }) {
                AssignmentBlockFields(block, enabled, task, findChoices, { chooseImage(active) }) { change ->
                    amendBlock(active.sectionId, active.blockId, change)
                }
                val index = blocks.indexOf(block)
                fun move(to: Int) {
                    val id = blocks[to].text("id")
                    amendSection(active.sectionId) { it.with("blocks", JsonArray(moveAssignmentItem(blocks, active.blockId, id))) }
                }
                StudioEditorAction("Move block up", Icons.Default.ArrowUpward, enabled && index > 0) { move(index - 1) }
                StudioEditorAction("Move block down", Icons.Default.ArrowDownward, enabled && index < blocks.lastIndex) { move(index + 1) }
                StudioEditorAction("Duplicate block", Icons.Default.ContentCopy, enabled && blocks.size < MAX_BLOCKS) {
                    val copy = block.with("id", studioId())
                    amendSection(active.sectionId) {
                        it.with("blocks", JsonArray(blocks.toMutableList().apply { add(index + 1, copy) }))
                    }
                    panel = active.copy(blockId = copy.text("id"))
                }
                StudioEditorAction("Delete block", Icons.Default.DeleteOutline, enabled) { panel = null; pendingDelete = active }
                AssignmentEditorDone(enabled) { panel = null }
            }
        }
        AssignmentPanel.Settings -> StudioEditorSheet("Access and grading settings", { panel = null }) {
            AssignmentSettings(document.child("settings"), findChoices, task) { onChange(document.with("settings", it)) }
            AssignmentEditorDone(enabled) { panel = null }
        }
        null -> Unit
    }

    pendingDelete?.let { item ->
        val sectionDelete = item is AssignmentPanel.Section
        ConfirmStudioAction(if (sectionDelete) "Delete section?" else "Delete block?",
            if (sectionDelete) "This removes the section and its blocks from the draft." else "This removes the block from the draft.",
            "Delete", onDismiss = { pendingDelete = null }) {
            when (item) {
                is AssignmentPanel.Section -> {
                    if (sections.size > 1) {
                        val next = sections.filterNot { it.text("id") == item.id }
                        onChange(document.with("sections", JsonArray(next)))
                        sectionId = next.firstOrNull()?.text("id")
                    }
                }
                is AssignmentPanel.Block -> amendSection(item.sectionId) {
                    it.with("blocks", JsonArray(it.items("blocks").filterNot { block -> block.text("id") == item.blockId }))
                }
                else -> Unit
            }
            pendingDelete = null
        }
    }
    if (closing) ConfirmStudioAction("Close assignment?", "Learners will no longer be able to start this assignment.",
        "Close assignment", onDismiss = { closing = false }) { closing = false; onClose() }
    if (confirmLeave) ConfirmStudioAction(
        "Discard unsaved changes?",
        "Save a draft from the editor to keep your changes.",
        "Discard changes",
        onDismiss = { confirmLeave = false },
        onConfirm = onBack
    )
    if (previewing) AssignmentLearnerPreview(document, blockLabels, pageNumber, onDismiss = { previewing = false })
}

@Composable
private fun AssignmentPageStrip(
    sections: List<JsonObject>,
    current: String?,
    enabled: Boolean,
    onSelect: (String?) -> Unit
) {
    val list = rememberLazyListState()
    val active = sections.indexOfFirst { it.text("id") == current } + 1
    LaunchedEffect(active, sections.size) {
        if (list.layoutInfo.visibleItemsInfo.none { it.index == active }) list.scrollToItem(active)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        LazyRow(state = list, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(current == null, { onSelect(null) }, { Text("Landing") }, enabled = enabled) }
            items(sections, key = { it.text("id") }) { section ->
                FilterChip(current == section.text("id"), { onSelect(section.text("id")) },
                    { Text(section.text("title").ifBlank { "Section" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    enabled = enabled, modifier = Modifier.widthIn(max = 180.dp))
            }
        }
    }
}

@Composable
private fun AssignmentSectionEditorPreview(
    section: JsonObject,
    blockLabels: JsonObject,
    enabled: Boolean,
    modifier: Modifier,
    onEditTitle: () -> Unit,
    onEdit: (String) -> Unit,
    onMove: (String, String) -> Unit,
    onAdd: () -> Unit
) {
    val blocks = section.items("blocks")
    val list = rememberLazyListState()
    val reorder = remember(list) { StudioReorderState(list) }

    LazyColumn(state = list, modifier = modifier, contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            AssignmentSectionHeader(section, onEditTitle.takeIf { enabled })
            if (blocks.size > 1) Text("Drag a block handle to reorder this section.", Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(blocks, key = { it.text("id") }) { block ->
            val id = block.text("id")
            val handle: @Composable (() -> Unit)? = if (enabled && blocks.size > 1) {
                {
                    StudioReorderHandle(id,
                        "Drag to reorder ${block.text("title").ifBlank { blockLabels.text(block.text("type")) }}",
                        reorder, onMove)
                }
            } else null
            AssignmentVisualBlock(block, blockLabels, reorder.targetKey == id, if (enabled) ({ onEdit(id) }) else null, handle)
        }
        item {
            Button(onClick = onAdd, enabled = enabled && blocks.size < MAX_BLOCKS,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.Add, null, Modifier.size(20.dp))
                Text("Add block", Modifier.padding(start = 6.dp))
            }
        }
    }
}
