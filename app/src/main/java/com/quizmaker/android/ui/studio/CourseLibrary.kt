package com.quizmaker.android.ui.studio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.text
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.formatShortDate
import kotlinx.serialization.json.JsonObject

internal enum class CourseFilter(val label: String) { ALL("All"), DRAFT("Drafts"), PUBLISHED("Published") }

@Composable
internal fun CourseLibrary(
    courses: List<JsonObject>?, task: StudioTask, scroll: LazyListState,
    query: String, search: (String) -> Unit, filter: CourseFilter, select: (CourseFilter) -> Unit,
    back: () -> Unit, refresh: () -> Unit, create: () -> Unit, demo: () -> Unit,
    edit: (JsonObject) -> Unit, preview: (JsonObject) -> Unit, share: (String) -> Unit,
    delete: (JsonObject) -> Unit
) {
    val matches = remember(courses, query, filter) {
        val term = query.trim()
        courses.orEmpty().filter { item ->
            val statusMatches = when (filter) {
                CourseFilter.ALL -> true
                CourseFilter.DRAFT -> !item.flag("is_published")
                CourseFilter.PUBLISHED -> item.flag("is_published")
            }
            statusMatches && (item.text("title").contains(term, true) || item.text("description").contains(term, true))
        }
    }
    Scaffold(containerColor = AppBackground, topBar = {
        FeatureBar("Course builder", back) {
            IconButton(refresh, enabled = !task.busy) { Icon(Icons.Default.Refresh, "Refresh courses") }
        }
    }, modifier = Modifier.imePadding()) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            task.error?.let { ErrorBanner(it, onDismiss = { task.error = null }, onRetry = refresh) }
            LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    FeatureSummary("Your courses", "Combine slides, quizzes and games in one course.", Icons.Default.AutoStories) {
                        Button(create, enabled = !task.busy, shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark),
                            contentPadding = PaddingValues(12.dp)) {
                            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                            Text(" Create course")
                        }
                    }
                }
                item { CourseBuilderGuideCard(demo) }
                if (!courses.isNullOrEmpty()) {
                    item {
                        DirectorySearch(query, "Search courses", search)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CourseFilter.entries.forEach { tab ->
                                FilterChip(filter == tab, { select(tab) }, label = { Text(tab.label) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
                            }
                        }
                        FeatureSection("Courses (${matches.size})")
                    }
                }
                if (courses != null && matches.isEmpty()) item {
                    val empty = courses.isEmpty()
                    EmptyState(Icons.Default.AutoStories, if (empty) "No courses yet" else "No matching courses",
                        if (empty) "Start with a blank course or an editable lesson outline." else "Try another name or status.")
                    if (!empty) TextButton({ search(""); select(CourseFilter.ALL) }, Modifier.fillMaxWidth()) { Text("Clear filters") }
                }
                items(matches, key = { it.text("id") }) { course ->
                    val published = course.flag("is_published")
                    val slug = course.text("slug")
                    val date = formatShortDate(course.text("updated_at"))
                    val enabled = !task.busy
                    Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp)) {
                        Column(Modifier.fillMaxWidth().clickable(enabled = enabled, onClickLabel = "Edit course") { edit(course) }
                            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(shape = RoundedCornerShape(9.dp), color = if (published) SuccessGreen.copy(alpha = .14f) else BrandIndigoLight) {
                                    Text(if (published) "Published" else "Draft", Modifier.padding(10.dp, 5.dp),
                                        color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                                if (course.flag("certification")) Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.WorkspacePremium, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(" Certificate included", fontSize = 13.sp, color = TextSecondary)
                                }
                            }
                            Text(course.text("title").ifBlank { "Untitled course" }, fontFamily = PoppinsFamily,
                                fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 18.sp)
                            val description = course.text("description")
                            if (description.isNotBlank()) Text(description, color = TextSecondary, fontSize = 14.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (date.isNotBlank()) Text("Updated $date", fontSize = 12.sp, color = TextSecondary)
                        }
                        HorizontalDivider(color = BorderGray)
                        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton({ edit(course) }, enabled = enabled) { Text("Edit") }
                            TextButton({ preview(course) }, enabled = enabled) { Text("Preview") }
                            if (published && slug.isNotBlank()) TextButton({ share(slug) }, enabled = enabled) { Text("Share") }
                            IconButton({ delete(course) }, enabled = enabled) {
                                Icon(Icons.Default.DeleteOutline, "Delete course", tint = ErrorRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
