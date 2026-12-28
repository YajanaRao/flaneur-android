package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlIntentAndGhostTest {

    @Test
    fun `UrlIntent parses localhost, domains, explicit schemes, and IPv4`() {
        assertEquals("http://localhost:3000", UrlIntent.parse("localhost:3000"))
        assertEquals("http://api.localhost:8080/health", UrlIntent.parse("api.localhost:8080/health"))
        assertEquals("https://github.com", UrlIntent.parse("github.com"))
        assertEquals("https://github.com/yajanarao/flaneur", UrlIntent.parse("github.com/yajanarao/flaneur"))
        assertEquals("https://example.org/docs", UrlIntent.parse("https://example.org/docs"))
        assertEquals("http://192.168.1.1:8080", UrlIntent.parse("192.168.1.1:8080"))
        assertEquals("http://myservice.local", UrlIntent.parse("myservice.local"))
        assertEquals("https://google.co.in", UrlIntent.parse("google.co.in"))
    }

    @Test
    fun `UrlIntent rejects ordinary searches and non-URLs`() {
        assertNull(UrlIntent.parse(""))
        assertNull(UrlIntent.parse("github"))
        assertNull(UrlIntent.parse("hello world"))
        assertNull(UrlIntent.parse("priya"))
        assertNull(UrlIntent.parse("/etc/hosts"))
        assertNull(UrlIntent.parse("~/notes"))
        assertNull(UrlIntent.parse("user@github.com"))
        assertNull(UrlIntent.parse("localhost:99999"))
        assertNull(UrlIntent.parse("foo.notatld"))
    }

    @Test
    fun `GhostText projects untyped URL suffix and strips scheme, www, and bare trailing slash`() {
        val chat = GhostText.completion("chat", "https://chatgpt.com/c/6b325f5d")
        assertNotNull(chat)
        assertEquals("gpt.com/c/6b325f5d", chat!!.suffix)
        assertEquals("chatgpt.com/c/6b325f5d", chat.full)

        val git = GhostText.completion("git", "https://www.github.com/")
        assertNotNull(git)
        assertEquals("hub.com", git!!.suffix)
        assertEquals("github.com", git.full)

        // Preserves typed casing in full while matching case-insensitively
        val upper = GhostText.completion("Git", "https://github.com/yajanarao")
        assertNotNull(upper)
        assertEquals("hub.com/yajanarao", upper!!.suffix)
        assertEquals("Github.com/yajanarao", upper.full)
    }

    @Test
    fun `GhostText enforces minimum length, no whitespace, and non-empty suffix`() {
        assertNull(GhostText.completion("c", "https://chatgpt.com"))
        assertNull(GhostText.completion("chat gpt", "https://chatgpt.com"))
        assertNull(GhostText.completion("github.com", "https://github.com/"))
        assertNull(GhostText.completion("gpt", "https://chatgpt.com"))

        assertTrue(GhostText.matchesUrlPrefix("github.com", "https://github.com/"))
        assertTrue(GhostText.matchesUrlPrefix("git", "https://www.github.com"))
        assertFalse(GhostText.matchesUrlPrefix("g", "https://github.com"))
        assertFalse(GhostText.matchesUrlPrefix("hub", "https://github.com"))
    }
}
