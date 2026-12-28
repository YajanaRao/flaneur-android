package com.yajanarao.flaneur.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Collections

/**
 * Process-wide singleton backing live notifications surfaced by [FlaneurNotificationListener].
 */
object NotificationStore {
    private val _notifications = MutableStateFlow<List<LiveNotification>>(emptyList())
    val notifications: StateFlow<List<LiveNotification>> = _notifications.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val dismissedKeys = Collections.synchronizedSet(HashSet<String>())

    @Volatile
    private var cancelCallback: ((String) -> Unit)? = null

    fun setConnected(connected: Boolean, canceller: ((String) -> Unit)? = null) {
        _isConnected.value = connected
        cancelCallback = if (connected) canceller else null
        if (!connected) {
            _notifications.value = emptyList()
        }
    }

    fun updateFromListener(items: List<LiveNotification>) {
        val filtered = items
            .filter { it.key !in dismissedKeys }
            .sortedWith(
                compareByDescending<LiveNotification> { it.otpMatch != null }
                    .thenByDescending { it.postTimeMillis }
            )
        _notifications.value = filtered
    }

    fun dismiss(key: String) {
        dismissedKeys.add(key)
        _notifications.value = _notifications.value.filterNot { it.key == key }
        runCatching { cancelCallback?.invoke(key) }
    }

    fun onRemoved(key: String) {
        dismissedKeys.remove(key)
        _notifications.value = _notifications.value.filterNot { it.key == key }
    }
}
