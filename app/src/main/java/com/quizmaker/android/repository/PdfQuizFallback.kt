package com.quizmaker.android.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.quizmaker.android.data.remote.dto.GenerateQuizAiImageInput
import com.quizmaker.android.data.remote.dto.GenerateQuizAiResponse
import com.quizmaker.android.ui.studio.markingPdfPages
import com.quizmaker.android.ui.studio.renderPdfPage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import kotlinx.serialization.json.*

/** Read only the pages required by this batch when the whole-PDF providers are unavailable. */
internal class PdfQuizFallback(private val context: Context, encoded: String) {
    private val bytes = Base64.decode(encoded, Base64.DEFAULT)
    private val pages = markingPdfPages(context, bytes)

    fun window(completed: Int, size: Int, total: Int): IntRange {
        val first = (completed.toLong() * pages / total).toInt().coerceIn(0, pages - 1)
        val end = kotlin.math.ceil((completed + size).toDouble() * pages / total).toInt()
        return (first + 1)..end.coerceIn(first + 1, pages)
    }

    fun photos(pages: List<Int>): List<GenerateQuizAiImageInput> = pages.map { index ->
        val page = renderPdfPage(context, bytes, index)
        try {
            val output = ByteArrayOutputStream()
            check(page.compress(Bitmap.CompressFormat.JPEG, 78, output))
            GenerateQuizAiImageInput("image/jpeg", Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
        } finally { page.recycle() }
    }

    fun text(range: IntRange): String {
        PDFBoxResourceLoader.init(context)
        return PDDocument.load(bytes).use { document ->
            PDFTextStripper().apply {
                startPage = range.first
                endPage = range.last
            }.getText(document).trim().take(24_000)
        }
    }
}

internal fun pdfPreviewPages(range: IntRange): List<Int> =
    listOf(range.first, range.first + (range.last - range.first) / 2, range.last).distinct()

internal fun GenerateQuizAiResponse.originalPdfPages(pages: List<Int>) = copy(questions = questions?.map { question ->
    val figure = question.figure ?: return@map question
    val local = figure["page"]?.jsonPrimitive?.intOrNull ?: return@map question
    val original = pages.getOrNull(local - 1) ?: return@map question.copy(figure = null)
    question.copy(figure = JsonObject(figure + ("page" to JsonPrimitive(original))))
})
