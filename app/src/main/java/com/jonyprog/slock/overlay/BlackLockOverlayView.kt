package com.jonyprog.slock.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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
import com.jonyprog.slock.domain.BurnInShiftCalculator
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.UnlockMode
import com.jonyprog.slock.domain.unlock.ChronoEclipseDetector
import com.jonyprog.slock.domain.unlock.HourToMinuteHoldDetector
import com.jonyprog.slock.domain.unlock.PointF2
import com.jonyprog.slock.domain.unlock.RectZone
import com.jonyprog.slock.domain.unlock.RhythmKnockDetector
import com.jonyprog.slock.domain.unlock.VolumeEmergencyDetector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure lightweight Android View for the OLED black lockscreen.
 * Zero Compose tree overhead while locked over YouTube in the gym.
 * Also reusable inside the in-app "Entsperren üben" practice mode.
 */
@SuppressLint("ViewConstructor")
class BlackLockOverlayView(
    context: Context,
    private var config: SlockConfig,
    private val practiceMode: Boolean = false,
    private val onUnlocked: () -> Unit
) : View(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val chronoDetector = ChronoEclipseDetector()
    private val rhythmDetector = RhythmKnockDetector()
    private val holdDetector = HourToMinuteHoldDetector()
    private val volumeDetector = VolumeEmergencyDetector()

    private val hourFormat = SimpleDateFormat("HH", Locale.GERMANY)
    private val minuteFormat = SimpleDateFormat("mm", Locale.GERMANY)
    private val dateFormat = SimpleDateFormat("EEE, d. MMM", Locale.GERMANY)

    private var unlockedAlready = false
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
    private var shiftXPx = 0f
    private var shiftYPx = 0f

    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }

    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val orbitTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val orbitProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val arcBounds = RectF()

    private val clockRefreshRunnable = object : Runnable {
        override fun run() {
            updateClockShift()
            invalidate()
            handler.postDelayed(this, 15_000L)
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
        updatePaintTheme()
    }

    fun updateConfig(newConfig: SlockConfig) {
        config = newConfig
        resetDetectors()
        updatePaintTheme()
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
        invalidate()
    }

    private fun updatePaintTheme() {
        val textAlpha = if (config.dimOledScreen && !practiceMode) 150 else 220
        val secondaryAlpha = if (config.dimOledScreen && !practiceMode) 95 else 155

        clockPaint.color = Color.argb(textAlpha, 212, 222, 240)
        clockPaint.textSize = sp(114f)
        datePaint.color = Color.argb(secondaryAlpha, 140, 150, 168)
        datePaint.textSize = sp(16f)
        hintPaint.color = Color.argb(120, 140, 150, 168)
        hintPaint.textSize = sp(13f)

        orbitTrackPaint.color = Color.argb(72, 140, 150, 168)
        orbitTrackPaint.strokeWidth = dp(3f)

        orbitProgressPaint.strokeWidth = dp(4.5f)
        bridgePaint.color = Color.argb(165, 56, 189, 248)
        bridgePaint.strokeWidth = dp(3f)
        ripplePaint.strokeWidth = dp(2.5f)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
        updateClockShift()
        handler.post(clockRefreshRunnable)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(clockRefreshRunnable)
        handler.removeCallbacks(gestureTickRunnable)
        super.onDetachedFromWindow()
    }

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
        val clockMiddleY = (h * 0.44f) + shiftYPx

        val digitHalf = sp(56f)
        val rowGap = dp(18f)

        hourBaselineY = clockMiddleY - rowGap / 2f
        minuteBaselineY = clockMiddleY + sp(104f) + rowGap / 2f
        dateBaselineY = minuteBaselineY + dp(40f)

        val zoneHalfW = dp(104f)
        hourZone = RectZone(
            left = clockCenterX - zoneHalfW,
            top = hourBaselineY - sp(106f),
            right = clockCenterX + zoneHalfW,
            bottom = hourBaselineY + dp(12f)
        )
        minuteZone = RectZone(
            left = clockCenterX - zoneHalfW,
            top = minuteBaselineY - sp(100f),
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
        // Pure OLED #000000 background keeps OLED pixels off
        canvas.drawColor(Color.BLACK)

        if (config.showClock || practiceMode) {
            val nowDate = Date()
            val hh = hourFormat.format(nowDate)
            val mm = minuteFormat.format(nowDate)
            val dateText = dateFormat.format(nowDate)

            canvas.drawText(hh, clockCenterX, hourBaselineY, clockPaint)
            canvas.drawText(mm, clockCenterX, minuteBaselineY, clockPaint)
            canvas.drawText(dateText, clockCenterX, dateBaselineY, datePaint)
        }

        when (config.unlockMode) {
            UnlockMode.CHRONO_ECLIPSE -> drawChronoEclipseOverlay(canvas)
            UnlockMode.RHYTHM_KNOCK -> drawRhythmRipple(canvas)
            UnlockMode.HOUR_TO_MINUTE_HOLD -> drawHourBridgeOverlay(canvas)
        }

        if (practiceMode) {
            canvas.drawText(
                config.unlockMode.gestureHint,
                width / 2f,
                height - dp(44f),
                hintPaint
            )
        }
    }

    private fun drawChronoEclipseOverlay(canvas: Canvas) {
        if (chronoDetector.phase != ChronoEclipseDetector.Phase.ARMED) return

        // Faint subtle ring around the minutes once unlocked by double-tap on hours
        canvas.drawCircle(minuteCenter.x, minuteCenter.y, orbitRadius, orbitTrackPaint)

        val sweep = chronoDetector.accumulatedDegrees
        if (sweep != 0f) {
            arcBounds.set(
                minuteCenter.x - orbitRadius,
                minuteCenter.y - orbitRadius,
                minuteCenter.x + orbitRadius,
                minuteCenter.y + orbitRadius
            )
            canvas.drawArc(
                arcBounds,
                chronoDetector.sweepStartAngleDeg,
                sweep.coerceIn(-360f, 360f),
                false,
                orbitProgressPaint
            )
        }
    }

    private fun drawRhythmRipple(canvas: Canvas) {
        val center = rippleCenter ?: return
        if (rippleStartedAtMs < 0L) return
        val age = (SystemClock.uptimeMillis() - rippleStartedAtMs).toFloat()
        val progress = (age / 650f).coerceIn(0f, 1f)
        if (progress >= 1f) return

        val radius = dp(18f) + progress * dp(54f)
        val alpha = ((1f - progress) * 145f).toInt().coerceIn(0, 145)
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

        when (config.unlockMode) {
            UnlockMode.CHRONO_ECLIPSE -> handleChronoTouch(event.actionMasked, point, now)
            UnlockMode.RHYTHM_KNOCK -> handleRhythmTouch(event.actionMasked, point, now)
            UnlockMode.HOUR_TO_MINUTE_HOLD -> handleHoldTouch(event.actionMasked, point, now)
        }

        // Always consume 100% of touch events so nothing reaches apps underneath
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
                // Consume back key while locked so accidental touches don't dismiss overlay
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
