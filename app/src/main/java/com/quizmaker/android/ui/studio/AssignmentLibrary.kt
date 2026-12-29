package com.quizmaker.android.ui.studio

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.text
import com.quizmaker.android.util.formatShortDate
import kotlinx.serialization.json.JsonObject

@Composable
internal fun AssignmentPage(
    title: String,
    back: () -> Unit,
    task: StudioTask,
    state: LazyListState = rememberLazyListState(),
    refresh: (() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = AppBackground,
        topBar = {
            Column(Modifier.fillMaxWidth().background(BrandIndigoLight).statusBarsPadding()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(back, Modifier.background(SurfaceWhite, RoundedCornerShape(15.dp))) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
                    }
                    Text(title, Modifier.weight(1f), color = TextPrimary, fontFamily = PoppinsFamily,
                        fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    if (refresh != null) IconButton(refresh, Modifier.background(SurfaceWhite, RoundedCornerShape(15.dp)),
                        enabled = !task.busy) { Icon(Icons.Default.Refresh, "Refresh", tint = TextPrimary) }
                }
                if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                task.error?.let { Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error) }
            }
        },
        bottomBar = {
            if (footer != null) Column(Modifier.fillMaxWidth().background(SurfaceWhite)
                .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) { footer() }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)
            .background(Brush.verticalGradient(0f to BrandIndigoLight, .36f to AppBackground)),
            state = state, contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun AssignmentSearch(value: String, label: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text(label, fontSize = 14.sp) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton({ change("") }) { Icon(Icons.Default.Close, "Clear search") }
        },
        shape = RoundedCornerShape(15.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = SurfaceWhite,
            focusedContainerColor = SurfaceWhite, unfocusedBorderColor = BorderGray))
}

@Composable
internal fun AssignmentTabs(labels: List<String>, selected: Int, select: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup().background(BrandIndigoLight, RoundedCornerShape(16.dp)).padding(4.dp)) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .background(if (active) SurfaceWhite else Color.Transparent)
                .selectable(active, role = Role.Tab) { select(index) }
                .heightIn(min = 48.dp).padding(4.dp), contentAlignment = Alignment.Center) {
                Text(label, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                    color = if (active) MaterialTheme.colorScheme.primary else TextSecondary, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun AssignmentPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = SurfaceWhite, border = BorderStroke(1.dp, BorderGray)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun AssignmentCover(document: JsonObject, modifier: Modifier) {
    val fallback = when (document.text("subject").lowercase()) {
        "science", "earth science", "astronomy" -> R.drawable.quiz_cover_orbit
        "math", "maths", "mathematics" -> R.drawable.quiz_cover_geometry
        "geography" -> R.drawable.quiz_cover_peaks
        "life science", "chemistry", "biology", "physics" -> R.drawable.quiz_cover_lab
        else -> R.drawable.quiz_cover_books
    }
    AsyncImage(document.text("cover").takeIf { it.isNotBlank() }?.let(::assignmentImage) ?: fallback,
        null, modifier, contentScale = ContentScale.Crop)
}

internal fun JsonObject.canDeleteAssignment() =
    text("published_version").isBlank() && text("status") in setOf("draft", "template", "archived")

internal fun assignmentActions(
    item: JsonObject, edit: () -> Unit, preview: () -> Unit, use: () -> Unit,
    review: () -> Unit, share: () -> Unit, remove: () -> Unit
): List<StudioCardAction> = buildList {
    val status = item.text("status")
    val published = item.text("published_version").isNotBlank()
    val canShare = status in setOf("published", "scheduled") && item.text("share_id").isNotBlank()
    val submissions = StudioCardAction("Submissions", Icons.Default.People, onClick = review)
    val editing = StudioCardAction("Edit", Icons.Default.Edit, onClick = edit)
    val viewing = StudioCardAction("Preview", Icons.Default.Visibility, onClick = preview)
    when {
        status == "template" -> add(StudioCardAction("Use template", Icons.Default.ContentCopy, onClick = use))
        published && status != "scheduled" -> add(submissions)
        else -> add(editing)
    }
    if (canShare) add(StudioCardAction("Share", Icons.Default.Share, onClick = share))
    add(viewing)
    if (editing !in this) add(editing)
    if (published && status != "template" && submissions !in this) add(submissions)
    if (item.canDeleteAssignment()) add(StudioCardAction("Delete", Icons.Default.Delete, true, remove))
    else if (status != "archived") add(StudioCardAction("Archive", Icons.Default.Archive, false, remove))
}

@Composable
internal fun AssignmentCard(item: JsonObject, enabled: Boolean, actions: List<StudioCardAction>, open: () -> Unit) {
    val document = item.child("document")
    val count = document.items("sections").size
    val detail = listOf(document.text("subject"), document.text("level"), if (count == 1) "1 section" else "$count sections")
        .filter(String::isNotBlank).joinToString(" · ")
    val date = formatShortDate(item.text("updated_at"))
    var menu by remember { mutableStateOf(false) }
    AssignmentPanel {
        Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = open),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AssignmentCover(document, Modifier.size(70.dp).clip(RoundedCornerShape(15.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AssignmentBadge(item.text("status").replaceFirstChar(Char::uppercase))
                Text(document.text("title"), fontFamily = PoppinsFamily, color = TextPrimary, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold)
                Text(detail, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (document.text("description").isNotBlank()) Text(document.text("description"), color = TextSecondary,
            maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        if (date.isNotBlank()) Text("Updated $date", color = TextSecondary, fontSize = 11.sp)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 300.dp
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                actions.take(2).forEachIndexed { index, action ->
                    Surface(onClick = action.onClick, enabled = enabled, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(13.dp), border = if (index == 1) BorderStroke(1.dp, BorderGray) else null,
                        color = if (index == 0) BrandIndigoLight else SurfaceWhite,
                        contentColor = MaterialTheme.colorScheme.primary) {
                        Row(Modifier.heightIn(min = 48.dp).padding(4.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center) {
                            if (!compact) Icon(action.icon, null, Modifier.size(18.dp).padding(end = 2.dp))
                            Text(action.label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
                if (actions.size > 2) Box {
                    OutlinedIconButton({ menu = true }, enabled = enabled, shape = RoundedCornerShape(13.dp)) {
                        Icon(Icons.Default.MoreHoriz, "More assignment actions")
                    }
                    DropdownMenu(menu, { menu = false }) {
                        actions.drop(2).forEach { action ->
                            DropdownMenuItem(text = { Text(action.label, color = if (action.destructive)
                                MaterialTheme.colorScheme.error else TextPrimary) }, leadingIcon = { Icon(action.icon, null) },
                                onClick = { menu = false; action.onClick() })
                        }
                    }
                }
            }
        }
    }
}

internal fun JsonObject.isReviewedSubmission() =
    text("status") in setOf("graded", "reviewed", "returned", "published", "released", "result_published")

@Composable
internal fun SubmissionHeader(document: JsonObject?, total: Int, reviewed: Int) {
    Column(Modifier.fillMaxWidth().background(assignmentGradient, RoundedCornerShape(22.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(document?.text("title").orEmpty().ifBlank { "Assignment submissions" }, color = Color.White,
            fontWeight = FontWeight.Bold, fontFamily = PoppinsFamily, fontSize = 21.sp)
        val detail = listOfNotNull(document?.text("subject"), document?.text("level")).filter(String::isNotBlank)
        if (detail.isNotEmpty()) Text(detail.joinToString(" · "), color = Color.White, fontSize = 13.sp)
        LinearProgressIndicator(progress = { reviewed.toFloat() / total.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = Color(0xFF77EBD4), trackColor = Color.White.copy(alpha = .3f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$reviewed reviewed", color = Color.White, fontSize = 12.sp)
            Text("${total - reviewed} to review", color = Color.White, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun LearnerRow(row: JsonObject, enabled: Boolean, open: (() -> Unit)? = null) {
    val name = row.text("name").ifBlank { "Learner" }
    val status = row.text("status")
    val badge = when (status) {
        "submitted", "pending", "resubmitted" -> "To review"
        else -> status.replace('_', ' ').replaceFirstChar(Char::uppercase)
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SurfaceWhite)
        .then(if (open == null) Modifier else Modifier.clickable(enabled = enabled, onClick = open))
        .padding(12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(36.dp).background(BrandIndigoLight, CircleShape), contentAlignment = Alignment.Center) {
            Text(name.split(' ').filter(String::isNotBlank).take(2).joinToString("") { it.take(1) }.uppercase(),
                color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 14.sp)
            if (row.text("email").isNotBlank()) Text(row.text("email"), color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
        }
        if (badge.isNotBlank()) AssignmentBadge(badge)
        if (open != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = TextSecondary)
    }
}

@Composable
internal fun AssignmentPrimary(label: String, enabled: Boolean, action: () -> Unit) {
    Button(action, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo, contentColor = Color.White)) {
        Text(label, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
    }
}
