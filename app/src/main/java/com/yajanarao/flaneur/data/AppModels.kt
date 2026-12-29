package com.yajanarao.flaneur.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import com.yajanarao.flaneur.core.FieldRole
import com.yajanarao.flaneur.core.SearchField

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
    val searchFields = listOf(SearchField(FieldRole.TITLE, label), SearchField(FieldRole.EXTRA, packageName))
    val firstLetter: String
        get() {
            val ch = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            return if (ch in 'A'..'Z') ch.toString() else "#"
        }
}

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
) {
    val searchFields = listOf(SearchField(FieldRole.TITLE, name), SearchField(FieldRole.SUBTITLE, phone))
}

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
    val hasDndAccess: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasContactsPermission: Boolean = false,
)
