package com.quizmaker.android.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.repository.TeachingToolsRepository
import com.quizmaker.android.repository.invitationStatus
import com.quizmaker.android.repository.text
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

@HiltViewModel
internal class TeachingToolsViewModel @Inject constructor(val repository: TeachingToolsRepository) : ViewModel()

@Composable
internal fun TeacherInvitationsScreen(back: () -> Unit, viewModel: TeachingToolsViewModel = hiltViewModel()) {
    val repo = viewModel.repository
    val task = rememberStudioTask()
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<JsonObject>?>(null) }
    var revoking by remember { mutableStateOf<JsonObject?>(null) }
    fun refresh() = task.run { items = repo.invitations() }
    fun share(item: JsonObject) = shareStudioLink(context, "${BuildConfig.SHARE_BASE_URL}/teacher-invite/${item.text("id")}")
    LaunchedEffect(Unit) { refresh() }
    StudioScreen("Add Teacher", { if (!task.busy) back() }, task) {
        Text("Invite a teacher to join with their own YunoLMS account.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        StudioField("Teacher email", email, { email = it.take(254) }, enabled = !task.busy)
        Button(enabled = !task.busy && email.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
            task.run {
                val created = repo.invite(email)
                email = ""
                items = listOf(created) + items.orEmpty().filterNot { it.text("id") == created.text("id") }
                share(created)
            }
        }) { Text("Create invitation") }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Invitations", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = ::refresh, enabled = !task.busy) { Text("Refresh") }
        }
        if (items?.isEmpty() == true) Text("No invitations yet.")
        items.orEmpty().forEach { item ->
            val status = invitationStatus(item)
            androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.ListItem(
                        headlineContent = { Text(item.text("invitee_email")) },
                        supportingContent = { Text(status) }
                    )
                    if (status == "Pending") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        OutlinedButton(onClick = { share(item) }, enabled = !task.busy) { Text("Share invitation") }
                        TextButton(onClick = { revoking = item }, enabled = !task.busy) { Text("Revoke") }
                    }
                }
            }
        }
    }
    revoking?.let { item ->
        ConfirmStudioAction("Revoke invitation?", "The invitation for ${item.text("invitee_email")} will stop working.", "Revoke",
            onDismiss = { revoking = null }, onConfirm = {
                revoking = null
                task.run { repo.revoke(item.text("id")); items = repo.invitations() }
            })
    }
}
