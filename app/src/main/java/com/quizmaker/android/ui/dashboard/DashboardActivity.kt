package com.quizmaker.android.ui.dashboard

import com.quizmaker.android.data.model.QuizResponse
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class ActivityBucket(val first: LocalDate, val last: LocalDate, val count: Int)

// Filtered attempts already respect the dashboard's rolling cutoff and exclusive custom end.
// Group only for presentation, using the learner dashboard's local calendar day.
internal fun activityBuckets(
    responses: List<QuizResponse>,
    start: Instant?,
    end: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): List<ActivityBucket> {
    if (responses.isEmpty()) return emptyList()
    fun day(time: Instant) = time.toLocalDateTime(zone).date.toEpochDays().toInt()
    val days = responses.mapNotNull { it.completedAt?.let(::day) }
    val first = start?.let(::day) ?: days.minOrNull() ?: return emptyList()
    val last = day(end)
    if (last < first) return emptyList()
    val span = last - first + 1
    val width = (span + 7) / 8
    val counts = IntArray((span + width - 1) / width)
    days.forEach { if (it in first..last) counts[(it - first) / width]++ }
    return counts.mapIndexed { index, count ->
        val from = first + index * width
        ActivityBucket(LocalDate.fromEpochDays(from), LocalDate.fromEpochDays(minOf(from + width - 1, last)), count)
    }
}
