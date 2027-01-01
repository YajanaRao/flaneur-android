package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SisyphusDayTest {

    private val utc = ZoneId.of("UTC")
    private val newYork = ZoneId.of("America/New_York")
    private val start = LocalTime.of(6, 0)
    private val end = LocalTime.of(23, 0)

    @Test
    fun `before day start sleeps at the bottom`() {
        val moment = SisyphusDay.moment(instant("2026-06-15T05:30:00Z"), utc, start, end)
        assertEquals(SisyphusPose.SLEEP, moment.pose)
        assertEquals(0.0, moment.progress, 0.0)
    }

    @Test
    fun `after day end rests at the summit`() {
        val moment = SisyphusDay.moment(instant("2026-06-15T23:30:00Z"), utc, start, end)
        assertEquals(SisyphusPose.REST, moment.pose)
        assertEquals(1.0, moment.progress, 0.0)
    }

    @Test
    fun `exactly at day start begins the climb`() {
        val moment = SisyphusDay.moment(instant("2026-06-15T06:00:00Z"), utc, start, end)
        assertEquals(SisyphusPose.WALK, moment.pose)
        assertEquals(0.0, moment.progress, 0.0)
    }

    @Test
    fun `exactly at day end reaches the summit and rests`() {
        val moment = SisyphusDay.moment(instant("2026-06-15T23:00:00Z"), utc, start, end)
        assertEquals(SisyphusPose.REST, moment.pose)
        assertEquals(1.0, moment.progress, 0.0)
    }

    @Test
    fun `midday progress is elapsed time over the climb window`() {
        val moment = SisyphusDay.moment(instant("2026-06-15T14:30:00Z"), utc, start, end)
        assertEquals(SisyphusPose.WALK, moment.pose)
        assertEquals(8.5 / 17.0, moment.progress, 1e-9)
    }

    @Test
    fun `overnight window from 08 to 01 keeps climbing past midnight`() {
        val overnightStart = LocalTime.of(8, 0)
        val overnightEnd = LocalTime.of(1, 0)

        val evening = SisyphusDay.moment(instant("2026-06-15T20:00:00Z"), utc, overnightStart, overnightEnd)
        assertEquals(SisyphusPose.WALK, evening.pose)
        assertEquals(12.0 / 17.0, evening.progress, 1e-9)

        val afterMidnight = SisyphusDay.moment(instant("2026-06-16T00:30:00Z"), utc, overnightStart, overnightEnd)
        assertEquals(SisyphusPose.WALK, afterMidnight.pose)
        assertEquals(16.5 / 17.0, afterMidnight.progress, 1e-9)

        val atEnd = SisyphusDay.moment(instant("2026-06-16T01:00:00Z"), utc, overnightStart, overnightEnd)
        assertEquals(SisyphusPose.REST, atEnd.pose)
        assertEquals(1.0, atEnd.progress, 0.0)

        val beforeStart = SisyphusDay.moment(instant("2026-06-16T07:00:00Z"), utc, overnightStart, overnightEnd)
        assertEquals(SisyphusPose.SLEEP, beforeStart.pose)
        assertEquals(0.0, beforeStart.progress, 0.0)
    }

    @Test
    fun `spring forward uses elapsed instants in America New York`() {
        val zone = newYork
        val day = LocalDate.of(2026, 3, 8)
        val dstStart = LocalTime.of(1, 0)
        val dstEnd = LocalTime.of(4, 0)
        val startAt = SisyphusDay.atLocal(day, dstStart, zone).toInstant()
        val endAt = SisyphusDay.atLocal(day, dstEnd, zone).toInstant()
        val now = SisyphusDay.atLocal(day, LocalTime.of(3, 30), zone).toInstant()

        val moment = SisyphusDay.moment(now, zone, dstStart, dstEnd)
        val expected = Duration.between(startAt, now).toMillis().toDouble() /
            Duration.between(startAt, endAt).toMillis().toDouble()
        assertEquals(SisyphusPose.WALK, moment.pose)
        assertEquals(expected, moment.progress, 1e-9)
        assertEquals(2 * 60 * 60 * 1000L, Duration.between(startAt, endAt).toMillis())
        assertEquals(90 * 60 * 1000L, Duration.between(startAt, now).toMillis())
        assertEquals(0.75, moment.progress, 1e-9)
    }

    @Test
    fun `fall back uses elapsed instants in America New York`() {
        val zone = newYork
        val day = LocalDate.of(2026, 11, 1)
        val dstStart = LocalTime.of(1, 0)
        val dstEnd = LocalTime.of(4, 0)
        val startAt = SisyphusDay.atLocal(day, dstStart, zone).toInstant()
        val endAt = SisyphusDay.atLocal(day, dstEnd, zone).toInstant()
        val now = SisyphusDay.atLocal(day, LocalTime.of(3, 30), zone).toInstant()

        val moment = SisyphusDay.moment(now, zone, dstStart, dstEnd)
        val expected = Duration.between(startAt, now).toMillis().toDouble() /
            Duration.between(startAt, endAt).toMillis().toDouble()
        assertEquals(SisyphusPose.WALK, moment.pose)
        assertEquals(expected, moment.progress, 1e-9)
        assertEquals(4 * 60 * 60 * 1000L, Duration.between(startAt, endAt).toMillis())
        assertTrue(Duration.between(startAt, now).toHours() >= 2L)
    }

    @Test
    fun `overnight window spanning spring forward still measures real elapsed time`() {
        val zone = newYork
        val overnightStart = LocalTime.of(22, 0)
        val overnightEnd = LocalTime.of(4, 0)
        val startAt = SisyphusDay.atLocal(LocalDate.of(2026, 3, 7), overnightStart, zone).toInstant()
        val endAt = SisyphusDay.atLocal(LocalDate.of(2026, 3, 8), overnightEnd, zone).toInstant()
        val now = SisyphusDay.atLocal(LocalDate.of(2026, 3, 8), LocalTime.of(3, 30), zone).toInstant()

        val moment = SisyphusDay.moment(now, zone, overnightStart, overnightEnd)
        val expected = Duration.between(startAt, now).toMillis().toDouble() /
            Duration.between(startAt, endAt).toMillis().toDouble()
        assertEquals(SisyphusPose.WALK, moment.pose)
        assertEquals(expected, moment.progress, 1e-9)
        assertEquals(5 * 60 * 60 * 1000L, Duration.between(startAt, endAt).toMillis())
    }

    private fun instant(value: String): Instant = Instant.parse(value)
}
