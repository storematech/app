package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.obj
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlin.math.ceil
import kotlin.math.roundToInt

internal enum class SlideHandle { TOP_LEFT, BOTTOM_RIGHT }

internal data class SlideBox(val x: Double, val y: Double, val width: Double, val height: Double) {
    fun constrained(): SlideBox {
        val w = width.coerceIn(5.0, 100.0)
        val h = height.coerceIn(5.0, 100.0)
        return SlideBox(x.coerceIn(0.0, 100.0-w), y.coerceIn(0.0, 100.0-h), w, h)
    }
    fun contains(x: Double, y: Double) = x in this.x..(this.x + width) && y in this.y..(this.y + height)

    fun moved(dx: Double, dy: Double) = copy(x = x + dx, y = y + dy).constrained()

    fun resized(handle: SlideHandle, dx: Double, dy: Double): SlideBox {
        val right = x + width
        val bottom = y + height
        return when (handle) {
            SlideHandle.TOP_LEFT -> {
                val left = (x + dx).coerceIn(0.0, (right - 5).coerceAtLeast(0.0))
                val top = (y + dy).coerceIn(0.0, (bottom - 5).coerceAtLeast(0.0))
                SlideBox(left, top, right - left, bottom - top)
            }
            SlideHandle.BOTTOM_RIGHT -> copy(
                width = (width + dx).coerceIn(5.0, (100 - x).coerceAtLeast(5.0)),
                height = (height + dy).coerceIn(5.0, (100 - y).coerceAtLeast(5.0))
            )
        }.constrained()
    }

    fun json() = obj().with("x", x).with("y", y).with("w", width).with("h", height)
}
internal fun JsonObject.box() = SlideBox(number("x"), number("y"), number("w"), number("h"))

internal data class SlideShape(val box: SlideBox, val color: String, val oval: Boolean)
internal data class SlideItem(val field: String, val box: SlideBox, val size: Int, val center: Boolean, val bold: Boolean, val bullets: Boolean, val color: String)
internal data class SlideScene(
    val shapes: List<SlideShape>, val text: List<SlideItem>, val image: SlideBox?,
    val labels: List<SlideLabel> = emptyList(), val lines: List<SlideLine> = emptyList()
) {
    fun bounds(field: String?) = if (field == "image") image else text.firstOrNull { it.field == field }?.box

    fun elementAt(x: Double, y: Double) = text.lastOrNull { it.box.contains(x, y) }?.field
        ?: "image".takeIf { image?.contains(x, y) == true }
}

internal fun slideScene(slide: JsonObject, theme: JsonObject, definitions: JsonObject): SlideScene {
    if ("design" in slide) return designedSlideScene(slide, presentationSlideTheme(slide, theme))
    val layout = definitions.child("layouts").child(slide.text("layout"))
    val bounds = slide.child("elementBounds")
    val themeShapes = theme.items("shapes").map { SlideShape(it.box(), it.text("fill"), it.text("kind") == "ellipse") }
    val image = (layout["image"] as? JsonObject)?.let { (bounds["image"] as? JsonObject ?: it).box().constrained() }
    val panels = if (image != null) listOf(SlideShape(image, theme.text("surface"), false)) else
        layout.items("shapes").map { SlideShape(it.box(), theme.text("surface"), false) }
    val items = layout.items("text").map { sample ->
        val key = sample.text("field")
        val place = ((bounds[key] as? JsonObject) ?: sample).box().constrained()
        val size = fitSlideText(slide.text(key), place, sample.number("fontSize").roundToInt())
        SlideItem(key, place, size, sample.text("align") == "center", sample.flag("bold"), sample.flag("bulleted"),
            theme.text(if (key == "secondary" && slide.text("layout") == "quote") "muted" else "ink"))
    }
    return SlideScene(themeShapes + panels, items, image)
}

internal fun fitSlideText(text: String, place: SlideBox, maxSize: Int): Int {
    var size = maxSize
    val lines = text.lines()
    while (size > 11 && lines.sumOf { ceil(it.length / (place.width * 9.6 / (size * .65))).coerceAtLeast(1.0) } * size * 1.32 > place.height * 5.4) size--
    return size
}

internal fun editSlideBounds(slide: JsonObject, key: String, box: SlideBox) =
    slide.with("elementBounds", slide.child("elementBounds").with(key, box.constrained().json()))

internal data class SlideRun(val text: String, val style: JsonObject)
internal fun slideRuns(slide: JsonObject, key: String): List<SlideRun> {
    val text = slide.text(key)
    var cursor = 0
    return buildList {
        for (span in slide.child("textStyles").items(key)) {
            val from = span.number("from").toInt().coerceIn(cursor, text.length)
            val end = span.number("to").toInt().coerceIn(from, text.length)
            if (from < end) {
                if (cursor < from) add(SlideRun(text.substring(cursor, from), obj()))
                add(SlideRun(text.substring(from, end), span.child("style")))
                cursor = end
            }
        }
        if (cursor < text.length) add(SlideRun(text.substring(cursor), obj()))
    }
}


internal fun editSlideText(slide: JsonObject, field: String, value: String): JsonObject {
    val previous = slide.text(field)
    if (previous == value) return slide
    val styles = slideCharacterStyles(slide, field)
    val prefix = previous.commonPrefixWith(value).length
    val suffix = previous.drop(prefix).commonSuffixWith(value.drop(prefix)).length
    val insertedStyle = styles.getOrNull(prefix) ?: styles.getOrNull(prefix - 1) ?: obj()
    val nextStyles = styles.take(prefix) + List(value.length - prefix - suffix) { insertedStyle } + styles.takeLast(suffix)
    return setSlideCharacterStyles(slide.with(field, value), field, nextStyles)
}

internal fun formatSlideText(slide: JsonObject, field: String, format: (JsonObject) -> JsonObject): JsonObject =
    setSlideCharacterStyles(slide, field, slideCharacterStyles(slide, field).map(format))

private fun slideCharacterStyles(slide: JsonObject, field: String): List<JsonObject> =
    slideRuns(slide, field).flatMap { run -> List(run.text.length) { run.style } }

private fun setSlideCharacterStyles(slide: JsonObject, field: String, styles: List<JsonObject>): JsonObject {
    val spans = buildList {
        var start = 0
        while (start < styles.size) {
            val style = styles[start]
            var end = start + 1
            while (end < styles.size && styles[end] == style) end++
            if (style.isNotEmpty()) add(obj().with("from", start).with("to", end).with("style", style))
            start = end
        }
    }
    return slide.with("textStyles", slide.child("textStyles").with(field, JsonArray(spans)))
}
