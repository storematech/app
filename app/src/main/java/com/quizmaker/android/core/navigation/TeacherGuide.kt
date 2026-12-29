package com.quizmaker.android.core.navigation

import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.quizmaker.android.R
import org.json.JSONObject
import java.util.Locale

@Composable
internal fun TeacherGuide(owner: String, country: String?, route: String?, aiHint: String, createHint: String, expanded: Boolean, expand: (Boolean) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember(owner) { context.getSharedPreferences("teacher-guide-$owner", Context.MODE_PRIVATE) }
    val india = (country?.takeIf { it.isNotBlank() } ?: Locale.getDefault().country).trim().lowercase() in setOf("in","india","भारत")
    var hindi by remember(prefs) { mutableStateOf(prefs.getBoolean("hindi", false)) }
    val hi = india && hindi
    var introduced by remember(prefs) { mutableStateOf(prefs.getBoolean("introduced", false)) }
    val quickHints = listOf("dashboard", "scanner", "manual", "ppt", "paid", "mark", "cert", "assignment", "flash")
    var quickIndex by rememberSaveable(owner, route) { mutableIntStateOf(0) }
    val hint = when (route) {
        Screen.Dashboard.route -> if (introduced) quickHints[quickIndex] else "welcome"
        Screen.AiQuiz.route -> aiHint
        Screen.CreateQuiz.route -> createHint
        Screen.QuizCreated.route -> "success"
        Screen.QuizList.route -> "list"
        Screen.Questions.route -> "bank"
        Screen.AiQuestionImport.route -> "import"
        else -> ""
    }
    if (hint.isEmpty()) {
        LaunchedEffect(route) { expand(false) }
        return
    }
    val captions = remember { JSONObject(context.assets.open("yuno_guide/captions.json").bufferedReader().use { it.readText() }) }
    Surface(modifier = modifier.widthIn(max = 356.dp).animateContentSize(), shape = RoundedCornerShape(26.dp),
        color = Color(0xFF162031), contentColor = Color.White, shadowElevation = 5.dp) {
        Row(verticalAlignment = Alignment.Top) {
            IconButton(onClick = { expand(!expanded) }, modifier = Modifier.size(48.dp)) {
                Image(painterResource(R.drawable.ic_yuno_owl),
                    if (expanded) (if (hi) "गाइड बंद करें" else "Close guide") else (if (hi) "गाइड खोलें" else "Open Yuno Guide"), Modifier.size(35.dp))
            }
            if (expanded) Column(Modifier.weight(1f).heightIn(max = 225.dp).verticalScroll(rememberScrollState()).padding(end = 12.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Yuno", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    GuideAction(if (hi) "बंद" else "Close") { expand(false) }
                }
                Text(if (hint == "recording") (if (hi) "आपकी आवाज़ सुन रही हूँ…" else "Listening to your prompt…")
                    else captions.getJSONArray(hint).getString(if (hi) 1 else 0), style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (india) GuideAction(if (hi) "English" else "हिन्दी") {
                        hindi = !hi; prefs.edit().putBoolean("hindi", hindi).apply()
                    }
                    if (route == Screen.Dashboard.route && introduced) GuideAction(if (hi) "अगला टूल" else "Next tool") {
                        quickIndex = (quickIndex + 1) % quickHints.size
                    }
                    if (hint == "welcome") GuideAction(if (hi) "शुरू करें" else "Guide me") {
                        introduced = true; prefs.edit().putBoolean("introduced", true).apply()
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideAction(label: String, act: () -> Unit) {
    Box(Modifier.clickable(onClick = act).sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center) { Text(label, color = Color(0xFFBED8FF), style = MaterialTheme.typography.labelLarge) }
}
