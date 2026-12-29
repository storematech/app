package com.quizmaker.android.ui.common

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun TrialPaywallSheet(onDismiss: () -> Unit, onViewPlans: () -> Unit) {
    YunoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your trial has ended") },
        text = { Text("Choose a plan to continue creating quizzes and questions.") },
        confirmButton = {
            YunoAlertButton(onClick = {
                onDismiss()
                onViewPlans()
            }) { Text("View plans") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Maybe later") } }
    )
}
