package com.quizmaker.android.ui.quizlist

import com.quizmaker.android.data.model.QuizDetailViewData
import com.quizmaker.android.data.model.StudentAnswerRow
import com.quizmaker.android.data.model.toDomain
import com.quizmaker.android.data.remote.dto.QuizDto
import com.quizmaker.android.util.QuizResultsExcelExporter
import java.io.ByteArrayOutputStream
import java.util.zip.ZipFile
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizLibraryTest {
    private val open = QuizDto("1", "Zoology").toDomain()
    private val timed = QuizDto("2", "Algebra", startsAt = "2026-01-01T00:00:00Z", endsAt = "2026-01-02T00:00:00Z").toDomain()
    private val closed = timed.copy(id = "3", title = "Chemistry", isClosed = true)

    @Test
    fun statusFollowsAttemptWindowAndManualClose() {
        val start = timed.startsAt!!.toEpochMilliseconds()
        val end = timed.endsAt!!.toEpochMilliseconds()
        assertEquals(QuizFilter.OPEN, open.libraryStatus(start))
        assertEquals(QuizFilter.SCHEDULED, timed.libraryStatus(start - 1))
        assertEquals(QuizFilter.OPEN, timed.libraryStatus(start))
        assertEquals(QuizFilter.OPEN, timed.libraryStatus(end))
        assertEquals(QuizFilter.CLOSED, timed.libraryStatus(end + 1))
        assertEquals(QuizFilter.CLOSED, closed.libraryStatus(start - 1))
    }

    @Test
    fun sortingKeepsIdsAndPutsUnknownCountsLast() {
        val rows = listOf(open, timed, closed)
        val counts = mapOf("1" to 0, "3" to 10)
        assertEquals(listOf(closed, open, timed), rows.libraryRows(QuizFilter.ALL, QuizSort.SUBMISSIONS, counts, 0))
        assertEquals(listOf(timed, closed, open), rows.libraryRows(QuizFilter.ALL, QuizSort.TITLE, counts, 0))
        assertEquals(listOf(timed), rows.libraryRows(QuizFilter.SCHEDULED, QuizSort.NEWEST, counts, 0))
    }

    private fun workbook(attempts: Boolean): Map<String, String> {
        val rows = (1..125).map {
            StudentAnswerRow("$it", "Learner $it", "test$it@example.org", 80, 8, 10, null, null, 60, 2)
        }
        val bytes = ByteArrayOutputStream()
        QuizResultsExcelExporter.write(bytes, QuizDetailViewData("Quiz", 10, attempts, rows.size, 80, 60, rows))
        val files = mutableMapOf<String, String>()
        // Read the central directory, including ZIP64 sizes written by FastExcel.
        val file = File.createTempFile("quiz-results", ".xlsx")
        try {
            file.writeBytes(bytes.toByteArray())
            ZipFile(file).use { zip ->
                for (entry in zip.entries()) {
                    if (entry.name.endsWith(".xml")) {
                        files[entry.name] = zip.getInputStream(entry).use { it.readBytes().decodeToString() }
                    }
                }
            }
        } finally {
            file.delete()
        }
        return files
    }

    @Test
    fun workbookIncludesEveryResponseAndAttemptColumn() {
        val files = workbook(true)
        val xml = files.getValue("xl/worksheets/sheet1.xml")
        val sheet = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
        assertEquals(126, sheet.getElementsByTagName("row").length)
        val strings = files.getValue("xl/sharedStrings.xml")
        assertTrue(strings.contains("Learner 125"))
        assertTrue(strings.contains("Attempt"))
        assertTrue(xml.contains("H126"))
    }

    @Test
    fun workbookOmitsAttemptForSingleAttemptQuizzes() {
        val files = workbook(false)
        assertFalse(files.getValue("xl/sharedStrings.xml").contains("Attempt"))
        assertFalse(files.getValue("xl/worksheets/sheet1.xml").contains("H126"))
    }
}
