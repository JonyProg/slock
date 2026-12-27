package com.jonyprog.slock.domain.unlock

import kotlin.math.atan2
import kotlin.math.hypot

data class PointF2(val x: Float, val y: Float)

data class RectZone(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val center: PointF2
        get() = PointF2((left + right) / 2f, (top + bottom) / 2f)

    fun contains(point: PointF2, padding: Float = 0f): Boolean =
        point.x >= (left - padding) &&
            point.x <= (right + padding) &&
            point.y >= (top - padding) &&
            point.y <= (bottom + padding)
}

object UnlockGeometry {
    fun distance(a: PointF2, b: PointF2): Float = hypot(a.x - b.x, a.y - b.y)

    /** Returns angle in degrees in range (-180, 180] measured clockwise from +X axis. */
    fun angleDegrees(center: PointF2, point: PointF2): Float =
        Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())).toFloat()

    /** Normalizes any angular difference to the shortest signed delta in (-180, 180]. */
    fun shortestSignedAngleDeltaDegrees(fromDeg: Float, toDeg: Float): Float {
        var delta = (toDeg - fromDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta <= -180f) delta += 360f
        return delta
    }
}
