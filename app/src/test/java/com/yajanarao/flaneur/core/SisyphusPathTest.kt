package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Test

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
}
