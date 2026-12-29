package com.quizmaker.android.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.PoppinsFamily

@Composable
internal fun QuizReportHeader(title: String, vararg metrics: Pair<String, String>) {
    FeatureBackdrop {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title.ifBlank { "Untitled quiz" }, fontFamily = PoppinsFamily, color = Color.White,
                fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp)
            Spacer(Modifier.height(14.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { (label, value) ->
                    Column(Modifier.widthIn(min = 82.dp).weight(1f)
                        .background(Color.Black.copy(alpha = .15f), RoundedCornerShape(13.dp))
                        .padding(9.dp, 12.dp)) {
                        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(label, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}
