package com.jonyprog.slock.integration

import android.app.Notification
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jonyprog.slock.domain.integration.ElRhinoRestTimerParser

/**
 * Strictly scoped NotificationListenerService:
 * ignores every app except El Rhino ("com.jonyprog.gymdata") and extracts only
 * the active Satzpause countdown timestamp — continuing seamlessly into negative
 * overtime after expiry until dismissed or a new timer starts.
 */
class SlockNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            activeNotifications
                ?.firstOrNull { ElRhinoRestTimerParser.isElRhinoPackage(it.packageName) && isTimerNotification(it) }
                ?.let { handlePosted(it) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || !ElRhinoRestTimerParser.isElRhinoPackage(sbn.packageName)) return
        handlePosted(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || !ElRhinoRestTimerParser.isElRhinoPackage(sbn.packageName)) return
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) sbn.notification.channelId else null

        // User or El Rhino dismissed the expired alert -> hide timer
        if (sbn.id == ElRhinoRestTimerParser.EXPIRED_ALERT_ID || channelId == ElRhinoRestTimerParser.ALERT_CHANNEL_ID) {
            LiveModulesBridge.updateRestTimer(null)
            return
        }

        if (sbn.id == ElRhinoRestTimerParser.TIMER_NOTIFICATION_ID || channelId == ElRhinoRestTimerParser.TIMER_CHANNEL_ID) {
            val current = LiveModulesBridge.restTimerState.value ?: return
            val now = System.currentTimeMillis()
            if (ElRhinoRestTimerParser.isEarlyCancel(current, now)) {
                // Manually cancelled/paused before expiry
                LiveModulesBridge.updateRestTimer(null)
            } else {
                // Normal expiry handoff -> preserve endTimeEpochMs so sLock counts negative overtime!
                LiveModulesBridge.updateRestTimer(
                    current.copy(
                        isExpired = true,
                        label = "ÜBERZEIT",
                        expiredAtEpochMs = current.expiredAtEpochMs ?: current.endTimeEpochMs
                    )
                )
            }
        }
    }

    private fun handlePosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId else null
        val title = notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val parsed = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = sbn.packageName,
            notificationId = sbn.id,
            channelId = channelId,
            endTimeEpochMs = notification.`when`,
            title = title,
            nowEpochMs = System.currentTimeMillis(),
            previous = LiveModulesBridge.restTimerState.value
        )
        if (parsed != null) {
            LiveModulesBridge.updateRestTimer(parsed)
        }
    }

    private fun isTimerNotification(sbn: StatusBarNotification): Boolean {
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) sbn.notification.channelId else null
        return sbn.id == ElRhinoRestTimerParser.TIMER_NOTIFICATION_ID ||
            sbn.id == ElRhinoRestTimerParser.EXPIRED_ALERT_ID ||
            channelId == ElRhinoRestTimerParser.TIMER_CHANNEL_ID ||
            channelId == ElRhinoRestTimerParser.ALERT_CHANNEL_ID
    }
}
