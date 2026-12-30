package com.quizmaker.android.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary

@Composable
internal fun PassageFields(value: String?, enabled: Boolean, onChange: (String?) -> Unit) {
    var cached by remember { mutableStateOf(value.orEmpty()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Passage question", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text("Add a reading passage above the question.", fontSize = 12.sp, color = TextSecondary)
        }
        Switch(checked = value != null, enabled = enabled, onCheckedChange = { show ->
            if (!show) cached = value.orEmpty()
            onChange(if (show) cached else null)
        })
    }
    if (value != null) {
        OutlinedTextField(value, onChange, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            label = { Text("Reading passage") }, placeholder = { Text("Paste or type the passage") },
            minLines = 4, maxLines = 9, shape = RoundedCornerShape(14.dp))
        if (value.isBlank()) Text("Enter the passage before saving.", color = TextSecondary, fontSize = 12.sp)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun AddPassageQuestionButton(enabled: Boolean, video: Boolean = false, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(if (video) "Save & add another on this video" else "Save & add another on this passage")
    }
}
