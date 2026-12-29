package com.quizmaker.android.ui.studio

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

internal data class MarkingPageGestures(
    val onPlace: (Float, Float) -> Unit,
    val onSelect: (JsonObject) -> Unit,
    val onMove: (String, Float, Float) -> Unit
)

@Composable
internal fun MarkingPageView(
    bitmap: Bitmap?,
    description: String,
    modifier: Modifier = Modifier,
    marks: List<JsonObject> = emptyList(),
    gestures: MarkingPageGestures? = null,
    loading: Boolean = false,
    unavailable: String = "The document page couldn’t be displayed."
) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            val ratio = bitmap.width.toFloat() / bitmap.height
            val width = minOf(maxWidth, maxHeight * ratio)
            if (width > 0.dp) Box(Modifier.width(width)) {
                MarkingPageImage(bitmap, description, marks, gestures)
            }
        } else if (loading) CircularProgressIndicator()
        else Text(unavailable, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MarkingPageImage(
    bitmap: Bitmap,
    description: String,
    marks: List<JsonObject>,
    gestures: MarkingPageGestures?
) {
    val currentMarks by rememberUpdatedState(marks)
    val actions by rememberUpdatedState(gestures)
    val touch = if (gestures == null) Modifier else Modifier.pointerInput(description) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val pageWidth = size.width.toFloat()
            val pageHeight = size.height.toFloat()
            fun point(mark: JsonObject) =
                Offset((mark.number("x") * pageWidth).toFloat(), (mark.number("y") * pageHeight).toFloat())
            val mark = currentMarks.minByOrNull { (point(it) - down.position).getDistance() }
                ?.takeIf { (point(it) - down.position).getDistance() <= 20.dp.toPx() }
            val origin = mark?.let(::point)
            var dragging = false
            while (true) {
                val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (pointer.isConsumed) break
                val delta = pointer.position - down.position
                if (!pointer.pressed) {
                    if (!dragging && delta.getDistance() < viewConfiguration.touchSlop) {
                        if (mark != null) actions?.onSelect?.invoke(mark)
                        else actions?.onPlace?.invoke((pointer.position.x / pageWidth).coerceIn(0f, 1f),
                            (pointer.position.y / pageHeight).coerceIn(0f, 1f))
                        pointer.consume()
                    }
                    break
                }
                if (mark != null && origin != null && (dragging || delta.getDistance() >= viewConfiguration.touchSlop)) {
                    dragging = true
                    pointer.consume()
                    val target = origin + delta
                    actions?.onMove?.invoke(mark.text("id"), (target.x / pageWidth).coerceIn(0f, 1f),
                        (target.y / pageHeight).coerceIn(0f, 1f))
                }
            }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height)
            .clip(RoundedCornerShape(8.dp)).background(Color.White).then(touch)
    ) {
        AsyncImage(bitmap, description, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        marks.forEach { mark ->
            val radius = 11.dp
            val x = (maxWidth * mark.number("x").toFloat() - radius).coerceIn(0.dp, (maxWidth - radius * 2).coerceAtLeast(0.dp))
            val y = (maxHeight * mark.number("y").toFloat() - radius).coerceIn(0.dp, (maxHeight - radius * 2).coerceAtLeast(0.dp))
            Box(Modifier.offset(x, y).size(radius * 2).clip(CircleShape).background(annotationColor(mark.text("kind"))),
                contentAlignment = Alignment.Center) {
                Text(markingGlyph(mark.text("kind")), color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

internal fun markingGlyph(kind: String): String = when (kind) {
    "correct" -> "✓"
    "wrong" -> "×"
    "partial" -> "−"
    else -> "N"
}

@Composable
internal fun MarkingPageControls(page: Int, first: Int, last: Int, onPage: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(enabled = page > first, onClick = { onPage(page - 1) }) {
            Icon(Icons.Default.KeyboardArrowLeft, "Previous page")
        }
        Text("Page $page of $last", style = MaterialTheme.typography.labelLarge)
        IconButton(enabled = page < last, onClick = { onPage(page + 1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MarkingSourcePreview(file: JsonObject, load: suspend () -> ByteArray, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val fileId = file.text("id")
    var bytes by remember(fileId) { mutableStateOf<ByteArray?>(null) }
    var bitmap by remember(fileId) { mutableStateOf<Bitmap?>(null) }
    var page by remember(fileId) { mutableIntStateOf(1) }
    var count by remember(fileId) { mutableIntStateOf(1) }
    var loading by remember(fileId) { mutableStateOf(true) }
    var retry by remember(fileId) { mutableIntStateOf(0) }
    val isPdf = file.text("mime") == "application/pdf" || file.text("name").endsWith(".pdf", ignoreCase = true)
    LaunchedEffect(fileId, retry) {
        loading = true
        try {
            val fileBytes = load()
            if (isPdf) count = withContext(Dispatchers.IO) { markingPdfPages(context, fileBytes) }.coerceAtLeast(1)
            bytes = fileBytes
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            bytes = null
        } finally { loading = false }
    }
    LaunchedEffect(bytes, page) {
        val current = bytes ?: return@LaunchedEffect
        loading = true
        bitmap = null
        try {
            bitmap = withContext(Dispatchers.IO) {
                if (isPdf) renderPdfPage(context, current, page) else renderMarkingImage(current)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            bitmap = null
        } finally { loading = false }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = { TopAppBar(title = { Text(file.text("name").ifBlank { "Document preview" }, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close preview") } }) }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
                MarkingPageView(bitmap, "Document page $page", Modifier.weight(1f), loading = loading)
                if (isPdf && bytes != null) MarkingPageControls(page, 1, count) { page = it }
                if (bitmap == null && !loading) TextButton(onClick = { retry++ }) { Text("Retry preview") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MarkingFullSheetPreview(bitmap: Bitmap?, page: Int, first: Int, last: Int, marks: List<JsonObject>,
    loading: Boolean, onPage: (Int) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = { TopAppBar(title = { Text("Answer sheet") }, navigationIcon = {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close full screen") }
            }) }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp)) {
                Surface(Modifier.weight(1f).fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
                    MarkingPageView(bitmap, "Answer sheet page $page", Modifier.fillMaxSize(), marks, loading = loading)
                }
                MarkingPageControls(page, first, last, onPage)
            }
        }
    }
}
