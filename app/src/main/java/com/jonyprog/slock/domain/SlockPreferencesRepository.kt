package com.jonyprog.slock.domain

import android.content.Context

class SlockPreferencesRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SlockConfig {
        val modeName = prefs.getString(KEY_UNLOCK_MODE, UnlockMode.CHRONO_ECLIPSE.name)
        val mode = UnlockMode.entries.firstOrNull { it.name == modeName } ?: UnlockMode.CHRONO_ECLIPSE
        return SlockConfig(
            unlockMode = mode,
            dimOledScreen = prefs.getBoolean(KEY_DIM_OLED, true),
            showClock = prefs.getBoolean(KEY_SHOW_CLOCK, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true),
            bubbleXFraction = prefs.getFloat(KEY_BUBBLE_X, 0.88f).coerceIn(0f, 1f),
            bubbleYFraction = prefs.getFloat(KEY_BUBBLE_Y, 0.42f).coerceIn(0f, 1f),
            hasCompletedOnboarding = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        )
    }

    fun save(config: SlockConfig) {
        prefs.edit()
            .putString(KEY_UNLOCK_MODE, config.unlockMode.name)
            .putBoolean(KEY_DIM_OLED, config.dimOledScreen)
            .putBoolean(KEY_SHOW_CLOCK, config.showClock)
            .putBoolean(KEY_HAPTIC, config.hapticFeedback)
            .putFloat(KEY_BUBBLE_X, config.bubbleXFraction.coerceIn(0f, 1f))
            .putFloat(KEY_BUBBLE_Y, config.bubbleYFraction.coerceIn(0f, 1f))
            .putBoolean(KEY_ONBOARDING_DONE, config.hasCompletedOnboarding)
            .apply()
    }

    fun saveBubblePosition(xFraction: Float, yFraction: Float) {
        prefs.edit()
            .putFloat(KEY_BUBBLE_X, xFraction.coerceIn(0f, 1f))
            .putFloat(KEY_BUBBLE_Y, yFraction.coerceIn(0f, 1f))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "slock_prefs"
        private const val KEY_UNLOCK_MODE = "unlock_mode"
        private const val KEY_DIM_OLED = "dim_oled"
        private const val KEY_SHOW_CLOCK = "show_clock"
        private const val KEY_HAPTIC = "haptic_feedback"
        private const val KEY_BUBBLE_X = "bubble_x"
        private const val KEY_BUBBLE_Y = "bubble_y"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
    }
}
