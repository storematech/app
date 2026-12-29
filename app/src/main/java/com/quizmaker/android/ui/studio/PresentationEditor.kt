package com.quizmaker.android.ui.studio

import com.quizmaker.android.ui.common.YunoAlertDialog
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.repository.MAX_ILLUSTRATION_DESCRIPTION
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.newPresentationSlide
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

private const val MAX_SLIDES = 30

private val slideLayouts = listOf(
    "cover" to "Title slide",
    "bullets" to "Bullet points",
    "comparison" to "Two columns",
    "image-right" to "Image right",
    "image-left" to "Image left",
    "quote" to "Quote"
)

private enum class EditorPanel(val label: String, val icon: ImageVector) {
    SLIDES("Slides", Icons.Default.Slideshow),
    LAYOUT("Layout", Icons.Default.GridView),
    EDIT("Edit", Icons.Default.TextFields),
    FILE("File", Icons.Default.FolderOpen),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PresentationEditor(
    deck: JsonObject,
    theme: JsonObject,
    themes: List<JsonObject>,
    definitions: JsonObject,
    task: StudioTask,
    notice: String,
    draftStatus: String,
    onBack: () -> Unit,
    onChange: (JsonObject) -> Unit,
    onSave: () -> Unit,
    onDownload: () -> Unit,
    loadImage: suspend (String) -> ByteArray,
    importImage: suspend (Uri) -> String,
    generateImage: suspend (JsonObject, String) -> JsonObject
) {
    val slides = remember(deck) { deck.items("slides") }
    var slideId by remember(deck.text("id")) { mutableStateOf(slides.firstOrNull()?.text("id")) }
    val index = slides.indexOfFirst { it.text("id") == slideId }.coerceAtLeast(0)
    val slide = slides.getOrNull(index) ?: return
    val scene = remember(slide, theme, definitions) { slideScene(slide, theme, definitions) }
    var selected by remember(slide.text("id"), slide.text("layout")) { mutableStateOf<String?>(null) }
    var panel by remember { mutableStateOf<EditorPanel?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deletingId by remember { mutableStateOf<String?>(null) }
    var actionsId by remember { mutableStateOf<String?>(null) }
    var moveId by remember { mutableStateOf<String?>(null) }
    var choosingTheme by remember { mutableStateOf(false) }
    var presenting by remember { mutableStateOf(false) }
    var pendingImageSlideId by remember { mutableStateOf<String?>(null) }
    var descriptions by remember(deck.text("id")) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val enabled = !task.busy
    val title = deck.text("title").ifBlank { "Untitled presentation" }
    val feedback = remember { SnackbarHostState() }
    val message = task.error ?: notice
    LaunchedEffect(message) {
        if (message.isNotBlank()) feedback.showSnackbar(message)
    }

    fun selectSlide(position: Int) {
        slideId = slides.getOrNull(position)?.text("id") ?: return
        selected = null
    }
    fun replaceSlides(next: List<JsonObject>, position: Int) {
        slideId = next[position].text("id")
        selected = null
        onChange(deck.with("slides", JsonArray(next)))
    }
    fun moveSlide(id: String, to: Int) {
        val from = slides.indexOfFirst { it.text("id") == id }
        val moved = moveStudioItem(slides, from, to)
        if (moved !== slides) replaceSlides(moved, to)
    }
    fun updateSlide(target: String = slide.text("id"), change: (JsonObject) -> JsonObject) {
        onChange(deck.with("slides", JsonArray(slides.map { if (it.text("id") == target) change(it) else it })))
    }
    fun addSlide() {
        if (slides.size >= MAX_SLIDES || !enabled) return
        val next = slides.toMutableList().apply { add(index + 1, newPresentationSlide()) }
        replaceSlides(next, index + 1)
        panel = null
    }
    fun editElement(field: String) {
        if (!enabled) return
        selected = field
        panel = EditorPanel.EDIT
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = pendingImageSlideId
        pendingImageSlideId = null
        if (uri != null && target != null) task.run {
            val path = importImage(uri)
            updateSlide(target) { it.with("imagePath", path).withVisibleImageLayout() }
        }
    }

    BackHandler { if (enabled) onBack() }
    val imagePath = slide.text("imagePath")
    val image = rememberPresentationImage(imagePath, loadImage)
    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(feedback) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite),
                title = {
                    Row(Modifier.clickable(enabled = enabled, onClickLabel = "Rename presentation") { renaming = true },
                        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f, fill = false)) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
                            if (draftStatus.isNotEmpty()) {
                                Text(draftStatus, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(enabled = enabled, onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = onSave, enabled = enabled) {
                        Icon(Icons.Default.Save, "Save presentation", tint = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                        shape = RoundedCornerShape(14.dp),
                        enabled = enabled,
                        onClick = { presenting = true },
                        modifier = Modifier.padding(end = 8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                        Text("Preview")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceWhite) {
                EditorPanel.entries.forEach { item ->
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = BrandIndigoLight,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary),
                        selected = panel == item || (panel == null && item == EditorPanel.EDIT && selected != null),
                        enabled = enabled,
                        onClick = {
                            if (item == EditorPanel.EDIT && scene.bounds(selected) == null) selected = scene.text.firstOrNull()?.field
                            panel = item
                        },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                val stageWidth = minOf(maxWidth, maxHeight * (16f / 9f))
                if (stageWidth > 0.dp) Surface(
                    modifier = Modifier.width(stageWidth),
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 5.dp
                ) {
                    SlidePreview(slide, theme, definitions, image, interaction = if (enabled) SlideInteraction(
                        selected = selected,
                        select = { selected = it },
                        edit = ::editElement,
                        changeBounds = { field, box -> updateSlide { editSlideBounds(it, field, box) } }
                    ) else null)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp, 6.dp).background(BrandIndigoLight, RoundedCornerShape(14.dp)).heightIn(min = 50.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val field = selected
                Column(Modifier.weight(1f)) {
                    if (field == null) Text("Tap text or an image to edit it", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else {
                        Text(slideFieldLabel(field), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text("Drag to move · Drag a corner to resize", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
                if (field != null) TextButton(enabled = enabled, onClick = { editElement(field) }) {
                    Text(if (field == "image") "Edit image" else "Edit text")
                }
            }
            SlideFilmstrip(slides, index, theme, definitions, image, enabled, ::selectSlide, ::addSlide,
                onMove = { from, target -> moveSlide(from, slides.indexOfFirst { it.text("id") == target }) },
                onHold = { actionsId = it })
        }
    }

    val activePanel = panel
    if (activePanel != null) StudioEditorSheet(
        title = when (activePanel) {
            EditorPanel.SLIDES -> "Slide ${index + 1} of ${slides.size}"
            EditorPanel.LAYOUT -> "Slide layout"
            EditorPanel.EDIT -> "Edit slide"
            EditorPanel.FILE -> "Presentation file"
        },
        onDismiss = { panel = null }
    ) {
        when (activePanel) {
            EditorPanel.SLIDES -> {
                StudioEditorAction("Add slide", Icons.Default.Add, enabled = enabled && slides.size < MAX_SLIDES, onClick = ::addSlide)
                StudioEditorAction("Duplicate slide", Icons.Default.ContentCopy, enabled = enabled && slides.size < MAX_SLIDES) {
                    val copy = slide.with("id", studioId())
                    val next = slides.toMutableList().apply { add(index + 1, copy) }
                    replaceSlides(next, index + 1)
                    panel = null
                }
                StudioEditorAction("Move earlier", Icons.Default.KeyboardArrowLeft, enabled = enabled && index > 0) {
                    replaceSlides(slides.toMutableList().apply { add(index - 1, removeAt(index)) }, index - 1)
                }
                StudioEditorAction("Move later", Icons.AutoMirrored.Filled.KeyboardArrowRight, enabled = enabled && index < slides.lastIndex) {
                    replaceSlides(slides.toMutableList().apply { add(index + 1, removeAt(index)) }, index + 1)
                }
                StudioEditorAction("Delete slide", Icons.Default.DeleteOutline, enabled = enabled && slides.size > 1) {
                    panel = null
                    deletingId = slide.text("id")
                }
            }
            EditorPanel.LAYOUT -> {
                val layouts = if ("design" in slide) slideLayouts + designedLayouts.filter {
                    it.first != "chart" || slide.child("design").child("visual").text("kind") == "chart"
                } else slideLayouts
                layouts.forEach { (id, label) ->
                    val isSelected = id == slide.text("layout")
                    ListItem(headlineContent = { Text(label) },
                        trailingContent = { RadioButton(selected = isSelected, onClick = null, enabled = enabled) },
                        modifier = Modifier.clickable(enabled = enabled && !isSelected, role = Role.RadioButton) {
                            updateSlide { it.with("layout", id).with("elementBounds", null) }
                            selected = null
                            panel = null
                        })
                }
                StudioEditorAction("Change presentation theme", Icons.Default.GridView, enabled = enabled,
                    description = theme.text("name")) { panel = null; choosingTheme = true }
            }
            EditorPanel.EDIT -> {
                val field = selected ?: scene.text.firstOrNull()?.field
                val fields = scene.text.map { it.field } + "image"
                SlideElementPicker(fields, field, enabled) { selected = it }
                if (field == "image") {
                    StudioEditorAction("Choose photo", Icons.Default.Image, enabled = enabled) {
                        pendingImageSlideId = slide.text("id")
                        panel = null
                        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    val description = descriptions[slide.text("id")].orEmpty()
                    StudioField("Visual description (optional)", description, {
                        descriptions = descriptions + (slide.text("id") to it.take(MAX_ILLUSTRATION_DESCRIPTION))
                    }, enabled = enabled)
                    val canGenerate = description.isNotBlank() || listOf("title", "body", "secondary").any { slide.text(it).isNotBlank() }
                    StudioEditorAction(if (imagePath.isBlank()) "Generate AI image" else "Generate new AI image",
                        Icons.Default.AutoAwesome, enabled = enabled && canGenerate) {
                        panel = null
                        task.run {
                            val illustrated = generateImage(slide, description)
                            updateSlide { illustrated.withVisibleImageLayout() }
                        }
                    }
                    StudioEditorAction("Remove image", Icons.Default.DeleteOutline, enabled = enabled && imagePath.isNotBlank()) {
                        updateSlide { it.with("imagePath", null).with("imageAlt", null) }
                    }
                } else if (field != null) {
                    val item = scene.text.firstOrNull { it.field == field }
                    if (item != null) SlideTextEditor(slide, item, presentationSlideTheme(slide, theme), enabled, onUpdate = { change -> updateSlide(change = change) }) {
                        panel = null
                    }
                    if ("design" in slide) {
                        val design = slide.child("design")
                        if (design.flag("fromStoryboard")) Text("Storyboard draft", color = MaterialTheme.colorScheme.primary)
                        StudioField("Speaker notes", design.text("notes"), { value ->
                            updateSlide { it.with("design", it.child("design").with("notes", value.take(2400))) }
                        }, lines = 4, enabled = enabled)
                    }
                }
            }
            EditorPanel.FILE -> {
                StudioEditorAction("Save presentation", Icons.Default.Save, enabled = enabled) { panel = null; onSave() }
                StudioEditorAction("Download PPTX", Icons.Default.Download, enabled = enabled,
                    description = "Editable PowerPoint file") { panel = null; onDownload() }
                StudioEditorAction("Rename presentation", Icons.Default.Edit, enabled = enabled) { panel = null; renaming = true }
            }
        }
    }

    if (renaming) {
        var name by remember { mutableStateOf(title) }
        YunoAlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename presentation") },
            text = {
                OutlinedTextField(name, { name = it.take(120) }, Modifier.fillMaxWidth(),
                    label = { Text("Presentation name") }, singleLine = true)
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    onChange(deck.with("title", name.trim()))
                    renaming = false
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } }
        )
    }
    val actionsIndex = slides.indexOfFirst { it.text("id") == actionsId }
    if (actionsIndex >= 0) StudioEditorSheet("Slide ${actionsIndex + 1}", onDismiss = { actionsId = null }) {
        val id = slides[actionsIndex].text("id")
        StudioEditorAction("Move to position", Icons.Default.DragHandle, enabled = enabled && slides.size > 1) {
            actionsId = null
            moveId = id
        }
        StudioEditorAction("Delete slide", Icons.Default.DeleteOutline, enabled = enabled && slides.size > 1) {
            actionsId = null
            deletingId = id
        }
    }
    val movingIndex = slides.indexOfFirst { it.text("id") == moveId }
    if (movingIndex >= 0) {
        var position by remember(moveId) { mutableStateOf((movingIndex + 1).toString()) }
        val target = position.toIntOrNull()
        YunoAlertDialog(onDismissRequest = { moveId = null }, title = { Text("Move slide ${movingIndex + 1}") }, text = {
            OutlinedTextField(position, { position = it.filter(Char::isDigit).take(2) },
                label = { Text("Position (1–${slides.size})") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        }, confirmButton = {
            Button(enabled = target != null && target in 1..slides.size && target != movingIndex + 1, onClick = {
                moveSlide(slides[movingIndex].text("id"), requireNotNull(target) - 1)
                moveId = null
            }) { Text("Move slide") }
        }, dismissButton = { TextButton(onClick = { moveId = null }) { Text("Cancel") } })
    }
    val removeIndex = slides.indexOfFirst { it.text("id") == deletingId }
    if (removeIndex >= 0 && slides.size > 1) ConfirmStudioAction("Delete slide?", "Slide ${removeIndex + 1} will be removed from this presentation.",
        "Delete", onDismiss = { deletingId = null }, onConfirm = {
            deletingId = null
            val remaining = slides.toMutableList().apply { removeAt(removeIndex) }
            val current = remaining.indexOfFirst { it.text("id") == slideId }
            replaceSlides(remaining, if (current >= 0) current else removeIndex.coerceAtMost(remaining.lastIndex))
        })
    if (choosingTheme) PptThemePicker(themes, definitions, theme.text("id"), enabled,
        onTheme = { onChange(deck.with("theme", it)) }, onDismiss = { choosingTheme = false })
    if (presenting) PresentationPlayback(slide, theme, definitions, image, index, slides.size,
        onDismiss = { presenting = false }, onPage = ::selectSlide)
}

private fun JsonObject.withVisibleImageLayout(): JsonObject {
    val layout = text("layout")
    return if (layout.startsWith("image-") || ("design" in this && layout in listOf("hero", "cover"))) this
    else with("layout", "image-right").with("elementBounds", null)
}

@Composable
private fun SlideFilmstrip(
    slides: List<JsonObject>,
    active: Int,
    theme: JsonObject,
    definitions: JsonObject,
    image: ByteArray?,
    enabled: Boolean,
    onPage: (Int) -> Unit,
    onAdd: () -> Unit,
    onMove: (String, String) -> Unit,
    onHold: (String) -> Unit
) {
    val list = rememberLazyListState()
    val reorder = remember(list) { StudioReorderState(list) }
    val move by rememberUpdatedState(onMove)
    val hold by rememberUpdatedState(onHold)
    LaunchedEffect(active, slides.size) {
        if (list.layoutInfo.visibleItemsInfo.none { it.index == active }) list.scrollToItem(active)
    }
    Surface(color = SurfaceWhite, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Slide ${active + 1} of ${slides.size}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (slides.size > 1) Text("Hold a slide to move or delete", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(enabled = enabled && active > 0, onClick = { onPage(active - 1) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowLeft, "Previous slide")
                }
                IconButton(enabled = enabled && active < slides.lastIndex, onClick = { onPage(active + 1) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next slide")
                }
                IconButton(enabled = enabled && slides.size < MAX_SLIDES, onClick = onAdd, modifier = Modifier.size(48.dp).background(BrandIndigoLight, RoundedCornerShape(14.dp))) {
                    Icon(Icons.Default.Add, "Add slide", tint = MaterialTheme.colorScheme.primary)
                }
            }
            LazyRow(state = list, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(slides, key = { _, item -> item.text("id") }) { position, item ->
                    val current = position == active
                    val shape = RoundedCornerShape(7.dp)
                    val key = item.text("id")
                    val target = reorder.targetKey == key
                    val gesture = if (enabled) Modifier.pointerInput(key, reorder) {
                        var displacement = 0f
                        detectDragGesturesAfterLongPress(
                            onDragStart = { displacement = 0f; reorder.start(key) },
                            onDragCancel = reorder::cancel,
                            onDragEnd = {
                                val positions = reorder.finish()
                                if (positions != null) move(positions.first, positions.second)
                                else if (displacement < viewConfiguration.touchSlop) hold(key)
                            }
                        ) { change, amount ->
                            change.consume()
                            displacement += abs(amount.x) + abs(amount.y)
                            reorder.moveBy(amount.x)
                        }
                    } else Modifier
                    Surface(
                        onClick = { onPage(position) },
                        enabled = enabled,
                        modifier = Modifier.width(96.dp).then(gesture).semantics {
                            contentDescription = "Slide ${position + 1}"
                            if (enabled) onLongClick("Slide actions") { hold(key); true }
                        },
                        shape = shape,
                        border = BorderStroke(if (current || target) 2.dp else 1.dp,
                            when {
                                target -> MaterialTheme.colorScheme.tertiary
                                current -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            })
                    ) {
                        Box(Modifier.padding(3.dp)) {
                            SlidePreview(item, theme, definitions, image.takeIf { current }, Modifier.clip(shape))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresentationPlayback(
    slide: JsonObject,
    theme: JsonObject,
    definitions: JsonObject,
    image: ByteArray?,
    index: Int,
    count: Int,
    onDismiss: () -> Unit,
    onPage: (Int) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close preview", tint = Color.White) }
                    Text("Slide ${index + 1} of $count", Modifier.weight(1f))
                    IconButton(enabled = index > 0, onClick = { onPage(index - 1) }) {
                        Icon(Icons.Default.KeyboardArrowLeft, "Previous slide", tint = Color.White.copy(alpha = if (index > 0) 1f else .35f))
                    }
                    IconButton(enabled = index < count - 1, onClick = { onPage(index + 1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next slide",
                            tint = Color.White.copy(alpha = if (index < count - 1) 1f else .35f))
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val width = minOf(maxWidth, maxHeight * (16f / 9f))
                    if (width > 0.dp) Box(Modifier.width(width)) { SlidePreview(slide, theme, definitions, image) }
                }
            }
        }
    }
}

@Composable
private fun rememberPresentationImage(path: String, load: suspend (String) -> ByteArray): ByteArray? {
    var image by remember(path) { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(path) {
        if (path.isNotBlank()) {
            image = try { load(path) } catch (error: CancellationException) { throw error } catch (_: Exception) { null }
        }
    }
    return image
}
