package com.quizmaker.android.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.text
import kotlinx.serialization.json.JsonObject

internal data class SlideInteraction(
    val selected: String?,
    val select: (String?) -> Unit,
    val edit: (String) -> Unit,
    val changeBounds: (String, SlideBox) -> Unit
)

internal fun slideFieldLabel(field: String) = when (field) {
    "title" -> "Title"
    "body" -> "Body"
    "secondary" -> "Secondary text"
    else -> "Image"
}

@Composable
internal fun SlidePreview(
    slide: JsonObject,
    theme: JsonObject,
    definitions: JsonObject,
    image: ByteArray?,
    modifier: Modifier = Modifier,
    interaction: SlideInteraction? = null
) {
    val scene = remember(slide, theme, definitions) { slideScene(slide, theme, definitions) }
    val colors = remember(slide, theme) { presentationSlideTheme(slide, theme) }
    val latestScene by rememberUpdatedState(scene)
    val actions by rememberUpdatedState(interaction)
    val editor = if (interaction != null) {
        Modifier.semantics {
            customActions = (scene.text.map { it.field } + listOfNotNull("image".takeIf { scene.image != null }))
                .map { field ->
                    CustomAccessibilityAction("Edit ${slideFieldLabel(field).lowercase()}") {
                        interaction.edit(field)
                        true
                    }
                }
        }.pointerInput(slide.text("id"), slide.text("layout")) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = down.position
                val slideWidth = size.width.toFloat()
                val slideHeight = size.height.toFloat()
                val selected = actions?.selected
                val selection = latestScene.bounds(selected)
                val handle = selection?.hitHandle(start, slideWidth, slideHeight, 20.dp.toPx())
                val field = if (handle != null) selected else latestScene.elementAt(
                    (start.x / slideWidth * 100).toDouble(), (start.y / slideHeight * 100).toDouble()
                )
                val original = latestScene.bounds(field)
                var dragging = false
                while (true) {
                    val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (pointer.isConsumed) break
                    if (!pointer.pressed) {
                        if (!dragging && handle == null) {
                            if (field != null && field == selected) actions?.edit?.invoke(field)
                            else actions?.select?.invoke(field)
                        }
                        if (dragging) pointer.consume()
                        break
                    }
                    val offset = pointer.position - start
                    if (original != null && field != null && (dragging || offset.getDistance() >= viewConfiguration.touchSlop)) {
                        if (!dragging) actions?.select?.invoke(field)
                        dragging = true
                        pointer.consume()
                        val dx = (offset.x / slideWidth * 100).toDouble()
                        val dy = (offset.y / slideHeight * 100).toDouble()
                        // The pointer stays in slide coordinates while the selected box moves.
                        val geometry = if (handle == null) original.moved(dx, dy) else original.resized(handle, dx, dy)
                        actions?.changeBounds?.invoke(field, geometry)
                    }
                }
            }
        }
    } else Modifier
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(16f / 9f).clipToBounds()
        .background(hex(colors.text("background"))).then(editor)) {
        val width = maxWidth
        val height = maxHeight
        val fontScale = LocalDensity.current.fontScale
        Canvas(Modifier.fillMaxSize()) {
            for (shape in scene.shapes) {
                val box = shape.box
                val offset = Offset(size.width * box.x.toFloat()/100, size.height * box.y.toFloat()/100)
                val shapeSize = Size(size.width * box.width.toFloat()/100, size.height * box.height.toFloat()/100)
                if (shape.oval) drawOval(hex(shape.color), offset, shapeSize) else drawRect(hex(shape.color), offset, shapeSize)
            }
            for (line in scene.lines) {
                drawLine(hex(line.color), Offset(size.width * line.x1.toFloat() / 100, size.height * line.y1.toFloat() / 100),
                    Offset(size.width * line.x2.toFloat() / 100, size.height * line.y2.toFloat() / 100), size.width / 440f)
            }
        }
        fun at(box: SlideBox) = Modifier.offset(width * (box.x.toFloat() / 100), height * (box.y.toFloat() / 100))
            .width(width * (box.width.toFloat() / 100)).height(height * (box.height.toFloat() / 100)).clipToBounds()

        if (scene.image != null) Box(at(scene.image), contentAlignment = Alignment.Center) {
            if (image != null) AsyncImage(image, slide.text("imageAlt").ifBlank { "Slide image" },
                Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else if (interaction != null) Text("Add image", color = hex(colors.text("ink")), style = MaterialTheme.typography.labelSmall)
        }
        val scale = width.value / (960f * fontScale)
        for (label in scene.labels) {
            Text(label.value, at(label.box), color = hex(label.color), fontSize = (label.size * scale).sp,
                lineHeight = (label.size * scale * 1.2).sp, fontFamily = fontFamily(colors.text("font")),
                fontWeight = if (label.bold) FontWeight.Bold else FontWeight.Normal,
                textAlign = if (label.center) TextAlign.Center else TextAlign.Start)
        }
        for (item in scene.text) {
            val content = buildAnnotatedString {
                var lineStart = true
                slideRuns(slide, item.field).forEach { run ->
                    val style = run.style
                    withStyle(SpanStyle(
                        color = hex(style.text("color").ifBlank { item.color }),
                        fontSize = ((style.text("fontSize").toIntOrNull() ?: item.size) * scale).sp,
                        fontWeight = if (style.text("bold").ifBlank { item.bold.toString() } == "true") FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (style.flag("italic")) FontStyle.Italic else FontStyle.Normal,
                        fontFamily = fontFamily(style.text("fontFamily").ifBlank { colors.text("font") }),
                        textDecoration = TextDecoration.combine(listOfNotNull(TextDecoration.Underline.takeIf { style.flag("underline") }, TextDecoration.LineThrough.takeIf { style.flag("strike") }))
                    )) {
                        run.text.split('\n').forEachIndexed { i, part ->
                            if (i > 0) { append('\n'); lineStart = true }
                            if (lineStart && item.bullets && part.isNotEmpty()) append("•  ")
                            append(part)
                            if (part.isNotEmpty()) lineStart = false
                        }
                    }
                }
            }
            Text(content, at(item.box), color = hex(item.color), fontSize = (item.size * scale).sp,
                lineHeight = (item.size * scale * 1.2).sp, textAlign = if (item.center) TextAlign.Center else TextAlign.Start)
        }
        if (interaction != null) {
            val selection = scene.bounds(interaction.selected)
            if (selection != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val (topLeft, bottomRight) = selection.corners(size.width, size.height)
                    val stroke = Size(bottomRight.x - topLeft.x, bottomRight.y - topLeft.y)
                    val blue = Color(0xFF1763D6)
                    drawRect(Color.White, topLeft, stroke, style = Stroke(3.dp.toPx()))
                    drawRect(blue, topLeft, stroke, style = Stroke(1.5.dp.toPx()))
                    listOf(topLeft, bottomRight).forEach { corner ->
                        drawCircle(blue, radius = 9.dp.toPx(), center = corner)
                        drawCircle(Color.White, radius = 6.dp.toPx(), center = corner)
                    }
                }
            }
        }
    }
}

private fun SlideBox.corners(widthPx: Float, heightPx: Float): Pair<Offset, Offset> =
    Offset((x * widthPx / 100).toFloat(), (y * heightPx / 100).toFloat()) to
        Offset(((x + width) * widthPx / 100).toFloat(), ((y + height) * heightPx / 100).toFloat())

private fun SlideBox.hitHandle(position: Offset, widthPx: Float, heightPx: Float, radius: Float): SlideHandle? {
    val (topLeft, bottomRight) = corners(widthPx, heightPx)
    val start = (position - topLeft).getDistance()
    val end = (position - bottomRight).getDistance()
    return when {
        start <= radius && start <= end -> SlideHandle.TOP_LEFT
        end <= radius -> SlideHandle.BOTTOM_RIGHT
        else -> null
    }
}

internal fun hex(color: String): Color = runCatching { Color(android.graphics.Color.parseColor("#" + color.removePrefix("#"))) }.getOrDefault(Color(0xFF14233C))
private fun fontFamily(name: String) = when (name) {
    "Georgia", "Times New Roman" -> FontFamily.Serif
    "Courier New" -> FontFamily.Monospace
    else -> FontFamily.SansSerif
}
