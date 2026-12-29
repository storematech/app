package com.quizmaker.android.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.BorderGray
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.text
import kotlinx.serialization.json.JsonObject

internal val assignmentGradient = Brush.linearGradient(listOf(Color(0xFF103BA9), BrandIndigo, Color(0xFF4382FC)))

@Composable
internal fun AssignmentBadge(text: String) {
    val (background, ink) = when (text.lowercase()) {
        "published", "graded", "reviewed", "released" -> Color(0xFFDBF8EE) to Color(0xFF047456)
        "scheduled", "to review" -> Color(0xFFE7F0FF) to Color(0xFF1555CC)
        "draft", "closed", "archived" -> Color(0xFFEEF1F8) to Color(0xFF52627B)
        else -> Color(0xFFF0EAFE) to Color(0xFF6944B7)
    }
    Text(text, Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 4.dp),
        fontSize = 11.sp, lineHeight = 15.sp, color = ink, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun AssignmentIllustration(modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 120f
        fun point(x: Int, y: Int) = Offset(x * u, y * u)
        fun rect(x: Int, y: Int, w: Int, h: Int, color: Color, radius: Int) =
            drawRoundRect(color, point(x, y), Size(w * u, h * u), CornerRadius(radius * u))
        val blue = Color(0xFF99CAFF)
        rotate(12f) { rect(30, 15, 66, 88, blue, 11) }
        rotate(-9f) {
            rect(23, 15, 66, 88, Color.White, 10)
            rect(40, 10, 32, 13, blue, 5)
            listOf(34, 25, 32, 17).forEachIndexed { i, width ->
                rect(35, 35 + i * 11, width, 5, Color(0xFF6394F6), 3)
            }
        }
        drawCircle(Color(0xFF102F85), 23 * u, point(84, 84))
        val mint = Color(0xFF8CFFE2)
        drawLine(mint, point(73, 84), point(81, 92), 6 * u, StrokeCap.Round)
        drawLine(mint, point(81, 92), point(96, 76), 6 * u, StrokeCap.Round)
        val gold = Color(0xFFFFDC82)
        rect(102, 16, 4, 16, gold, 2)
        rect(96, 22, 16, 4, gold, 2)
        rect(10, 76, 4, 12, gold, 2)
        rect(6, 80, 12, 4, gold, 2)
    }
}

@Composable
internal fun AssignmentHero(title: String, description: String, action: (@Composable () -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(assignmentGradient)
        .drawBehind {
            for (radius in listOf(95, 70, 45)) drawCircle(Color.White.copy(alpha = .055f), radius.dp.toPx(),
                Offset(size.width * .83f, size.height / 2))
        }) {
        AssignmentIllustration(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.31f).aspectRatio(1f))
        Column(Modifier.fillMaxWidth(.72f).padding(start = 18.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = Color.White, fontFamily = PoppinsFamily, fontSize = 20.sp,
                lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            Text(description, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
            action?.invoke()
        }
    }
}

@Composable
internal fun AssignmentStartCard(title: String, detail: String, icon: ImageVector, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BorderGray),
        color = SurfaceWhite
    ) {
        Row(
            Modifier.padding(15.dp).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = RoundedCornerShape(13.dp), color = tint.copy(alpha = .12f), contentColor = tint) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { Icon(icon, null) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = colors.primary)
        }
    }
}

@Composable
internal fun AssignmentTemplateCard(template: JsonObject, enabled: Boolean, onOpen: () -> Unit) {
    val document = template.child("document")
    val cover = document.text("cover")
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onOpen, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(2.5f).background(studioTint(StudioFeature.ASSIGNMENTS))) {
                if (cover.isNotBlank()) {
                    AsyncImage(assignmentImage(cover), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.AutoMirrored.Filled.LibraryBooks, null, Modifier.align(Alignment.Center), tint = colors.primary)
                }
            }
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AssignmentBadge(template.text("category"))
                Text(document.text("title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(document.text("description"), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sectionCount = document.items("sections").size
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$sectionCount ${if (sectionCount == 1) "section" else "sections"}", style = MaterialTheme.typography.labelMedium)
                    Text("Preview", color = colors.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
internal fun AssignmentPageNavigator(title: String, page: Int, total: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(enabled = enabled && page > 0, onClick = { onSelect(page - 1) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous page")
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Page ${page + 1} of $total", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            IconButton(enabled = enabled && page < total - 1, onClick = { onSelect(page + 1) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, "Next page")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssignmentLearnerPreview(
    document: JsonObject,
    labels: JsonObject,
    startPage: Int,
    onDismiss: () -> Unit,
    onUseTemplate: (() -> Unit)? = null
) {
    val sections = document.items("sections")
    var selected by rememberSaveable { mutableIntStateOf(startPage.coerceIn(0, sections.size)) }
    val section = sections.getOrNull(selected - 1)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(if (onUseTemplate == null) "Learner preview" else "Template preview") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close preview") } }
                )
            },
            bottomBar = {
                if (onUseTemplate != null) {
                    Surface(shadowElevation = 4.dp) {
                        Button(
                            onClick = onUseTemplate,
                            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Use this template") }
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    AssignmentPageNavigator(section?.text("title")?.ifBlank { "Section $selected" } ?: "Landing page",
                        selected, sections.size + 1, true) { selected = it }
                }
                key(selected) {
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (section == null) {
                            item { AssignmentLandingPreview(document) }
                            if (sections.isNotEmpty()) item {
                                Button(onClick = { selected = 1 }, modifier = Modifier.fillMaxWidth()) { Text("View first section") }
                            }
                        } else {
                            item { AssignmentSectionHeader(section) }
                            items(section.items("blocks"), key = { it.text("id") }) { block -> AssignmentVisualBlock(block, labels) }
                        }
                    }
                }
            }
        }
    }
}
