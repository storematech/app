package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

internal val designedLayouts = listOf(
    "hero" to "Hero", "table" to "Table", "timeline" to "Timeline", "process" to "Process",
    "chart" to "Chart", "case-study" to "Case study", "quiz" to "Quiz", "focus" to "Takeaway"
)

internal data class SlideLabel(
    val value: String, val box: SlideBox, val color: String, val size: Int,
    val bold: Boolean = false, val center: Boolean = false
)

internal data class SlideLine(
    val x1: Double, val y1: Double, val x2: Double, val y2: Double, val color: String
)

private fun box(x: Number, y: Number, w: Number, h: Number) =
    SlideBox(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble())

private fun luminance(color: String): Double {
    val rgb = color.toIntOrNull(16) ?: 0
    return listOf(16, 8, 0).zip(listOf(.2126, .7152, .0722)).sumOf { (shift, weight) ->
        val channel = ((rgb shr shift) and 255) / 255.0
        weight * if (channel <= .04045) channel / 12.92 else ((channel + .055) / 1.055).pow(2.4)
    }
}

private fun contrast(first: String, second: String): Double {
    val a = luminance(first)
    val b = luminance(second)
    return (max(a, b) + .05) / (min(a, b) + .05)
}

private fun mix(first: String, second: String, amount: Double): String {
    val a = first.toIntOrNull(16) ?: 0
    val b = second.toIntOrNull(16) ?: 0
    return listOf(16, 8, 0).joinToString("") { shift ->
        (((a shr shift) and 255) * (1 - amount) + ((b shr shift) and 255) * amount).roundToInt()
            .toString(16).padStart(2, '0')
    }
}

internal fun presentationSlideTheme(slide: JsonObject, preset: JsonObject): JsonObject {
    if ("design" !in slide) return preset
    val brand = slide.child("design").child("brand")
    val background = brand.text("background").ifBlank { preset.text("background") }
    val accent = brand.text("accent").ifBlank { preset.text("accent") }
    val preferredInk = brand.text("ink").ifBlank { preset.text("ink") }
    val ink = if (contrast(preferredInk, background) >= 4.5) preferredInk
        else if (contrast("111827", background) >= 4.5) "111827" else "FFFFFF"
    val surface = if ("background" in brand || "accent" in brand) mix(background, accent, .14) else preset.text("surface")
    return preset.with("background", background).with("accent", accent).with("surface", surface)
        .with("ink", ink).with("muted", mix(ink, background, .22).takeIf { contrast(it, background) >= 4.5 } ?: ink)
        .with("font", brand.text("font").ifBlank { preset.text("font") })
}

internal fun designedSlideScene(slide: JsonObject, theme: JsonObject): SlideScene {
    val design = slide.child("design")
    val visual = design.child("visual")
    val layout = slide.text("layout")
    val hero = layout == "hero" || layout == "cover"
    val ink = theme.text("ink")
    val muted = theme.text("muted")
    val background = theme.text("background")
    val accent = theme.text("accent")
    val accentInk = accent.takeIf { contrast(it, background) >= 4.5 } ?: ink
    val surface = theme.text("surface")
    val surfaceInk = ink.takeIf { contrast(it, surface) >= 4.5 }
        ?: "111827".takeIf { contrast(it, surface) >= 4.5 } ?: "FFFFFF"
    val bounds = slide.child("elementBounds")
    val text = mutableListOf<SlideItem>()
    val shapes = mutableListOf<SlideShape>()
    val labels = mutableListOf<SlideLabel>()
    val lines = mutableListOf<SlideLine>()

    fun place(field: String, geometry: SlideBox) = (bounds[field] as? JsonObject)?.box()?.constrained() ?: geometry
    fun item(field: String, geometry: SlideBox, size: Int, color: String, bold: Boolean = false) {
        val actual = place(field, geometry)
        text += SlideItem(field, actual, fitSlideText(slide.text(field), actual, size), false, bold, false, color)
    }
    fun shape(geometry: SlideBox, color: String, oval: Boolean = false) { shapes += SlideShape(geometry, color, oval) }
    fun label(value: String, geometry: SlideBox, size: Int, color: String, bold: Boolean = false, center: Boolean = false) {
        if (value.isNotBlank()) labels += SlideLabel(value, geometry, color, fitSlideText(value, geometry, size), bold, center)
    }
    fun summary() = item("body", box(7, 33, 86, 7), 18, muted)
    fun image(geometry: SlideBox): SlideBox = place("image", geometry).also { shape(it, surface) }

    if (hero) {
        shape(box(0, 0, 1.2, 100), accent)
        shape(box(7, 19, 12, .85), accent)
    } else shape(box(7, 7, 3.6, .85), accent)
    val job = design.text("job").trim()
    if (job.isNotBlank() && job.lowercase() !in designedLayouts.map { it.first } + listOf("bullets", "image-right", "image-left")
        && job.split(Regex("\\s+")).size <= 6) {
        label(job, box(7, if (hero) 22 else 9, 86, 6), if (hero) 15 else 12, accentInk, true)
    }
    shape(box(7, 91, 86, .25), surface)
    val citations = design.items("citations").take(3)
    citations.forEachIndexed { index, citation ->
        val width = 86.0 / citations.size
        label(citation.text("label").take(if (citations.size == 1) 75 else 35), box(7 + index * width, 92, width - 1.5, 5), 11, accentInk)
    }

    var picture: SlideBox? = null
    if (hero) {
        val hasImage = slide.text("imagePath").isNotBlank()
        if (hasImage) picture = image(box(53, 27, 40, 49))
        item("title", box(7, 29, if (hasImage) 43 else 86, 38), if (hasImage) 43 else 52, ink, true)
        item("body", box(7, 69, if (hasImage) 43 else 73, 16), if (hasImage) 20 else 24, muted)
    } else {
        item("title", box(7, 15, 86, 18), 36, ink, true)
        when {
            layout == "image-left" || layout == "image-right" -> {
                val left = layout == "image-left"
                picture = image(box(if (left) 7 else 50.5, 40, 42.5, 47))
                item("body", box(if (left) 53 else 7, 42, 40, 40), 24, ink)
            }
            layout == "comparison" || layout == "quote" -> {
                item("body", box(7, 39, 39, 47), 25, ink)
                item("secondary", box(53, 39, 40, 47), 21, muted)
            }
            layout == "focus" -> {
                shape(box(7, 42, 1.1, 41), accent)
                item("body", box(11, 47, 76, 30), 31, ink, true)
            }
            layout == "table" && visual.text("kind") == "table" -> {
                summary()
                val rows = (visual["rows"] as? JsonArray).orEmpty().mapNotNull { it as? JsonArray }
                val height = 45.0 / rows.size.coerceAtLeast(1)
                rows.forEachIndexed { rowIndex, row ->
                    val width = 86.0 / row.size.coerceAtLeast(1)
                    val y = 42 + rowIndex * height
                    shape(box(7, y, 86, height - .25), if (rowIndex % 2 == 0) surface else background)
                    row.forEachIndexed { column, cell ->
                        label((cell as? JsonPrimitive)?.content.orEmpty(), box(8 + column * width, y + .25, width - 2, height - .5),
                            16, if (rowIndex % 2 == 0) surfaceInk else ink, rowIndex == 0)
                    }
                }
            }
            layout == "chart" && visual.text("kind") == "chart" -> {
                summary()
                val data = visual.child("data")
                val categories = (data["categories"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
                val series = data.items("series").map { entry ->
                    entry.text("name") to (entry["values"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
                }.filter { it.second.size == categories.size }
                val values = series.flatMap { it.second }
                if (categories.isNotEmpty() && values.isNotEmpty()) {
                    val lower = min(0.0, values.min())
                    val upper = max(0.0, values.max())
                    val grouped = 79.0 / categories.size
                    val range = (upper - lower).takeIf { it > 0 } ?: 1.0
                    fun chartY(value: Double) = 77 - 28 * (value - lower) / range
                    val zero = chartY(0.0)
                    val palette = listOf(accentInk, if (luminance(background) < .3) "FAAE91" else "A34327",
                        if (luminance(background) < .3) "A0D7FF" else "365CA4")
                    label(data.text("unit"), box(7, 41, 86, 6), 13, muted, true)
                    shape(box(10, zero, 81, .28), muted)
                    categories.forEachIndexed { index, category ->
                        label(category, box(11 + index * grouped, 78, grouped, 6), 12, ink, center = true)
                    }
                    series.forEachIndexed { index, (name, scores) ->
                        val color = palette[index % palette.size]
                        val barWidth = grouped * .72 / series.size
                        label(name, box(8 + index * (84.0 / series.size), 85, 84.0 / series.size - 1, 5), 12, color, true)
                        scores.forEachIndexed { position, score ->
                            val center = 11 + grouped * (position + .5)
                            val y = chartY(score)
                            if (visual.text("style") == "line") {
                                shape(box(center - .5, y - .65, 1, 1.3), color, true)
                                scores.getOrNull(position + 1)?.let { next -> lines += SlideLine(center, y, center + grouped, chartY(next), color) }
                            } else {
                                val x = center - grouped * .36 + index * barWidth
                                shape(box(x, min(zero, y), barWidth * .91, abs(zero - y).coerceAtLeast(.22)), color)
                            }
                        }
                    }
                    label(upper.toString().removeSuffix(".0"), box(2, 47, 8, 5), 10, muted)
                    if (lower != upper) label(lower.toString().removeSuffix(".0"), box(2, 74, 8, 5), 10, muted)
                }
            }
            layout in listOf("timeline", "process", "case-study", "quiz") && visual.text("kind") == "steps" -> {
                summary()
                val entries = visual.items("items")
                val horizontal = layout == "timeline" || layout == "process"
                val columns = if (horizontal) entries.size.coerceIn(1, if (layout == "process" && entries.size > 4) 3 else 6) else 1
                val rows = ((entries.size + columns - 1) / columns).coerceAtLeast(1)
                val width = 86.0 / columns
                val height = 45.0 / rows
                if (layout == "timeline") shape(box(7, 49, 86, .65), accent)
                entries.forEachIndexed { index, entry ->
                    val x = 7 + index % columns * width
                    val y = 42 + index / columns * height
                    val timeline = layout == "timeline"
                    if (timeline) shape(box(x + 1, 48, 1.8, 2.8), accent, true)
                    else shape(box(x, y, width - 1.2, height - 1), surface)
                    val color = if (timeline) ink else surfaceInk
                    if (horizontal) {
                        val labelTop = if (timeline) 53.0 else y + 1
                        val labelHeight = if (rows == 1) 10.0 else 7.0
                        label(entry.text("label"), box(x + 1, labelTop, width - 3.2, labelHeight), 18, color, true)
                        label(entry.text("detail"), box(x + 1, labelTop + labelHeight, width - 3.2, if (rows == 1) 20 else 12), 14, color)
                    } else {
                        label(entry.text("label"), box(x + 2, y + .5, 26, height - 2), 17, color, true)
                        label(entry.text("detail"), box(x + 30, y + .5, 54, height - 2), 17, color)
                    }
                }
            }
            else -> item("body", box(7, 39, 79, 42), 31, ink)
        }
    }
    return SlideScene(shapes, text, picture, labels, lines)
}
