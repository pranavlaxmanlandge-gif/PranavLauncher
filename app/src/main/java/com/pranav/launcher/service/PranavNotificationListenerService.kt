package com.pranav.launcher.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pranav.launcher.data.NotificationPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Strictly on-device NotificationListenerService providing:
 * 1) Inline dots + 1-line notification previews with tap-to-open and swipe-to-dismiss.
 * 2) MediaSessionManager active playback monitoring for the minimalist media mini-widget.
 * Data lives strictly in memory while active and is never written to disk or sent anywhere.
 */
class PranavNotificationListenerService : NotificationListenerService() {

    private var mediaMonitor: MediaControllerMonitor? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
        mediaMonitor = MediaControllerMonitor(applicationContext).also {
            MediaControllerMonitor.activeInstance = it
            it.start()
        }
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        mediaMonitor?.stop()
        mediaMonitor = null
        MediaControllerMonitor.activeInstance = null
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isConnected.value = false
        _previews.value = emptyMap()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        mediaMonitor?.stop()
        mediaMonitor = null
        if (MediaControllerMonitor.activeInstance != null) {
            MediaControllerMonitor.activeInstance = null
        }
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveNotifications()
        mediaMonitor?.refreshSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveNotifications()
        mediaMonitor?.refreshSessions()
    }

    private fun refreshActiveNotifications() {
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        val grouped = mutableMapOf<String, MutableList<StatusBarNotification>>()

        for (sbn in current) {
            if (sbn.packageName == packageName) continue
            val notification = sbn.notification ?: continue
            if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            if (!sbn.isClearable) continue

            val extras = notification.extras ?: continue
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()?.trim().orEmpty()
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
                notificationKey = latest.key,
                packageName = pkg,
                title = title,
                text = text,
                count = list.size,
                timestamp = latest.postTime,
                isClearable = latest.isClearable,
                contentIntent = latest.notification.contentIntent
            )
        }
        _previews.value = map
    }

    companion object {
        private var instanceRef: WeakReference<PranavNotificationListenerService>? = null

        private val _previews = MutableStateFlow<Map<String, NotificationPreview>>(emptyMap())
        val previews: StateFlow<Map<String, NotificationPreview>> = _previews.asStateFlow()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun dismissNotification(notificationKey: String): Boolean {
            val service = instanceRef?.get() ?: return false
            return runCatching {
                service.cancelNotification(notificationKey)
                // Optimistically remove immediately for zero-lag 120Hz feedback
                _previews.value = _previews.value.filterValues { it.notificationKey != notificationKey }
                true
            }.getOrDefault(false)
        }

        fun openNotification(preview: NotificationPreview): Boolean {
            val intent = preview.contentIntent ?: return false
            return runCatching {
                intent.send()
                true
            }.getOrDefault(false)
        }
    }
}
