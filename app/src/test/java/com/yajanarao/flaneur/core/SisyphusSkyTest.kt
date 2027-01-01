package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SisyphusSkyTest {

    @Test
    fun `dawn dusk and night stops stay unchanged`() {
        assertEquals(0xFF1B2A4A.toInt(), SisyphusSky.DawnTop)
        assertEquals(0xFFE8A87C.toInt(), SisyphusSky.DawnHorizon)
        assertEquals(0xFF3D2A4A.toInt(), SisyphusSky.DuskTop)
        assertEquals(0xFFE07A4C.toInt(), SisyphusSky.DuskHorizon)
        assertEquals(0xFF07080A.toInt(), SisyphusSky.NightTop)
        assertEquals(0xFF171A21.toInt(), SisyphusSky.NightHorizon)

        assertEquals(SisyphusSky.Dawn, SisyphusSky.colors(SisyphusMoment(0.0, SisyphusPose.SLEEP)))
        assertEquals(SisyphusSky.Dawn, SisyphusSky.colors(SisyphusMoment(0.0, SisyphusPose.WALK)))
        assertEquals(SisyphusSky.Night, SisyphusSky.colors(SisyphusMoment(1.0, SisyphusPose.REST)))
        assertEquals(SisyphusSky.Night, SisyphusSky.colors(SisyphusMoment(0.90, SisyphusPose.WALK)))
    }

    @Test
    fun `midday sky is near white at the horizon and very pale blue at the top`() {
        val noon = SisyphusSky.colors(SisyphusMoment(6.0 / 17.0, SisyphusPose.WALK))
        assertEquals(SisyphusSky.Day, noon)

        val horizon = channels(noon.horizon)
        assertTrue(horizon.all { it >= 240 })

        val top = channels(noon.top)
        assertTrue(top[2] > top[0] && top[2] > top[1])
        assertTrue(top.all { it >= 200 })
        assertTrue(top[2] - top[0] <= 40)
    }

    @Test
    fun `midday silhouettes keep at least 4 5 to 1 contrast in every theme`() {
        val noon = SisyphusSky.colors(SisyphusMoment(6.0 / 17.0, SisyphusPose.WALK))
        for (theme in FlaneurTheme.entries) {
            val ink = SisyphusSky.silhouette(theme, noon)
            assertTrue(SisyphusSky.contrastRatio(ink, noon.top) >= 4.5)
            assertTrue(SisyphusSky.contrastRatio(ink, noon.horizon) >= 4.5)
            val channels = channels(ink)
            assertTrue(channels.all { it < 50 })
        }
    }

    @Test
    fun `afternoon still holds the light daytime sky`() {
        val afternoon = SisyphusSky.colors(SisyphusMoment(9.0 / 17.0, SisyphusPose.WALK))
        assertEquals(SisyphusSky.Day, afternoon)
    }

    private fun channels(color: Int): IntArray = intArrayOf(
        color shr 16 and 0xFF,
        color shr 8 and 0xFF,
        color and 0xFF,
    )
}
