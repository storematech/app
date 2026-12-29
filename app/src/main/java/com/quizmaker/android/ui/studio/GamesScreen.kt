package com.quizmaker.android.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Surface
import com.quizmaker.android.ui.common.FeatureBar
import com.quizmaker.android.ui.common.ListCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.repository.GameKind
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.jsonValue
import com.quizmaker.android.repository.studioJson
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal data class GameEntry(val first: String, val second: String = "")

internal fun gameEntries(kind: GameKind, game: JsonObject?): List<GameEntry> {
    val data = game?.get(if (kind == GameKind.MATCHING) "pairs" else "words")
    val array = when (data) {
        is JsonArray -> data
        is JsonPrimitive -> runCatching { studioJson.parseToJsonElement(data.content) as? JsonArray }.getOrNull()
        else -> null
    }
    return array.orEmpty().mapNotNull { entry ->
        when (kind) {
            GameKind.WORD_SEARCH -> (entry as? JsonPrimitive)?.contentOrNull?.let { GameEntry(it) }
            GameKind.CROSSWORD -> (entry as? JsonObject)?.let { GameEntry(it.text("word"), it.text("clue")) }
            GameKind.MATCHING -> (entry as? JsonObject)?.let { GameEntry(it.text("left"), it.text("right")) }
        }
    }
}

internal fun gameEntryPayload(kind: GameKind, entries: List<GameEntry>): JsonElement {
    val array = JsonArray(entries.map { entry ->
        when (kind) {
            GameKind.WORD_SEARCH -> JsonPrimitive(entry.first)
            GameKind.CROSSWORD -> fields("word" to entry.first, "clue" to entry.second)
            GameKind.MATCHING -> fields("left" to entry.first, "right" to entry.second)
        }
    })
    return if (kind == GameKind.WORD_SEARCH) array else JsonPrimitive(array.toString())
}

@Composable
internal fun GamesScreen(back: () -> Unit, viewModel: TeachingToolsViewModel = hiltViewModel()) {
    val repo = viewModel.repository
    val task = rememberStudioTask()
    val context = LocalContext.current
    var kind by remember { mutableStateOf(GameKind.WORD_SEARCH) }
    var games by remember { mutableStateOf<List<JsonObject>?>(null) }
    var choosing by remember { mutableStateOf(true) }
    var building by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<JsonObject?>(null) }
    var deleting by remember { mutableStateOf<JsonObject?>(null) }

    fun load() = task.run { games = repo.games(kind) }
    LaunchedEffect(kind, choosing) { if (!choosing) load() }
    val goBack: () -> Unit = {
        if (!task.busy) {
            when {
                editing && building -> building = false
                editing -> editing = false
                !choosing -> choosing = true
                else -> back()
            }
        }
    }
    BackHandler(editing || !choosing, goBack)
    val screenTitle = when {
        !editing && choosing -> "Games"
        !editing -> "Saved ${kind.label.lowercase()} games"
        selected == null -> "Create ${kind.label.lowercase()}"
        else -> "Edit ${kind.label.lowercase()}"
    }
    StudioScreen(screenTitle, goBack, task, customBar = { FeatureBar(screenTitle, goBack) {
        if (!editing && !choosing) IconButton(onClick = ::load, enabled = !task.busy) { Icon(Icons.Default.Refresh, "Refresh games") }
    } }) {
        if (editing) {
            key(kind, selected?.text("id")) {
                GameEditor(kind, selected, !task.busy, building, onContinue = { building = true }) { payload ->
                    task.run {
                        repo.saveGame(kind, selected, payload)
                        editing = false
                        building = false
                        if (choosing) choosing = false else games = repo.games(kind)
                    }
                }
            }
        } else if (choosing) {
            Text("Choose a game", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            GameKind.entries.forEach { option ->
                GamePanel(option, create = {
                    kind = option
                    selected = null
                    games = null
                    building = false
                    editing = true
                }, openSaved = {
                    kind = option
                    games = null
                    choosing = false
                })
            }
        } else {
            Button(onClick = { selected = null; building = false; editing = true }, enabled = !task.busy) {
                Icon(Icons.Default.Add, null)
                Text("Create ${kind.label.lowercase()}")
            }
            if (games?.isEmpty() == true) ListCard {
                Text("No ${kind.label.lowercase()} games yet", style = MaterialTheme.typography.titleMedium)
                Text("Create a game to start your collection.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            games.orEmpty().forEach { game ->
                val shareId = game.text("share_id")
                val online = game.text("quiz_mode") != "offline"
                val edit = { selected = game; building = false; editing = true }
                StudioSavedCard(
                    title = game.text("title"),
                    detail = "${gameEntries(kind, game).size} ${kind.entryLabel}" +
                        (game.text("timer_limit").takeIf { online && game.flag("has_timer") && it.isNotBlank() }?.let { " · $it min" } ?: ""),
                    status = if (online) "Online" else "Offline",
                    updatedAt = game.text("updated_at"),
                    enabled = !task.busy,
                    actions = buildList {
                        add(StudioCardAction("Edit game", Icons.Default.Edit, onClick = edit))
                        if (online && shareId.isNotBlank()) {
                            val link = "${BuildConfig.SHARE_BASE_URL}/${kind.path}/$shareId"
                            add(StudioCardAction("Play game", Icons.Default.PlayArrow) {
                                task.run {
                                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)))
                                }
                            })
                            add(StudioCardAction("Share game", Icons.Default.Share) { shareStudioLink(context, link) })
                        }
                        add(StudioCardAction("Delete game", Icons.Default.Delete, destructive = true) { deleting = game })
                    },
                    onOpen = edit
                )
            }
        }
    }
    deleting?.let { game ->
        ConfirmStudioAction("Delete game?", "“${game.text("title")}” will be removed.", "Delete", onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                task.run { repo.deleteGame(kind, game.text("id")); games = repo.games(kind) }
            })
    }
}

@Composable
private fun GameEditor(kind: GameKind, game: JsonObject?, enabled: Boolean, building: Boolean, onContinue: () -> Unit, save: (JsonObject) -> Unit) {
    var title by remember { mutableStateOf(game?.text("title").orEmpty()) }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf(gameEntries(kind, game)) }
    var timed by remember { mutableStateOf(game?.flag("has_timer") == true) }
    var timer by remember { mutableStateOf(game?.text("timer_limit")?.ifBlank { "5" } ?: "5") }
    var online by remember { mutableStateOf(game?.text("quiz_mode") != "offline") }

    val minutes = timer.toIntOrNull()?.takeIf { it > 0 }
    Text(if (building) "Step 2 of 2 · Add ${kind.entryLabel}" else "Step 1 of 2 · Set up your game",
        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
    if (!building) {
        ListCard {
            Text("Game details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            StudioField("Game title", title, { title = it.take(120) }, enabled = enabled)
        }
        ListCard {
            Text("Play settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Online game", Modifier.weight(1f))
                Switch(checked = online, onCheckedChange = { online = it }, enabled = enabled)
            }
            if (online) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Time limit", Modifier.weight(1f))
                    Switch(checked = timed, onCheckedChange = { timed = it }, enabled = enabled)
                }
                if (timed) StudioField("Time limit in minutes", timer, { timer = it.filter(Char::isDigit).take(3) }, enabled = enabled)
            }
        }
        Button(onClick = onContinue, enabled = enabled && title.isNotBlank() && (!online || !timed || minutes != null),
            modifier = Modifier.fillMaxWidth()) { Text("Continue to ${kind.entryLabel}") }
        return
    }
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    val firstLabel = if (kind == GameKind.MATCHING) "Prompt" else "Word"
    val entry = if (kind == GameKind.MATCHING) first.trim() else first.trim().uppercase().filter { it in 'A'..'Z' }
    val canAdd = entry.length >= (if (kind == GameKind.MATCHING) 1 else 2) &&
        rows.none { it.first.equals(entry, ignoreCase = true) } && (kind == GameKind.WORD_SEARCH || second.isNotBlank()) &&
        rows.size < 40
    ListCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${kind.entryLabel.replaceFirstChar { it.uppercase() }} · ${rows.size}/40", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StudioField(firstLabel, first, { first = it.take(if (kind == GameKind.MATCHING) 120 else 24) }, enabled = enabled)
            if (kind != GameKind.WORD_SEARCH) StudioField(if (kind == GameKind.CROSSWORD) "Clue" else "Match", second,
                { second = it.take(200) }, enabled = enabled)
            OutlinedButton(enabled = enabled && canAdd, onClick = {
                rows = rows + GameEntry(entry, second.trim())
                first = ""
                second = ""
            }) { Text("Add ${if (kind == GameKind.MATCHING) "pair" else "word"}") }
            if (rows.size < 3) Text("Add ${3 - rows.size} more to save this game.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            rows.forEachIndexed { index, row ->
                ListItem(headlineContent = { Text(row.first) }, supportingContent = row.second.takeIf(String::isNotBlank)?.let { { Text(it) } },
                    trailingContent = {
                        IconButton(enabled = enabled, onClick = { rows = rows.filterIndexed { position, _ -> index != position } }) {
                            Icon(Icons.Default.Delete, "Remove ${row.first}")
                        }
                    })
            }
        }
    }
    Button(enabled = enabled && title.isNotBlank() && rows.size >= 3 && (!online || !timed || minutes != null),
        modifier = Modifier.fillMaxWidth(), onClick = {
            val payload = fields("title" to title.trim(), "quiz_mode" to if (online) "online" else "offline")
                .with("has_timer", online && timed)
                .with("timer_limit", if (online && timed) JsonPrimitive(minutes) else null.jsonValue())
                .with(if (kind == GameKind.MATCHING) "pairs" else "words", gameEntryPayload(kind, rows))
            save(payload)
        }) { Text("Save game") }
}

private val GameKind.entryLabel: String get() = when (this) {
    GameKind.WORD_SEARCH -> "words"
    GameKind.CROSSWORD -> "clues"
    GameKind.MATCHING -> "pairs"
}

@Composable
private fun GamePanel(kind: GameKind, create: () -> Unit, openSaved: () -> Unit) {
    val (description, tiles) = when (kind) {
        GameKind.WORD_SEARCH -> "Hide vocabulary in a letter grid." to listOf("W", "O", "R", "D")
        GameKind.CROSSWORD -> "Build a puzzle from words and clues." to listOf("C", "", "A", "T")
        GameKind.MATCHING -> "Pair each prompt with its answer." to listOf("A", "1", "B", "2")
    }
    val ink = when (kind) {
        GameKind.WORD_SEARCH -> Color(0xFF153766)
        GameKind.CROSSWORD -> Color(0xFF244C82)
        GameKind.MATCHING -> Color(0xFF185865)
    }
    Surface(color = ink, contentColor = Color.White, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(kind.label, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                    Text(description, color = Color(0xFFDAE8FA), style = MaterialTheme.typography.bodyMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.clearAndSetSemantics { }) {
                    tiles.chunked(2).forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            line.forEach { letter ->
                                Box(Modifier.size(24.dp).background(if (letter.isEmpty()) Color.Transparent else Color(0xFFCEE1FF),
                                    RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                                    Text(letter, color = Color(0xFF153766), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = create, colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Color.White, contentColor = ink)) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Create")
                }
                TextButton(onClick = openSaved) { Text("Saved games", color = Color.White) }
            }
        }
    }
}
