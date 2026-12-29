package com.quizmaker.android.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.*

@Composable
internal fun LiveHero(
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null
) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF103BA9), BrandIndigo)))
        .drawBehind {
            val center = Offset(size.width - 56.dp.toPx(), size.height / 2)
            for (radius in listOf(94, 70, 46)) {
                drawCircle(Color.White.copy(alpha = .065f), radius.dp.toPx(), center)
            }
        }.padding(18.dp)) {
        Icon(Icons.Default.Sensors, null, Modifier.size(76.dp).align(Alignment.CenterEnd), tint = Color.White)
        Column(Modifier.padding(end = 78.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, fontSize = 21.sp, lineHeight = 27.sp, fontFamily = PoppinsFamily,
                fontWeight = FontWeight.Bold, color = Color.White)
            Text(subtitle, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
            if (action != null) {
                Spacer(Modifier.height(4.dp))
                action()
            }
        }
    }
}

@Composable
internal fun LivePrimary(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo, contentColor = Color.White)) {
        Text(label, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
    }
}
