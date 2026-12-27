package com.jonyprog.slock.domain

import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic OLED burn-in mitigation shift for the stacked Pixel 10 clock.
 * Smooth Lissajous drift keeps text comfortably inside viewport bounds.
 */
object BurnInShiftCalculator {
    fun offsetDpForMinute(
        epochMinute: Long,
        maxX: Float = 10f,
        maxY: Float = 14f
    ): Pair<Float, Float> {
        require(maxX >= 0f && maxY >= 0f) { "Max drift bounds must be non-negative" }
        val angleX = epochMinute * 0.23
        val angleY = epochMinute * 0.17
        val dx = (sin(angleX) * maxX).toFloat()
        val dy = (cos(angleY) * maxY).toFloat()
        return dx to dy
    }
}
