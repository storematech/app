package com.quizmaker.android.ui.quizlist

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.Quiz

internal enum class QuizFilter(val label: String) { ALL("All"), OPEN("Open"), SCHEDULED("Scheduled"), CLOSED("Closed") }
internal enum class QuizSort(val label: String) { NEWEST("Newest first"), SUBMISSIONS("Most submissions"), TITLE("Title A–Z") }

internal fun Quiz.libraryStatus(now: Long): QuizFilter = when {
    isClosed || (endsAt != null && now > endsAt.toEpochMilliseconds()) -> QuizFilter.CLOSED
    startsAt != null && now < startsAt.toEpochMilliseconds() -> QuizFilter.SCHEDULED
    else -> QuizFilter.OPEN
}

internal fun List<Quiz>.libraryRows(filter: QuizFilter, sort: QuizSort, counts: Map<String, Int>, now: Long): List<Quiz> {
    val rows = if (filter == QuizFilter.ALL) this else filter { it.libraryStatus(now) == filter }
    return when (sort) {
        QuizSort.NEWEST -> rows
        QuizSort.SUBMISSIONS -> rows.sortedByDescending { counts[it.id] ?: -1 }
        QuizSort.TITLE -> rows.sortedBy { it.title.lowercase() }
    }
}

private val accents = listOf(Color(0xFF215BDF), Color(0xFF7044D7), Color(0xFF008B81), Color(0xFFB65A16), Color(0xFF3553C5))

@Composable
internal fun QuizArt(accent: Color, hero: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val u = size.minDimension / 76f
        fun pt(x: Int, y: Int) = Offset(x * u, y * u)
        fun rect(x: Int, y: Int, w: Int, h: Int, radius: Int, color: Color) =
            drawRoundRect(color, pt(x,y), Size(w * u,h * u), CornerRadius(radius * u))
        if (!hero) {
            drawRect(Color.White)
            drawRect(accent.copy(alpha = .13f))
            drawCircle(accent.copy(alpha = .08f), 31*u, pt(70,4))
            drawCircle(accent.copy(alpha = .08f), 32*u, pt(1,80))
        }
        rotate(13f) { rect(25,17,36,46,7, if (hero) Color(0xFFA5D5FF) else accent.copy(alpha = .4f)) }
        rotate(-10f) {
            rect(17,14,36,47,7,accent.copy(alpha = .13f))
            rect(17,12,36,47,7,Color.White)
            if (hero) rect(22,17,26,23,5,Color(0xFFE5EFFF))
            val mark = Path().apply {
                moveTo(28*u, 25*u)
                cubicTo(28*u, 16*u, 42*u, 16*u, 42*u, 25*u)
                cubicTo(42*u, 30*u, 35*u, 29*u, 35*u, 34*u)
            }
            drawPath(mark, accent, style = androidx.compose.ui.graphics.drawscope.Stroke(4*u, cap = StrokeCap.Round))
            drawCircle(accent, 2*u, pt(35,39))
            rect(24,46,21,3,2,accent.copy(alpha = .4f))
            rect(24,52,13,3,2,accent.copy(alpha = .4f))
        }
        if (hero) {
            drawCircle(Color(0xFFFFC74E), 12*u, pt(55,50))
            drawPath(Path().apply {
                moveTo(58*u,41*u); lineTo(48*u,52*u); lineTo(54*u,52*u)
                lineTo(52*u,59*u); lineTo(62*u,48*u); lineTo(56*u,48*u); close()
            }, Color(0xFF824307))
            rect(8,9,2,10,1,Color.White)
            rect(4,13,10,2,1,Color.White)
        } else {
            drawCircle(accent, 10*u, pt(53,55))
            drawLine(Color.White, pt(48,55), pt(52,58), 2*u, StrokeCap.Round)
            drawLine(Color.White, pt(52,58), pt(58,51), 2*u, StrokeCap.Round)
        }
    }
}

@Composable
internal fun QuizThumbnail(quiz: Quiz, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(15.dp))) {
        QuizArt(accents[quiz.id.hashCode().ushr(1) % accents.size], false)
        quiz.coverImageUrl?.takeIf { it.isNotBlank() }?.let {
            AsyncImage(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
internal fun QuizLibraryHero(subtitle: String, create: () -> Unit, ai: () -> Unit) {
    com.quizmaker.android.ui.common.LibraryHero("My quizzes", subtitle, "Create quiz", create, ai) {
        QuizArt(BrandIndigo, true)
    }
}

@Composable
internal fun QuizSearch(query: String, change: (String) -> Unit, sort: QuizSort, sortBy: (QuizSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedTextField(query, change, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(15.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = SurfaceWhite, unfocusedContainerColor = SurfaceWhite,
            unfocusedBorderColor = BorderGray),
        placeholder = { Text("Search quizzes", fontSize = 14.sp) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            Row {
                if (query.isNotEmpty()) IconButton({ change("") }) { Icon(Icons.Default.Close, "Clear search") }
                Box {
                    IconButton({ expanded = true }) { Icon(Icons.Default.Sort, "Sort quizzes, ${sort.label}", tint = MaterialTheme.colorScheme.primary) }
                    DropdownMenu(expanded, { expanded = false }) {
                        QuizSort.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.label) }, trailingIcon = {
                                if (option == sort) Icon(Icons.Default.Check, null)
                            }, onClick = { expanded = false; sortBy(option) })
                        }
                    }
                }
            }
        })
}

@Composable
internal fun QuizFilters(selected: QuizFilter, count: String, select: (QuizFilter) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        QuizFilter.entries.forEach { tab ->
            val active = selected == tab
            Box(Modifier.clip(CircleShape).selectable(active, role = Role.Tab) { select(tab) }.heightIn(min = 48.dp),
                contentAlignment = Alignment.Center) {
                Text(if (tab == QuizFilter.ALL) "All · $count" else tab.label,
                    Modifier.background(if (active) BrandIndigo else SurfaceWhite, CircleShape)
                        .border(1.dp, if (active) BrandIndigo else BorderGray, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold, color = if (active) Color.White else TextSecondary)
            }
        }
    }
}

@Composable
internal fun QuizStatusBadge(status: QuizFilter) {
    val (bg, fg) = when (status) {
        QuizFilter.OPEN -> Color(0xFFDBF8EE) to Color(0xFF047456)
        QuizFilter.SCHEDULED -> Color(0xFFE7F0FF) to Color(0xFF1555CC)
        else -> Color(0xFFEEF1F8) to Color(0xFF52627B)
    }
    Text(status.label, Modifier.background(bg, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
        color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp)
}

@Composable
internal fun RowScope.QuizShortcut(label: String, icon: ImageVector, enabled: Boolean, weight: Float = 1f,
                                   background: Color = Color.Transparent, tint: Color = TextPrimary, click: () -> Unit) {
    Column(Modifier.weight(weight).clip(RoundedCornerShape(11.dp)).background(background)
        .clickable(enabled = enabled, role = Role.Button, onClick = click).heightIn(min = 50.dp).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, Modifier.size(19.dp), tint = tint)
        Spacer(Modifier.height(4.dp))
        Text(label, color = tint, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}
