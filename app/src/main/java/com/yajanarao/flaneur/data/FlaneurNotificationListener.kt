package com.yajanarao.flaneur.data

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.yajanarao.flaneur.core.OtpExtractor
import java.util.concurrent.ConcurrentHashMap

/**
 * Listens for active user notifications, filters out ongoing system noise,
 * classifies OTP codes via [OtpExtractor], and pushes updates to [NotificationStore].
 */
class FlaneurNotificationListener : NotificationListenerService() {
    private val labelCache = ConcurrentHashMap<String, String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationStore.setConnected(true) { key ->
            runCatching { cancelNotification(key) }
        }
        syncActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationStore.setConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        syncActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) {
            NotificationStore.onRemoved(sbn.key)
        }
        syncActiveNotifications()
    }

    private fun syncActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val selfPkg = applicationContext.packageName
        val parsed = ArrayList<LiveNotification>()

        for (sbn in active) {
            if (sbn.packageName == selfPkg) continue
            val notification = sbn.notification ?: continue
            val flags = notification.flags

            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) continue
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue

            val extras = notification.extras ?: Bundle.EMPTY
            val extracted = extractTitleAndText(extras)
            val title = extracted.first
            val text = extracted.second
            if (title.isBlank() && text.isBlank()) continue

            val otp = OtpExtractor.extract(title, text)
            if (otp == null && isSystemNoisePackage(sbn.packageName)) continue

            val appLabel = resolveAppLabel(sbn.packageName)
            parsed.add(
                LiveNotification(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title.ifBlank { appLabel },
                    text = text,
                    postTimeMillis = sbn.postTime,
                    contentIntent = notification.contentIntent,
                    otpMatch = otp,
                )
            )
        }

        NotificationStore.updateFromListener(parsed)
    }

    @Suppress("DEPRECATION")
    private fun extractTitleAndText(extras: Bundle): Pair<String, String> {
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        // Inspect MessagingStyle bundles when present so group/DM chats show the freshest line.
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!messages.isNullOrEmpty()) {
            val lastBundle = messages.lastOrNull() as? Bundle
            if (lastBundle != null) {
                val msgText = lastBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                val sender = lastBundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
                if (msgText.isNotEmpty()) {
                    val title = convTitle.ifEmpty { rawTitle.ifEmpty { sender } }
                    val body = if (convTitle.isNotEmpty() && sender.isNotEmpty() && sender != convTitle) {
                        "$sender: $msgText"
                    } else {
                        msgText
                    }
                    return title to body
                }
            }
        }

        val title = convTitle.ifEmpty { rawTitle }
        val body = bigText.ifEmpty { rawText }
        return title to body
    }

    private fun resolveAppLabel(packageName: String): String {
        return labelCache.getOrPut(packageName) {
            runCatching {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(packageName.substringAfterLast('.'))
        }
    }

    private fun isSystemNoisePackage(packageName: String): Boolean =
        packageName == "android" ||
            packageName == "com.android.systemui" ||
            packageName == "com.android.providers.downloads" ||
            packageName == "com.android.vending" ||
            packageName == "com.google.android.gms"
}
