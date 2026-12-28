package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchTest {
    private data class DummyItem(val title: String, val subtitle: String = "")

    private fun rankItems(query: String, items: List<DummyItem>): List<Ranking<DummyItem>> =
        Match.rank(
            query = query,
            items = items,
            fieldsOf = {
                buildList {
                    add(SearchField(FieldRole.TITLE, it.title))
                    if (it.subtitle.isNotEmpty()) {
                        add(SearchField(FieldRole.SUBTITLE, it.subtitle))
                    }
                }
            },
        )

    @Test
    fun `prefix match beats scattered title subsequence`() {
        val items = listOf(
            DummyItem("Cash Handler Assistant Tool"),
            DummyItem("ChatGPT"),
        )
        val ranked = rankItems("chat", items)
        assertEquals(2, ranked.size)
        assertEquals("ChatGPT", ranked[0].item.title)
        assertEquals(listOf(Mark(0, 4)), ranked[0].titleMarks)
        assertTrue(ranked[0].score > ranked[1].score)
    }

    @Test
    fun `contiguous word boundary preferred over earlier scattered letters`() {
        val items = listOf(DummyItem("c-h-a-t.chatgpt.site"))
        val ranked = rankItems("chat", items)
        assertEquals(1, ranked.size)
        // Contiguous `chat` after `.` at index 8 must be highlighted instead of scattered `c-h-a-t`
        assertEquals(listOf(Mark(8, 4)), ranked[0].titleMarks)
    }

    @Test
    fun `prefix beats boundary beats mid-word beats scattered`() {
        val items = listOf(
            DummyItem("xsxcxaxn"),          // scattered non-boundary subsequence
            DummyItem("autoscan"),          // mid-word contiguous
            DummyItem("CRED Scan QR"),      // word-boundary contiguous
            DummyItem("Scanner"),           // prefix contiguous
        )
        val ranked = rankItems("scan", items)
        assertEquals(
            listOf("Scanner", "CRED Scan QR", "autoscan", "xsxcxaxn"),
            ranked.map { it.item.title },
        )
        assertEquals(listOf(Mark(0, 4)), ranked[0].titleMarks)
        assertEquals(listOf(Mark(5, 4)), ranked[1].titleMarks)
        assertEquals(listOf(Mark(4, 4)), ranked[2].titleMarks)
    }

    @Test
    fun `acronym camelCase boundaries beat non-boundary subsequence`() {
        val ranked = rankItems("gp", listOf(DummyItem("Gaping"), DummyItem("GooglePay")))
        assertEquals("GooglePay", ranked[0].item.title)
        assertEquals(listOf(Mark(0, 1), Mark(6, 1)), ranked[0].titleMarks)
        assertTrue(ranked[0].score > ranked[1].score)
    }

    @Test
    fun `camelCase word boundary gets boundary bonus`() {
        val camel = Match.scoreText("pay", "GooglePay")
        val mid = Match.scoreText("pay", "googlepay")
        assertNotNull(camel)
        assertNotNull(mid)
        assertTrue(camel!!.first > mid!!.first)
        assertEquals(listOf(Mark(6, 3)), camel.second)
    }

    @Test
    fun `multi-term query matches across title and subtitle`() {
        val items = listOf(
            DummyItem("Priya Sharma", "Engineering · Slack"),
            DummyItem("Priya Nair", "Design · WhatsApp"),
            DummyItem("Arjun Sharma", "WhatsApp"),
        )
        val ranked = rankItems("priya slack", items)
        assertEquals(1, ranked.size)
        assertEquals("Priya Sharma", ranked[0].item.title)
        assertEquals(listOf(Mark(0, 5)), ranked[0].titleMarks)
        assertEquals(listOf(Mark(14, 5)), ranked[0].subtitleMarks)
    }

    @Test
    fun `quoted phrase keeps spaces together and ranks contiguous phrase first`() {
        assertEquals(listOf("new tab", "chrome"), Match.split("\"new tab\" chrome"))
        val items = listOf(
            DummyItem("New Incognito Tab"),
            DummyItem("New Tab Incognito"),
        )
        val ranked = rankItems("\"new tab\"", items)
        assertEquals("New Tab Incognito", ranked[0].item.title)
        assertEquals(listOf(Mark(0, 7)), ranked[0].titleMarks)
        assertTrue(ranked[0].score > ranked[1].score)
    }

    @Test
    fun `empty query returns original order without marks`() {
        val items = listOf(DummyItem("WhatsApp"), DummyItem("Slack"), DummyItem("Chrome"))
        val ranked = rankItems("   ", items)
        assertEquals(items, ranked.map { it.item })
        assertTrue(ranked.all { it.titleMarks.isEmpty() && it.subtitleMarks.isEmpty() })
    }

    @Test
    fun `diacritics are folded cleanly`() {
        val hit = Match.scoreText("cafe", "Café Notes")
        assertNotNull(hit)
        assertEquals(listOf(Mark(0, 4)), hit!!.second)
    }

    @Test
    fun `non-matching query returns null`() {
        assertNull(Match.scoreText("xyz", "WhatsApp"))
    }
}
