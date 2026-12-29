package com.quizmaker.android.ui.learners

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.ui.common.BlurBehindDialog

/** Standalone "Create Group/Batch" dialog, off the Learners screen's own button — same shape as ClassListScreen's CreateClassDialog. */
@Composable
fun CreateGroupDialog(isSaving: Boolean, onDismiss: () -> Unit, onCreate: (name: String, description: String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    YunoAlertDialog(
        onDismissRequest = onDismiss,
        title = { BlurBehindDialog(); Text("Create Group/Batch") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            YunoAlertButton(enabled = !isSaving, onClick = { onCreate(name, description) }) {
                Text(if (isSaving) "Creating…" else "Create", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
