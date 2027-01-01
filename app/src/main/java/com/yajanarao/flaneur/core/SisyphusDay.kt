package com.yajanarao.flaneur.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class SisyphusPose {
    SLEEP,
    WALK,
    REST,
}

data class SisyphusMoment(
    val progress: Double,
    val pose: SisyphusPose,
)

object SisyphusDay {
    val DefaultStart: LocalTime = LocalTime.of(6, 0)
    val DefaultEnd: LocalTime = LocalTime.of(23, 0)

    fun moment(
        now: Instant,
        zone: ZoneId,
        dayStart: LocalTime = DefaultStart,
        dayEnd: LocalTime = DefaultEnd,
    ): SisyphusMoment {
        val zonedNow = now.atZone(zone)
        val (start, end) = climbWindow(zonedNow, dayStart, dayEnd)
        val startInstant = start.toInstant()
        val endInstant = end.toInstant()
        return when {
            now.isBefore(startInstant) -> SisyphusMoment(0.0, SisyphusPose.SLEEP)
            now == endInstant -> SisyphusMoment(1.0, SisyphusPose.REST)
            now.isAfter(endInstant) -> {
                if (zonedNow.toLocalTime().isBefore(dayStart)) {
                    SisyphusMoment(0.0, SisyphusPose.SLEEP)
                } else {
                    SisyphusMoment(1.0, SisyphusPose.REST)
                }
            }
            else -> {
                val elapsed = Duration.between(startInstant, now).toMillis().toDouble()
                val span = Duration.between(startInstant, endInstant).toMillis().coerceAtLeast(1L).toDouble()
                SisyphusMoment((elapsed / span).coerceIn(0.0, 1.0), SisyphusPose.WALK)
            }
        }
    }

    fun climbWindow(
        now: ZonedDateTime,
        dayStart: LocalTime,
        dayEnd: LocalTime,
    ): Pair<ZonedDateTime, ZonedDateTime> {
        val zone = now.zone
        val date = now.toLocalDate()
        if (dayEnd.isAfter(dayStart)) {
            return atLocal(date, dayStart, zone) to atLocal(date, dayEnd, zone)
        }
        val time = now.toLocalTime()
        return if (!time.isBefore(dayStart)) {
            atLocal(date, dayStart, zone) to atLocal(date.plusDays(1), dayEnd, zone)
        } else {
            atLocal(date.minusDays(1), dayStart, zone) to atLocal(date, dayEnd, zone)
        }
    }

    fun atLocal(date: LocalDate, time: LocalTime, zone: ZoneId): ZonedDateTime =
        ZonedDateTime.of(date, time, zone)

    fun nightBounds(
        now: Instant,
        zone: ZoneId,
        dayStart: LocalTime = DefaultStart,
        dayEnd: LocalTime = DefaultEnd,
    ): Pair<Instant, Instant>? {
        val zonedNow = now.atZone(zone)
        val (start, end) = climbWindow(zonedNow, dayStart, dayEnd)
        val startInstant = start.toInstant()
        val endInstant = end.toInstant()
        if (!now.isBefore(startInstant) && now.isBefore(endInstant)) return null
        if (!now.isBefore(endInstant)) {
            val nextStart = nextDayStart(zonedNow, dayStart, dayEnd)
            return endInstant to nextStart.toInstant()
        }
        val previousEnd = previousDayEnd(zonedNow, dayStart, dayEnd)
        return previousEnd.toInstant() to startInstant
    }

    private fun nextDayStart(
        now: ZonedDateTime,
        dayStart: LocalTime,
        dayEnd: LocalTime,
    ): ZonedDateTime {
        val date = now.toLocalDate()
        val zone = now.zone
        return if (dayEnd.isAfter(dayStart) || !now.toLocalTime().isBefore(dayStart)) {
            atLocal(date.plusDays(1), dayStart, zone)
        } else {
            atLocal(date, dayStart, zone)
        }
    }

    private fun previousDayEnd(
        now: ZonedDateTime,
        dayStart: LocalTime,
        dayEnd: LocalTime,
    ): ZonedDateTime {
        val date = now.toLocalDate()
        val zone = now.zone
        return if (dayEnd.isAfter(dayStart)) {
            atLocal(date.minusDays(1), dayEnd, zone)
        } else {
            atLocal(date, dayEnd, zone)
        }
    }
}
