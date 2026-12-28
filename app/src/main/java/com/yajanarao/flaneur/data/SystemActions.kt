package com.yajanarao.flaneur.data

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Clean wrappers around Android system settings, DND policy, Camera, Contacts/WA/Dial,
 * URL/web search launching, and permission checks. Every action degrades safely without crashing.
 */
object SystemActions {
    fun getPermissionStatus(context: Context): PermissionStatus = PermissionStatus(
        isDefaultHome = isDefaultHome(context),
        hasNotificationAccess = isNotificationListenerEnabled(context),
        hasDndAccess = isDndAccessGranted(context),
        hasUsageAccess = hasUsageAccess(context),
        hasContactsPermission = hasContactsPermission(context),
    )

    fun isDefaultHome(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        val target = ComponentName(context, FlaneurNotificationListener::class.java).flattenToString()
        val shortTarget = ComponentName(context, FlaneurNotificationListener::class.java).flattenToShortString()
        return flat.split(':').any { it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true) }
    }

    fun isDndAccessGranted(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun isDndActive(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }

    /**
     * Toggles Do Not Disturb. Returns the new DND active state (`true` = ON, `false` = OFF),
     * or `null` if policy access is not granted (in which case Settings is opened).
     */
    fun toggleDnd(context: Context): Boolean? {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return null
        if (!nm.isNotificationPolicyAccessGranted) {
            openDndSettings(context)
            return null
        }
        val enable = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        val filter = if (enable) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        return runCatching {
            nm.setInterruptionFilter(filter)
            enable
        }.getOrNull()
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun openDefaultHomeSettings(context: Context) {
        startActivitySafely(context, Intent(Settings.ACTION_HOME_SETTINGS))
    }

    fun openNotificationListenerSettings(context: Context) {
        startActivitySafely(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun openDndSettings(context: Context) {
        startActivitySafely(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    fun openUsageAccessSettings(context: Context) {
        startActivitySafely(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    fun launchCamera(context: Context): Boolean {
        val stillCamera = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        if (startActivitySafely(context, stillCamera)) return true
        val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        return startActivitySafely(context, fallback)
    }

    fun openUrl(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        return startActivitySafely(context, intent)
    }

    fun openWebSearch(context: Context, query: String): Boolean {
        val encoded = Uri.encode(query.trim())
        return openUrl(context, "https://www.google.com/search?q=$encoded")
    }

    fun dialPhone(context: Context, phone: String): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
        return startActivitySafely(context, intent)
    }

    fun openWhatsApp(context: Context, digitsOnly: String): Boolean {
        if (digitsOnly.isBlank()) return false
        return openUrl(context, "https://wa.me/$digitsOnly")
    }

    fun openAppInfo(context: Context, packageName: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        return startActivitySafely(context, intent)
    }

    fun uninstallApp(context: Context, packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        return startActivitySafely(context, intent)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun startActivitySafely(context: Context, intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
