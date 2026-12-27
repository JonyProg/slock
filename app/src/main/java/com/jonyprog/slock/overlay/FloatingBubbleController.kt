package com.jonyprog.slock.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.jonyprog.slock.R
import com.jonyprog.slock.domain.LockTriggerMode
import com.jonyprog.slock.domain.unlock.BubbleTapRouter
import kotlin.math.abs

/**
 * Flagship floating Eclipse Orb & vertical Glassmorphic "Obsidian Command Dock".
 * Pure Android View implementation (zero Compose overhead).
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
    private val orbWindowSizePx = dp(64)
    private val edgeMarginPx = dp(6)
    private val topSafeMarginPx = dp(38)
    private val bottomSafeMarginPx = dp(48)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())
    private val tapRouter = BubbleTapRouter(doubleTapWindowMs = DOUBLE_TAP_WINDOW_MS)

    private var orbView: EclipseOrbView? = null
    private var menuView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var snapAnimator: ValueAnimator? = null
    private var isMenuOpen = false
    private var longPressTriggered = false

    private val longPressRunnable = Runnable {
        longPressTriggered = true
        orbView?.setPressedVisual(false)
        orbView?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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
        if (orbView != null) return

        val (screenW, screenH) = screenSize()
        val maxX = (screenW - orbWindowSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val maxY = (screenH - orbWindowSizePx - bottomSafeMarginPx).coerceAtLeast(topSafeMarginPx)
        val startX = (edgeMarginPx + initialXFraction.coerceIn(0f, 1f) * (maxX - edgeMarginPx)).toInt()
        val startY = (topSafeMarginPx + initialYFraction.coerceIn(0f, 1f) * (maxY - topSafeMarginPx)).toInt()

        val orb = EclipseOrbView(context)
        val params = WindowManager.LayoutParams(
            orbWindowSizePx,
            orbWindowSizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = startY
        }

        attachDragAndTapListener(orb, params)
        runCatching {
            windowManager.addView(orb, params)
            orbView = orb
            layoutParams = params
        }
    }

    fun detach() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(doubleTapTimeoutRunnable)
        snapAnimator?.cancel()
        snapAnimator = null
        tapRouter.reset()
        collapseMenu(immediate = true)
        val view = orbView
        orbView = null
        layoutParams = null
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragAndTapListener(view: EclipseOrbView, params: WindowManager.LayoutParams) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    longPressTriggered = false
                    view.setPressedVisual(true)
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        view.setPressedVisual(false)
                        handler.removeCallbacks(longPressRunnable)
                        handler.removeCallbacks(doubleTapTimeoutRunnable)
                        tapRouter.reset()
                        if (isMenuOpen) collapseMenu(immediate = false)
                    }
                    if (isDragging) {
                        val (screenW, screenH) = screenSize()
                        val minX = edgeMarginPx
                        val maxX = (screenW - orbWindowSizePx - edgeMarginPx).coerceAtLeast(minX)
                        val maxY = (screenH - orbWindowSizePx - bottomSafeMarginPx).coerceAtLeast(topSafeMarginPx)
                        params.x = (startX + dx.toInt()).coerceIn(minX, maxX)
                        params.y = (startY + dy.toInt()).coerceIn(topSafeMarginPx, maxY)
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    view.setPressedVisual(false)
                    if (isDragging) {
                        snapOrbToNearestEdge(view, params)
                    } else if (!longPressTriggered) {
                        view.performClick()
                        handleShortTap(SystemClock.uptimeMillis())
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    view.setPressedVisual(false)
                    true
                }

                else -> false
            }
        }
    }

    private fun snapOrbToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        val (screenW, screenH) = screenSize()
        val minX = edgeMarginPx
        val maxX = (screenW - orbWindowSizePx - edgeMarginPx).coerceAtLeast(minX)
        val targetX = if (params.x + orbWindowSizePx / 2 > screenW / 2) maxX else minX
        val startX = params.x

        val maxY = (screenH - orbWindowSizePx - bottomSafeMarginPx).coerceAtLeast(topSafeMarginPx)
        val yFrac = ((params.y - topSafeMarginPx).toFloat() / (maxY - topSafeMarginPx).coerceAtLeast(1)).coerceIn(0f, 1f)
        val xFrac = if (targetX == minX) 0f else 1f
        onPositionChanged(xFrac, yFrac)

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = 230L
            interpolator = OvershootInterpolator(0.55f)
            addUpdateListener { anim ->
                params.x = (anim.animatedValue as Int).coerceIn(minX, maxX)
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun handleShortTap(nowMs: Long) {
        when (tapRouter.onShortTap(lockTriggerMode, nowMs)) {
            BubbleTapRouter.Action.OPEN_MENU -> toggleMenu()
            BubbleTapRouter.Action.LOCK_NOW -> {
                handler.removeCallbacks(doubleTapTimeoutRunnable)
                collapseMenu(immediate = true)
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
        if (isMenuOpen) collapseMenu(immediate = false) else expandMenu()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun expandMenu() {
        val bubbleParams = layoutParams ?: return
        val (screenW, screenH) = screenSize()

        val dockWidth = dp(200)
        val dock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = createDockBackground()
            elevation = dp(18).toFloat()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                outlineAmbientShadowColor = Color.parseColor("#D9000000")
                outlineSpotShadowColor = Color.parseColor("#D9000000")
            }
        }

        // Primary action: Lock screen (gradient pill button)
        val lockButton = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = "Bildschirm sperren"
            setPadding(dp(14), dp(0), dp(14), dp(0))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0EA5E9"))
            ).apply {
                cornerRadius = dp(16).toFloat()
            }
            setOnClickListener {
                collapseMenu(immediate = true)
                onLockRequested()
            }
        }
        lockButton.addView(
            ImageView(context).apply {
                setImageResource(R.drawable.ic_lock_screen)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            LinearLayout.LayoutParams(dp(18), dp(18))
        )
        lockButton.addView(
            TextView(context).apply {
                text = "Sperren"
                setTextColor(Color.parseColor("#040812"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                paint.isFakeBoldText = true
                setPadding(dp(10), 0, 0, 0)
            }
        )
        dock.addView(lockButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)))

        // Subtle divider
        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#1AFFFFFF"))
        }
        dock.addView(
            divider,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(0.75f).coerceAtLeast(1)).apply {
                setMargins(dp(8), dp(7), dp(8), dp(5))
            }
        )

        // Secondary action: Settings
        dock.addView(
            createDockRow(
                label = "Einstellungen",
                contentDesc = "sLock Einstellungen öffnen",
                iconRes = R.drawable.ic_settings_gear,
                badgeBgHex = "#14FFFFFF",
                labelHex = "#EDF2FA",
                onClick = {
                    collapseMenu(immediate = true)
                    onSettingsRequested()
                }
            ),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
        )

        // Destructive action: Close / stop overlay
        dock.addView(
            createDockRow(
                label = "Beenden",
                contentDesc = "Overlay schließen",
                iconRes = R.drawable.ic_close_overlay,
                badgeBgHex = "#1EEF4444",
                labelHex = "#FCA5A5",
                onClick = {
                    collapseMenu(immediate = true)
                    onCloseRequested()
                }
            ),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                topMargin = dp(2)
            }
        )

        // Dismiss immediately on outside touch
        dock.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                collapseMenu(immediate = false)
                true
            } else {
                false
            }
        }

        dock.measure(
            View.MeasureSpec.makeMeasureSpec(dockWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(screenH, View.MeasureSpec.AT_MOST)
        )
        val dockH = dock.measuredHeight
        val gap = dp(10)

        val placeLeftOfOrb = (bubbleParams.x + orbWindowSizePx / 2) > (screenW / 2)
        val rawX = if (placeLeftOfOrb) {
            bubbleParams.x - dockWidth - gap
        } else {
            bubbleParams.x + orbWindowSizePx + gap
        }
        val clampedX = rawX.coerceIn(dp(12), (screenW - dockWidth - dp(12)).coerceAtLeast(dp(12)))
        val rawY = bubbleParams.y + (orbWindowSizePx - dockH) / 2
        val clampedY = rawY.coerceIn(dp(44), (screenH - dockH - dp(56)).coerceAtLeast(dp(44)))

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0

        val menuParams = WindowManager.LayoutParams(
            dockWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clampedX
            y = clampedY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = dp(18)
            }
        }

        // Prepare entrance animation
        val slideFromX = if (placeLeftOfOrb) dp(10).toFloat() else -dp(10).toFloat()
        dock.alpha = 0f
        dock.scaleX = 0.88f
        dock.scaleY = 0.88f
        dock.translationX = slideFromX
        dock.pivotX = if (placeLeftOfOrb) dockWidth.toFloat() else 0f
        dock.pivotY = dockH / 2f

        runCatching {
            windowManager.addView(dock, menuParams)
            menuView = dock
            isMenuOpen = true
            orbView?.setMenuOpen(true)
            dock.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .setDuration(175L)
                .setInterpolator(DecelerateInterpolator(2.2f))
                .start()
        }
    }

    private fun createDockRow(
        label: String,
        contentDesc: String,
        iconRes: Int,
        badgeBgHex: String,
        labelHex: String,
        onClick: () -> Unit
    ): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = contentDesc
            setPadding(dp(8), dp(0), dp(12), dp(0))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.TRANSPARENT)
            }
            setOnClickListener { onClick() }
        }
        val badge = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(badgeBgHex))
            }
        }
        badge.addView(
            ImageView(context).apply {
                setImageResource(iconRes)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        )
        row.addView(badge, LinearLayout.LayoutParams(dp(30), dp(30)))
        row.addView(
            TextView(context).apply {
                text = label
                setTextColor(Color.parseColor(labelHex))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(10), 0, 0, 0)
            }
        )
        return row
    }

    private fun createDockBackground(): LayerDrawable {
        val outerBorder = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#3DFFFFFF"),
                Color.parseColor("#2A38BDF8"),
                Color.parseColor("#14FFFFFF")
            )
        ).apply {
            cornerRadius = dp(24).toFloat()
        }
        val innerFill = GradientDrawable().apply {
            cornerRadius = dp(23).toFloat()
            setColor(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Color.parseColor("#DC0D111B")
                } else {
                    Color.parseColor("#F50D111B")
                }
            )
        }
        return LayerDrawable(arrayOf(outerBorder, innerFill)).apply {
            val inset = dp(1)
            setLayerInset(1, inset, inset, inset, inset)
        }
    }

    private fun collapseMenu(immediate: Boolean) {
        val view = menuView ?: run {
            isMenuOpen = false
            orbView?.setMenuOpen(false)
            return
        }
        menuView = null
        isMenuOpen = false
        orbView?.setMenuOpen(false)

        if (immediate) {
            runCatching { windowManager.removeView(view) }
            return
        }

        view.animate()
            .alpha(0f)
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(115L)
            .withEndAction {
                runCatching { windowManager.removeView(view) }
            }
            .start()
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
