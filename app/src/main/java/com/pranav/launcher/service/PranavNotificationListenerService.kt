package com.pranav.launcher.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pranav.launcher.data.NotificationPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Strictly on-device NotificationListenerService providing inline 1-line previews beneath app names.
 * Data lives only in memory while active and is never written to disk or sent anywhere.
 */
class PranavNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        _previews.value = emptyMap()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveNotifications()
    }

    private fun refreshActiveNotifications() {
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        val grouped = mutableMapOf<String, MutableList<StatusBarNotification>>()

        for (sbn in current) {
            if (sbn.packageName == packageName) continue
            val notification = sbn.notification ?: continue
            // Skip group summaries and silent low-value persistent foreground service notifications
            if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            if (!sbn.isClearable) continue

            val extras = notification.extras ?: continue
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            if (title.isEmpty() && text.isEmpty()) continue

            grouped.getOrPut(sbn.packageName) { mutableListOf() }.add(sbn)
        }

        val map = mutableMapOf<String, NotificationPreview>()
        for ((pkg, list) in grouped) {
            val latest = list.maxByOrNull { it.postTime } ?: continue
            val extras = latest.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()?.trim().orEmpty()
            map[pkg] = NotificationPreview(
                packageName = pkg,
                title = title,
                text = text,
                count = list.size,
                timestamp = latest.postTime
            )
        }
        _previews.value = map
    }

    companion object {
        private val _previews = MutableStateFlow<Map<String, NotificationPreview>>(emptyMap())
        val previews: StateFlow<Map<String, NotificationPreview>> = _previews.asStateFlow()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
