package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.text
import java.io.OutputStream
import kotlinx.serialization.json.JsonObject

internal fun Double.asMarks(): String = if (isFinite() && this == toInt().toDouble()) toInt().toString()
else "%.2f".format(java.util.Locale.US, this).trimEnd('0').trimEnd('.')

internal fun resultRows(rows: List<JsonObject>, max: Double): List<List<Any>> =
    listOf(listOf("Learner", "Student ID", "Email", "Max marks", "Obtained", "Percentage", "Status")) + rows.map { row ->
        val mark = row.number("marks")
        val evaluated = row.text("marks").isNotBlank()
        listOf(row.text("name"), row.text("student_id"), row.text("email"), max, if (evaluated) mark else "",
            if (evaluated && max > 0) mark * 100 / max else "", row.text("status"))
    }

internal fun writeMarksCsv(output: OutputStream, rows: List<JsonObject>, max: Double) {
    val csv = resultRows(rows,max).joinToString("\r\n") { row ->
        row.joinToString(",") { field ->
            val value = field.toString()
            val safe = if (field is String && value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
            "\"${safe.replace("\"", "\"\"")}\""
        }
    }
    output.write(csv.encodeToByteArray())
}

