package com.quizmaker.android.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.quizmaker.android.data.model.QuizDetailViewData
import org.dhatim.fastexcel.Workbook
import java.io.File
import java.io.OutputStream

internal object QuizResultsExcelExporter {
    fun write(output: OutputStream, data: QuizDetailViewData) {
        val book = Workbook(output, "YunoLMS", "1.0")
        val sheet = book.newWorksheet("Quiz results")
        val headers = buildList {
            add("Name")
            add("Email")
            if (data.allowMultipleAttempts) add("Attempt")
            addAll(listOf("Score (%)", "Correct", "Graded questions", "Time (seconds)", "Completed"))
        }
        headers.forEachIndexed { col, label ->
            sheet.value(0, col, label)
            sheet.width(col, when (label) { "Email" -> 36.0; "Name", "Completed" -> 26.0; else -> 20.0 })
        }
        sheet.range(0, 0, 0, headers.lastIndex).style().bold().fillColor("DCE8FF").set()
        sheet.freezePane(0, 1)
        data.rows.forEachIndexed { index, row ->
            val i = index + 1
            var col = 0
            sheet.value(i, col++, row.name)
            sheet.value(i, col++, row.email)
            if (data.allowMultipleAttempts) sheet.value(i, col++, row.attemptNumber)
            sheet.value(i, col++, row.scorePercent)
            sheet.value(i, col++, row.correctCount)
            sheet.value(i, col++, data.gradedCount)
            row.timeSeconds?.let { sheet.value(i, col, it) }
            sheet.value(i, col + 1, formatDateTime(row.completedAt))
        }
        sheet.finish()
        book.finish()
    }

    fun export(context: Context, data: QuizDetailViewData): Intent {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val name = data.quizTitle.replace(Regex("[^A-Za-z0-9]+"), "_").take(60)
        val file = File.createTempFile("quiz_${name}_", ".xlsx", dir)
        file.outputStream().use { write(it, data) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
