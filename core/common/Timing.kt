package dev.nothingscroll.core

import java.time.Duration
import java.time.ZonedDateTime

/** Compute the next deadline without periodic wake-ups, including offset transitions. */
fun Policy.nextChange(now: ZonedDateTime): Long {
    val deadlines = mutableListOf(now.toLocalDate().plusDays(1).atStartOfDay(now.zone))
    if (scheduled) {
        now.zone.rules.nextTransition(now.toInstant())?.let { deadlines += it.instant.atZone(now.zone) }
        for (period in periods) for (offset in -1L..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (date.dayOfWeek !in period.days) continue
            for (minute in listOf(period.start, period.end)) {
                val day = if (minute == period.end && period.end < period.start) date.plusDays(1) else date
                val time = day.atTime(minute / 60, minute % 60).atZone(now.zone)
                deadlines += time.withEarlierOffsetAtOverlap()
                deadlines += time.withLaterOffsetAtOverlap()
            }
        }
    }
    val next = deadlines.filter { it > now }.minOrNull()!!
    val remaining = pauseUntil - now.toInstant().toEpochMilli()
    return minOf(Duration.between(now, next).toMillis() + 1, if (remaining > 0) remaining else Long.MAX_VALUE)
}
