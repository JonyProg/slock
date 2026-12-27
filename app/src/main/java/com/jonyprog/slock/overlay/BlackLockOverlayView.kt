package com.jonyprog.slock.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import com.jonyprog.slock.domain.AdaptiveBrightnessCalculator
import com.jonyprog.slock.domain.AdaptiveDisplayLevels
import com.jonyprog.slock.domain.BurnInShiftCalculator
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.UnlockMode
import com.jonyprog.slock.domain.integration.ElRhinoRestTimerParser
import com.jonyprog.slock.domain.integration.RestTimerSnapshot
import com.jonyprog.slock.domain.integration.YouTubeAdStatus
import com.jonyprog.slock.domain.unlock.ChronoEclipseDetector
import com.jonyprog.slock.domain.unlock.HourToMinuteHoldDetector
import com.jonyprog.slock.domain.unlock.PointF2
import com.jonyprog.slock.domain.unlock.RectZone
import com.jonyprog.slock.domain.unlock.RhythmKnockDetector
import com.jonyprog.slock.domain.unlock.VolumeEmergencyDetector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure lightweight Android View for the OLED black lockscreen.
 * Features:
 * - Adaptive ambient light brightness & legibility (Sensor.TYPE_LIGHT)
 * - Stacked Pixel-10 clock with tabular numerals & burn-in drift
 * - Top capsule: Live El Rhino ("com.jonyprog.gymdata") Satzpause countdown
 * - Bottom pill: Contextual YouTube "Werbung überspringen" button
 * - Dual-stroke Eclipse Orbit glow & crisp haptics for all 3 unlock modes
 */
@SuppressLint("ViewConstructor")
class BlackLockOverlayView(
    context: Context,
    private var config: SlockConfig,
    private val practiceMode: Boolean = false,
    private val onSkipYouTubeAd: () -> Boolean = { false },
    private val onAdaptiveBrightnessChanged: (Float) -> Unit = {},
    private val onUnlocked: () -> Unit
) : View(context), SensorEventListener {

    private val handler = Handler(Looper.getMainLooper())
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val chronoDetector = ChronoEclipseDetector()
    private val rhythmDetector = RhythmKnockDetector()
    private val holdDetector = HourToMinuteHoldDetector()
    private val volumeDetector = VolumeEmergencyDetector()

    private val hourFormat = SimpleDateFormat("HH", Locale.GERMANY)
    private val minuteFormat = SimpleDateFormat("mm", Locale.GERMANY)
    private val dateFormat = SimpleDateFormat("EEE, d. MMM", Locale.GERMANY)

    private var unlockedAlready = false
    private var smoothedLux: Float? = null
    private var currentLevels: AdaptiveDisplayLevels = AdaptiveBrightnessCalculator.fixedLevels()
    private var lastDispatchedBrightness = -2f

    private var restTimerSnapshot: RestTimerSnapshot? = null
    private var youTubeAdStatus: YouTubeAdStatus = YouTubeAdStatus.NONE
    private var skipButtonRect = RectF()
    private var skipButtonPressed = false

    private var rippleCenter: PointF2? = null
    private var rippleStartedAtMs: Long = -1L

    private var hourZone = RectZone(0f, 0f, 0f, 0f)
    private var minuteZone = RectZone(0f, 0f, 0f, 0f)
    private var minuteCenter = PointF2(0f, 0f)
    private var orbitRadius = 180f
    private var clockCenterX = 0f
    private var hourBaselineY = 0f
    private var minuteBaselineY = 0f
    private var dateBaselineY = 0f
    private var topCapsuleCenterY = 0f
    private var bottomSkipCenterY = 0f
    private var shiftXPx = 0f
    private var shiftYPx = 0f

    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(Typeface.SANS_SERIF, 250, false)
        } else {
            Typeface.create("sans-serif-thin", Typeface.NORMAL)
        }
        fontFeatureSettings = "tnum"
    }

    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        letterSpacing = 0.04f
    }

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val orbitTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val orbitGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val orbitProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val tipDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F8FAFC")
    }

    private val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    // Top El Rhino capsule paints
    private val capsuleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0D111A")
    }
    private val capsuleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val capsuleRingTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.4f)
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#24FFFFFF")
    }
    private val capsuleRingProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.4f)
        strokeCap = Paint.Cap.ROUND
    }
    private val capsuleTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        textSize = sp(21f)
    }
    private val capsuleTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        letterSpacing = 0.11f
        textSize = sp(10.5f)
    }

    // Bottom YouTube skip pill paints
    private val skipFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val skipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.25f)
    }
    private val skipGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(4.5f)
        color = Color.parseColor("#1F38BDF8")
    }
    private val skipIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val skipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textSize = sp(14f)
    }
    private val skipIconPath = Path()
    private val arcBounds = RectF()
    private val capsuleRect = RectF()

    private val clockRefreshRunnable = object : Runnable {
        override fun run() {
            updateClockShift()
            val nowMs = System.currentTimeMillis()
            val timer = restTimerSnapshot
            if (timer != null && ElRhinoRestTimerParser.shouldHideExpired(timer, nowMs)) {
                restTimerSnapshot = null
            }
            invalidate()
            val nextDelay = if (hasVisibleTimer(nowMs)) 500L else 15_000L
            handler.postDelayed(this, nextDelay)
        }
    }

    private val gestureTickRunnable = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            var keepTicking = false

            when (config.unlockMode) {
                UnlockMode.CHRONO_ECLIPSE -> {
                    chronoDetector.checkTimeout(now)
                    keepTicking = chronoDetector.phase != ChronoEclipseDetector.Phase.IDLE
                }

                UnlockMode.HOUR_TO_MINUTE_HOLD -> {
                    val res = holdDetector.onTick(now)
                    if (res.hourArmedJustNow) performTickHaptic()
                    if (res.unlocked) triggerUnlock()
                    keepTicking = holdDetector.phase != HourToMinuteHoldDetector.Phase.IDLE &&
                        holdDetector.phase != HourToMinuteHoldDetector.Phase.UNLOCKED
                }

                UnlockMode.RHYTHM_KNOCK -> {
                    keepTicking = rippleStartedAtMs >= 0L && (now - rippleStartedAtMs) < 700L
                    if (!keepTicking) {
                        rippleCenter = null
                        rippleStartedAtMs = -1L
                    }
                }
            }

            invalidate()
            if (keepTicking && !unlockedAlready) {
                handler.postDelayed(this, 16L)
            }
        }
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        contentDescription = "sLock Sperrbildschirm aktiv"
        applyDisplayLevels(resolveDefaultLevels(), notifyWindow = false)
    }

    fun updateConfig(newConfig: SlockConfig) {
        val brightnessModeChanged = config.dimOledScreen != newConfig.dimOledScreen
        config = newConfig
        resetDetectors()
        if (brightnessModeChanged) {
            unregisterLightSensor()
            registerLightSensorIfNeeded()
        }
        applyDisplayLevels(resolveDefaultLevels(), notifyWindow = true)
        invalidate()
    }

    fun updateRestTimer(snapshot: RestTimerSnapshot?) {
        restTimerSnapshot = snapshot
        handler.removeCallbacks(clockRefreshRunnable)
        handler.post(clockRefreshRunnable)
    }

    fun updateYouTubeAdState(status: YouTubeAdStatus) {
        if (youTubeAdStatus == status) return
        youTubeAdStatus = status
        skipButtonPressed = false
        if (status == YouTubeAdStatus.NONE) {
            skipButtonRect.setEmpty()
        }
        invalidate()
    }

    fun resetDetectors() {
        unlockedAlready = false
        chronoDetector.reset()
        rhythmDetector.reset()
        holdDetector.reset()
        volumeDetector.reset()
        rippleCenter = null
        rippleStartedAtMs = -1L
        skipButtonPressed = false
        invalidate()
    }

    private fun resolveDefaultLevels(): AdaptiveDisplayLevels {
        if (practiceMode || !config.dimOledScreen) {
            return AdaptiveBrightnessCalculator.fixedLevels()
        }
        return smoothedLux?.let { AdaptiveBrightnessCalculator.levelsForLux(it) }
            ?: AdaptiveBrightnessCalculator.levelsForLux(120f) // sensible gym default until first lux event
    }

    private fun applyDisplayLevels(levels: AdaptiveDisplayLevels, notifyWindow: Boolean) {
        currentLevels = levels

        clockPaint.color = Color.argb(levels.clockAlpha, 232, 238, 248)
        clockPaint.textSize = sp(118f)
        datePaint.color = Color.argb(levels.dateAlpha, 155, 167, 188)
        datePaint.textSize = sp(15f)
        hintPaint.color = Color.argb(135, 140, 150, 168)
        hintPaint.textSize = sp(13f)

        orbitTrackPaint.color = Color.argb(72, 140, 150, 168)
        orbitTrackPaint.strokeWidth = dp(2.8f)
        orbitGlowPaint.color = Color.argb(42, 56, 189, 248)
        orbitGlowPaint.strokeWidth = dp(9f)
        orbitProgressPaint.strokeWidth = dp(3.8f)
        bridgePaint.color = Color.argb(175, 56, 189, 248)
        bridgePaint.strokeWidth = dp(3f)
        ripplePaint.strokeWidth = dp(2.5f)

        if (notifyWindow && !practiceMode) {
            val target = levels.windowBrightness
            if (abs(target - lastDispatchedBrightness) >= 0.03f) {
                lastDispatchedBrightness = target
                onAdaptiveBrightnessChanged(target)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
        updateClockShift()
        registerLightSensorIfNeeded()
        applyDisplayLevels(resolveDefaultLevels(), notifyWindow = true)
        handler.post(clockRefreshRunnable)
    }

    override fun onDetachedFromWindow() {
        unregisterLightSensor()
        handler.removeCallbacks(clockRefreshRunnable)
        handler.removeCallbacks(gestureTickRunnable)
        super.onDetachedFromWindow()
    }

    private fun registerLightSensorIfNeeded() {
        if (!practiceMode && config.dimOledScreen && lightSensor != null) {
            sensorManager?.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterLightSensor() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_LIGHT || practiceMode || !config.dimOledScreen) return
        val rawLux = event.values.firstOrNull() ?: return
        val newLux = AdaptiveBrightnessCalculator.smoothLux(smoothedLux, rawLux)
        smoothedLux = newLux
        val levels = AdaptiveBrightnessCalculator.levelsForLux(newLux)
        if (levels != currentLevels) {
            applyDisplayLevels(levels, notifyWindow = true)
            invalidate()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        recomputeGeometry(w.toFloat(), h.toFloat())
    }

    private fun updateClockShift() {
        if (practiceMode) {
            shiftXPx = 0f
            shiftYPx = 0f
        } else {
            val epochMinute = System.currentTimeMillis() / 60_000L
            val (dxDp, dyDp) = BurnInShiftCalculator.offsetDpForMinute(epochMinute)
            shiftXPx = dp(dxDp)
            shiftYPx = dp(dyDp)
        }
        if (width > 0 && height > 0) {
            recomputeGeometry(width.toFloat(), height.toFloat())
        }
    }

    private fun recomputeGeometry(w: Float, h: Float) {
        clockCenterX = (w / 2f) + shiftXPx
        val clockMiddleY = (h * 0.46f) + shiftYPx
        topCapsuleCenterY = (h * 0.165f) + shiftYPx
        bottomSkipCenterY = (h * 0.845f) + shiftYPx * 0.5f

        val rowGap = dp(10f)
        hourBaselineY = clockMiddleY - rowGap / 2f
        minuteBaselineY = clockMiddleY + sp(106f) + rowGap / 2f
        dateBaselineY = minuteBaselineY + dp(34f)

        val zoneHalfW = dp(108f)
        hourZone = RectZone(
            left = clockCenterX - zoneHalfW,
            top = hourBaselineY - sp(108f),
            right = clockCenterX + zoneHalfW,
            bottom = hourBaselineY + dp(12f)
        )
        minuteZone = RectZone(
            left = clockCenterX - zoneHalfW,
            top = minuteBaselineY - sp(102f),
            right = clockCenterX + zoneHalfW,
            bottom = minuteBaselineY + dp(18f)
        )
        minuteCenter = PointF2(
            x = clockCenterX,
            y = (minuteZone.top + minuteZone.bottom) / 2f
        )
        orbitRadius = (minOf(w, h) * 0.25f).coerceIn(dp(74f), dp(112f))

        orbitProgressPaint.shader = LinearGradient(
            minuteCenter.x - orbitRadius,
            minuteCenter.y - orbitRadius,
            minuteCenter.x + orbitRadius,
            minuteCenter.y + orbitRadius,
            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#6366F1")),
            null,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val nowMs = System.currentTimeMillis()

        // 1. Top Zone: El Rhino Satzpause capsule (only when active/recently expired)
        if (config.enableElRhinoTimer && hasVisibleTimer(nowMs)) {
            drawElRhinoCapsule(canvas, restTimerSnapshot!!, nowMs)
        }

        // 2. Center Zone: Stacked Pixel-10 Clock
        if (config.showClock || practiceMode) {
            val nowDate = Date(nowMs)
            canvas.drawText(hourFormat.format(nowDate), clockCenterX, hourBaselineY, clockPaint)
            canvas.drawText(minuteFormat.format(nowDate), clockCenterX, minuteBaselineY, clockPaint)
            canvas.drawText(dateFormat.format(nowDate), clockCenterX, dateBaselineY, datePaint)
        }

        // 3. Unlock gesture overlays
        when (config.unlockMode) {
            UnlockMode.CHRONO_ECLIPSE -> drawChronoEclipseOverlay(canvas)
            UnlockMode.RHYTHM_KNOCK -> drawRhythmRipple(canvas)
            UnlockMode.HOUR_TO_MINUTE_HOLD -> drawHourBridgeOverlay(canvas)
        }

        // 4. Bottom Zone: YouTube Skip-Ad pill (only when ad detected)
        if (config.enableYouTubeAdSkip && !practiceMode && youTubeAdStatus != YouTubeAdStatus.NONE) {
            drawYouTubeSkipPill(canvas, youTubeAdStatus)
        } else {
            skipButtonRect.setEmpty()
        }

        // 5. Practice hint
        if (practiceMode) {
            canvas.drawText(
                config.unlockMode.gestureHint,
                width / 2f,
                height - dp(44f),
                hintPaint
            )
        }
    }

    private fun hasVisibleTimer(nowMs: Long): Boolean {
        val snap = restTimerSnapshot ?: return false
        return !ElRhinoRestTimerParser.shouldHideExpired(snap, nowMs)
    }

    private fun drawElRhinoCapsule(canvas: Canvas, snap: RestTimerSnapshot, nowMs: Long) {
        val remSec = ElRhinoRestTimerParser.remainingSeconds(snap, nowMs)
        val isExpired = snap.isExpired || remSec <= 0
        val isUrgent = !isExpired && remSec <= 10
        val progress = ElRhinoRestTimerParser.progressFraction(snap, nowMs)
        val modAlpha = currentLevels.moduleAlpha

        val accentColor = when {
            isExpired -> Color.argb(modAlpha, 52, 211, 153)   // SuccessMint
            isUrgent -> Color.argb(modAlpha, 245, 158, 11)    // WarnAmber
            else -> Color.argb(modAlpha, 56, 189, 248)        // AccentCyan
        }
        val borderColor = when {
            isExpired -> Color.argb((modAlpha * 0.55f).toInt(), 52, 211, 153)
            isUrgent -> Color.argb((modAlpha * 0.50f).toInt(), 245, 158, 11)
            else -> Color.argb((modAlpha * 0.30f).toInt(), 56, 189, 248)
        }

        val timeText = if (isExpired) "00:00" else ElRhinoRestTimerParser.formatCountdown(remSec)
        val tagText = if (isExpired) "BEREIT" else "PAUSE"

        val timeW = capsuleTimePaint.measureText(timeText)
        val tagW = capsuleTagPaint.measureText(tagText)
        val ringDia = dp(20f)
        val gap1 = dp(10f)
        val gap2 = dp(10f)
        val padH = dp(18f)
        val capsuleW = maxOf(dp(168f), padH * 2f + ringDia + gap1 + timeW + gap2 + tagW)
        val capsuleH = dp(46f)
        val radius = capsuleH / 2f

        capsuleRect.set(
            clockCenterX - capsuleW / 2f,
            topCapsuleCenterY - capsuleH / 2f,
            clockCenterX + capsuleW / 2f,
            topCapsuleCenterY + capsuleH / 2f
        )

        canvas.drawRoundRect(capsuleRect, radius, radius, capsuleFillPaint)
        capsuleBorderPaint.color = borderColor
        canvas.drawRoundRect(capsuleRect, radius, radius, capsuleBorderPaint)

        // Mini circular countdown ring
        val contentStartX = capsuleRect.left + (capsuleW - (ringDia + gap1 + timeW + gap2 + tagW)) / 2f
        val ringCx = contentStartX + ringDia / 2f
        val ringCy = topCapsuleCenterY
        val ringR = dp(8.5f)
        canvas.drawCircle(ringCx, ringCy, ringR, capsuleRingTrackPaint)
        capsuleRingProgressPaint.color = accentColor
        if (isExpired) {
            canvas.drawCircle(ringCx, ringCy, ringR, capsuleRingProgressPaint)
        } else {
            arcBounds.set(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
            canvas.drawArc(arcBounds, -90f, 360f * progress, false, capsuleRingProgressPaint)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(ringCx, ringCy, dp(2.2f), dotPaint)

        // Countdown text (tabular numerals)
        val timeX = contentStartX + ringDia + gap1
        val timeFm = capsuleTimePaint.fontMetrics
        val timeBaseY = topCapsuleCenterY - (timeFm.ascent + timeFm.descent) / 2f
        capsuleTimePaint.color = Color.argb(modAlpha, 237, 242, 250)
        canvas.drawText(timeText, timeX, timeBaseY, capsuleTimePaint)

        // Status tag ("PAUSE" / "BEREIT")
        val tagX = timeX + timeW + gap2
        val tagFm = capsuleTagPaint.fontMetrics
        val tagBaseY = topCapsuleCenterY - (tagFm.ascent + tagFm.descent) / 2f
        capsuleTagPaint.color = if (isExpired) accentColor else Color.argb((modAlpha * 0.7f).toInt(), 140, 150, 168)
        canvas.drawText(tagText, tagX, tagBaseY, capsuleTagPaint)
    }

    private fun drawYouTubeSkipPill(canvas: Canvas, status: YouTubeAdStatus) {
        val isReady = status is YouTubeAdStatus.SKIPPABLE
        val label = when (status) {
            YouTubeAdStatus.SKIPPABLE -> "Werbung überspringen"
            is YouTubeAdStatus.COUNTDOWN -> "Werbung in ${status.secondsLeft}s…"
            YouTubeAdStatus.NONE -> return
        }
        val modAlpha = currentLevels.moduleAlpha

        val iconW = if (isReady) dp(16f) else 0f
        val iconGap = if (isReady) dp(10f) else 0f
        val textW = skipTextPaint.measureText(label)
        val padH = dp(22f)
        val pillW = maxOf(dp(200f), padH * 2f + iconW + iconGap + textW)
        val pillH = dp(48f)
        val radius = pillH / 2f

        val scale = if (skipButtonPressed && isReady) 0.95f else 1f
        val drawW = pillW * scale
        val drawH = pillH * scale
        skipButtonRect.set(
            clockCenterX - drawW / 2f,
            bottomSkipCenterY - drawH / 2f,
            clockCenterX + drawW / 2f,
            bottomSkipCenterY + drawH / 2f
        )

        skipFillPaint.shader = LinearGradient(
            skipButtonRect.left,
            skipButtonRect.top,
            skipButtonRect.right,
            skipButtonRect.bottom,
            intArrayOf(Color.parseColor("#E0131A29"), Color.parseColor("#E01B2438")),
            null,
            Shader.TileMode.CLAMP
        )

        if (isReady) {
            canvas.drawRoundRect(skipButtonRect, radius, radius, skipGlowPaint)
            skipBorderPaint.shader = LinearGradient(
                skipButtonRect.left,
                skipButtonRect.top,
                skipButtonRect.right,
                skipButtonRect.bottom,
                intArrayOf(
                    Color.argb((modAlpha * 0.72f).toInt(), 56, 189, 248),
                    Color.argb((modAlpha * 0.72f).toInt(), 99, 102, 241)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        } else {
            skipBorderPaint.shader = null
            skipBorderPaint.color = Color.argb((modAlpha * 0.22f).toInt(), 255, 255, 255)
        }

        canvas.drawRoundRect(skipButtonRect, radius, radius, skipFillPaint)
        canvas.drawRoundRect(skipButtonRect, radius, radius, skipBorderPaint)

        val contentStartX = skipButtonRect.left + (drawW - (iconW + iconGap + textW)) / 2f
        if (isReady) {
            val ix = contentStartX
            val iy = bottomSkipCenterY
            val s = dp(6.5f)
            skipIconPath.reset()
            skipIconPath.moveTo(ix, iy - s)
            skipIconPath.lineTo(ix + s * 1.45f, iy)
            skipIconPath.lineTo(ix, iy + s)
            skipIconPath.close()
            skipIconPaint.color = Color.argb(modAlpha, 56, 189, 248)
            canvas.drawPath(skipIconPath, skipIconPaint)
            canvas.drawRoundRect(
                ix + s * 1.72f,
                iy - s,
                ix + s * 2.15f,
                iy + s,
                dp(1.2f),
                dp(1.2f),
                skipIconPaint
            )
        }

        val fm = skipTextPaint.fontMetrics
        val baseY = bottomSkipCenterY - (fm.ascent + fm.descent) / 2f
        skipTextPaint.color = if (isReady) {
            Color.argb(modAlpha, 237, 242, 250)
        } else {
            Color.argb((modAlpha * 0.65f).toInt(), 155, 167, 188)
        }
        canvas.drawText(label, contentStartX + iconW + iconGap, baseY, skipTextPaint)
    }

    private fun drawChronoEclipseOverlay(canvas: Canvas) {
        if (chronoDetector.phase != ChronoEclipseDetector.Phase.ARMED) return

        canvas.drawCircle(minuteCenter.x, minuteCenter.y, orbitRadius, orbitTrackPaint)

        val sweep = chronoDetector.accumulatedDegrees
        if (sweep != 0f) {
            arcBounds.set(
                minuteCenter.x - orbitRadius,
                minuteCenter.y - orbitRadius,
                minuteCenter.x + orbitRadius,
                minuteCenter.y + orbitRadius
            )
            val clampedSweep = sweep.coerceIn(-360f, 360f)
            canvas.drawArc(arcBounds, chronoDetector.sweepStartAngleDeg, clampedSweep, false, orbitGlowPaint)
            canvas.drawArc(arcBounds, chronoDetector.sweepStartAngleDeg, clampedSweep, false, orbitProgressPaint)

            // Luminous leading tip dot
            val tipRad = Math.toRadians((chronoDetector.sweepStartAngleDeg + clampedSweep).toDouble())
            val tipX = minuteCenter.x + (cos(tipRad) * orbitRadius).toFloat()
            val tipY = minuteCenter.y + (sin(tipRad) * orbitRadius).toFloat()
            canvas.drawCircle(tipX, tipY, dp(3.8f), tipDotPaint)
        }
    }

    private fun drawRhythmRipple(canvas: Canvas) {
        val center = rippleCenter ?: return
        if (rippleStartedAtMs < 0L) return
        val age = (SystemClock.uptimeMillis() - rippleStartedAtMs).toFloat()
        val progress = (age / 650f).coerceIn(0f, 1f)
        if (progress >= 1f) return

        val radius = dp(18f) + progress * dp(54f)
        val alpha = ((1f - progress) * 155f).toInt().coerceIn(0, 155)
        ripplePaint.color = Color.argb(alpha, 56, 189, 248)
        canvas.drawCircle(center.x, center.y, radius, ripplePaint)
    }

    private fun drawHourBridgeOverlay(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        when (holdDetector.phase) {
            HourToMinuteHoldDetector.Phase.HOLDING_HOUR -> {
                val p = holdDetector.hourHoldProgress(now)
                val r = dp(48f)
                arcBounds.set(
                    clockCenterX - r,
                    (hourZone.top + hourZone.bottom) / 2f - r,
                    clockCenterX + r,
                    (hourZone.top + hourZone.bottom) / 2f + r
                )
                canvas.drawArc(arcBounds, -90f, 360f * p, false, orbitGlowPaint)
                canvas.drawArc(arcBounds, -90f, 360f * p, false, orbitProgressPaint)
            }

            HourToMinuteHoldDetector.Phase.HOUR_ARMED,
            HourToMinuteHoldDetector.Phase.HOLDING_MINUTE -> {
                val hCy = (hourZone.top + hourZone.bottom) / 2f
                val mCy = minuteCenter.y
                canvas.drawLine(clockCenterX, hCy + dp(24f), clockCenterX, mCy - dp(24f), bridgePaint)
                canvas.drawCircle(minuteCenter.x, minuteCenter.y, dp(52f), orbitTrackPaint)

                if (holdDetector.phase == HourToMinuteHoldDetector.Phase.HOLDING_MINUTE) {
                    val p = holdDetector.minuteHoldProgress(now)
                    val r = dp(52f)
                    arcBounds.set(
                        minuteCenter.x - r,
                        minuteCenter.y - r,
                        minuteCenter.x + r,
                        minuteCenter.y + r
                    )
                    canvas.drawArc(arcBounds, -90f, 360f * p, false, orbitGlowPaint)
                    canvas.drawArc(arcBounds, -90f, 360f * p, false, orbitProgressPaint)
                }
            }

            else -> Unit
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (unlockedAlready) return true
        val point = PointF2(event.x, event.y)
        val now = SystemClock.uptimeMillis()

        // Isolate touches on the YouTube Skip-Ad pill so they never confuse unlock gestures
        if (config.enableYouTubeAdSkip && !practiceMode && youTubeAdStatus is YouTubeAdStatus.SKIPPABLE && !skipButtonRect.isEmpty) {
            val pad = dp(10f)
            val hit = point.x in (skipButtonRect.left - pad)..(skipButtonRect.right + pad) &&
                point.y in (skipButtonRect.top - pad)..(skipButtonRect.bottom + pad)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (hit) {
                    skipButtonPressed = true
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> if (skipButtonPressed) {
                    if (!hit) {
                        skipButtonPressed = false
                        invalidate()
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> if (skipButtonPressed) {
                    skipButtonPressed = false
                    if (hit) {
                        performUnlockHaptic()
                        onSkipYouTubeAd()
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> if (skipButtonPressed) {
                    skipButtonPressed = false
                    invalidate()
                    return true
                }
            }
        }

        when (config.unlockMode) {
            UnlockMode.CHRONO_ECLIPSE -> handleChronoTouch(event.actionMasked, point, now)
            UnlockMode.RHYTHM_KNOCK -> handleRhythmTouch(event.actionMasked, point, now)
            UnlockMode.HOUR_TO_MINUTE_HOLD -> handleHoldTouch(event.actionMasked, point, now)
        }

        return true
    }

    private fun handleChronoTouch(action: Int, point: PointF2, now: Long) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                val res = chronoDetector.onDown(point, now, hourZone, minuteCenter, orbitRadius)
                if (res.armedJustNow) {
                    performTickHaptic()
                    scheduleGestureTick()
                }
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val res = chronoDetector.onMove(point, now, minuteCenter, orbitRadius)
                if (res.hapticTick) performTickHaptic()
                if (res.unlocked) triggerUnlock()
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                chronoDetector.onUp(now)
                invalidate()
            }
        }
    }

    private fun handleRhythmTouch(action: Int, point: PointF2, now: Long) {
        if (action == MotionEvent.ACTION_DOWN) {
            val res = rhythmDetector.onTap(now)
            if (res.doubleTapRecognized) {
                rippleCenter = point
                rippleStartedAtMs = now
                performTickHaptic()
                scheduleGestureTick()
            }
            if (res.unlocked) {
                triggerUnlock()
            }
            invalidate()
        }
    }

    private fun handleHoldTouch(action: Int, point: PointF2, now: Long) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                holdDetector.onDown(point, now, hourZone)
                if (holdDetector.phase == HourToMinuteHoldDetector.Phase.HOLDING_HOUR) {
                    scheduleGestureTick()
                }
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val res = holdDetector.onMove(point, now, hourZone, minuteZone)
                if (res.hourArmedJustNow) performTickHaptic()
                if (res.unlocked) triggerUnlock()
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                holdDetector.onUp()
                invalidate()
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                if (volumeDetector.onVolumeDown(SystemClock.uptimeMillis())) {
                    triggerUnlock()
                    return true
                }
            }
            if (!practiceMode && event.keyCode == KeyEvent.KEYCODE_BACK) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun scheduleGestureTick() {
        handler.removeCallbacks(gestureTickRunnable)
        handler.postDelayed(gestureTickRunnable, 16L)
    }

    private fun triggerUnlock() {
        if (unlockedAlready) return
        unlockedAlready = true
        performUnlockHaptic()
        handler.removeCallbacks(gestureTickRunnable)
        onUnlocked()
    }

    private fun performTickHaptic() {
        if (!config.hapticFeedback) return
        val vibrator = resolveVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun performUnlockHaptic() {
        if (!config.hapticFeedback) return
        val vibrator = resolveVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(40L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun resolveVibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)
}
