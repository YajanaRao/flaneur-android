package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2

class SisyphusPathTest {

    private val path = SisyphusPath.parse(
        points = listOf(0.0 to 1.0, 0.5 to 0.5, 1.0 to 0.0),
        anchor = 0.5 to 0.9,
        frameScale = 0.2,
    )

    @Test
    fun `interpolates along arc length from bottom to summit`() {
        val start = path.interpolate(0.0)
        assertEquals(0.0, start.x, 1e-9)
        assertEquals(1.0, start.y, 1e-9)

        val end = path.interpolate(1.0)
        assertEquals(1.0, end.x, 1e-9)
        assertEquals(0.0, end.y, 1e-9)

        val mid = path.interpolate(0.5)
        assertEquals(0.5, mid.x, 1e-6)
        assertEquals(0.5, mid.y, 1e-6)
    }

    @Test
    fun `places the frame so the anchor sits on the path`() {
        val placed = path.placeFrame(progress = 0.0, screenWidth = 1000f, screenHeight = 2000f)
        assertEquals(200f, placed.size, 0.01f)
        assertEquals(-100f, placed.left, 0.01f)
        assertEquals(2000f - 180f, placed.top, 0.01f)
    }

    @Test
    fun `slope angle uses screen pixels rather than normalized units`() {
        val angle = path.slopeAngleDegrees(progress = 0.25, surfaceWidth = 1000.0, surfaceHeight = 2000.0)
        val expected = Math.toDegrees(atan2(-1000.0, 500.0))
        assertEquals(expected, angle, 1e-6)
        val square = path.slopeAngleDegrees(progress = 0.25, surfaceWidth = 1000.0, surfaceHeight = 1000.0)
        assertEquals(-45.0, square, 1e-6)
        assertTrue(abs(angle) > abs(square))
    }

    @Test
    fun `slope angle eases across a segment join`() {
        val bent = SisyphusPath.parse(
            points = listOf(0.0 to 1.0, 0.5 to 0.5, 1.0 to 0.5),
            anchor = 0.5 to 0.9,
            frameScale = 0.2,
        )
        val width = 1000.0
        val height = 1000.0
        val firstLen = kotlin.math.hypot(0.5, 0.5)
        val secondLen = 0.5
        val joinProgress = firstLen / (firstLen + secondLen)
        val first = bent.slopeAngleDegrees(0.0, width, height)
        val join = bent.slopeAngleDegrees(joinProgress, width, height)
        val last = bent.slopeAngleDegrees(1.0, width, height)
        val before = bent.slopeAngleDegrees(joinProgress - 0.01, width, height)
        val after = bent.slopeAngleDegrees(joinProgress + 0.01, width, height)
        assertEquals(-45.0, first, 1e-6)
        assertEquals(0.0, last, 1e-6)
        assertEquals(-22.5, join, 1e-6)
        assertTrue(abs(after - before) < 3.0)
        assertTrue(join in last..first || join in first..last)
    }

    @Test
    fun `final hill path slopes stay within the expected climb range`() {
        val hill = SisyphusPath.parse(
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
        val width = 1080.0
        val height = 2400.0
        val climb = (2..16).map { hill.slopeAngleDegrees(it / 20.0, width, height) }
        assertTrue(climb.all { it < -20.0 && it > -52.0 })
        assertEquals(0.0, hill.slopeAngleDegrees(1.0, width, height), 0.2)
        val eased = (0..17).map { hill.slopeAngleDegrees(it / 20.0, width, height) }
        for (i in 1 until eased.size) {
            assertTrue(abs(eased[i] - eased[i - 1]) < 8.0)
        }
    }
}
