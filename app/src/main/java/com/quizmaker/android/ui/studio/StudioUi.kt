package com.quizmaker.android.ui.studio

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.quizmaker.android.repository.StudioFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

@Stable
internal class StudioTask(private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { block() }
            catch (error: CancellationException) { throw error }
            catch (error: StudioFailure) { this@StudioTask.error = error.message }
            catch (_: Exception) { this@StudioTask.error = "Couldn’t complete this action. Check your connection and try again." }
            finally { busy = false }
        }
    }
}

@Composable
internal fun rememberStudioTask(): StudioTask {
    val scope = rememberCoroutineScope()
    return remember(scope) { StudioTask(scope) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudioScreen(
    title: String,
    back: () -> Unit,
    task: StudioTask,
    intro: StudioIntroduction? = null,
    introPage: (@Composable () -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    showTopProgress: Boolean = true,
    customBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val hasFooter = intro != null || footer != null
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = if (customBar == null) MaterialTheme.colorScheme.background else com.quizmaker.android.core.theme.AppBackground,
        topBar = { if (customBar != null) customBar() else TopAppBar(title = { Text(title) }, navigationIcon = {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        }) },
        bottomBar = {
            if (hasFooter) Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (intro != null) {
                        Button(
                            onClick = intro.onNext,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Next")
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                            }
                        }
                    } else {
                        task.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        footer?.invoke(this)
                    }
                }
            }
        }
    ) { padding ->
        if (intro != null && introPage != null) {
            Box(Modifier.fillMaxSize().padding(padding)) { introPage() }
        } else key(title, intro != null) {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (intro != null) StudioIntroContent(intro.feature) else {
                    if (task.busy && showTopProgress) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (!hasFooter) task.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    content()
                }
            }
        }
    }
}

@Composable
internal fun StudioFormPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
internal fun StudioField(label: String, value: String, onChange: (String) -> Unit, lines: Int = 1, enabled: Boolean = true) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = lines == 1, minLines = lines, enabled = enabled)
}

@Composable
internal fun StudioSelect(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    enabled: Boolean = true,
    onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        OutlinedButton(onClick = { open = true }, enabled = enabled) {
            Text("$label · ${options.firstOrNull { it.first == value }?.second ?: value}")
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { (key, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = { open = false; onSelect(key) })
            }
        }
    }
}

@Composable
internal fun StudioActions(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
internal fun rememberStudioExport(
    mime: String,
    task: StudioTask,
    writer: suspend (OutputStream) -> Unit
): (String) -> Unit {
    val context = LocalContext.current
    val currentWriter by androidx.compose.runtime.rememberUpdatedState(writer)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        if (uri != null) task.run {
            withContext(Dispatchers.IO) {
                val output = context.contentResolver.openOutputStream(uri) ?: throw StudioFailure("Couldn’t open the destination.")
                output.use { currentWriter(it) }
            }
        }
    }
    return { name -> launcher.launch(name.replace(Regex("[\\/:*?\"<>|]"), "_").take(125)) }
}

internal fun shareStudioLink(context: Context, link: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, link) }
    context.startActivity(Intent.createChooser(send, null))
}
