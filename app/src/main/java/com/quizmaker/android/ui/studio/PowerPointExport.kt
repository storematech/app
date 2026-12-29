package com.quizmaker.android.ui.studio

import android.graphics.BitmapFactory
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import kotlinx.serialization.json.JsonObject
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToLong
import kotlin.math.abs
import kotlin.math.min

private const val DRAW = "http://schemas.openxmlformats.org/drawingml/2006/main"
private const val PRESENT = "http://schemas.openxmlformats.org/presentationml/2006/main"
private const val RELATION = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006/relationships"
private const val WIDTH = 12192000
private const val HEIGHT = 6858000

internal suspend fun writePowerPoint(
    template: InputStream,
    destination: OutputStream,
    deck: JsonObject,
    theme: JsonObject,
    definitions: JsonObject,
    readImage: suspend (String) -> ByteArray
) {
    val slides = deck.items("slides")
    val indices = slides.indices
    val notes = slides.map { it.child("design").text("notes").trim() }
    ZipOutputStream(destination).use { out ->
        fun part(name: String, contents: ByteArray) {
            out.putNextEntry(ZipEntry(name))
            out.write(contents)
            out.closeEntry()
        }
        fun xml(name: String, contents: String) = part(name, contents.encodeToByteArray())
        ZipInputStream(template).use { base ->
            while (true) {
                val entry = base.nextEntry ?: break
                if (entry.isDirectory || entry.name.startsWith("ppt/slides/") || entry.name.startsWith("ppt/notesSlides/")) continue
                val bytes = base.readBytes()
                when (entry.name) {
                    "[Content_Types].xml" -> xml(entry.name, bytes.decodeToString()
                        .replace(Regex("""<Override PartName="/ppt/(slides|notesSlides)/[^"]+"[^>]*/>"""), "")
                        .replace("</Types>", indices.joinToString("") { index ->
                            val ordinal = index + 1
                            """<Override PartName="/ppt/slides/slide$ordinal.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""" +
                                if (notes[index].isNotBlank()) """<Override PartName="/ppt/notesSlides/notesSlide$ordinal.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.notesSlide+xml"/>""" else ""
                        } + "</Types>"))
                    "ppt/presentation.xml" -> xml(entry.name, bytes.decodeToString()
                        .replace(Regex("<p:sldIdLst>.*?</p:sldIdLst>"), indices.joinToString("", "<p:sldIdLst>", "</p:sldIdLst>") { index ->
                            """<p:sldId id="${256 + index}" r:id="rId${20 + index}"/>"""
                        }))
                    "ppt/_rels/presentation.xml.rels" -> xml(entry.name, bytes.decodeToString()
                        .replace(Regex("""<Relationship Id="rId2"[^>]*/>"""), "")
                        .replace("</Relationships>", indices.joinToString("") { index ->
                            """<Relationship Id="rId${20 + index}" Type="$RELATION/slide" Target="slides/slide${index + 1}.xml"/>"""
                        } + "</Relationships>"))
                    "docProps/app.xml" -> xml(entry.name, bytes.decodeToString()
                        .replace(Regex("<Slides>\\d+</Slides>"), "<Slides>${slides.size}</Slides>"))
                    else -> part(entry.name, bytes)
                }
            }
        }
        slides.forEachIndexed { index, slide ->
            val scene = slideScene(slide, theme, definitions)
            val colors = presentationSlideTheme(slide, theme)
            val ordinal = index + 1
            val imagePath = slide.text("imagePath")
            val imageBytes = if (scene.image != null && imagePath.isNotBlank()) readImage(imagePath) else null
            val picture = imageBytes?.let { fittedImage(requireNotNull(scene.image), it) }
            if (imageBytes != null) part("ppt/media/image$ordinal.jpeg", imageBytes)
            val note = notes[index]
            if (note.isNotBlank()) {
                xml("ppt/notesSlides/notesSlide$ordinal.xml", speakerNote(note))
                xml("ppt/notesSlides/_rels/notesSlide$ordinal.xml.rels",
                    """<Relationships xmlns="$PACKAGE"><Relationship Id="rId1" Type="$RELATION/notesMaster" Target="../notesMasters/notesMaster1.xml"/><Relationship Id="rId2" Type="$RELATION/slide" Target="../slides/slide$ordinal.xml"/></Relationships>""")
            }
            xml("ppt/slides/_rels/slide$ordinal.xml.rels", buildString {
                append("""<Relationships xmlns="$PACKAGE"><Relationship Id="rId1" Type="$RELATION/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>""")
                if (picture != null) append("""<Relationship Id="rId2" Type="$RELATION/image" Target="../media/image$ordinal.jpeg"/>""")
                if (note.isNotBlank()) append("""<Relationship Id="rId3" Type="$RELATION/notesSlide" Target="../notesSlides/notesSlide$ordinal.xml"/>""")
                append("</Relationships>")
            })
            xml("ppt/slides/slide$ordinal.xml", buildString {
                append("""<p:sld xmlns:a="$DRAW" xmlns:r="$RELATION" xmlns:p="$PRESENT"><p:cSld><p:bg><p:bgPr>${solid(colors.text("background"))}<a:effectLst/></p:bgPr></p:bg><p:spTree>""")
                append("""<p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>""")
                var id = 2
                scene.shapes.forEach { shape ->
                    append("""<p:sp>${shapeProperties(id++, "Decoration", false)}<p:spPr>${location(shape.box)}<a:prstGeom prst="${if (shape.oval) "ellipse" else "rect"}"><a:avLst/></a:prstGeom>${solid(shape.color)}<a:ln><a:noFill/></a:ln></p:spPr></p:sp>""")
                }
                scene.lines.forEach { line ->
                    val bounds = SlideBox(min(line.x1, line.x2), min(line.y1, line.y2), abs(line.x2 - line.x1), abs(line.y2 - line.y1))
                    val flip = if ((line.x2 - line.x1) * (line.y2 - line.y1) < 0) """ flipV="1"""" else ""
                    append("""<p:sp>${shapeProperties(id++, "Chart line", false)}<p:spPr>${location(bounds, flip)}<a:prstGeom prst="line"><a:avLst/></a:prstGeom><a:ln w="19050">${solid(line.color)}</a:ln></p:spPr></p:sp>""")
                }
                if (picture != null) append("""<p:pic><p:nvPicPr><p:cNvPr id="${id++}" name="Illustration" descr="${xmlText(slide.text("imageAlt"))}"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr><p:blipFill><a:blip r:embed="rId2"/><a:stretch><a:fillRect/></a:stretch></p:blipFill><p:spPr>${location(picture)}<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr></p:pic>""")
                scene.labels.forEach { label ->
                    val alignment = if (label.center) "ctr" else "l"
                    append("""<p:sp>${shapeProperties(id++, "Visual label", true)}<p:spPr>${location(label.box)}<a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:noFill/></p:spPr><p:txBody><a:bodyPr wrap="square" lIns="0" tIns="0" rIns="0" bIns="0"/><a:lstStyle/><a:p><a:pPr algn="$alignment"/><a:r><a:rPr sz="${label.size * 100}" b="${if (label.bold) 1 else 0}">${solid(label.color)}<a:latin typeface="${xmlText(colors.text("font"))}"/></a:rPr><a:t>${xmlText(label.value)}</a:t></a:r></a:p></p:txBody></p:sp>""")
                }
                scene.text.filter { slide.text(it.field).isNotBlank() }.forEach { item ->
                    append("""<p:sp>${shapeProperties(id++, item.field, true)}<p:spPr>${location(item.box)}<a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:noFill/></p:spPr><p:txBody><a:bodyPr wrap="square" lIns="0" tIns="0" rIns="0" bIns="0"/><a:lstStyle/>""")
                    val rows = mutableListOf(mutableListOf<SlideRun>())
                    for (run in slideRuns(slide, item.field)) run.text.split('\n').forEachIndexed { i, line ->
                        if (i != 0) rows.add(mutableListOf())
                        if (line.isNotEmpty()) rows.last().add(run.copy(text = line))
                    }
                    rows.forEach { row ->
                        val alignment = if (item.center) "ctr" else "l"
                        append("""<a:p><a:pPr algn="$alignment">""")
                        if (item.bullets && row.isNotEmpty()) append("""<a:buChar char="•"/>""")
                        append("</a:pPr>")
                        row.forEach { run ->
                            val style = run.style
                            val points = if ("fontSize" in style) style.number("fontSize").toInt().coerceIn(8,96) else item.size
                            val bold = style.text("bold").ifBlank { item.bold.toString() } == "true"
                            val font = style.text("fontFamily").ifBlank { colors.text("font") }
                            append("""<a:r><a:rPr lang="en-US" sz="${points * 100}" b="${if (bold) 1 else 0}" i="${if (style.flag("italic")) 1 else 0}" u="${if (style.flag("underline")) "sng" else "none"}" strike="${if (style.flag("strike")) "sngStrike" else "noStrike"}">${solid(style.text("color").ifBlank { item.color })}<a:latin typeface="${xmlText(font)}"/></a:rPr><a:t xml:space="preserve">${xmlText(run.text)}</a:t></a:r>""")
                        }
                        append("</a:p>")
                    }
                    append("</p:txBody></p:sp>")
                }
                append("</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>")
            })
        }
    }
}

private fun fittedImage(box: SlideBox, bytes: ByteArray): SlideBox {
    if (bytes.size < 3 || bytes[0] != 0xff.toByte() || bytes[1] != 0xd8.toByte()) return box
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
    if (size.outWidth <= 0 || size.outHeight <= 0) return box
    val ratio = size.outWidth.toDouble() / size.outHeight * HEIGHT / WIDTH
    val width = min(box.width, box.height * ratio)
    val height = width / ratio
    return SlideBox(box.x + (box.width - width) / 2, box.y + (box.height - height) / 2, width, height)
}

private fun speakerNote(note: String): String {
    val paragraphs = note.lines().joinToString("") { """<a:p><a:r><a:t xml:space="preserve">${xmlText(it)}</a:t></a:r></a:p>""" }
    return """<p:notes xmlns:a="$DRAW" xmlns:r="$RELATION" xmlns:p="$PRESENT"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/><p:sp><p:nvSpPr><p:cNvPr id="2" name="Speaker notes"/><p:cNvSpPr/><p:nvPr><p:ph type="body" idx="1"/></p:nvPr></p:nvSpPr><p:spPr/><p:txBody><a:bodyPr/><a:lstStyle/>$paragraphs</p:txBody></p:sp></p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:notes>"""
}

private fun xmlText(text: String): String = buildString {
    for (c in text) when (c) {
        '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;"); '\'' -> append("&apos;")
        else -> if (c >= ' ' || c == '\n' || c == '\t') append(c)
    }
}

private fun solid(hex: String) = """<a:solidFill><a:srgbClr val="${hex.takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) } ?: "14233C"}"/></a:solidFill>"""
private fun shapeProperties(id: Int, name: String, text: Boolean) =
    """<p:nvSpPr><p:cNvPr id="$id" name="$name"/><p:cNvSpPr${if (text) " txBox=\"1\"" else ""}/><p:nvPr/></p:nvSpPr>"""
private fun location(box: SlideBox, attributes: String = "") =
    """<a:xfrm$attributes><a:off x="${(box.x * WIDTH / 100).roundToLong()}" y="${(box.y * HEIGHT / 100).roundToLong()}"/><a:ext cx="${(box.width * WIDTH / 100).roundToLong()}" cy="${(box.height * HEIGHT / 100).roundToLong()}"/></a:xfrm>"""
