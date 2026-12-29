package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.Flashcard
import com.quizmaker.android.repository.FlashcardDeck
import com.quizmaker.android.repository.MAX_FLASHCARDS
import com.quizmaker.android.repository.MAX_FLASHCARD_DESCRIPTION
import com.quizmaker.android.repository.MAX_FLASHCARD_TEXT
import com.quizmaker.android.repository.MAX_FLASHCARD_TITLE
import com.quizmaker.android.repository.limitFlashcardLength
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.ui.common.*

private enum class FlashcardEditorTab(val label: String, val icon: ImageVector) {
    CARDS("Cards", Icons.Default.Layers),
    EDIT("Edit", Icons.Default.Edit),
    PREVIEW("Preview", Icons.Default.PlayCircleOutline),
    PUBLISH("Publish", Icons.Default.Publish)
}

private data class EditorCard(val id: String = studioId(), val card: Flashcard = Flashcard())

private sealed interface FlashcardPanel {
    data object Cards : FlashcardPanel
    data object Details : FlashcardPanel
    data object Publish : FlashcardPanel
    data class Edit(val id: String, val side: FlashcardSide) : FlashcardPanel
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FlashcardDeckEditor(
    deck: FlashcardDeck,
    task: StudioTask,
    notice: String,
    onBack: () -> Unit,
    onUpdate: (FlashcardDeck) -> Unit,
    onSave: (Boolean) -> Unit,
    onShare: () -> Unit
) {
    var items by remember(deck.id) {
        mutableStateOf(deck.cards.map { EditorCard(card = it) }.ifEmpty { listOf(EditorCard()) })
    }
    val pager = rememberPagerState(pageCount = { items.size })
    val index = pager.currentPage.coerceIn(items.indices)
    val active = items[index]
    var side by remember(active.id) { mutableStateOf(FlashcardSide.QUESTION) }
    var panel by remember { mutableStateOf<FlashcardPanel?>(null) }
    var preview by remember { mutableStateOf(false) }
    var previewTextSize by remember { mutableStateOf(FlashcardTextSize.STANDARD) }
    var previewWidth by remember { mutableStateOf(FlashcardPreviewWidth.FULL) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var unpublish by remember { mutableStateOf(false) }
    val feedback = remember { SnackbarHostState() }
    val message = task.error ?: notice.takeIf { it.isNotBlank() }
    LaunchedEffect(message) { if (message != null) feedback.showSnackbar(message) }

    val enabled = !task.busy
    val title = deck.title.ifBlank { "Untitled deck" }
    val ready = deck.cards.filter { it.isComplete }
    val activeTab = when (panel) {
        FlashcardPanel.Cards -> FlashcardEditorTab.CARDS
        is FlashcardPanel.Edit, FlashcardPanel.Details -> FlashcardEditorTab.EDIT
        FlashcardPanel.Publish -> FlashcardEditorTab.PUBLISH
        null -> null
    }

    fun edit(item: EditorCard, startOn: FlashcardSide) {
        if (enabled) panel = FlashcardPanel.Edit(item.id, startOn)
    }

    fun updateCards(next: List<EditorCard>, activeId: String = active.id) {
        items = next
        onUpdate(deck.copy(cards = next.map { it.card }))
        val target = next.indexOfFirst { it.id == activeId }.takeIf { it >= 0 } ?: index.coerceIn(next.indices)
        if (target != pager.currentPage) pager.requestScrollToPage(target)
    }

    fun addCard() {
        if (!enabled || items.size >= MAX_FLASHCARDS) return
        val item = EditorCard()
        updateCards(items.toMutableList().apply { add(index + 1, item) }, item.id)
        edit(item, FlashcardSide.QUESTION)
    }

    fun moveCard(from: Int, to: Int) {
        val next = moveStudioItem(items, from, to)
        if (next !== items) updateCards(next)
    }

    BackHandler { if (enabled) onBack() }
    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(feedback) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite),
                title = {
                    Row(
                        modifier = Modifier.clickable(enabled = enabled, onClickLabel = "Edit deck details") { panel = FlashcardPanel.Details },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(title, Modifier.weight(1f, fill = false), fontFamily = PoppinsFamily,
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Default.Edit, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(enabled = enabled, onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    FilledTonalButton(enabled = ready.isNotEmpty() && enabled, onClick = { preview = true },
                        modifier = Modifier.padding(end = 10.dp), shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(12.dp)) { Text("Preview") }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceWhite) {
                FlashcardEditorTab.entries.forEach { tab ->
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = BrandIndigoLight,
                            selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary),
                        selected = activeTab == tab,
                        enabled = enabled && (tab != FlashcardEditorTab.PREVIEW || ready.isNotEmpty()),
                        onClick = {
                            when (tab) {
                                FlashcardEditorTab.CARDS -> panel = FlashcardPanel.Cards
                                FlashcardEditorTab.EDIT -> edit(active, side)
                                FlashcardEditorTab.PREVIEW -> preview = true
                                FlashcardEditorTab.PUBLISH -> panel = FlashcardPanel.Publish
                            }
                        },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${ready.size} of ${items.size} cards complete", Modifier.weight(1f), color = TextPrimary,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                TextButton({ panel = FlashcardPanel.Details }, enabled = enabled) {
                    Text(if (deck.title.isBlank()) "Add title" else "Deck details")
                }
            }
            LinearProgressIndicator(progress = { ready.size.toFloat() / items.size },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), trackColor = BorderGray)
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val width = minOf((maxWidth - 32.dp).coerceAtLeast(1.dp), (maxHeight - 20.dp).coerceAtLeast(0.dp) * 1.2f, 550.dp) * previewWidth.fraction
                if (width > 0.dp) HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    key = { items[it].id },
                    userScrollEnabled = enabled
                ) { page ->
                    val item = items[page]
                    val visibleSide = if (page == index) side else FlashcardSide.QUESTION
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FlashcardFace(
                            text = visibleSide.content(item.card),
                            side = visibleSide,
                            textSize = previewTextSize,
                            modifier = Modifier.width(width).aspectRatio(1.2f)
                                .clickable(enabled = enabled, onClickLabel = "Edit ${visibleSide.label.lowercase()}") {
                                    edit(item, visibleSide)
                                },
                            placeholder = "Tap to add ${visibleSide.label.lowercase()}"
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlashcardSide.entries.forEach { face ->
                    FilterChip(selected = face == side, onClick = { side = face }, label = { Text(face.label) },
                        enabled = enabled, shape = RoundedCornerShape(12.dp), colors = flashcardChipColors(),
                        leadingIcon = if (face.content(active.card).isNotBlank()) {
                            { Icon(Icons.Default.Check, "Filled", Modifier.size(16.dp)) }
                        } else null)
                }
            }
            Surface(color = SurfaceWhite, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Card ${index + 1} of ${items.size}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { pager.requestScrollToPage(index - 1) }, enabled = enabled && index > 0) {
                        Icon(Icons.Default.KeyboardArrowLeft, "Previous card")
                    }
                    IconButton(onClick = { pager.requestScrollToPage(index + 1) }, enabled = enabled && index < items.lastIndex) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next card")
                    }
                    FilledTonalIconButton(onClick = ::addCard, enabled = enabled && items.size < MAX_FLASHCARDS) {
                        Icon(Icons.Default.Add, "Add card")
                    }
                }
            }
        }
    }

    when (val open = panel) {
        FlashcardPanel.Cards -> {
            val list = rememberLazyListState()
            val reorder = remember(list) { StudioReorderState(list) }
            StudioEditorSheet("Cards", onDismiss = { panel = null }, scrollContent = false) {
                if (items.size > 1) Text("Drag a handle to reorder cards.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp).weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(items, key = { _, card -> card.id }) { position, item ->
                        val targeted = reorder.targetKey == item.id
                        val selected = item.id == active.id
                        val question = item.card.front.ifBlank { "Add a question" }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (targeted || selected) studioTint(StudioFeature.FLASHCARDS) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (targeted) 2.dp else 1.dp,
                                if (targeted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable(enabled = enabled, onClickLabel = "Open card ${position + 1}") {
                                    pager.requestScrollToPage(position)
                                    panel = null
                                }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Card ${position + 1} · " + if (item.card.isComplete) "Complete" else "Incomplete", style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary)
                                    Text(question, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (items.size > 1 && enabled) StudioReorderHandle(
                                    item.id, "Drag to reorder card ${position + 1}", reorder
                                ) { source, destination ->
                                    val from = items.indexOfFirst { it.id == source }
                                    val to = items.indexOfFirst { it.id == destination }
                                    moveCard(from, to)
                                }
                            }
                        }
                    }
                }
                StudioEditorAction("Add card", Icons.Default.Add, enabled && items.size < MAX_FLASHCARDS, onClick = ::addCard)
            }
        }
        FlashcardPanel.Details -> StudioEditorSheet("Deck details", onDismiss = { panel = null }) {
            FlashcardEditorField("Title", deck.title, enabled, MAX_FLASHCARD_TITLE, singleLine = true) {
                onUpdate(deck.copy(title = it))
            }
            FlashcardEditorField("Description (optional)", deck.description, enabled, MAX_FLASHCARD_DESCRIPTION) {
                onUpdate(deck.copy(description = it))
            }
            FlashcardEditorDone(enabled) { panel = null }
        }
        is FlashcardPanel.Edit -> {
            val position = items.indexOfFirst { it.id == open.id }
            val entry = items.getOrNull(position)
            if (entry != null) StudioEditorSheet("Edit card ${position + 1}", onDismiss = { panel = null }) {
                val question = remember(entry.id) { FocusRequester() }
                val answer = remember(entry.id) { FocusRequester() }
                LaunchedEffect(open) {
                    val focus = if (open.side == FlashcardSide.QUESTION) question else answer
                    focus.requestFocus()
                }
                fun changeCard(card: Flashcard) = updateCards(items.toMutableList().apply { set(position, entry.copy(card = card)) })
                FlashcardEditorField("Question", entry.card.front, enabled, MAX_FLASHCARD_TEXT, focusRequester = question) {
                    changeCard(entry.card.copy(front = it))
                }
                FlashcardEditorField("Answer", entry.card.back, enabled, MAX_FLASHCARD_TEXT, focusRequester = answer) {
                    changeCard(entry.card.copy(back = it))
                }
                FlashcardEditorDone(enabled) { panel = null }
                FlashcardPreviewAppearance(previewTextSize, previewWidth, enabled,
                    onTextSize = { previewTextSize = it }, onWidth = { previewWidth = it })
                StudioEditorAction("Move card up", Icons.Default.ArrowUpward, enabled && position > 0) {
                    moveCard(position, position - 1)
                }
                StudioEditorAction("Move card down", Icons.Default.ArrowDownward, enabled && position < items.lastIndex) {
                    moveCard(position, position + 1)
                }
                StudioEditorAction("Duplicate card", Icons.Default.ContentCopy, enabled && items.size < MAX_FLASHCARDS) {
                    val copy = EditorCard(card = entry.card)
                    updateCards(items.toMutableList().apply { add(position + 1, copy) }, copy.id)
                    edit(copy, open.side)
                }
                StudioEditorAction("Delete card", Icons.Default.DeleteOutline, enabled && items.size > 1) {
                    pendingDelete = entry.id
                    panel = null
                }
            }
        }
        FlashcardPanel.Publish -> StudioEditorSheet("Save and publish", onDismiss = { panel = null }) {
            FeatureSummary(title, "${ready.size} of ${items.size} cards complete", Icons.Default.Style)
            if (deck.title.isBlank()) {
                TextButton({ panel = FlashcardPanel.Details }, enabled = enabled) { Text("Add deck title") }
            } else if (ready.size < items.size) {
                TextButton({ edit(items.first { !it.card.isComplete }, FlashcardSide.QUESTION) }, enabled = enabled) {
                    Text("Edit first incomplete card")
                }
            }
            deck.validationMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Button(
                onClick = { panel = null; onSave(true) },
                enabled = enabled && deck.isComplete,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Publish, null, Modifier.size(20.dp))
                Text(if (deck.published) "Publish changes" else "Publish deck", Modifier.padding(start = 7.dp))
            }
            if (deck.published) {
                StudioEditorAction("Share deck", Icons.Default.Share, enabled && deck.shareId.isNotBlank(), onClick = onShare)
                StudioEditorAction("Unpublish deck", Icons.Default.Close, enabled && deck.isComplete) { panel = null; unpublish = true }
            } else StudioEditorAction("Save as draft", Icons.Default.Save, enabled && deck.isComplete) { panel = null; onSave(false) }
        }
        null -> Unit
    }

    pendingDelete?.let { id ->
        ConfirmStudioAction("Delete card?", "This removes the card from your deck.", "Delete",
            onDismiss = { pendingDelete = null }) {
            if (items.size > 1) updateCards(items.filterNot { it.id == id })
            pendingDelete = null
        }
    }
    if (unpublish) ConfirmStudioAction("Unpublish deck?",
        "Learners will lose access to the study link until you publish the deck again.", "Unpublish",
        onDismiss = { unpublish = false }) { unpublish = false; onSave(false) }
    if (preview && ready.isNotEmpty()) {
        val startingCard = deck.cards.take(index).count { it.isComplete }.coerceIn(ready.indices)
        FlashcardStudyPreview(ready, startingCard, previewTextSize, previewWidth, onDismiss = { preview = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashcardPreviewAppearance(
    textSize: FlashcardTextSize,
    width: FlashcardPreviewWidth,
    enabled: Boolean,
    onTextSize: (FlashcardTextSize) -> Unit,
    onWidth: (FlashcardPreviewWidth) -> Unit
) {
    val colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )
    val buttonShape = RoundedCornerShape(12.dp)
    Text("Preview text size", style = MaterialTheme.typography.titleSmall)
    FlowRow(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlashcardTextSize.entries.forEach { size ->
            FilterChip(selected = textSize == size, onClick = { onTextSize(size) }, label = { Text(size.label) },
                enabled = enabled, shape = buttonShape, colors = colors)
        }
    }
    Text("Preview card width", style = MaterialTheme.typography.titleSmall)
    FlowRow(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlashcardPreviewWidth.entries.forEach { option ->
            FilterChip(selected = width == option, onClick = { onWidth(option) }, label = { Text(option.label) },
                enabled = enabled, shape = buttonShape, colors = colors)
        }
    }
}

@Composable
private fun FlashcardEditorField(
    label: String,
    value: String,
    enabled: Boolean,
    limit: Int,
    singleLine: Boolean = false,
    focusRequester: FocusRequester? = null,
    onChange: (String) -> Unit
) {
    val focus = focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.limitFlashcardLength(limit)) },
        modifier = Modifier.fillMaxWidth().then(focus),
        label = { Text(label) },
        supportingText = { Text("${value.codePointCount(0, value.length)} / $limit") },
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = AppBackground, unfocusedBorderColor = BorderGray),
        shape = RoundedCornerShape(14.dp),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        maxLines = if (singleLine) 1 else 5,
        enabled = enabled
    )
}

@Composable
private fun FlashcardEditorDone(enabled: Boolean, onDone: () -> Unit) {
    Button(onClick = onDone, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp),
        shape = RoundedCornerShape(14.dp)) { Text("Done") }
}
