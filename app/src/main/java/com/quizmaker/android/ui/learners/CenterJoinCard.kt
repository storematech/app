package com.quizmaker.android.ui.learners

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

@HiltViewModel
class CenterLinkModel @Inject constructor(private val db: SupabaseClient) : ViewModel() {
    var handle by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set

    fun update(name: String? = null, done: () -> Unit = {}) {
        if (busy) return
        busy = true
        message = ""
        viewModelScope.launch {
            try {
                handle = db.postgrest.rpc("my_center_username", buildJsonObject {
                    if (name != null) put("requested", name)
                }).decodeAs<String>()
                done()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                message = if (error.message.orEmpty().contains("23505") || error.message.orEmpty().contains("duplicate key"))
                    "That username is taken. Try another." else "Couldn’t update the link. Please try again."
            } finally { busy = false }
        }
    }
}

@Composable
fun CenterJoinCard(model: CenterLinkModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val link = "https://yunolms.com/join/" + model.handle
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Invite learners", style = MaterialTheme.typography.titleMedium)
            if (model.handle.isNotEmpty()) {
                Text(link, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                        context.startActivity(Intent.createChooser(share, "Share learner link"))
                    }) { Text("Share link") }
                    TextButton(onClick = { draft = model.handle; editing = true }, enabled = !model.busy) { Text("Edit") }
                }
            } else if (model.busy) Text("Loading link…")
            if (!editing && model.message.isNotEmpty()) {
                Text(model.message)
                TextButton(onClick = { model.update() }) { Text("Retry") }
            }
        }
    }
    if (editing) YunoAlertDialog(onDismissRequest = { if (!model.busy) editing = false },
        title = { Text("Edit join link") },
        text = { Column {
            OutlinedTextField(draft, { draft = it.lowercase() }, singleLine = true, label = { Text("Username") },
                supportingText = { Text("Use 1–40 letters, numbers or hyphens. Changing it replaces your old link.") })
            if (model.message.isNotEmpty()) Text(model.message)
        } },
        confirmButton = { YunoAlertButton(enabled = !model.busy && draft.matches(Regex("[a-z0-9][a-z0-9-]{0,39}")),
            onClick = { model.update(draft) { editing = false } }) { Text("Save") } },
        dismissButton = { TextButton(enabled = !model.busy, onClick = { editing = false }) { Text("Cancel") } })
}
