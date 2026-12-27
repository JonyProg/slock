package com.jonyprog.slock.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.jonyprog.slock.R
import com.jonyprog.slock.domain.LockTriggerMode
import com.jonyprog.slock.domain.unlock.BubbleTapRouter
import kotlin.math.abs

/**
 * Ultra-lean pure Android View floating overlay bubble (no Compose overhead).
 * - Freely draggable anywhere on screen, saving its normalized position.
 * - Supports configurable [LockTriggerMode] via [BubbleTapRouter]:
 *     * MENU_TAP:        short tap opens the action pill (Sperren / Einstellungen / Schließen)
 *     * SINGLE_TAP_LOCK: short tap locks immediately; long-press opens the action pill
 *     * DOUBLE_TAP_LOCK: double tap locks immediately; single tap opens the action pill
 */
class FloatingBubbleController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val initialXFraction: Float,
    private val initialYFraction: Float,
    private var lockTriggerMode: LockTriggerMode,
    private val onLockRequested: () -> Unit,
    private val onCloseRequested: () -> Unit,
    private val onSettingsRequested: () -> Unit,
    private val onPositionChanged: (xFraction: Float, yFraction: Float) -> Unit
) {
    private val bubbleSizePx = dp(52)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())
    private val tapRouter = BubbleTapRouter(doubleTapWindowMs = DOUBLE_TAP_WINDOW_MS)

    private var rootView: View? = null
    private var menuView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isMenuOpen = false
    private var longPressTriggered = false

    private val longPressRunnable = Runnable {
        longPressTriggered = true
        if (tapRouter.onLongPress() == BubbleTapRouter.Action.OPEN_MENU) {
            toggleMenu()
        }
    }

    private val doubleTapTimeoutRunnable = Runnable {
        val action = tapRouter.onDoubleTapTimeout(lockTriggerMode, SystemClock.uptimeMillis())
        if (action == BubbleTapRouter.Action.OPEN_MENU) {
            toggleMenu()
        }
    }

    fun updateLockTriggerMode(mode: LockTriggerMode) {
        lockTriggerMode = mode
        handler.removeCallbacks(doubleTapTimeoutRunnable)
        tapRouter.reset()
    }

    fun attach() {
        if (rootView != null) return

        val (screenW, screenH) = screenSize()
        val maxX = (screenW - bubbleSizePx).coerceAtLeast(0)
        val maxY = (screenH - bubbleSizePx).coerceAtLeast(0)
        val startX = (initialXFraction.coerceIn(0f, 1f) * maxX).toInt()
        val startY = (initialYFraction.coerceIn(0f, 1f) * maxY).toInt()

        val bubble = createBubbleView()
        val params = WindowManager.LayoutParams(
            bubbleSizePx,
            bubbleSizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = startY
        }

        attachDragAndTapListener(bubble, params)
        runCatching {
            windowManager.addView(bubble, params)
            rootView = bubble
            layoutParams = params
        }
    }

    fun detach() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(doubleTapTimeoutRunnable)
        tapRouter.reset()
        collapseMenu()
        val view = rootView
        rootView = null
        layoutParams = null
        if (view != null) {
            runCatching {
                windowManager.removeView(view)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createBubbleView(): View {
        val container = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            contentDescription = "sLock schwebendes Menü"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6131722"))
                setStroke(dp(1.2f), Color.parseColor("#6638BDF8"))
            }
            elevation = dp(8).toFloat()
        }
        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_slock_key)
            contentDescription = null
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val iconSize = dp(24)
        container.addView(icon, LinearLayout.LayoutParams(iconSize, iconSize))
        return container
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragAndTapListener(view: View, params: WindowManager.LayoutParams) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    longPressTriggered = false
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        handler.removeCallbacks(longPressRunnable)
                        handler.removeCallbacks(doubleTapTimeoutRunnable)
                        tapRouter.reset()
                        if (isMenuOpen) collapseMenu()
                    }
                    if (isDragging) {
                        val (screenW, screenH) = screenSize()
                        val maxX = (screenW - bubbleSizePx).coerceAtLeast(0)
                        val maxY = (screenH - bubbleSizePx).coerceAtLeast(0)
                        params.x = (startX + dx.toInt()).coerceIn(0, maxX)
                        params.y = (startY + dy.toInt()).coerceIn(0, maxY)
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (isDragging) {
                        val (screenW, screenH) = screenSize()
                        val maxX = (screenW - bubbleSizePx).coerceAtLeast(1)
                        val maxY = (screenH - bubbleSizePx).coerceAtLeast(1)
                        onPositionChanged(
                            (params.x.toFloat() / maxX).coerceIn(0f, 1f),
                            (params.y.toFloat() / maxY).coerceIn(0f, 1f)
                        )
                    } else if (!longPressTriggered) {
                        view.performClick()
                        handleShortTap(SystemClock.uptimeMillis())
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    true
                }

                else -> false
            }
        }
    }

    private fun handleShortTap(nowMs: Long) {
        when (tapRouter.onShortTap(lockTriggerMode, nowMs)) {
            BubbleTapRouter.Action.OPEN_MENU -> toggleMenu()
            BubbleTapRouter.Action.LOCK_NOW -> {
                handler.removeCallbacks(doubleTapTimeoutRunnable)
                collapseMenu()
                onLockRequested()
            }
            BubbleTapRouter.Action.WAIT_FOR_DOUBLE_TAP -> {
                handler.removeCallbacks(doubleTapTimeoutRunnable)
                handler.postDelayed(doubleTapTimeoutRunnable, DOUBLE_TAP_WINDOW_MS)
            }
            BubbleTapRouter.Action.NONE -> Unit
        }
    }

    private fun toggleMenu() {
        if (isMenuOpen) collapseMenu() else expandMenu()
    }

    private fun expandMenu() {
        val bubbleParams = layoutParams ?: return
        val (screenW, screenH) = screenSize()

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(Color.parseColor("#F5131722"))
                setStroke(dp(1), Color.parseColor("#2A3348"))
            }
            elevation = dp(12).toFloat()
        }

        // Primary action: Lock screen
        val lockButton = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = "Bildschirm sperren"
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#38BDF8"))
            }
            setOnClickListener {
                collapseMenu()
                onLockRequested()
            }
        }
        lockButton.addView(
            ImageView(context).apply {
                setImageResource(R.drawable.ic_lock_screen)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            LinearLayout.LayoutParams(dp(16), dp(16))
        )
        lockButton.addView(
            TextView(context).apply {
                text = "Sperren"
                setTextColor(Color.parseColor("#0A0C12"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                paint.isFakeBoldText = true
                setPadding(dp(6), 0, 0, 0)
            }
        )

        // Settings icon button
        val settingsButton = ImageView(context).apply {
            setImageResource(R.drawable.ic_settings_gear)
            contentDescription = "sLock Einstellungen öffnen"
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1B2030"))
            }
            setOnClickListener {
                collapseMenu()
                onSettingsRequested()
            }
        }

        // Close / stop overlay action
        val closeButton = ImageView(context).apply {
            setImageResource(R.drawable.ic_close_overlay)
            contentDescription = "Overlay schließen"
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A161A"))
            }
            setOnClickListener {
                collapseMenu()
                onCloseRequested()
            }
        }

        pill.addView(lockButton)
        pill.addView(
            settingsButton,
            LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(8) }
        )
        pill.addView(
            closeButton,
            LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(6) }
        )

        pill.measure(
            View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(screenH, View.MeasureSpec.AT_MOST)
        )
        val pillW = pill.measuredWidth
        val pillH = pill.measuredHeight
        val gap = dp(10)

        val placeLeftOfBubble = bubbleParams.x > (screenW / 2)
        val rawX = if (placeLeftOfBubble) {
            bubbleParams.x - pillW - gap
        } else {
            bubbleParams.x + bubbleSizePx + gap
        }
        val clampedX = rawX.coerceIn(dp(12), (screenW - pillW - dp(12)).coerceAtLeast(dp(12)))
        val rawY = bubbleParams.y + (bubbleSizePx - pillH) / 2
        val clampedY = rawY.coerceIn(dp(36), (screenH - pillH - dp(36)).coerceAtLeast(dp(36)))

        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clampedX
            y = clampedY
        }

        runCatching {
            windowManager.addView(pill, menuParams)
            menuView = pill
            isMenuOpen = true
        }
    }

    private fun collapseMenu() {
        val view = menuView
        menuView = null
        isMenuOpen = false
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).toInt()

    companion object {
        private const val DOUBLE_TAP_WINDOW_MS = 320L
        private const val LONG_PRESS_MS = 450L
    }
}
