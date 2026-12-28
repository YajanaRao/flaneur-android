package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    @Test
    fun `all four built-in themes expose exact palette flags and hex tokens`() {
        assertEquals(4, FlaneurTheme.entries.size)

        val obsidian = FlaneurTheme.OBSIDIAN.palette
        assertEquals(0xFF0A0B0DL, obsidian.bg)
        assertEquals(0xFF6EE7B7L, obsidian.accent)
        assertTrue(obsidian.isDark)
        assertFalse(obsidian.monoIcons)

        val mono = FlaneurTheme.MONOCHROME.palette
        assertEquals(0xFF0C0C0DL, mono.bg)
        assertEquals(0xFFFF4D4DL, mono.accent)
        assertTrue(mono.isDark)
        assertTrue(mono.monoIcons)

        val paper = FlaneurTheme.PAPER.palette
        assertEquals(0xFFF6F5F0L, paper.bg)
        assertEquals(0xFFFFFFFFL, paper.surfaceSolid)
        assertFalse(paper.isDark)
        assertFalse(paper.monoIcons)

        val forest = FlaneurTheme.FOREST.palette
        assertEquals(0xFF131A16L, forest.bg)
        assertEquals(0xFF9DC2A0L, forest.accent)
        assertTrue(forest.isDark)
        assertTrue(forest.monoIcons)
    }

    @Test
    fun `fromId resolves known themes and falls back to Obsidian`() {
        assertEquals(FlaneurTheme.OBSIDIAN, FlaneurTheme.fromId("obsidian"))
        assertEquals(FlaneurTheme.MONOCHROME, FlaneurTheme.fromId("monochrome"))
        assertEquals(FlaneurTheme.PAPER, FlaneurTheme.fromId("paper"))
        assertEquals(FlaneurTheme.FOREST, FlaneurTheme.fromId("forest"))
        assertEquals(FlaneurTheme.OBSIDIAN, FlaneurTheme.fromId(null))
        assertEquals(FlaneurTheme.OBSIDIAN, FlaneurTheme.fromId("unknown"))
    }
}
