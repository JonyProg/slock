package com.jonyprog.slock.domain.integration

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Pure parser and countdown helper for rest timer notifications posted by
 * El Rhino ("com.jonyprog.gymdata" TimerForegroundService).
 * Supports seamless negative overtime counting after 00:00 (e.g. "-00:01", "-01:12").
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
    const val DEFAULT_OVERTIME_HOLD_MS = 30L * 60L * 1_000L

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

        // Completion alert notification (ID 998): preserve original endTimeEpochMs so overtime counts continuously!
        if (notificationId == EXPIRED_ALERT_ID || channelId == ALERT_CHANNEL_ID) {
            val preservedEndMs = previous?.endTimeEpochMs ?: nowEpochMs
            return RestTimerSnapshot(
                endTimeEpochMs = preservedEndMs,
                initialDurationSec = previous?.initialDurationSec ?: 0,
                label = "ÜBERZEIT",
                isExpired = true,
                expiredAtEpochMs = previous?.expiredAtEpochMs ?: preservedEndMs
            )
        }

        // Ongoing rest timer chronometer notification (ID 999)
        if (notificationId == TIMER_NOTIFICATION_ID || channelId == TIMER_CHANNEL_ID) {
            val signedSec = signedRemainingFromEnd(endTimeEpochMs, nowEpochMs)
            if (signedSec <= 0) {
                return RestTimerSnapshot(
                    endTimeEpochMs = endTimeEpochMs,
                    initialDurationSec = previous?.initialDurationSec ?: 0,
                    label = if (signedSec < 0) "ÜBERZEIT" else "BEREIT",
                    isExpired = true,
                    expiredAtEpochMs = endTimeEpochMs
                )
            }
            val initialSec = if (previous != null && !previous.isExpired && previous.endTimeEpochMs == endTimeEpochMs) {
                maxOf(previous.initialDurationSec, signedSec)
            } else {
                signedSec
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

    /** Positive seconds before end, 0 at expiry, negative seconds in overtime (-1, -2, ...). */
    fun signedRemainingSeconds(snapshot: RestTimerSnapshot, nowEpochMs: Long): Int =
        signedRemainingFromEnd(snapshot.endTimeEpochMs, nowEpochMs)

    fun remainingSeconds(snapshot: RestTimerSnapshot, nowEpochMs: Long): Int =
        signedRemainingSeconds(snapshot, nowEpochMs).coerceAtLeast(0)

    fun progressFraction(snapshot: RestTimerSnapshot, nowEpochMs: Long): Float {
        if (snapshot.isExpired || snapshot.initialDurationSec <= 0) return 0f
        val remMs = (snapshot.endTimeEpochMs - nowEpochMs).coerceAtLeast(0L)
        val totalMs = snapshot.initialDurationSec.toLong() * 1000L
        return (remMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    }

    fun formatCountdown(signedSeconds: Int): String {
        val sign = if (signedSeconds < 0) "-" else ""
        val absSec = abs(signedSeconds)
        val mins = absSec / 60
        val secs = absSec % 60
        return String.format(Locale.ROOT, "%s%02d:%02d", sign, mins, secs)
    }

    /** Distinguishes manual early cancellation/pause from normal expiry handoff at 00:00. */
    fun isEarlyCancel(snapshot: RestTimerSnapshot, nowEpochMs: Long, graceMs: Long = 2_000L): Boolean =
        !snapshot.isExpired && nowEpochMs < (snapshot.endTimeEpochMs - graceMs)

    fun shouldHideExpired(
        snapshot: RestTimerSnapshot,
        nowEpochMs: Long,
        holdMs: Long = DEFAULT_OVERTIME_HOLD_MS
    ): Boolean {
        if (!snapshot.isExpired) return false
        val expiredAt = snapshot.expiredAtEpochMs ?: snapshot.endTimeEpochMs
        return (nowEpochMs - expiredAt) >= holdMs
    }

    private fun signedRemainingFromEnd(endTimeEpochMs: Long, nowEpochMs: Long): Int {
        val diffMs = endTimeEpochMs - nowEpochMs
        return if (diffMs > 0L) {
            ceil(diffMs / 1000.0).toInt()
        } else {
            -floor((-diffMs) / 1000.0).toInt()
        }
    }
}
