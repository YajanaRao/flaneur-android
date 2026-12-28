package com.yajanarao.flaneur.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Enumerates installed launchable activities and Android App Shortcuts via [LauncherApps],
 * caches icons in memory, and refreshes live when packages or shortcuts change.
 */
class AppRepository(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val launcherApps: LauncherApps =
        context.getSystemService(LauncherApps::class.java)
    private val myUser: UserHandle = Process.myUserHandle()
    private val selfPackage: String = context.packageName

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val shortcutIconCache = ConcurrentHashMap<String, ImageBitmap>()

    private val _apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps: StateFlow<List<InstalledApp>> = _apps.asStateFlow()

    private val iconSizePx: Int =
        (48 * context.resources.displayMetrics.density).toInt().coerceIn(72, 192)
    private val shortcutIconSizePx: Int =
        (32 * context.resources.displayMetrics.density).toInt().coerceIn(48, 128)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            invalidatePackageIcons(packageName)
            refreshAsync()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            refreshAsync()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            invalidatePackageIcons(packageName)
            refreshAsync()
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) {
            packageNames.forEach(::invalidatePackageIcons)
            refreshAsync()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) {
            packageNames.forEach(::invalidatePackageIcons)
            refreshAsync()
        }

        override fun onShortcutsChanged(
            packageName: String,
            shortcuts: MutableList<ShortcutInfo>,
            user: UserHandle,
        ) {
            shortcutIconCache.keys.removeAll { it.startsWith("$packageName/") }
            refreshAsync()
        }
    }

    init {
        runCatching { launcherApps.registerCallback(callback) }
    }

    fun unregister() {
        runCatching { launcherApps.unregisterCallback(callback) }
    }

    fun refreshAsync() {
        scope.launch {
            refresh()
        }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val activities = runCatching {
            launcherApps.getActivityList(null, myUser)
        }.getOrDefault(emptyList())

        val canReadShortcuts = runCatching {
            launcherApps.hasShortcutHostPermission()
        }.getOrDefault(false)

        val seenPackages = HashSet<String>(activities.size)
        val loaded = ArrayList<InstalledApp>(activities.size)

        for (info in activities) {
            val component = info.componentName
            val pkg = component.packageName
            if (pkg == selfPackage) continue

            val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val cacheKey = component.flattenToShortString()
            val icon = iconCache[cacheKey] ?: runCatching {
                val drawable = info.getBadgedIcon(0)
                drawableToBitmap(drawable, iconSizePx)?.also { iconCache[cacheKey] = it }
            }.getOrNull()

            // Attach shortcuts once per package (on its primary launcher activity)
            val shortcuts = if (canReadShortcuts && seenPackages.add(pkg)) {
                loadShortcutsForPackage(pkg, info.user)
            } else {
                emptyList()
            }

            loaded.add(
                InstalledApp(
                    packageName = pkg,
                    activityName = component.className,
                    label = label,
                    componentName = component,
                    userHandle = info.user,
                    icon = icon,
                    shortcuts = shortcuts,
                )
            )
        }

        loaded.sortBy { it.label.lowercase() }
        _apps.value = loaded
    }

    private fun loadShortcutsForPackage(packageName: String, user: UserHandle): List<AppShortcut> {
        return try {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            val raw = launcherApps.getShortcuts(query, user) ?: return emptyList()
            raw.filter { it.isEnabled }
                .sortedWith(compareBy<ShortcutInfo>({ it.rank }, { it.shortLabel?.toString().orEmpty() }))
                .take(6)
                .map { info ->
                    val cacheKey = "$packageName/${info.id}"
                    val icon = shortcutIconCache[cacheKey] ?: runCatching {
                        val drawable = launcherApps.getShortcutIconDrawable(info, 0)
                        drawable?.let { drawableToBitmap(it, shortcutIconSizePx) }
                            ?.also { shortcutIconCache[cacheKey] = it }
                    }.getOrNull()

                    AppShortcut(
                        id = info.id,
                        packageName = info.`package`,
                        shortLabel = info.shortLabel?.toString().orEmpty(),
                        longLabel = info.longLabel?.toString().orEmpty(),
                        icon = icon,
                        userHandle = info.userHandle,
                        rank = info.rank,
                    )
                }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }

    fun launchApp(app: InstalledApp): Boolean {
        val started = runCatching {
            launcherApps.startMainActivity(app.componentName, app.userHandle, null, null)
            true
        }.getOrDefault(false)
        if (started) return true

        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                ?: return false
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchShortcut(shortcut: AppShortcut): Boolean {
        return runCatching {
            launcherApps.startShortcut(
                shortcut.packageName,
                shortcut.id,
                null,
                null,
                shortcut.userHandle,
            )
            true
        }.getOrDefault(false)
    }

    private fun invalidatePackageIcons(packageName: String) {
        iconCache.keys.removeAll { it.startsWith("$packageName/") }
        shortcutIconCache.keys.removeAll { it.startsWith("$packageName/") }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): ImageBitmap? =
        runCatching {
            drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
        }.getOrNull()
}
