package com.tellabs.networktabula

import com.tellabs.networktabula.domain.model.ProbeWindow
import com.tellabs.networktabula.domain.util.DayBounds
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DayBoundsTest {
    @Test
    fun todayStartsAtLocalMidnight() {
        val jakarta = ZoneId.of("Asia/Jakarta")
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 12, 26, 15, 30, 0), jakarta)
        val expectedStart = ZonedDateTime.of(LocalDateTime.of(2026, 12, 26, 0, 0, 0), jakarta)

        val bounds = DayBounds.forWindow(
            window = ProbeWindow.TODAY,
            nowMillis = now.toInstant().toEpochMilli(),
            zoneId = jakarta
        )

        assertEquals(expectedStart.toInstant().toEpochMilli(), bounds.startTimeMillis)
        assertEquals(now.toInstant().toEpochMilli(), bounds.endTimeMillis)
        assertEquals("Asia/Jakarta", bounds.zoneId)
    }

    @Test
    fun todayHandlesDstSpringForwardDay() {
        val newYork = ZoneId.of("America/New_York")
        // 2026-03-08 is DST spring-forward in America/New_York (23-hour day)
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 3, 8, 12, 0, 0), newYork)
        val expectedStart = ZonedDateTime.of(LocalDateTime.of(2026, 3, 8, 0, 0, 0), newYork)

        val bounds = DayBounds.forWindow(
            window = ProbeWindow.TODAY,
            nowMillis = now.toInstant().toEpochMilli(),
            zoneId = newYork
        )

        // 11 real elapsed hours from 00:00 EST to 12:00 EDT
        val elapsedHours = (bounds.endTimeMillis - bounds.startTimeMillis) / 3_600_000L
        assertEquals(expectedStart.toInstant().toEpochMilli(), bounds.startTimeMillis)
        assertEquals(11L, elapsedHours)
    }

    @Test
    fun last24HoursSubtracts24Hours() {
        val utc = ZoneId.of("UTC")
        val nowMillis = 1_766_740_000_000L
        val bounds = DayBounds.forWindow(ProbeWindow.LAST_24_HOURS, nowMillis, utc)
        assertEquals(24L * 3_600_000L, bounds.endTimeMillis - bounds.startTimeMillis)
    }
}
