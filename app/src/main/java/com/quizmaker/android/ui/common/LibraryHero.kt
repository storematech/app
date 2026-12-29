package com.quizmaker.android.ui.common

import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.AutoAwesome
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
internal fun LibraryHero(
    title: String, subtitle: String, actionLabel: String,
    create: () -> Unit, ai: () -> Unit, illustration: @Composable () -> Unit
) {
    FeatureBackdrop {
        Box(Modifier.fillMaxWidth(.32f).aspectRatio(1f).align(Alignment.CenterEnd)) { illustration() }
        Column(Modifier.fillMaxWidth(.72f).padding(start = 14.dp, top = 17.dp, bottom = 16.dp)) {
            Text(title, fontFamily = PoppinsFamily, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text(subtitle, color = Color.White, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Button(create, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark)) {
                    Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                    Text(" $actionLabel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(ai, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(9.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = .6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White, containerColor = Color.White.copy(alpha = .1f))) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                    Text(" Use AI", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun FeatureBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(
        Brush.linearGradient(listOf(Color(0xFF102D82), Color(0xFF1956DF), Color(0xFF4586FF))))
        .drawBehind {
            for (radius in listOf(100, 76, 52)) drawCircle(Color.White.copy(alpha = .065f),
                radius.dp.toPx(), Offset(size.width * .83f, size.height / 2))
        }) {
        content()
    }
}

@Composable
internal fun FeatureBar(title: String, back: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(AppBackground).statusBarsPadding().padding(12.dp, 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(back, modifier = Modifier.background(SurfaceWhite, RoundedCornerShape(16.dp))) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
        }
        Text(title, Modifier.weight(1f).padding(horizontal = 10.dp), color = TextPrimary,
            fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        actions()
    }
}

@Composable
internal fun FeatureSummary(title: String, detail: String, icon: ImageVector,
    action: (@Composable () -> Unit)? = null) {
    FeatureBackdrop {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = Color.White)
                Text(detail, Modifier.padding(top = 4.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Color.White)
                if (action != null) {
                    Spacer(Modifier.height(10.dp))
                    action()
                }
            }
            Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(54.dp).rotate(-14f).background(Color(0xFF96C6FF), RoundedCornerShape(14.dp)))
                Box(Modifier.size(54.dp).rotate(9f).background(Color.White, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(32.dp), tint = BrandIndigo)
                }
            }
        }
    }
}

@Composable
internal fun FeatureSection(label: String) {
    Text(label, Modifier.padding(vertical = 6.dp), color = TextPrimary, fontSize = 16.sp,
        fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun FeatureIcon(icon: ImageVector) {
    Box(Modifier.size(42.dp).background(BrandIndigoLight, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun DirectorySearch(query: String, hint: String, onChange: (String) -> Unit) {
    OutlinedTextField(query, onChange, Modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text(hint, fontSize = 14.sp) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Default.Close, "Clear search") }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = BorderGray,
            unfocusedContainerColor = SurfaceWhite, focusedContainerColor = SurfaceWhite))
}
