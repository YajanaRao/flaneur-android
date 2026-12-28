package com.yajanarao.flaneur.data

import android.content.Context
import android.content.SharedPreferences
import com.yajanarao.flaneur.core.FlaneurTheme

/**
 * Lightweight [SharedPreferences] store for Flaneur's pinned anchors,
 * quick-action shortcut slot, selected theme, and recent URLs.
 */
class PrefsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("flaneur_prefs", Context.MODE_PRIVATE)

    fun getTheme(): FlaneurTheme =
        FlaneurTheme.fromId(prefs.getString(KEY_THEME, FlaneurTheme.OBSIDIAN.id))

    fun setTheme(theme: FlaneurTheme) {
        prefs.edit().putString(KEY_THEME, theme.id).apply()
    }

    fun hasSavedPinnedPackages(): Boolean = prefs.contains(KEY_PINNED_PACKAGES)

    fun getPinnedPackages(): List<String> {
        val raw = prefs.getString(KEY_PINNED_PACKAGES, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return raw.split(SEP).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun setPinnedPackages(packages: List<String>) {
        val cleaned = packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit().putString(KEY_PINNED_PACKAGES, cleaned.joinToString(SEP)).apply()
    }

    /**
     * Resolves sensible first-run pinned anchors (up to 5) from installed apps,
     * preserving the exact fixed order once initialized.
     */
    fun getOrInitPinnedPackages(installedApps: List<InstalledApp>): List<String> {
        if (hasSavedPinnedPackages()) {
            val installedSet = installedApps.map { it.packageName }.toSet()
            return getPinnedPackages().filter { it in installedSet }
        }
        if (installedApps.isEmpty()) return emptyList()

        val selected = LinkedHashSet<String>()
        for (rule in DEFAULT_ANCHOR_RULES) {
            if (selected.size >= MAX_DEFAULT_ANCHORS) break
            val match = installedApps.firstOrNull { app ->
                app.packageName !in selected && rule(app)
            }
            if (match != null) {
                selected.add(match.packageName)
            }
        }
        // On minimal emulators where fewer than 5 preferred apps exist, fill gracefully.
        if (selected.size < MAX_DEFAULT_ANCHORS) {
            for (app in installedApps) {
                if (selected.size >= MAX_DEFAULT_ANCHORS) break
                selected.add(app.packageName)
            }
        }
        val list = selected.toList()
        setPinnedPackages(list)
        return list
    }

    fun getPinnedQuickShortcut(): PinnedQuickShortcut? {
        val pkg = prefs.getString(KEY_QUICK_PKG, null)?.takeIf { it.isNotBlank() } ?: return null
        val id = prefs.getString(KEY_QUICK_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val label = prefs.getString(KEY_QUICK_LABEL, null)?.takeIf { it.isNotBlank() } ?: id
        return PinnedQuickShortcut(packageName = pkg, shortcutId = id, label = label)
    }

    fun setPinnedQuickShortcut(shortcut: PinnedQuickShortcut?) {
        prefs.edit().apply {
            if (shortcut == null) {
                remove(KEY_QUICK_PKG)
                remove(KEY_QUICK_ID)
                remove(KEY_QUICK_LABEL)
            } else {
                putString(KEY_QUICK_PKG, shortcut.packageName)
                putString(KEY_QUICK_ID, shortcut.shortcutId)
                putString(KEY_QUICK_LABEL, shortcut.label)
            }
        }.apply()
    }

    fun getRecentUrls(): List<RecentUrlEntry> {
        val raw = prefs.getString(KEY_RECENT_URLS, null)
        if (raw.isNullOrBlank()) return STARTER_URLS
        val parsed = raw.split('\n').mapNotNull { line ->
            val parts = line.split('\t', limit = 2)
            val url = parts.getOrNull(0)?.trim().orEmpty()
            if (url.isEmpty()) null else RecentUrlEntry(url = url, title = parts.getOrNull(1)?.trim().orEmpty())
        }
        return if (parsed.isEmpty()) STARTER_URLS else parsed
    }

    fun recordRecentUrl(url: String, title: String = "") {
        val normalized = url.trim()
        if (normalized.isEmpty()) return
        val existing = getRecentUrls().filterNot { it.url.equals(normalized, ignoreCase = true) }
        val updated = (listOf(RecentUrlEntry(normalized, title.ifBlank { normalized })) + existing)
            .take(25)
        val encoded = updated.joinToString("\n") { "${it.url}\t${it.title}" }
        prefs.edit().putString(KEY_RECENT_URLS, encoded).apply()
    }

    companion object {
        private const val KEY_THEME = "theme"
        private const val KEY_PINNED_PACKAGES = "pinned_packages"
        private const val KEY_QUICK_PKG = "quick_shortcut_pkg"
        private const val KEY_QUICK_ID = "quick_shortcut_id"
        private const val KEY_QUICK_LABEL = "quick_shortcut_label"
        private const val KEY_RECENT_URLS = "recent_urls"
        private const val SEP = "|"
        private const val MAX_DEFAULT_ANCHORS = 5

        private val DEFAULT_ANCHOR_RULES: List<(InstalledApp) -> Boolean> = listOf(
            // WhatsApp
            { app ->
                app.packageName == "com.whatsapp" ||
                    app.packageName == "com.whatsapp.w4b" ||
                    app.label.equals("WhatsApp", ignoreCase = true)
            },
            // Slack
            { app ->
                app.packageName == "com.Slack" ||
                    app.label.equals("Slack", ignoreCase = true)
            },
            // Chrome
            { app ->
                app.packageName == "com.android.chrome" ||
                    app.label.equals("Chrome", ignoreCase = true)
            },
            // CRED
            { app ->
                app.packageName == "com.dreamplug.androidapp" ||
                    app.label.equals("CRED", ignoreCase = true)
            },
            // Camera
            { app ->
                app.label.equals("Camera", ignoreCase = true) ||
                    app.packageName.contains("camera", ignoreCase = true)
            },
            // Phone
            { app ->
                app.label.equals("Phone", ignoreCase = true) ||
                    app.packageName.contains("dialer", ignoreCase = true)
            },
            // Messages
            { app ->
                app.label.equals("Messages", ignoreCase = true) ||
                    app.packageName.contains("messaging", ignoreCase = true)
            },
        )

        private val STARTER_URLS = listOf(
            RecentUrlEntry("https://github.com", "GitHub"),
            RecentUrlEntry("https://chatgpt.com", "ChatGPT"),
            RecentUrlEntry("https://claude.ai", "Claude"),
        )
    }
}
