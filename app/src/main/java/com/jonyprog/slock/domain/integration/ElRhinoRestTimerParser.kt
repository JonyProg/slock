package com.jonyprog.slock.domain.integration

import java.util.Locale
import kotlin.math.ceil

/**
 * Pure parser and countdown helper for rest timer notifications posted by
 * El Rhino ("com.jonyprog.gymdata" TimerForegroundService).
 */
data class RestTimerSnapshot(
    val endTimeEpochMs: Long,
    val initialDurationSec: Int,
    val label: String,
    val isExpired: Boolean,
    val expiredAtEpochMs: Long? = null
)

object ElRhinoRestTimerParser {
    const val EL_RHINO_PACKAGE = "com.jonyprog.gymdata"
    const val TIMER_NOTIFICATION_ID = 999
    const val EXPIRED_ALERT_ID = 998
    const val TIMER_CHANNEL_ID = "gymdata_timer_channel"
    const val ALERT_CHANNEL_ID = "gymdata_timer_alert_channel_v2"

    fun isElRhinoPackage(pkg: String?): Boolean = pkg == EL_RHINO_PACKAGE

    fun parseActiveNotification(
        packageName: String?,
        notificationId: Int,
        channelId: String?,
        endTimeEpochMs: Long,
        title: String?,
        nowEpochMs: Long,
        previous: RestTimerSnapshot? = null
    ): RestTimerSnapshot? {
        if (!isElRhinoPackage(packageName)) return null

        val cleanLabel = title?.trim().orEmpty().ifEmpty { "PAUSE" }

        // Completion alert notification (ID 998)
        if (notificationId == EXPIRED_ALERT_ID || channelId == ALERT_CHANNEL_ID) {
            return RestTimerSnapshot(
                endTimeEpochMs = nowEpochMs,
                initialDurationSec = previous?.initialDurationSec ?: 0,
                label = "BEREIT",
                isExpired = true,
                expiredAtEpochMs = nowEpochMs
            )
        }

        // Ongoing rest timer chronometer notification (ID 999)
        if (notificationId == TIMER_NOTIFICATION_ID || channelId == TIMER_CHANNEL_ID) {
            val remainingSec = remainingSecondsFromEnd(endTimeEpochMs, nowEpochMs)
            if (remainingSec <= 0) {
                return RestTimerSnapshot(
                    endTimeEpochMs = endTimeEpochMs,
                    initialDurationSec = previous?.initialDurationSec ?: 0,
                    label = "BEREIT",
                    isExpired = true,
                    expiredAtEpochMs = nowEpochMs
                )
            }
            val initialSec = if (previous != null && !previous.isExpired && previous.endTimeEpochMs == endTimeEpochMs) {
                maxOf(previous.initialDurationSec, remainingSec)
            } else {
                remainingSec
            }
            return RestTimerSnapshot(
                endTimeEpochMs = endTimeEpochMs,
                initialDurationSec = initialSec,
                label = cleanLabel,
                isExpired = false,
                expiredAtEpochMs = null
            )
        }

        return null
    }

    fun remainingSeconds(snapshot: RestTimerSnapshot, nowEpochMs: Long): Int {
        if (snapshot.isExpired) return 0
        return remainingSecondsFromEnd(snapshot.endTimeEpochMs, nowEpochMs)
    }

    fun progressFraction(snapshot: RestTimerSnapshot, nowEpochMs: Long): Float {
        if (snapshot.isExpired) return 0f
        if (snapshot.initialDurationSec <= 0) return 0f
        val remMs = (snapshot.endTimeEpochMs - nowEpochMs).coerceAtLeast(0L)
        val totalMs = snapshot.initialDurationSec.toLong() * 1000L
        return (remMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    }

    fun formatCountdown(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.ROOT, "%02d:%02d", mins, secs)
    }

    fun shouldHideExpired(
        snapshot: RestTimerSnapshot,
        nowEpochMs: Long,
        holdMs: Long = 6_000L
    ): Boolean {
        if (!snapshot.isExpired) return false
        val expiredAt = snapshot.expiredAtEpochMs ?: snapshot.endTimeEpochMs
        return (nowEpochMs - expiredAt) >= holdMs
    }

    private fun remainingSecondsFromEnd(endTimeEpochMs: Long, nowEpochMs: Long): Int {
        val diffMs = endTimeEpochMs - nowEpochMs
        if (diffMs <= 0L) return 0
        return ceil(diffMs / 1000.0).toInt()
    }
}
