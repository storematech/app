package com.quizmaker.android.util

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import jxl.Workbook
import jxl.WorkbookSettings
import jxl.read.biff.CompoundFile
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

internal sealed interface AiQuizFile {
    data class Pdf(val data: String) : AiQuizFile
    data class Photo(val data: String) : AiQuizFile
    data class Document(val text: String) : AiQuizFile
}

internal object QuizFileReader {
    private const val MAX_TEXT = 120_000
    private const val MAX_EXPANDED = 32 * 1024 * 1024
    private val slide = Regex("ppt/slides/slide([0-9]+)\\.xml")

    fun read(context: Context, uri: Uri): AiQuizFile {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth > 0) {
            return when (val image = AiAttachmentUtils.compressImageAsBase64(context, uri)) {
                is AiAttachmentUtils.AttachmentResult.Success -> AiQuizFile.Photo(image.base64)
                is AiAttachmentUtils.AttachmentResult.Error -> throw IllegalArgumentException(image.message)
            }
        }
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(out.size() + n <= AiAttachmentUtils.MAX_PDF_BYTES) { "Choose a document smaller than 8 MB." }
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        } ?: error("Couldn’t open this file.")
        if (bytes.take(5).toByteArray().contentEquals("%PDF-".toByteArray())) {
            return AiQuizFile.Pdf(Base64.encodeToString(bytes, Base64.NO_WRAP))
        }
        return AiQuizFile.Document(documentText(bytes))
    }

    internal fun documentText(bytes: ByteArray): String {
        val text = when {
            bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte() -> officeText(bytes)
            bytes.size >= 8 && bytes[0] == 0xd0.toByte() && bytes[1] == 0xcf.toByte() -> legacyText(bytes)
            else -> {
                val charset = when {
                    bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte() -> Charsets.UTF_16LE
                    bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte() -> Charsets.UTF_16BE
                    else -> Charsets.UTF_8
                }
                val decoded = try { charset.newDecoder().decode(ByteBuffer.wrap(bytes)).toString() }
                    catch (_: java.nio.charset.CharacterCodingException) {
                        require(bytes.count { it < 0 } < bytes.size / 4 + 1) { "Choose a readable text, Office, image or PDF file." }
                        bytes.toString(charset("windows-1252"))
                    }
                require(decoded.none { it.isISOControl() && !it.isWhitespace() }) { "This file does not contain readable document text." }
                decoded.removePrefix("\uFEFF")
            }
        }.trim()
        require(text.isNotEmpty()) { "No readable text was found. For scanned material, upload a PDF or image." }
        checkLength(text.length)
        return text
    }

    private fun checkLength(length: Int) = require(length <= MAX_TEXT) { "Choose a smaller section (up to 120,000 characters)." }

    private fun officeText(bytes: ByteArray): String {
        val parts = sortedMapOf<Int, String>()
        val sheets = sortedMapOf<Int, ByteArray>()
        val strings = mutableListOf<String>()
        val worksheet = Regex("xl/worksheets/sheet([0-9]+)\\.xml")
        var workbook = false
        var expanded = 0
        var entries = 0
        var characters = 0
        val buffer = ByteArray(8192)
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++entries <= 10_000) { "This document has too many entries." }
                val number = slide.matchEntire(entry.name)?.groupValues?.get(1)?.toIntOrNull()
                val word = entry.name == "word/document.xml"
                if (entry.name == "xl/workbook.xml") workbook = true
                val sheet = worksheet.matchEntire(entry.name)?.groupValues?.get(1)?.toIntOrNull()
                val shared = entry.name == "xl/sharedStrings.xml"
                val part = if (word || number != null || sheet != null || shared) ByteArrayOutputStream() else null
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    expanded += n
                    require(expanded <= MAX_EXPANDED) { "This Office file is too large to expand." }
                    part?.write(buffer, 0, n)
                }
                if (part != null && sheet != null) sheets[sheet] = part.toByteArray()
                else if (part != null && shared) {
                    val cell = StringBuilder()
                    var reading = false
                    parseXml(part.toByteArray(), object : DefaultHandler() {
                        override fun startElement(uri: String, local: String, q: String, attrs: Attributes) {
                            if (local == "si") cell.clear()
                            reading = local == "t"
                        }
                        override fun characters(ch: CharArray, start: Int, count: Int) {
                            if (reading) { cell.append(ch, start, count); checkLength(cell.length) }
                        }
                        override fun endElement(uri: String, local: String, q: String) {
                            if (local == "t") reading = false
                            if (local == "si") strings.add(cell.toString())
                        }
                    })
                } else if (part != null) {
                    val content = xmlText(part.toByteArray())
                    characters += content.length
                    checkLength(characters)
                    parts[number ?: 0] = content
                }
            }
        }
        if (workbook) return buildString {
            for (sheet in sheets.values) {
                var type = ""
                var reading = false
                val cell = StringBuilder()
                parseXml(sheet, object : DefaultHandler() {
                    override fun startElement(uri: String, local: String, q: String, attrs: Attributes) {
                        if (local == "c") { type = attrs.getValue("t").orEmpty(); cell.clear() }
                        reading = local == "t" || local == "v"
                    }
                    override fun characters(ch: CharArray, start: Int, count: Int) {
                        if (reading) { cell.append(ch, start, count); checkLength(cell.length) }
                    }
                    override fun endElement(uri: String, local: String, q: String) {
                        if (local == "t" || local == "v") reading = false
                        if (local == "c") {
                            val value = if (type == "s") strings.getOrNull(cell.toString().toIntOrNull() ?: -1).orEmpty() else cell.toString()
                            append(value).append('\t')
                        }
                        if (local == "row") appendLine()
                        checkLength(length)
                    }
                })
            }
        }
        require(parts.isNotEmpty()) { "Choose a DOCX, PowerPoint or Excel file instead of a ZIP archive." }
        return parts.values.joinToString("\n")
    }

    private fun parseXml(bytes: ByteArray, handler: DefaultHandler) {
        val parser = SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }.newSAXParser()
        require(!bytes.toString(Charsets.UTF_8).replace("\u0000","").contains("<!DOCTYPE", true)) { "Unsupported Office XML." }
        parser.parse(bytes.inputStream(), handler)
    }

    private fun xmlText(bytes: ByteArray): String = buildString {
        parseXml(bytes, object : DefaultHandler() {
            var inText = false
            override fun startElement(uri: String, local: String, q: String, attrs: Attributes) {
                inText = local == "t"
                if (local == "tab" || local == "br") append(' ')
            }
            override fun characters(ch: CharArray, start: Int, count: Int) {
                if (inText) { append(ch, start, count); checkLength(length) }
            }
            override fun endElement(uri: String, local: String, q: String) {
                if (local == "t") inText = false
                if (local == "p") appendLine()
            }
        })
    }

    private fun legacyText(bytes: ByteArray): String {
        val settings = WorkbookSettings().apply { setDrawingsDisabled(true); setGCDisabled(true) }
        val file = CompoundFile(bytes, settings)
        if (file.findPropertyStorage("PowerPoint Document") != null) {
            val stream = ByteBuffer.wrap(file.getStream("PowerPoint Document")).order(ByteOrder.LITTLE_ENDIAN)
            return buildString {
                fun records(end: Int, depth: Int) {
                    require(depth < 64)
                    while (stream.position() + 8 <= end) {
                        val version = stream.short.toInt() and 15
                        val type = stream.short.toInt() and 0xffff
                        val size = stream.int
                        require(size in 0..(end - stream.position()))
                        val next = stream.position() + size
                        when {
                            version == 15 -> records(next, depth + 1)
                            type == 4000 || type == 4008 -> {
                                appendLine(String(stream.array(), stream.position(), size,
                                    if (type == 4000) Charsets.UTF_16LE else Charsets.ISO_8859_1))
                                checkLength(length)
                            }
                        }
                        stream.position(next)
                    }
                }
                records(stream.limit(), 0)
            }
        }
        val book = Workbook.getWorkbook(bytes.inputStream(), settings)
        return try { buildString {
            for (sheet in book.sheets) for (r in 0 until sheet.rows) {
                appendLine(sheet.getRow(r).joinToString("\t") { it.contents })
                checkLength(length)
            }
        } } finally { book.close() }
    }
}
