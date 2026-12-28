package com.yajanarao.flaneur.core

import java.net.URI

/**
 * Conservative URL detection ported from macOS Flaneur's URLIntent.swift.
 * Returns a normalized URL string when the query is unambiguously a web/network address,
 * and `null` for ordinary searches.
 */
object UrlIntent {
    private val secureTLDs: Set<String> = setOf(
        "com", "net", "org", "dev", "app", "io", "co", "ai", "sh", "me", "info",
        "xyz", "cloud", "tech", "site", "online", "store", "gg", "so", "to", "fm",
    )

    private val localTLDs: Set<String> = setOf(
        "test", "local", "lan", "internal", "home", "corp",
    )

    private val schemeRegex = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*://""")
    private val labelRegex = Regex("""^[a-z0-9]([a-z0-9-]*[a-z0-9])?$""", RegexOption.IGNORE_CASE)

    fun parse(query: String): String? {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        if (trimmed.startsWith("/") || trimmed.startsWith("~")) return null

        if (schemeRegex.containsMatchIn(trimmed)) {
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val host = uri.host
            if (host.isNullOrBlank()) return null
            return trimmed
        }

        val authorityEnd = trimmed.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val authority = if (authorityEnd >= 0) trimmed.substring(0, authorityEnd) else trimmed
        if (authority.isEmpty() || authority.contains("@")) return null

        val colonIndex = authority.indexOf(':')
        val host: String
        if (colonIndex >= 0) {
            if (authority.indexOf(':', colonIndex + 1) >= 0) return null
            host = authority.substring(0, colonIndex).lowercase()
            val portStr = authority.substring(colonIndex + 1)
            val port = portStr.toIntOrNull() ?: return null
            if (port !in 1..65535) return null
        } else {
            host = authority.lowercase()
        }

        if (host == "localhost" || host.endsWith(".localhost") || isIPv4(host)) {
            return validUriOrNull("http://$trimmed")
        }

        if (!isDomain(host)) return null
        val tld = host.substringAfterLast('.')
        val scheme = if (tld in localTLDs) "http" else "https"
        return validUriOrNull("$scheme://$trimmed")
    }

    private fun validUriOrNull(candidate: String): String? {
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        return if (uri.host.isNullOrBlank()) null else candidate
    }

    private fun isIPv4(host: String): Boolean {
        val octets = host.split('.')
        if (octets.size != 4) return false
        return octets.all { octet ->
            octet.isNotEmpty() &&
                octet.length <= 3 &&
                octet.all { it.isDigit() } &&
                (octet.toIntOrNull()?.let { it in 0..255 } == true)
        }
    }

    private fun isDomain(host: String): Boolean {
        val labels = host.split('.')
        if (labels.size < 2) return false
        if (!labels.all { labelRegex.matches(it) }) return false
        val tld = labels.last().lowercase()
        if (tld.any { it.isDigit() }) return false
        return tld in secureTLDs || tld in localTLDs || tld.length == 2
    }
}
