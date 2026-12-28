package com.yajanarao.flaneur.data

import android.app.PendingIntent
import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import com.yajanarao.flaneur.core.OtpMatch

data class AppShortcut(
    val id: String,
    val packageName: String,
    val shortLabel: String,
    val longLabel: String,
    val icon: ImageBitmap?,
    val userHandle: UserHandle,
    val rank: Int,
) {
    val displayLabel: String
        get() = shortLabel.ifBlank { longLabel }.ifBlank { id }
}

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val componentName: ComponentName,
    val userHandle: UserHandle,
    val icon: ImageBitmap?,
    val shortcuts: List<AppShortcut> = emptyList(),
) {
    val firstLetter: String
        get() {
            val ch = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            return if (ch in 'A'..'Z') ch.toString() else "#"
        }
}

data class LiveNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long,
    val contentIntent: PendingIntent?,
    val otpMatch: OtpMatch?,
)

data class RecentAppEntry(
    val packageName: String,
    val lastUsedMillis: Long,
)

data class ContactEntry(
    val id: String,
    val name: String,
    val phone: String,
    val digitsOnly: String,
    val initials: String,
)

data class PinnedQuickShortcut(
    val packageName: String,
    val shortcutId: String,
    val label: String,
)

data class RecentUrlEntry(
    val url: String,
    val title: String,
)

data class PermissionStatus(
    val isDefaultHome: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasDndAccess: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasContactsPermission: Boolean = false,
)
