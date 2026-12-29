package com.quizmaker.android.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionType
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

internal const val QUESTION_IMPORT_TEXT_LIMIT = 30_000
internal const val QUESTION_SCAN_PAGE_LIMIT = 20
private const val QUESTION_IMPORT_FILE_LIMIT = 4 * 1024 * 1024
private val questionImportPhotos = setOf("image/jpeg", "image/png", "image/webp")
private const val PDF = "application/pdf"
private const val TEXT = "text/plain"

internal data class QuestionFigure(val page: Int, val top: Int, val left: Int, val bottom: Int, val right: Int)

internal data class ImportedQuestion(
    val id: String = studioId(),
    val text: String,
    val choices: List<String>,
    val correct: Set<Int>,
    val expectedAnswer: String,
    val points: Int,
    val figure: QuestionFigure? = null,
    val image: ByteArray? = null,
    val replacement: Uri? = null,
    val selected: Boolean = true,
    val error: String? = null
)

internal fun importFigure(raw: JsonObject, maxPage: Int = 20): QuestionFigure? {
    val bounds = (raw["bounds"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.intOrNull }
    val page = raw.text("page").toIntOrNull() ?: return null
    if (bounds.size != 4 || bounds.any { it !in 0..1000 } || page !in 1..maxPage) return null
    val (top, left, bottom, right) = bounds
    val width = right - left
    val height = bottom - top
    if (width < 20 || height < 20 || width * height >= 800000) return null
    return QuestionFigure(page, top, left, bottom, right)
}

internal data class QuestionPaper(val questions: List<ImportedQuestion>, val moreAvailable: Boolean)
private data class QuestionSource(val name: String, val mime: String, val bytes: ByteArray)

internal class QuestionPaperImportRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val api: StudioApi,
    private val questions: QuestionRepository,
    private val assessmentImages: AssessmentImageRepository
) {
    suspend fun extract(text: String, uri: Uri?, scans: List<Uri> = emptyList()): QuestionPaper = withContext(Dispatchers.IO) {
        val source = if (scans.isEmpty()) uri?.let { readSource(it) } else readScannedPages(scans)
        val inputText = (if (source?.mime == TEXT) source.bytes.decodeToString().removePrefix("\uFEFF") else text).trim()
        val file = source?.takeUnless { it.mime == TEXT }
        if (file == null && inputText.isEmpty()) throw StudioFailure("Paste questions or choose a source file.")
        if (file == null && inputText.length > QUESTION_IMPORT_TEXT_LIMIT) {
            throw StudioFailure("Use up to 30,000 characters at a time.")
        }
        val boundary = "yuno-${studioId()}"
        val body = ByteArrayOutputStream()
        if (file == null) {
            body.write("--$boundary\r\nContent-Disposition: form-data; name=\"text\"\r\n\r\n".encodeToByteArray())
            body.write(inputText.encodeToByteArray())
        } else {
            val extension = if (file.mime == PDF) "pdf" else "jpg"
            body.write(("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"question-paper.$extension\"\r\n" +
                "Content-Type: ${file.mime}\r\n\r\n").encodeToByteArray())
            body.write(file.bytes)
        }
        body.write("\r\n--$boundary--\r\n".encodeToByteArray())
        val response = api.request("/api/import-questions", body.toByteArray(), "multipart/form-data; boundary=$boundary", timeoutMillis = 170_000)
        val json = studioJson.parseToJsonElement(response.decodeToString()) as? JsonObject
            ?: throw StudioFailure("The question paper could not be read.")
        val entries = json.items("questions").take(110).mapNotNull { item ->
            val wording = item.text("text").trim().take(4000)
            if (wording.isEmpty()) return@mapNotNull null
            val choices = (item["options"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.take(16)
            val correct = (item["correctOptions"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.intOrNull }
                .filter { it in choices.indices }.toSet()
            ImportedQuestion(text = wording, choices = choices, correct = correct, expectedAnswer = item.text("expectedAnswer"),
                points = item.text("points").toIntOrNull()?.coerceIn(1, 1000) ?: 1, figure = importFigure(item.child("figure")))
        }
        if (entries.isEmpty()) throw StudioFailure("No questions were found. Try a clearer source.")
        val restored = if (file == null || entries.none { it.figure != null }) entries else {
            try {
                val figures = entries.mapNotNull { item -> item.figure?.let { item.id to it } }.toMap()
                val images = cropQuestionFigures(context, file.bytes, file.mime == PDF, figures)
                entries.map { it.copy(image = images[it.id]) }
            }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { entries }
        }
        QuestionPaper(restored, json.flag("hasMore"))
    }

    suspend fun save(entry: ImportedQuestion): String? {
        if (entry.text.isBlank() || entry.choices.size == 1 || entry.choices.any { it.isBlank() } || entry.points !in 1..1000) {
            return "Enter the question, its complete choices, and valid marks."
        }
        val owner = api.owner()
        val upload = entry.replacement?.let { assessmentImages.upload(owner, it) }
            ?: entry.image?.let { assessmentImages.uploadPreparedJpeg(owner, it) }
        if (upload is AppResult.Error) return upload.message
        val imageUrl = (upload as? AppResult.Success)?.data
        val answer = entry.expectedAnswer.trim().ifBlank { null }
        val correct = entry.correct.filter { it in entry.choices.indices }.toSet()
        val type = when {
            entry.choices.isEmpty() -> QuestionType.FREE_TEXT
            correct.size > 1 -> QuestionType.MULTI_CHOICE
            else -> QuestionType.SINGLE_CHOICE
        }
        return when (val result = questions.createQuestion(
            userId = owner, text = entry.text.trim(), type = type, points = entry.points.toDouble(),
            difficulty = QuestionDifficulty.MEDIUM, explanation = null, tags = emptyList(),
            options = entry.choices.mapIndexed { index, value -> value.trim() to (index in correct) },
            freeTextAnswer = answer.takeIf { entry.choices.isEmpty() }, imageUrl = imageUrl,
            isUngraded = if (entry.choices.isEmpty()) answer == null else correct.isEmpty()
        )) {
            is AppResult.Success -> null
            is AppResult.Error -> result.message
        }
    }

    private suspend fun readSource(uri: Uri): QuestionSource {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "Question paper"
        val mime = resolver.getType(uri)
        val extension = name.substringAfterLast('.', "").lowercase()
        return when {
            mime == PDF || extension == "pdf" -> QuestionSource(name, PDF, readToolFile(context, uri, QUESTION_IMPORT_FILE_LIMIT))
            mime == TEXT || extension == "txt" -> QuestionSource(name, TEXT, readToolFile(context, uri, QUESTION_IMPORT_FILE_LIMIT))
            mime in questionImportPhotos || extension in setOf("jpg", "jpeg", "png", "webp") ->
                QuestionSource(name, "image/jpeg", assessmentImages.prepareJpeg(uri))
            else -> throw StudioFailure("Choose a PDF, JPG, PNG, WebP or TXT file.")
        }
    }

    private suspend fun readScannedPages(scans: List<Uri>): QuestionSource {
        if (scans.size > QUESTION_SCAN_PAGE_LIMIT) throw StudioFailure("Scan up to $QUESTION_SCAN_PAGE_LIMIT pages at a time.")
        val maxPageBytes = minOf(256 * 1024, (QUESTION_IMPORT_FILE_LIMIT - 128 * 1024) / scans.size)
        val images = scans.mapIndexed { index, uri ->
            try {
                assessmentImages.prepareJpeg(uri, maxPageBytes)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                throw StudioFailure("Couldn’t read scanned page ${index + 1}. Replace it and try again.")
            }
        }
        if (images.size == 1) return QuestionSource("Scanned page", "image/jpeg", images.single())

        val bytes = renderScannedPdf(images)
        if (bytes.size > QUESTION_IMPORT_FILE_LIMIT) {
            throw StudioFailure("These scans are too large to import together. Split them into smaller groups.")
        }
        return QuestionSource("Scanned question paper", PDF, bytes)
    }

    private suspend fun renderScannedPdf(images: List<ByteArray>): ByteArray {
        PDFBoxResourceLoader.init(context)
        val output = ByteArrayOutputStream()
        PDDocument().use { pdf ->
            images.forEach { bytes ->
                kotlin.coroutines.coroutineContext.ensureActive()
                // Keep the already budgeted JPEG bytes in the PDF without allocating a page bitmap.
                val image = JPEGFactory.createFromByteArray(pdf, bytes)
                val width = image.width.toFloat()
                val height = image.height.toFloat()
                val page = PDPage(PDRectangle(width, height))
                pdf.addPage(page)
                PDPageContentStream(pdf, page).use { canvas ->
                    canvas.drawImage(image, 0f, 0f, width, height)
                }
            }
            pdf.save(output)
        }
        return output.toByteArray()
    }
}

internal suspend fun cropQuestionFigures(
    context: Context, bytes: ByteArray, isPdf: Boolean, figures: Map<String, QuestionFigure>
): Map<String, ByteArray> {
    val grouped = figures.entries.groupBy { it.value.page }
    val images = mutableMapOf<String, ByteArray>()
    fun capture(page: Bitmap, items: List<Map.Entry<String, QuestionFigure>>) {
        items.forEach { item ->
            crop(page, item.value)?.let { images[item.key] = it }
        }
    }
    if (isPdf) {
        val temp = File.createTempFile("question-paper-", ".pdf", context.cacheDir)
        try {
            temp.writeBytes(bytes)
            val descriptor = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try { PdfRenderer(descriptor) } catch (error: Exception) { descriptor.close(); throw error }
            renderer.use { pdf ->
                grouped.forEach { (number, items) ->
                    kotlin.coroutines.coroutineContext.ensureActive()
                    if (number > pdf.pageCount) return@forEach
                    pdf.openPage(number - 1).use { page ->
                        val scale = minOf(1200f / page.width, 1800f / page.height)
                        val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, Matrix().apply { setScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            capture(bitmap, items)
                        } finally { bitmap.recycle() }
                    }
                }
            }
        } finally { temp.delete() }
    } else {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { page ->
            try { capture(page, grouped[1].orEmpty()) } finally { page.recycle() }
        }
    }
    return images
}

private fun crop(page: Bitmap, figure: QuestionFigure): ByteArray? {
    val bounds = Rect(page.width * figure.left / 1000, page.height * figure.top / 1000,
        page.width * figure.right / 1000, page.height * figure.bottom / 1000)
    if (bounds.width() <= 0 || bounds.height() <= 0) return null
    val image = Bitmap.createBitmap(page, bounds.left, bounds.top, bounds.width(), bounds.height())
    try {
        val output = ByteArrayOutputStream()
        for (quality in listOf(85, 70, 55, 40)) {
            output.reset()
            if (image.compress(Bitmap.CompressFormat.JPEG, quality, output) && output.size() <= 256 * 1024) {
                return output.toByteArray()
            }
        }
        return null
    } finally { if (image !== page) image.recycle() }
}
