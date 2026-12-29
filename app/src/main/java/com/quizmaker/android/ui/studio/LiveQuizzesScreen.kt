package com.quizmaker.android.ui.studio

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.LiveSession
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import com.quizmaker.android.ui.common.MathText
import com.quizmaker.android.ui.quizcreate.StepIndicator
import com.quizmaker.android.util.QrCodeGenerator
import com.quizmaker.android.util.formatShortDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

@Composable
internal fun LiveQuizzesScreen(
    back: () -> Unit,
    onCreate: (() -> Unit)? = null,
    initialQuizId: String? = null,
    viewModel: TeachingToolsViewModel = hiltViewModel()
) {
    val repo = viewModel.repository
    val task = rememberStudioTask()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var quizzes by remember { mutableStateOf<List<JsonObject>?>(null) }
    var selectedId by rememberSaveable { mutableStateOf(initialQuizId) }
    var session by remember { mutableStateOf<LiveSession?>(null) }
    var pollFailed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JsonObject?>(null) }
    var deleting by remember { mutableStateOf<JsonObject?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }
    fun refresh() = task.run { quizzes = repo.liveQuizzes() }
    // The dedicated host route is entered after Create & open lobby. Library taps only inspect a quiz.
    var openOnArrival by rememberSaveable(initialQuizId) { mutableStateOf(initialQuizId != null) }
    var showShare by rememberSaveable(initialQuizId) { mutableStateOf(initialQuizId != null) }
    fun open(id: String) = task.run {
        val loaded = repo.liveSession(id)
        selectedId = id
        session = loaded
        pollFailed = false
        if (openOnArrival) {
            openOnArrival = false
            if (loaded.quiz.text("status") == "draft" && loaded.questions.isNotEmpty()) {
                session = loaded.copy(quiz = repo.advanceLiveQuiz(loaded, "lobby"))
            }
        }
    }
    val goBack: () -> Unit = {
        if (!task.busy) {
            if (showShare && session?.quiz?.text("status") == "waiting") {
                showShare = false
            } else if (initialQuizId == null && selectedId != null) {
                showShare = false
                selectedId = null
                session = null
                refresh()
            } else back()
        }
    }
    BackHandler(selectedId != null, goBack)
    LaunchedEffect(initialQuizId) { selectedId?.let { open(it) } ?: refresh() }

    val current = session
    val sessionId = current?.quiz?.text("id")
    val state = current?.quiz?.text("status")
    LaunchedEffect(sessionId, state, lifecycle) {
        if (sessionId == null || state == "completed" || state == "closed") return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(5000)
                val before = session
                if (!task.busy && before?.quiz?.text("id") == sessionId) {
                    try {
                        val updated = repo.liveSession(sessionId)
                        if (!task.busy && session === before) {
                            session = updated
                            pollFailed = false
                        }
                    } catch (error: CancellationException) { throw error }
                    catch (_: Exception) { if (session === before) pollFailed = true }
                }
            }
        }
    }

    fun advance(action: String) = task.run {
        val latest = session ?: return@run
        val changed = repo.advanceLiveQuiz(latest, action)
        session = latest.copy(quiz = changed)
        showShare = action == "lobby"
    }

    val sharing = showShare && state == "waiting"
    val finished = state == "completed" || state == "closed"
    val title = when {
        sharing && initialQuizId != null -> "Create live quiz"
        sharing -> "Join live quiz"
        finished -> "Results"
        current != null || selectedId != null -> "Quiz host"
        else -> "Live quizzes"
    }
    Scaffold(
        containerColor = AppBackground,
        topBar = {
            Column(Modifier.fillMaxWidth().background(BrandIndigoLight).statusBarsPadding()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = goBack, enabled = !task.busy,
                        modifier = Modifier.background(SurfaceWhite, RoundedCornerShape(15.dp))) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
                    }
                    Text(title, fontFamily = PoppinsFamily, color = TextPrimary,
                        fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
                if (sharing && initialQuizId != null) {
                    StepIndicator(3, live = true)
                    Spacer(Modifier.height(12.dp))
                }
                if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                task.error?.let { Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error) }
            }
        },
        bottomBar = {
            if (current != null) {
                Column(Modifier.fillMaxWidth().background(SurfaceWhite).navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)) {
                    if (sharing) LivePrimary("Go to lobby", !task.busy) { showShare = false }
                    else HostActions(current, !task.busy, ::advance, { confirmEnd = true }, goBack)
                }
            }
        }
    ) { padding ->
        val body = Modifier.fillMaxSize().padding(padding)
            .background(Brush.verticalGradient(listOf(BrandIndigoLight, AppBackground), endY = 640f))
        when {
            current != null && sharing -> LiveShare(current, body) { open(current.quiz.text("id")) }
            current != null -> LiveRoom(current, body, task.busy, pollFailed,
                refresh = { open(current.quiz.text("id")) },
                share = { shareStudioLink(context, joinLink(current.quiz)) },
                qr = { showShare = true })
            selectedId != null -> Box(body, contentAlignment = Alignment.Center) {
                if (!task.busy) TextButton(onClick = { selectedId?.let { open(it) } }) { Text("Retry opening quiz") }
            }
            else -> LazyColumn(body, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    LiveHero("Quiz together", "Host a real-time challenge.") {
                        if (onCreate != null) HeroAction("Create live quiz", Icons.Default.Add, !task.busy, onCreate)
                    }
                }
                item { LiveHeading("My quizzes", quizzes?.size, !task.busy, ::refresh) }
                if (quizzes?.isEmpty() == true) item {
                    LivePanel { Text("No live quizzes yet. Create one to invite your players.", color = TextSecondary) }
                }
                items(quizzes.orEmpty(), key = { it.text("id") }) { quiz ->
                    LiveCard(quiz, !task.busy, { open(quiz.text("id")) }, { editing = quiz },
                        { deleting = quiz }, { shareStudioLink(context, joinLink(quiz)) })
                }
            }
        }
    }
    editing?.let { quiz ->
        var title by remember(quiz) { mutableStateOf(quiz.text("title")) }
        YunoAlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit live quiz") },
            text = { StudioField("Title", title, { title = it }) },
            confirmButton = {
                YunoAlertButton(enabled = title.isNotBlank(), onClick = {
                    editing = null
                    task.run {
                        val updated = repo.renameLiveQuiz(quiz, title)
                        quizzes = quizzes.orEmpty().map { if (it == quiz) updated else it }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }
    deleting?.let { quiz ->
        ConfirmStudioAction("Delete live quiz?", "Remove “${quiz.text("title")}” and its results?", "Delete",
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                task.run {
                    repo.deleteLiveQuiz(quiz)
                    quizzes = quizzes.orEmpty() - quiz
                }
            })
    }
    if (confirmEnd) ConfirmStudioAction("End live quiz?", "Participants will see the final results.", "End quiz",
        onDismiss = { confirmEnd = false }, onConfirm = { confirmEnd = false; advance("end") })
}

private fun liveStatus(status: String) = when (status) {
    "waiting" -> "Lobby open"
    "active" -> "Live now"
    "completed", "closed" -> "Completed"
    else -> "Draft"
}


internal fun joinLink(quiz: JsonObject): String {
    if (quiz.text("status") != "waiting") return ""
    val id = quiz.text("share_id")
    return if (id.isBlank()) "" else "${BuildConfig.SHARE_BASE_URL}/livequiz/$id"
}

@Composable
private fun LivePanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = SurfaceWhite, border = BorderStroke(1.dp, BorderGray)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun HeroAction(label: String, icon: ImageVector, enabled: Boolean, click: () -> Unit) {
    Button(click, enabled = enabled, shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark),
        contentPadding = PaddingValues(10.dp), modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(icon, null, Modifier.size(19.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun LiveHeading(label: String, count: Int?, enabled: Boolean, refresh: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label + (count?.let { " · $it" } ?: ""), Modifier.weight(1f), color = TextPrimary,
            fontWeight = FontWeight.SemiBold, fontFamily = PoppinsFamily, fontSize = 17.sp)
        TextButton(refresh, enabled = enabled) {
            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
            Text(" Refresh", fontSize = 12.sp)
        }
    }
}

@Composable
private fun LiveBadge(status: String) {
    val (bg, fg) = when (status) {
        "waiting" -> Color(0xFFE7F0FF) to Color(0xFF1555CC)
        "active" -> Color(0xFFDBF8EE) to Color(0xFF047456)
        "completed", "closed" -> Color(0xFFF0EAFE) to Color(0xFF6944B7)
        else -> Color(0xFFEEF1F8) to Color(0xFF52627B)
    }
    Text(liveStatus(status), Modifier.background(bg, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
        fontWeight = FontWeight.SemiBold, color = fg, fontSize = 12.sp)
}

private val liveCovers = listOf(R.drawable.quiz_cover_orbit, R.drawable.quiz_cover_geometry,
    R.drawable.quiz_cover_peaks, R.drawable.quiz_cover_books, R.drawable.quiz_cover_lab)

@Composable
private fun LiveCard(quiz: JsonObject, enabled: Boolean, open: () -> Unit, edit: () -> Unit,
                     delete: () -> Unit, share: () -> Unit) {
    val status = quiz.text("status")
    val done = status == "completed" || status == "closed"
    var menu by remember { mutableStateOf(false) }
    LivePanel {
        Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = open),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            val cover = liveCovers[quiz.text("id").hashCode().ushr(1) % liveCovers.size]
            Image(painterResource(cover), null, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveBadge(status)
                Text(quiz.text("title"), fontFamily = PoppinsFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                val date = formatShortDate(quiz.text("updated_at"))
                if (date.isNotBlank()) Text("Updated $date", fontSize = 12.sp, color = TextSecondary)
            }
        }
        val description = quiz.text("description")
        if (description.isNotBlank()) Text(description, color = TextSecondary, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(open, Modifier.weight(1f).heightIn(min = 48.dp), enabled = enabled,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = BrandIndigoLight, contentColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(6.dp)) {
                Icon(if (done) Icons.Default.EmojiEvents else Icons.Default.Sensors, null, Modifier.size(18.dp))
                Text(when { done -> " Leaderboard"; status == "active" -> " Resume hosting"; else -> " Host quiz" })
            }
            if (status == "waiting" && joinLink(quiz).isNotBlank()) {
                OutlinedButton(share, Modifier.weight(1f).heightIn(min = 48.dp), enabled = enabled,
                    shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(6.dp)) {
                    Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                    Text(" Share link")
                }
            }
            if (done || status == "draft") Box {
                OutlinedIconButton(onClick = { menu = true }, enabled = enabled, shape = RoundedCornerShape(13.dp)) {
                    Icon(Icons.Default.MoreHoriz, "Quiz options")
                }
                DropdownMenu(menu, { menu = false }) {
                    if (!done) DropdownMenuItem(text = { Text("Edit title") }, onClick = { menu = false; edit() })
                    DropdownMenuItem(text = { Text("Delete quiz", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; delete() })
                }
            }
        }
    }
}

@Composable
private fun HostActions(session: LiveSession, enabled: Boolean, advance: (String) -> Unit, end: () -> Unit, back: () -> Unit) {
    val status = session.quiz.text("status")
    val position = session.quiz.text("current_question_index").toIntOrNull() ?: -1
    when (status) {
        "draft" -> LivePrimary("Open lobby", enabled && session.questions.isNotEmpty()) { advance("lobby") }
        "waiting" -> LivePrimary("Start quiz", enabled && session.questions.isNotEmpty()) { advance("start") }
        "active" -> if (position < session.questions.lastIndex) {
            LivePrimary(if (position < 0) "Release first question" else "Release next question", enabled) { advance("next") }
        } else {
            LivePrimary("End quiz", enabled, end)
            return
        }
        "completed", "closed" -> LivePrimary("Back to quizzes", enabled, back)
    }
    if (status == "active" || status == "waiting") {
        TextButton(end, Modifier.fillMaxWidth(), enabled = enabled) { Text("End quiz", color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun LiveRoom(session: LiveSession, modifier: Modifier, busy: Boolean, delayed: Boolean,
                     refresh: () -> Unit, share: () -> Unit, qr: () -> Unit) {
    val status = session.quiz.text("status")
    val count = session.participants.size
    val waiting = status == "waiting"
    val position = session.quiz.text("current_question_index").toIntOrNull() ?: -1
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(session.quiz.text("title"), Modifier.weight(1f), fontWeight = FontWeight.Bold,
                    color = TextPrimary, fontFamily = PoppinsFamily, fontSize = 21.sp)
                LiveBadge(status)
            }
            when (status) {
                "active" -> Column(Modifier.fillMaxWidth().background(
                    Brush.linearGradient(listOf(Color(0xFF103BA9), BrandIndigo)), RoundedCornerShape(22.dp)
                ).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val released = session.questions.getOrNull(position)
                    val size = session.questions.size
                    Text(if (released == null) "Quiz started" else "Question ${position + 1} of $size", color = Color.White)
                    LinearProgressIndicator(progress = { (position + 1f) / size.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth(), color = Color.White, trackColor = Color.White.copy(alpha = .25f))
                    MathText(released?.text("text") ?: "Ready to release the first question.", color = Color.White, fontSize = 19.sp, bold = true)
                }
                "waiting" -> {
                    LiveHero("$count joined", "Invite more players to join.") {
                        HeroAction("Share join link", Icons.Default.Share, !busy && joinLink(session.quiz).isNotBlank(), share)
                    }
                    TextButton(qr, Modifier.fillMaxWidth(), enabled = !busy) {
                        Icon(Icons.Default.QrCode2, null)
                        Text(" Show QR code")
                    }
                }
                "draft" -> LiveHero("Ready to host?", "Open the lobby to invite players.")
                else -> LiveHero("Quiz complete", "Final scores for $count players.")
            }
            LiveHeading(if (waiting) "Participants" else "Leaderboard", count, !busy, refresh)
            if (delayed) Text("Live updates are delayed. Refresh to try again.", color = TextSecondary)
            if (count == 0) LivePanel { Text("No participants yet.", color = TextSecondary) }
        }
        itemsIndexed(session.participants) { index, person ->
            val name = person.text("participant_name")
            val top = if (index == 0) 18.dp else 0.dp
            val bottom = if (index == count - 1) 18.dp else 0.dp
            Row(Modifier.fillMaxWidth().background(SurfaceWhite, RoundedCornerShape(top, top, bottom, bottom))
                .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!waiting) Text("${index + 1}", color = TextSecondary, fontSize = 13.sp)
                Box(Modifier.size(36.dp).background(BrandIndigoLight, CircleShape), contentAlignment = Alignment.Center) {
                    Text(name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase(),
                        color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(name, Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.Medium)
                if (!waiting) Text("${person.number("score").asMarks()} pts", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun LiveShare(session: LiveSession, modifier: Modifier, refresh: () -> Unit) {
    val link = joinLink(session.quiz)
    val context = LocalContext.current
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val scale = remember { Animatable(.65f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, tween(280)) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Default.Check, "Lobby open", Modifier.size(56.dp).scale(scale.value)
            .background(Color(0xFF008869), CircleShape).padding(12.dp), tint = Color.White)
        Text("Your quiz is ready!", fontSize = 23.sp, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
        if (link.isBlank()) {
            Text("The lobby is open. The join link isn’t available yet.", color = TextSecondary)
            TextButton(refresh) { Text("Retry loading link") }
            return@Column
        }
        Text("The lobby is open. Players can scan to join.", color = TextSecondary, textAlign = TextAlign.Center)
        LivePanel {
            Text(session.quiz.text("title"), Modifier.align(Alignment.CenterHorizontally), fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold, color = TextPrimary, textAlign = TextAlign.Center)
            val count = session.questions.size
            Text(if (count == 1) "1 question" else "$count questions", Modifier.align(Alignment.CenterHorizontally), color = TextSecondary)
            val bitmap by produceState<Result<ImageBitmap>?>(null, link) {
                value = withContext(Dispatchers.Default) {
                    runCatching { QrCodeGenerator.generate(link).asImageBitmap() }
                }
            }
            Box(Modifier.align(Alignment.CenterHorizontally).size(226.dp), contentAlignment = Alignment.Center) {
                val image = bitmap?.getOrNull()
                when {
                    bitmap == null -> CircularProgressIndicator()
                    image == null -> Text("QR code unavailable. Share the link below.", color = TextSecondary)
                    else -> Image(image, "Scan to join the live quiz", Modifier.fillMaxSize(), filterQuality = FilterQuality.None)
                }
            }
            Text(link, Modifier.fillMaxWidth().background(BrandIndigoLight, RoundedCornerShape(12.dp)).padding(12.dp),
                textAlign = TextAlign.Center, fontSize = 13.sp, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                var copied by remember(link) { mutableStateOf(false) }
                FilledTonalButton(onClick = {
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Live quiz", link))
                    copied = clipboard != null
                },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(8.dp)) {
                    Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                    Text(if (copied) " Copied" else " Copy link")
                }
                OutlinedButton(onClick = { shareStudioLink(context, link) }, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(8.dp)) {
                    Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                    Text(" Share")
                }
            }
        }
    }
}
