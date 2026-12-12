package dev.nothingscroll.core

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class PolicyTest {
    private val monday = ZonedDateTime.parse("2026-04-06T22:00:00Z")
    private val sleep = Period("Sleep", setOf(DayOfWeek.MONDAY), 22*60, 7*60)
    private val policy = enabled().copy(scheduled = true, periods = listOf(sleep))
    @Test fun overnightAndDaySpecific() {
        assertFalse(policy.active(monday.minusMinutes(1)))
        assertTrue(policy.active(monday))
        assertTrue(policy.active(monday.plusHours(8)))
        assertFalse(policy.active(monday.plusHours(9)))
        assertFalse(policy.active(monday.plusDays(1)))
        assertEquals(60001L, policy.nextChange(monday.minusMinutes(1)))
    }
    @Test fun pauseRestoresOnlyWhenPermitted() {
        val paused = policy.paused(monday.toInstant().toEpochMilli())
        assertEquals(300000L, paused.nextChange(monday))
        assertFalse(paused.active(monday.plusSeconds(299)))
        assertTrue(paused.active(monday.plusMinutes(5)))
        assertFalse(paused.copy(enabled = false).active(monday.plusMinutes(6)))
        assertFalse(paused.copy(consent = false).active(monday.plusMinutes(6)))
        assertFalse(paused.active(monday.plusHours(12)))
    }
    @Test fun realCountsAndEmptyHistory() {
        val today = monday.toLocalDate()
        assertEquals(0L, Report(emptyList(),today).estimatedMinutes)
        val data = Report(listOf(Count(today,"a",2), Count(today,"b",1), Count(today.minusDays(1),"a",1),
            Count(today.minusDays(10),"b",10)),today)
        assertEquals(3L,data.todayCount)
        assertEquals(2,data.streak)
        assertEquals(4L,data.month)
        assertEquals(14L,data.total)
        assertEquals(4L,data.lastSeven.sumOf { it.second })
        assertEquals("b",data.byApp.first().first)
    }
}
