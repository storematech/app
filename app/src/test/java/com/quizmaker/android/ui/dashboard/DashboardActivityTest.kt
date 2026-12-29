package com.quizmaker.android.ui.dashboard

import com.quizmaker.android.data.model.QuizResponse
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class DashboardActivityTest {
    private val start = Instant.parse("2026-12-01T00:00:00Z")
    private fun attempt(at: Instant?) = QuizResponse("id", "quiz", "", null, 90, true, false, null, at)

    @Test fun calendarDaysFollowLocalMidnightAndIncludeQuietDays() {
        val attempts = listOf(attempt(Instant.parse("2026-12-01T18:29:59Z")),
            attempt(Instant.parse("2026-12-01T18:30:00Z")), attempt(start + 3.days))
        val result = activityBuckets(attempts, start, start + 3.days, TimeZone.of("Asia/Kolkata"))
        assertEquals(listOf(1, 1, 0, 1), result.map { it.count })
    }

    @Test fun longRangesKeepAllDatedAttemptsIncludingFinalPartialBucket() {
        val attempts = (0..90).map { attempt(start + it.days) }
        val result = activityBuckets(attempts, null, start + 90.days, TimeZone.UTC)
        assertTrue(result.size <= 8)
        assertEquals(91, result.sumOf { it.count })
        assertEquals("2027-03-01", result.last().last.toString())
    }

    @Test fun missingDatesDoNotProduceFakeActivity() {
        assertTrue(activityBuckets(listOf(attempt(null)), null, start, TimeZone.UTC).isEmpty())
    }
}
