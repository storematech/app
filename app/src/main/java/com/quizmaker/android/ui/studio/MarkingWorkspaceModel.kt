package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.number
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonObject
import java.util.Locale

internal val markingRunningFiles = setOf("queued", "processing")
internal val markingRunningLearners = setOf("queued", "processing", "batch")
internal val markingResultStatuses = setOf("review", "approved")

internal fun questionSubmissionError(questions: List<JsonObject>): String? = when {
    questions.isEmpty() -> "Add at least one question."
    questions.any {
        it.text("number").isBlank() || it.text("text").isBlank() ||
            it.text("maxMarks").toDoubleOrNull()?.let { marks -> marks in 0.0..100_000.0 } != true
    } -> "Enter a number, question and maximum marks for every question."
    questions.map { it.text("number").trim().lowercase(Locale.ROOT) }.distinct().size != questions.size ->
        "Use a distinct number for each question and subquestion."
    questions.sumOf { it.number("maxMarks") } <= 0 -> "Total marks must be greater than zero."
    else -> null
}

internal fun markingMappingRow(file: String, first: Int, last: Int, key: String = studioId()): JsonObject =
    fields("key" to key, "fileId" to file, "name" to "", "studentId" to "", "email" to "")
        .with("pageStart", first).with("pageEnd", last)

internal fun markingMappingError(files: List<JsonObject>, rows: List<JsonObject>): String? {
    if (files.isEmpty()) return "Upload a learner PDF."
    if (files.any { it.text("status") !in setOf("ready", "failed") || it.number("pages") < 1 }) {
        return "Wait for PDF detection or remove files that failed to open."
    }
    val byFile = rows.groupBy { it.text("fileId") }
    for (file in files) {
        val fileRows = byFile[file.text("id")].orEmpty().sortedBy { it.number("pageStart") }
        if (fileRows.isEmpty()) return "Add at least one learner for every PDF."
        val pages = file.number("pages").toInt()
        var previous = 0
        for (row in fileRows) {
            val first = row.text("pageStart").toIntOrNull()
            val last = row.text("pageEnd").toIntOrNull()
            if (first == null || last == null || first !in 1..pages || last !in first..pages) {
                return "Keep each learner’s page range inside their PDF."
            }
            if (first <= previous) return "Learner page ranges cannot overlap within a PDF."
            previous = last
        }
    }
    return null
}

internal fun markingStatus(status: String): String = when (status) {
    "queued" -> "Queued"
    "processing", "batch" -> "Evaluating"
    "review" -> "Needs review"
    "approved" -> "Approved"
    "failed" -> "Failed"
    "mapped" -> "Ready to mark"
    "ready" -> "Ready"
    "uploading" -> "Uploading"
    else -> status.replaceFirstChar(Char::uppercase)
}
