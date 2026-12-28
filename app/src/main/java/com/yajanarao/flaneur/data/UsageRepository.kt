package com.yajanarao.flaneur.data

import android.app.usage.UsageStatsManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads recently used non-pinned apps via [UsageStatsManager].
 * Returns an empty list gracefully when `PACKAGE_USAGE_STATS` is not yet granted.
 */
class UsageRepository(private val context: Context) {
    suspend fun loadRecentApps(
        excludedPackages: Set<String>,
        limit: Int = 10,
    ): List<RecentAppEntry> = withContext(Dispatchers.IO) {
        if (!SystemActions.hasUsageAccess(context)) return@withContext emptyList()
        val manager = context.getSystemService(UsageStatsManager::class.java)
            ?: return@withContext emptyList()

        val now = System.currentTimeMillis()
        val start = now - 7L * 24L * 60L * 60L * 1000L
        val stats = runCatching {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now)
        }.getOrDefault(emptyList())

        val selfPackage = context.packageName
        val latestByPackage = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (pkg == selfPackage || pkg in excludedPackages) continue
            val lastUsed = stat.lastTimeUsed
            if (lastUsed <= 0L) continue
            val prev = latestByPackage[pkg]
            if (prev == null || lastUsed > prev) {
                latestByPackage[pkg] = lastUsed
            }
        }

        latestByPackage.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { RecentAppEntry(packageName = it.key, lastUsedMillis = it.value) }
    }
}
