package com.tellabs.networktabula.domain.util

import com.tellabs.networktabula.domain.model.ProbeWindow
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class TimeBounds(
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val zoneId: String
)

/**
 * Computes query boundaries using java.time so local midnight and DST transitions
 * are handled accurately without assuming every day is 24 hours.
 */
object DayBounds {
    fun forWindow(
        window: ProbeWindow,
        nowMillis: Long,
        zoneId: ZoneId
    ): TimeBounds {
        val nowInstant = Instant.ofEpochMilli(nowMillis)
        val startInstant = when (window) {
            ProbeWindow.TODAY -> nowInstant.atZone(zoneId)
                .toLocalDate()
                .atStartOfDay(zoneId)
                .toInstant()

            ProbeWindow.LAST_24_HOURS -> nowInstant.minus(24, ChronoUnit.HOURS)
        }
        val startMillis = startInstant.toEpochMilli().coerceAtMost(nowMillis)
        return TimeBounds(
            startTimeMillis = startMillis,
            endTimeMillis = nowMillis,
            zoneId = zoneId.id
        )
    }
}
