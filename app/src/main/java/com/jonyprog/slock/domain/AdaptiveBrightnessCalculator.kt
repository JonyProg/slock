package com.jonyprog.slock.domain

/**
 * Pure adaptive brightness & OLED alpha calculator driven by Sensor.TYPE_LIGHT (lux).
 * Keeps the Pixel-10 lock clock subtle at night and crisp/legible in bright gyms or daylight.
 */
data class AdaptiveDisplayLevels(
    val windowBrightness: Float,
    val clockAlpha: Int,
    val dateAlpha: Int,
    val moduleAlpha: Int
)

object AdaptiveBrightnessCalculator {

    fun smoothLux(previousLux: Float?, rawLux: Float, factor: Float = 0.28f): Float {
        val safeRaw = if (rawLux.isFinite() && rawLux >= 0f) rawLux else 0f
        if (previousLux == null || !previousLux.isFinite() || previousLux < 0f) {
            return safeRaw
        }
        val safeFactor = factor.coerceIn(0.05f, 1f)
        return previousLux + (safeRaw - previousLux) * safeFactor
    }

    fun levelsForLux(lux: Float): AdaptiveDisplayLevels {
        val safeLux = if (lux.isFinite() && lux >= 0f) lux else 0f
        return when {
            safeLux < 5f -> AdaptiveDisplayLevels(
                windowBrightness = 0.05f,
                clockAlpha = 120,
                dateAlpha = 78,
                moduleAlpha = 135
            )
            safeLux < 40f -> AdaptiveDisplayLevels(
                windowBrightness = 0.14f,
                clockAlpha = 172,
                dateAlpha = 112,
                moduleAlpha = 185
            )
            safeLux < 300f -> AdaptiveDisplayLevels(
                windowBrightness = 0.28f,
                clockAlpha = 224,
                dateAlpha = 152,
                moduleAlpha = 230
            )
            else -> AdaptiveDisplayLevels(
                windowBrightness = 0.52f,
                clockAlpha = 252,
                dateAlpha = 182,
                moduleAlpha = 250
            )
        }
    }

    /** Used when adaptive dimming is switched off or in the in-app practice mode. */
    fun fixedLevels(): AdaptiveDisplayLevels = AdaptiveDisplayLevels(
        windowBrightness = -1f, // WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        clockAlpha = 235,
        dateAlpha = 165,
        moduleAlpha = 235
    )
}
