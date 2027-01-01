package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

class SisyphusFallTest {

    private val path = SisyphusPath.parse(
        points = listOf(
            0.07 to 0.922,
            0.15 to 0.908,
            0.23 to 0.888,
            0.31 to 0.862,
            0.39 to 0.83,
            0.47 to 0.793,
            0.55 to 0.754,
            0.615 to 0.72,
            0.665 to 0.694,
            0.705 to 0.672,
            0.735 to 0.657,
            0.76 to 0.6495,
            0.785 to 0.6475,
            0.815 to 0.6475,
        ),
        anchor = 0.3125 to 0.8906,
        frameScale = 0.3,
    )
    private val width = 1080.0
    private val height = 1920.0

    @Test
    fun `phase boundaries follow the day-end sequence`() {
        assertEquals(SisyphusFallPhase.REST, frame(0).phase)
        assertEquals(SisyphusFallPhase.REST, frame(1_049).phase)
        assertTrue(frame(0).usesBakedRest)
        assertEquals(SisyphusFallSprite.REST, frame(500).figureSprite)

        assertEquals(SisyphusFallPhase.SLIP, frame(1_050).phase)
        assertEquals(SisyphusFallSprite.SLIP_00, frame(1_050).figureSprite)
        assertEquals(SisyphusFallSprite.SLIP_01, frame(1_270).figureSprite)
        assertEquals(SisyphusFallSprite.SLIP_02, frame(1_490).figureSprite)
        assertEquals(SisyphusFallPhase.SLIP, frame(1_699).phase)

        assertEquals(SisyphusFallPhase.WALK_DOWN, frame(1_700).phase)
        assertTrue(frame(1_700).figureMirrored)
        assertEquals(SisyphusFallPhase.WALK_DOWN, frame(3_549).phase)

        assertEquals(SisyphusFallPhase.LOOK_BACK, frame(3_550).phase)
        assertEquals(SisyphusFallSprite.SLIP_01, frame(3_550).figureSprite)
        assertTrue(frame(3_550).figureMirrored)
        assertEquals(SisyphusFallSprite.SLIP_02, frame(3_950).figureSprite)

        assertEquals(SisyphusFallSprite.SLEEP_EMPTY, frame(4_300).figureSprite)
        assertEquals(SisyphusFallPhase.BOUNCE, frame(4_350).phase)
        assertEquals(SisyphusFallPhase.SETTLED, frame(4_950).phase)
        assertEquals(SisyphusFallSprite.SLEEP_EMPTY, frame(4_950).figureSprite)
    }

    @Test
    fun `boulder roll eases in with the quadratic formula`() {
        assertEquals(0.0, SisyphusFall.rollProgress(0.0), 0.0)
        assertEquals(1.0, SisyphusFall.rollProgress(1.0), 0.0)
        assertEquals(0.12 * 0.25 + 0.88 * 0.25 * 0.25, SisyphusFall.rollProgress(0.25), 1e-12)
        assertEquals(0.12 * 0.5 + 0.88 * 0.5 * 0.5, SisyphusFall.rollProgress(0.5), 1e-12)
        assertEquals(0.12 * 0.75 + 0.88 * 0.75 * 0.75, SisyphusFall.rollProgress(0.75), 1e-12)

        val pathLength = path.lengthPx(width, height)
        val mid = frame(1_750 + 1_300)
        val expected = SisyphusFall.rollProgress(0.5) * pathLength
        assertEquals(expected, mid.boulderTravelledPx, 1e-6)
        assertTrue(frame(1_750).boulderTravelledPx < frame(3_000).boulderTravelledPx)
        assertTrue(frame(3_000).boulderTravelledPx < frame(4_350).boulderTravelledPx)
    }

    @Test
    fun `boulder rotation equals distance travelled over radius`() {
        val radius = SisyphusFall.screenRadius(path.frameScale, width)
        val rolling = frame(3_000)
        assertEquals(rolling.boulderTravelledPx / radius, -rolling.boulderRollRadians, 1e-9)
        assertEquals(
            SisyphusFall.rollRadians(rolling.boulderTravelledPx, radius),
            rolling.boulderRollRadians,
            0.0,
        )
        val settled = frame(4_950)
        assertEquals(settled.boulderTravelledPx / radius, -settled.boulderRollRadians, 1e-9)
    }

    @Test
    fun `settled boulder sits one offset past the path start`() {
        val settle = SisyphusFall.settleOffsetPx(path.frameScale, width)
        val settled = SisyphusFall.settled(path, width, height)
        assertEquals(settle, settled.boulderDistanceFromStartPx, 1e-9)
        assertEquals(0.0, settled.figureProgress, 0.0)

        val start = path.pointAtDistanceFromStartPx(0.0, width, height)
        val parked = path.pointAtDistanceFromStartPx(settle, width, height)
        assertTrue(parked.x > start.x)
        assertTrue(path.progressAtDistanceFromStartPx(settle, width, height) > 0.0)
    }

    @Test
    fun `play-once state survives visibility changes and resets at day start`() {
        val utc = ZoneId.of("UTC")
        val start = LocalTime.of(6, 0)
        val end = LocalTime.of(23, 0)
        val night = Instant.parse("2026-06-15T23:10:00Z")
        val bounds = SisyphusDay.nightBounds(night, utc, start, end)!!.let { it.first.toEpochMilli() to it.second.toEpochMilli() }

        var memory = SisyphusFallMemory()
        assertEquals(
            SisyphusNightAction.PLAY_FALL,
            SisyphusFallPlayback.action(visible = true, nightBounds = bounds, memory = memory, fallPlaying = false),
        )

        memory = SisyphusFallPlayback.markPlayed(bounds)
        assertEquals(
            SisyphusNightAction.SETTLED_SLEEP,
            SisyphusFallPlayback.action(visible = false, nightBounds = bounds, memory = memory, fallPlaying = false),
        )
        assertEquals(
            SisyphusNightAction.SETTLED_SLEEP,
            SisyphusFallPlayback.action(visible = true, nightBounds = bounds, memory = memory, fallPlaying = false),
        )

        val laterNight = Instant.parse("2026-06-16T05:30:00Z")
        val laterBounds = SisyphusDay.nightBounds(laterNight, utc, start, end)!!.let {
            it.first.toEpochMilli() to it.second.toEpochMilli()
        }
        assertEquals(bounds.first, laterBounds.first)
        memory = SisyphusFallPlayback.resetIfDayStarted(laterNight.toEpochMilli(), laterBounds, memory)
        assertEquals(bounds.first, memory.playedEndEpochMs)
        assertEquals(
            SisyphusNightAction.SETTLED_SLEEP,
            SisyphusFallPlayback.action(visible = true, nightBounds = laterBounds, memory = memory, fallPlaying = false),
        )

        val morning = Instant.parse("2026-06-16T06:00:00Z")
        val morningNight = SisyphusDay.nightBounds(morning, utc, start, end)
        assertEquals(null, morningNight)
        val morningBounds = morningNight?.let { it.first.toEpochMilli() to it.second.toEpochMilli() }
        memory = SisyphusFallPlayback.resetIfDayStarted(morning.toEpochMilli(), morningBounds, memory)
        assertEquals(null, memory.playedEndEpochMs)
        assertEquals(
            SisyphusNightAction.CLIMB,
            SisyphusFallPlayback.action(visible = true, nightBounds = morningBounds, memory = memory, fallPlaying = false),
        )

        val nextNight = Instant.parse("2026-06-16T23:00:00Z")
        val nextBounds = SisyphusDay.nightBounds(nextNight, utc, start, end)!!.let {
            it.first.toEpochMilli() to it.second.toEpochMilli()
        }
        memory = SisyphusFallPlayback.resetIfDayStarted(nextNight.toEpochMilli(), nextBounds, memory)
        assertEquals(
            SisyphusNightAction.PLAY_FALL,
            SisyphusFallPlayback.action(visible = true, nightBounds = nextBounds, memory = memory, fallPlaying = false),
        )
    }

    @Test
    fun `unplayed night waits at rest while hidden and plays when first shown`() {
        val bounds = 1000L to 2000L
        val memory = SisyphusFallMemory()
        assertEquals(
            SisyphusNightAction.REST_AT_SUMMIT,
            SisyphusFallPlayback.action(visible = false, nightBounds = bounds, memory = memory, fallPlaying = false),
        )
        assertEquals(
            SisyphusNightAction.PLAY_FALL,
            SisyphusFallPlayback.action(visible = true, nightBounds = bounds, memory = memory, fallPlaying = false),
        )
        assertFalse(frame(0).boulderVisible)
        assertTrue(frame(1_050).boulderVisible)
    }

    private fun frame(elapsedMs: Long): SisyphusFallFrame =
        SisyphusFall.frame(elapsedMs, path, width, height)
}
