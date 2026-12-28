package com.yajanarao.flaneur.core

import java.net.URI

data class GhostCompletion(
    val suffix: String,
    val full: String,
)

/**
 * Projects the untyped URL tail of the selected `#1` item back into the search input.
 * Strict invariant: minimum 2 chars, no whitespace, and strictly mirrors `#1`.
 */
object GhostText {
    private const val MINIMUM_QUERY_LENGTH = 2

    fun completion(query: String, urlString: String?): GhostCompletion? {
        if (urlString.isNullOrEmpty() || !isEligible(query)) return null
        for (candidate in urlCandidates(urlString)) {
            if (!candidate.startsWith(query, ignoreCase = true)) continue
            val suffix = candidate.substring(query.length)
            if (suffix.isNotEmpty()) {
                return GhostCompletion(suffix = suffix, full = query + suffix)
            }
        }
        return null
    }

    fun matchesUrlPrefix(query: String, urlString: String?): Boolean {
        if (urlString.isNullOrEmpty() || !isEligible(query)) return false
        return urlCandidates(urlString).any { candidate ->
            candidate.startsWith(query, ignoreCase = true)
        }
    }

    fun urlCandidates(urlString: String): List<String> {
        val trimmed = stripBareTrailingSlash(urlString.trim())
        if (trimmed.isEmpty()) return emptyList()
        val forms = ArrayList<String>(3)
        fun appendUnique(value: String) {
            if (value.isNotEmpty() && value !in forms) {
                forms.add(value)
            }
        }

        val lower = trimmed.lowercase()
        val withoutScheme = when {
            lower.startsWith("https://") -> trimmed.substring("https://".length)
            lower.startsWith("http://") -> trimmed.substring("http://".length)
            else -> trimmed
        }

        appendUnique(trimmed)
        appendUnique(withoutScheme)
        if (withoutScheme.lowercase().startsWith("www.")) {
            appendUnique(withoutScheme.substring("www.".length))
        }
        return forms
    }

    private fun isEligible(query: String): Boolean =
        query.length >= MINIMUM_QUERY_LENGTH && query.none { it.isWhitespace() }

    private fun stripBareTrailingSlash(urlString: String): String {
        if (!urlString.endsWith("/")) return urlString
        val uri = runCatching { URI(urlString) }.getOrNull() ?: return urlString
        return if (uri.rawPath == "/" && uri.rawQuery == null && uri.rawFragment == null) {
            urlString.dropLast(1)
        } else {
            urlString
        }
    }
}
