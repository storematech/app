package com.quizmaker.android.ui.studio

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.Flashcard
import com.quizmaker.android.repository.FlashcardDeck
import com.quizmaker.android.repository.FlashcardRepository
import com.quizmaker.android.repository.MAX_FLASHCARDS
import com.quizmaker.android.repository.MAX_FLASHCARD_TOPIC
import com.quizmaker.android.repository.StudioFailure
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.formatShortDate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@HiltViewModel
internal class FlashcardsViewModel @Inject constructor(val repository: FlashcardRepository) : ViewModel()

@Composable
internal fun FlashcardsScreen(back: () -> Unit, shareId: String? = null, viewModel: FlashcardsViewModel = hiltViewModel()) {
    val repository = viewModel.repository
    val context = LocalContext.current
    val task = rememberStudioTask()
    val feedbackView = LocalView.current
    var decks by remember { mutableStateOf<List<FlashcardDeck>>(emptyList()) }
    var draft by remember { mutableStateOf<FlashcardDeck?>(null) }
    var studying by remember { mutableStateOf<FlashcardDeck?>(null) }
    var delete by remember { mutableStateOf<FlashcardDeck?>(null) }
    val libraryState = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("All") }
    var loaded by remember { mutableStateOf(false) }
    var showGenerator by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    fun refresh() = task.run { decks = repository.list(); loaded = true }
    val goBack = {
        when {
            shareId != null -> back()
            studying != null -> studying = null
            draft != null -> { draft = null; notice = "" }
            showGenerator -> if (!task.busy) showGenerator = false
            else -> back()
        }
    }
    BackHandler(studying != null || showGenerator, goBack)
    LaunchedEffect(shareId) {
        if (shareId == null) refresh() else task.run {
            studying = repository.study(shareId) ?: throw StudioFailure("This flashcard deck is no longer available.")
        }
    }
    val preview = studying
    val deck = draft
    fun saveDeck(value: FlashcardDeck, publish: Boolean) = task.run {
        val saved = repository.save(value.copy(published = publish))
        if (publish) feedbackView.playInteractionFeedback(confirmation = true, sound = true)
        decks = listOf(saved) + decks.filterNot { it.id == saved.id }
        draft = null
        decks = repository.list()
    }
    fun generateDeck(topic: String, count: Int) = task.run {
        val generated = repository.generate(topic, count)
        val saved = try {
            repository.save(generated)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        if (saved != null) decks = listOf(saved) + decks.filterNot { it.id == saved.id }
        notice = buildList {
            if (generated.cards.size < count) add("AI drafted ${generated.cards.size} of $count cards.")
            if (saved == null) add("The draft couldn’t be saved automatically. Save it from the editor.")
        }.joinToString(" ")
        draft = saved ?: generated
        showGenerator = false
    }
    if (shareId == null && preview == null && deck != null) {
        FlashcardDeckEditor(
            deck = deck,
            task = task,
            notice = notice,
            onBack = goBack,
            onUpdate = { draft = it },
            onSave = { publish -> saveDeck(deck, publish) },
            onShare = { shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/take-flashcards/${deck.shareId}") }
        )
        return
    }
    val intro = rememberStudioIntroduction(StudioFeature.FLASHCARDS, loaded, decks.size, revision = 2)
    val title = when {
        preview != null || shareId != null -> "Study cards"
        showGenerator -> "Create with AI"
        else -> "Flashcards"
    }
    if (preview != null || shareId != null || showGenerator || intro != null) {
        StudioScreen(
            title = title, back = goBack, task = task,
            customBar = { FeatureBar(title, goBack) },
            intro = intro.takeIf { shareId == null && preview == null && !showGenerator },
            introPage = { FlashcardsIntro() }
        ) {
            when {
                preview != null -> {
                    FeatureSection(preview.title)
                    if (preview.description.isNotBlank()) Text(preview.description, color = TextSecondary)
                    FlashcardPlayer(preview.cards)
                }
                shareId != null -> if (!task.busy && task.error == null) Text("Loading flashcards…")
                showGenerator -> FlashcardGenerationForm(task.busy, ::generateDeck)
            }
        }
    } else {
        val matches = remember(decks, filter, status) {
            decks.filter { it.title.contains(filter.trim(), ignoreCase = true) &&
                (status == "All" || it.published == (status == "Published")) }
        }
        Scaffold(containerColor = AppBackground, modifier = Modifier.imePadding(), topBar = {
            FeatureBar(title, goBack) {
                IconButton(::refresh, enabled = !task.busy) { Icon(Icons.Default.Refresh, "Refresh decks") }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                task.error?.let { ErrorBanner(it, onDismiss = { task.error = null }, onRetry = ::refresh) }
                LazyColumn(Modifier.fillMaxSize(), state = libraryState, contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        FeatureBackdrop {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Study decks", color = Color.White, fontFamily = PoppinsFamily,
                                            fontWeight = FontWeight.Bold, fontSize = 22.sp)
                                        Text("Write your own cards or start with a topic.", color = Color.White, fontSize = 14.sp)
                                    }
                                    Icon(Icons.Default.Style, null, Modifier.size(62.dp), tint = Color.White)
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        notice = ""
                                        draft = FlashcardDeck(cards = listOf(Flashcard()))
                                    }, enabled = loaded && !task.busy, shape = RoundedCornerShape(13.dp),
                                        contentPadding = PaddingValues(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark)) {
                                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                                        Text(" New deck")
                                    }
                                    OutlinedButton({ showGenerator = true }, enabled = !task.busy,
                                        shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .7f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                                        Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                                        Text(" Create with AI")
                                    }
                                }
                            }
                        }
                    }
                    if (loaded && decks.isEmpty()) item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Your decks will appear here.", color = TextSecondary)
                            StudioExamples(flashcardExamples.size, title = "Try a sample card") { FlashcardExample(it) }
                        }
                    }
                    if (decks.isNotEmpty()) item {
                        DirectorySearch(filter, "Search decks") { filter = it }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Drafts", "Published").forEach { label ->
                                FilterChip(status == label, { status = label }, label = { Text(label) },
                                    shape = RoundedCornerShape(12.dp), colors = flashcardChipColors())
                            }
                        }
                        FeatureSection("Your decks (${matches.size})")
                        if (matches.isEmpty()) {
                            Text("No matching decks.", color = TextSecondary)
                            TextButton({ filter = ""; status = "All" }) { Text("Clear filters") }
                        }
                    }
                    items(matches, key = { it.id }) { row ->
                        fun open(study: Boolean) = task.run {
                            val value = repository.load(row.id) ?: throw StudioFailure("This deck is no longer available.")
                            if (study) studying = value else {
                                notice = ""
                                draft = value
                            }
                        }
                        DeckCard(row, enabled = !task.busy, edit = { open(false) }, study = { open(true) },
                            share = { shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/take-flashcards/${row.shareId}") },
                            remove = { delete = row })
                    }
                }
            }
        }
    }
    delete?.let { row ->
        ConfirmStudioAction(
            title = "Delete deck?",
            message = "“${row.title}” and its cards will be deleted. Its study link will stop working.",
            action = "Delete",
            onDismiss = { delete = null },
            onConfirm = {
                delete = null
                task.run { repository.delete(row); decks = repository.list() }
            }
        )
    }
}

@Composable
private fun FlashcardGenerationForm(busy: Boolean, onGenerate: (String, Int) -> Unit) {
    var topic by rememberSaveable { mutableStateOf("") }
    var countInput by rememberSaveable { mutableStateOf("10") }
    var promptFocused by remember { mutableStateOf(false) }
    val count = countInput.toIntOrNull()
    FeatureSummary("Build a deck", "Describe a topic, then review the questions and answers before publishing.", Icons.Default.AutoAwesome)
    StudioFormPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FeatureSection("What are you studying?")
        }
        OutlinedTextField(
            value = topic,
            onValueChange = { if (it.length <= MAX_FLASHCARD_TOPIC) topic = it },
            placeholder = { FlashcardPromptExample(animate = !busy && !promptFocused && topic.isEmpty()) },
            supportingText = { Text("${topic.length} / $MAX_FLASHCARD_TOPIC") },
            minLines = 3,
            shape = RoundedCornerShape(20.dp),
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { promptFocused = it.hasFocus }
                .semantics { contentDescription = "Describe your flashcards" }
        )
        if (topic.isBlank()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Solar system", "World capitals", "Fractions").forEach { subject ->
                AssistChip({ topic = "Create flashcards about $subject" }, { Text(subject) }, enabled = !busy)
            }
        }
        HorizontalDivider(color = BorderGray)
        FeatureSection("Deck size")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 20, 50).filter { it <= MAX_FLASHCARDS }.forEach { size ->
                FilterChip(count == size, { countInput = size.toString() }, label = { Text("$size") },
                    enabled = !busy, colors = flashcardChipColors())
            }
        }
        OutlinedTextField(
            value = countInput,
            shape = RoundedCornerShape(14.dp),
            isError = countInput.isNotBlank() && count !in 1..MAX_FLASHCARDS,
            onValueChange = { if (it.length <= 3 && it.all { char -> char in '0'..'9' }) countInput = it },
            label = { Text("Number of cards") },
            supportingText = { Text("Choose 1 to $MAX_FLASHCARDS cards") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        )
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(
            onClick = { if (count != null) onGenerate(topic.trim(), count) },
            enabled = !busy && topic.isNotBlank() && count != null && count in 1..MAX_FLASHCARDS,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Text(if (busy) "Generating flashcards…" else "Generate flashcards")
            }
        }
    }
}

private val flashcardPromptExamples = listOf(
    "Create flashcards about environmental science",
    "Create flashcards on countries and their capitals"
)

@Composable
private fun FlashcardPromptExample(animate: Boolean) {
    val context = LocalContext.current
    val motionEnabled = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    var example by remember { mutableStateOf("") }
    LaunchedEffect(animate, motionEnabled) {
        if (!animate || !motionEnabled) return@LaunchedEffect
        while (true) {
            for (prompt in flashcardPromptExamples) {
                for (length in 1..prompt.length) {
                    example = prompt.take(length)
                    delay(42)
                }
                delay(1_650)
                for (length in prompt.lastIndex downTo 0) {
                    example = prompt.take(length)
                    delay(24)
                }
                delay(260)
            }
        }
    }
    Text(if (animate && motionEnabled) "${example}▏" else "e.g. ${flashcardPromptExamples.first()}")
}

private data class FlashcardExample(val subject: String, val question: String, val answer: String)

private val flashcardExamples = listOf(
    FlashcardExample("Science vocabulary", "What do plants use sunlight to make?", "Sugars. Plants use light energy to turn water and carbon dioxide into sugars."),
    FlashcardExample("Mental maths", "What is ¾ as a percentage?", "75%. Divide 3 by 4, then multiply by 100."),
    FlashcardExample("Language practice", "How do you say “thank you” in Japanese?", "ありがとうございます · arigatō gozaimasu")
)

@Composable
private fun FlashcardExample(index: Int) {
    val example = flashcardExamples[index]
    var revealed by remember(example) { mutableStateOf(false) }
    val feature = StudioFeature.FLASHCARDS
    StudioExampleCard(feature, example.subject, "Tap the card to reveal the answer. Swipe for another example.") {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp)
                .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                .clickable(onClickLabel = if (revealed) "Show question" else "Reveal answer") { revealed = !revealed }
                .padding(15.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Text(if (revealed) "Answer" else "Question", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            Text(if (revealed) example.answer else example.question, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        }
    }
}


@Composable
internal fun flashcardChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
)

@Composable
private fun DeckCard(deck: FlashcardDeck, enabled: Boolean, edit: () -> Unit, study: () -> Unit,
    share: () -> Unit, remove: () -> Unit) {
    Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp)) {
        Column(Modifier.fillMaxWidth().clickable(enabled = enabled, onClickLabel = "Edit deck", onClick = edit)
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FeatureIcon(Icons.Default.Style)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(deck.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(if (deck.count == 1) "1 card" else "${deck.count} cards", fontSize = 13.sp, color = TextSecondary)
                }
            }
            if (deck.description.isNotBlank()) Text(deck.description, color = TextSecondary, fontSize = 14.sp,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (deck.published) "Published" else "Draft", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary)
                val date = formatShortDate(deck.revision)
                if (date.isNotBlank()) Text("Updated $date", fontSize = 13.sp, color = TextSecondary)
            }
        }
        HorizontalDivider(color = BorderGray)
        FlowRow(Modifier.fillMaxWidth().padding(10.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(study, enabled = enabled, contentPadding = PaddingValues(10.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.PlayCircleOutline, null, Modifier.size(18.dp))
                Text(" Study")
            }
            TextButton(edit, enabled = enabled) { Text("Edit") }
            if (deck.published && deck.shareId.isNotBlank()) TextButton(share, enabled = enabled) { Text("Share") }
            IconButton(remove, enabled = enabled) { Icon(Icons.Default.DeleteOutline, "Delete deck", tint = ErrorRed) }
        }
    }
}
