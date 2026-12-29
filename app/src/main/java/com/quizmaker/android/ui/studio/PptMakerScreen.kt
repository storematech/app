package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.PresentationRepository
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.newPresentationSlide
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.studioJson
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import com.quizmaker.android.ui.common.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@HiltViewModel
internal class PptMakerViewModel @Inject constructor(val repository: PresentationRepository) : ViewModel()

@Composable
internal fun PptMakerScreen(back: () -> Unit, viewModel: PptMakerViewModel = hiltViewModel()) {
    val repo = viewModel.repository
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val definitions = remember { studioJson.parseToJsonElement(context.assets.open("presentation-designs.json").bufferedReader().use { it.readText() }) as JsonObject }
    val themes = remember(definitions) { definitions.items("themes") }
    val task = rememberStudioTask()
    val scope = rememberCoroutineScope()
    val draftLock = remember { Mutex() }
    var list by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var deck by remember { mutableStateOf<JsonObject?>(null) }
    var pendingDelete by remember { mutableStateOf<JsonObject?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val libraryScroll = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf("All") }
    var search by rememberSaveable { mutableStateOf("") }
    var generator by remember { mutableStateOf(false) }
    var themeId by remember { mutableStateOf("notebook") }
    var prompt by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("auto") }
    var minutes by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(8) }
    var images by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }
    var draftError by remember { mutableStateOf("") }
    var latestSaved by remember { mutableStateOf<JsonObject?>(null) }
    var latestDraft by remember { mutableStateOf<JsonObject?>(null) }
    var draftRevision by remember { mutableStateOf<String?>(null) }
    fun refresh() = task.run { list = repo.list(); loaded = true }
    fun openDeck(next: JsonObject) {
        deck = next
        notice = ""
        draftError = ""
        draftRevision = next.text("draft_updated_at").ifBlank { null }
        latestDraft = next.takeIf { draftRevision != null }
        latestSaved = next.takeIf { draftRevision == null && next.text("updated_at").isNotBlank() }
    }
    suspend fun writeDraft(snapshot: JsonObject, finalize: Boolean = false) = draftLock.withLock {
        if (!finalize && (deck != snapshot || snapshot == latestDraft || snapshot == latestSaved)) return@withLock
        val saved = repo.save(snapshot.with("draft_updated_at", draftRevision?.let(::JsonPrimitive)), finalize)
        draftRevision = saved.text("draft_updated_at").ifBlank { null }
        draftError = ""
        if (finalize) {
            deck = saved
            latestSaved = saved
            latestDraft = null
            notice = "Saved to YunoLMS"
        } else latestDraft = snapshot
    }
    val navigateBack: () -> Unit = {
        val currentDeck = deck
        if (currentDeck != null) {
            task.run {
                writeDraft(currentDeck)
                deck = null
                generator = false
                list = repo.list()
                loaded = true
            }
        } else if (generator) {
            if (!task.busy) {
                generator = false
                refresh()
            }
        } else back()
    }
    BackHandler(generator && deck == null, navigateBack)
    LaunchedEffect(Unit) { refresh() }
    val current = deck
    LaunchedEffect(current) {
        if (current == null || current == latestSaved || current == latestDraft) return@LaunchedEffect
        if (latestDraft != null || latestSaved != null) delay(700)
        // An edit cancels the debounce, but a write already sent must return its new revision.
        scope.launch {
            try { writeDraft(current) }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                if (deck == current) draftError = error.message ?: "Could not save the draft."
            }
        }
    }
    val currentTheme = themes.firstOrNull { it.text("id") == (current?.text("theme") ?: themeId) } ?: themes.first()
    val export = rememberStudioExport("application/vnd.openxmlformats-officedocument.presentationml.presentation", task) { output ->
        if (current != null) context.assets.open("presentation-base.pptx").use {
            writePowerPoint(it, output, current, currentTheme, definitions, repo::image)
        }
    }
    if (current != null) {
        PresentationEditor(
            deck = current,
            theme = currentTheme,
            themes = themes,
            definitions = definitions,
            task = task,
            notice = notice,
            draftStatus = when {
                current == latestSaved -> ""
                draftError.isNotBlank() -> draftError
                current == latestDraft -> "Draft saved"
                else -> "Saving draft…"
            },
            onBack = navigateBack,
            onChange = { deck = it; notice = ""; draftError = "" },
            onSave = { task.run { writeDraft(current, finalize = true) } },
            onDownload = { export(current.text("title").ifBlank { "Presentation" } + ".pptx") },
            loadImage = repo::image,
            importImage = repo::pickImage,
            generateImage = repo::generateImage
        )
        return
    }
    val creating = generator
    val intro = rememberStudioIntroduction(StudioFeature.PRESENTATIONS, loaded, list.size, revision = 2)
    if (!creating && intro == null) {
        val matches = remember(list, search, filter) {
            list.filter { item ->
                item.text("title").contains(search.trim(), ignoreCase = true) &&
                    (filter == "All" || item.flag("is_draft") == (filter == "Drafts"))
            }
        }
        Scaffold(Modifier.imePadding(), containerColor = AppBackground, topBar = {
            FeatureBar("AI PPT Maker", navigateBack) {
                IconButton(onClick = ::refresh, enabled = !task.busy) {
                    Icon(Icons.Default.Refresh, "Refresh presentations")
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                task.error?.let { ErrorBanner(it, onRetry = ::refresh, onDismiss = { task.error = null }) }
                LazyColumn(Modifier.fillMaxSize(), state = libraryScroll, contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        FeatureSummary("Create slides with AI", "Turn a topic into an editable PowerPoint.", Icons.Default.Slideshow) {
                            Button(onClick = { generator = true }, enabled = loaded && !task.busy,
                                shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark)) {
                                Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                                Text(" New presentation")
                            }
                        }
                    }
                    if (loaded && list.isNotEmpty()) item {
                        DirectorySearch(search, "Search presentations") { search = it }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Drafts", "Saved").forEach { label ->
                                FilterChip(filter == label, { filter = label }, label = { Text(label) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
                            }
                        }
                        FeatureSection("Presentations (${matches.size})")
                        if (matches.isEmpty()) {
                            Text("No matches for this search and filter.", color = TextSecondary)
                            TextButton({ filter = "All"; search = "" }) { Text("Clear filters") }
                        }
                    }
                    items(matches, key = { it.text("id") }) { item ->
                        val isDraft = item.flag("is_draft")
                        val open = { task.run { openDeck(repo.load(item.text("id"))) } }
                        val style = themes.firstOrNull { it.text("id") == item.text("theme") }
                        StudioSavedCard(
                            title = item.text("title"),
                            detail = style?.text("name").orEmpty(),
                            status = if (isDraft) "Draft" else "Saved",
                            leading = {
                                if (style != null) {
                                    val cover = remember(item) {
                                        newPresentationSlide("cover").with("title", item.text("title")).with("body", "")
                                    }
                                    Box(Modifier.fillMaxWidth(.32f).clip(RoundedCornerShape(9.dp)).clearAndSetSemantics {}) {
                                        SlidePreview(cover, style, definitions, null)
                                    }
                                }
                            },
                            updatedAt = item.text("updated_at"),
                            enabled = !task.busy,
                            actions = listOf(
                                StudioCardAction("Edit", Icons.Default.Edit, onClick = open),
                                StudioCardAction("Duplicate", Icons.Default.ContentCopy) {
                                    task.run {
                                        val original = repo.load(item.text("id"))
                                        openDeck(original.with("id", studioId()).with("updated_at", null).with("draft_updated_at", null)
                                            .with("title", original.text("title").take(113) + " (copy)")
                                            .with("slides", JsonArray(original.items("slides").map { it.with("id", studioId()) })))
                                    }
                                },
                                StudioCardAction(if (isDraft) "Discard draft" else "Delete", Icons.Default.Delete, destructive = true) { pendingDelete = item }
                            ),
                            onOpen = open
                        )
                    }
                    if (loaded && list.isEmpty()) item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Your drafts and saved presentations will appear here.", color = TextSecondary)
                            StudioExamples(presentationExamples.size, title = "Try a sample slide",
                                preview = { page ->
                                    val sample = presentationExamples[page]
                                    val theme = themes.firstOrNull { it.text("id") == sample.theme } ?: themes.first()
                                    StudioExampleCard(StudioFeature.PRESENTATIONS, sample.title, sample.caption) {
                                        SlidePreview(sample.slide, theme, definitions, null)
                                        TextButton(enabled = !task.busy, onClick = {
                                            openDeck(fields("id" to studioId(), "title" to sample.title, "theme" to sample.theme)
                                                .with("slides", JsonArray(listOf(sample.slide.with("id", studioId())))))
                                        }) { Text("Try this slide") }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    } else StudioScreen(
        title = if (creating) "New presentation" else "AI PPT Maker",
        customBar = { FeatureBar(if (creating) "New presentation" else "AI PPT Maker", navigateBack) },
        back = navigateBack,
        task = task,
        intro = intro.takeUnless { generator },
        introPage = { PptMakerIntro(definitions, themes.first { it.text("id") == "evergreen" }) },
        showTopProgress = !creating,
        footer = if (creating) {
            {
                PptGenerationFooter(
                    generating = task.busy,
                    canGenerate = prompt.isNotBlank() && (minutes.isBlank() || minutes.toIntOrNull() in 2..120),
                    onStartBlank = {
                        generator = false
                        openDeck(fields("id" to studioId(), "title" to "Untitled presentation", "theme" to themeId)
                            .with("slides", JsonArray(listOf(newPresentationSlide("cover")))))
                    },
                    onGenerate = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        task.run {
                            val design = fields("kind" to kind).let { brief ->
                                minutes.toIntOrNull()?.let { brief.with("minutes", it) } ?: brief
                            }
                            val generated = repo.generate(prompt.trim(), count, themeId, images, design)
                            generator = false
                            openDeck(generated.deck)
                            notice = generated.notices.joinToString(" ")
                        }
                    }
                )
            }
        } else null
    ) {
        PresentationGeneratorForm(
            themes = themes,
            definitions = definitions,
            selectedTheme = currentTheme,
            onTheme = { themeId = it },
            prompt = prompt,
            onPrompt = { prompt = it.take(1500) },
            kind = kind,
            onKind = { kind = it },
            minutes = minutes,
            onMinutes = { minutes = it },
            count = count,
            onCount = { count = it },
            images = images,
            onImages = { images = it },
            enabled = !task.busy
        )
    }
    pendingDelete?.let { item ->
        val isDraft = item.flag("is_draft")
        ConfirmStudioAction(
            title = if (isDraft) "Discard draft?" else "Delete presentation?",
            message = if (isDraft) "Unsaved work in “${item.text("title")}” will be removed."
                else "“${item.text("title")}” will be removed from your saved presentations.",
            action = if (isDraft) "Discard" else "Delete",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                task.run {
                    if (isDraft) repo.discardDraft(item.text("id"), item.text("updated_at"))
                    else repo.delete(item.text("id"), item.text("updated_at"))
                    list = repo.list()
                }
            }
        )
    }
}

@Composable
private fun PptGenerationFooter(generating: Boolean, canGenerate: Boolean, onStartBlank: () -> Unit, onGenerate: () -> Unit) {
    if (generating) {
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(16.dp),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(25.dp),
                    color = colors.onPrimaryContainer,
                    strokeWidth = 2.5.dp
                )
                Column {
                    Text("Generating slides…", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Your presentation will open when it’s ready.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    } else {
        StudioActions {
            OutlinedButton(onClick = onStartBlank, modifier = Modifier.weight(.85f).heightIn(min = 52.dp), contentPadding = PaddingValues(8.dp),
                shape = RoundedCornerShape(14.dp)) { Text("Start blank") }
            Button(onClick = onGenerate, enabled = canGenerate, modifier = Modifier.weight(1.15f).heightIn(min = 52.dp), contentPadding = PaddingValues(8.dp),
                shape = RoundedCornerShape(14.dp)) { Text("Generate slides") }
        }
    }
}

@Composable
private fun PresentationGeneratorForm(
    themes: List<JsonObject>,
    definitions: JsonObject,
    selectedTheme: JsonObject,
    onTheme: (String) -> Unit,
    prompt: String,
    onPrompt: (String) -> Unit,
    kind: String,
    onKind: (String) -> Unit,
    minutes: String,
    onMinutes: (String) -> Unit,
    count: Int,
    onCount: (Int) -> Unit,
    images: Boolean,
    onImages: (Boolean) -> Unit,
    enabled: Boolean
) {
    var showThemes by remember { mutableStateOf(false) }
    val selectedId = selectedTheme.text("id")
    val featured = remember(themes, selectedTheme) {
        val previews = listOf("notebook", "science-lab", "editorial", "chalkboard")
            .mapNotNull { id -> themes.firstOrNull { it.text("id") == id } }
        if (selectedTheme in previews) previews else listOf(selectedTheme) + previews.take(3)
    }
    StudioFormPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FeatureIcon(Icons.Default.AutoAwesome)
            Text("Describe your slides", Modifier.weight(1f).padding(start = 12.dp),
                fontFamily = PoppinsFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = prompt, onValueChange = onPrompt, modifier = Modifier.fillMaxWidth(),
            enabled = enabled, label = { Text("Topic and instructions") },
            placeholder = { Text("Explain the water cycle to Class 5. End with a recap question.") },
            supportingText = { Text("${prompt.length} / 1500") },
            minLines = 4, maxLines = 7, shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = AppBackground, unfocusedBorderColor = BorderGray)
        )
        if (prompt.isBlank()) {
            Text("Try a prompt", color = TextSecondary, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Science" to "Explain photosynthesis for Class 6 with a labelled diagram and a quick quiz.",
                    "Maths" to "Teach fractions to Class 5 with everyday examples and two practice questions.",
                    "History" to "Introduce ancient Egypt to Class 7 with a timeline and discussion questions.").forEach { (name, example) ->
                    AssistChip(onClick = { onPrompt(example) }, label = { Text(name) }, enabled = enabled)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Slide theme", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(selectedTheme.text("name"), color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        }
        TextButton(enabled = enabled, onClick = { showThemes = true }) { Text("View all (${themes.size})") }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(featured, key = { it.text("id") }) { theme ->
            PptThemeCard(theme, definitions, selectedId == theme.text("id"), enabled, Modifier.width(142.dp)) {
                onTheme(theme.text("id"))
            }
        }
    }
    StudioFormPanel {
        FeatureSection("Presentation settings")
        Text("Presentation type", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("auto" to "Auto", "lesson" to "Lesson", "pitch" to "Investor pitch", "report" to "Report").forEach { (id, label) ->
                FilterChip(selected = kind == id, onClick = { onKind(id) }, label = { Text(label) }, enabled = enabled)
            }
        }
        OutlinedTextField(
            value = minutes,
            onValueChange = { onMinutes(it.filter(Char::isDigit).take(3)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Minutes (optional)") },
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            enabled = enabled,
            isError = minutes.isNotBlank() && minutes.toIntOrNull() !in 2..120,
            supportingText = { if (minutes.isNotBlank() && minutes.toIntOrNull() !in 2..120) Text("Enter 2–120 minutes.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Slide count", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("$count slides", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = count.toFloat(),
            onValueChange = { onCount(it.roundToInt()) },
            valueRange = 3f..15f,
            steps = 11,
            enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = "Slide count"
                stateDescription = "$count slides"
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("3 slides", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("15 slides", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(color = BorderGray)
        Row(Modifier.fillMaxWidth().toggleable(images, enabled, Role.Switch, onValueChange = onImages),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeatureIcon(Icons.Default.Image)
            Text("Generate illustrations", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(images, null, enabled = enabled)
        }
    }

    if (showThemes) PptThemePicker(themes, definitions, selectedId, enabled, onTheme) { showThemes = false }
}

@Composable
internal fun PptThemePicker(
    themes: List<JsonObject>,
    definitions: JsonObject,
    selectedId: String,
    enabled: Boolean,
    onTheme: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = remember(themes) { listOf("All") + themes.map { it.text("category") }.distinct() }
    var category by rememberSaveable { mutableStateOf("All") }
    val visible = remember(themes, category) { themes.filter { category == "All" || it.text("category") == category } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 680.dp).fillMaxWidth().fillMaxHeight(0.87f),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Choose a theme", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close themes") }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { label ->
                        FilterChip(category == label, { category = label }, label = { Text(label) })
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(132.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visible, key = { it.text("id") }) { theme ->
                        PptThemeCard(theme, definitions, selectedId == theme.text("id"), enabled, Modifier.fillMaxWidth()) {
                            onTheme(theme.text("id"))
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PptThemeCard(
    theme: JsonObject,
    definitions: JsonObject,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val name = theme.text("name")
    val sample = remember(theme) { presentationThemeCover(theme.text("id")) }
    val shape = RoundedCornerShape(14.dp)
    OutlinedCard(
        modifier = modifier.clip(shape).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        shape = shape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) studioTint(StudioFeature.PRESENTATIONS) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.clip(RoundedCornerShape(8.dp)).clearAndSetSemantics {}) {
                SlidePreview(sample, theme, definitions, null)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(theme.text("category"), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private data class PresentationExample(val title: String, val theme: String, val caption: String, val slide: JsonObject)

private val presentationExamples = listOf(
    PresentationExample("How plants make food", "science-lab", "An opening slide for a science lesson.",
        newPresentationSlide("cover").with("title", "How plants make food").with("body", "Light, water, and carbon dioxide")),
    PresentationExample("Fractions and percentages", "notebook", "Compare two ways to express the same value.",
        newPresentationSlide("comparison").with("title", "One value, two formats")
            .with("body", "Fraction\n3 ÷ 4 = 0.75").with("secondary", "Percentage\n0.75 × 100 = 75%")),
    PresentationExample("Reading for evidence", "editorial", "Use a question slide to start a discussion.",
        newPresentationSlide("quote").with("title", "Read and reflect")
            .with("body", "What detail from the passage supports your answer?").with("secondary", "Share your evidence with a partner."))
)

