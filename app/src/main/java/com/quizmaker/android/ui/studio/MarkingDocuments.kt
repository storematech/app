package com.quizmaker.android.ui.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.Color
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import java.io.File
import java.io.OutputStream
import kotlinx.serialization.json.JsonObject

internal fun annotationColor(kind: String) = when(kind) {
    "correct" -> Color(0xFF15803D); "wrong" -> Color(0xFFB91C1C); "partial" -> Color(0xFFB45309); else -> Color(0xFF1D4ED8)
}

private fun <T> usePdf(context: Context, bytes: ByteArray, reader: (PdfRenderer) -> T): T {
    val file = File.createTempFile("answer-sheet-", ".pdf", context.cacheDir)
    try {
        file.writeBytes(bytes)
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try { PdfRenderer(descriptor) } catch (exception: Exception) { descriptor.close(); throw exception }
        return renderer.use(reader)
    } finally { file.delete() }
}

internal fun renderPdfPage(context: Context, bytes: ByteArray, index: Int): Bitmap = usePdf(context,bytes) { pdf ->
    pdf.openPage(index-1).use { page ->
        val width = page.width.coerceAtMost(1000)
        Bitmap.createBitmap(width, (width.toFloat() / page.width * page.height).toInt().coerceIn(1,2200),Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
            page.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    }
}

internal fun exportMarkedPdf(context: Context, bytes: ByteArray, first: Int, last: Int, marks: List<JsonObject>,
    learner: String, score: Double, maximum: Double, output: OutputStream) {
    usePdf(context,bytes) { source ->
        val document = PdfDocument()
        try {
            for (pageNumber in first..minOf(last, source.pageCount)) source.openPage(pageNumber-1).use { original ->
                val width = original.width.coerceIn(320,1200)
                val height = (width.toDouble()/original.width * original.height).toInt().coerceIn(360,1700)
                val top = if (pageNumber == first) 56 else 0
                val page = document.startPage(PdfDocument.PageInfo.Builder(width,height+top,pageNumber-first+1).create())
                val bitmap = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    original.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    page.canvas.drawBitmap(bitmap,null,Rect(0,top,width,height+top),null)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = android.graphics.Color.BLACK }
                    if (top > 0) {
                        page.canvas.drawText(learner.take(70),18f,22f,paint)
                        page.canvas.drawText("${score.asMarks()} / ${maximum.asMarks()} marks",18f,43f,paint)
                    }
                    for (mark in marks.filter { it.number("page").toInt() == pageNumber }) {
                        val x = (mark.number("x") * width).toFloat().coerceIn(6f,(width-28).toFloat())
                        val y = (mark.number("y") * height).toFloat()+top
                        paint.color = when (mark.text("kind")) { "correct" -> 0xFF15803D.toInt(); "wrong" -> 0xFFB91C1C.toInt(); "partial" -> 0xFFB45309.toInt(); else -> 0xFF1D4ED8.toInt() }
                        val content = when (mark.text("kind")) { "correct" -> "✓"; "wrong" -> "✗"; "partial" -> "Partial"; else -> mark.text("text") }
                        val maxWidth = (width - 18).toFloat()
                        val textWidth = paint.measureText(content)
                        val left = x.coerceAtMost((maxWidth - textWidth).coerceAtLeast(6f))
                        val count = paint.breakText(content,true,maxWidth-left,null)
                        page.canvas.drawText(content.take(count),left,y.coerceIn((top+14).toFloat(),(top+height-4).toFloat()),paint)
                    }
                } finally { bitmap.recycle(); document.finishPage(page) }
            }
            document.writeTo(output)
        } finally { document.close() }
    }
}

internal fun markingPdfPages(context: Context, bytes: ByteArray): Int = usePdf(context, bytes) { it.pageCount }

internal fun renderMarkingImage(bytes: ByteArray): Bitmap? {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
}
