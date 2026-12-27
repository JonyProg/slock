package com.jonyprog.slock.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import com.jonyprog.slock.R

/**
 * 5-layer Dual-Contrast Floating Eclipse Orb matching Icon 2 ("Eclipse Keyhole").
 * High legibility on both pure YouTube black (#000000) and white apps (#FFFFFF).
 */
class EclipseOrbView(context: Context) : View(context) {

    private var menuOpen = false
    private var pressedVisual = false

    private val darkShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val coronaPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val isolationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(0.8f)
        color = Color.parseColor("#D904060A")
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.6f)
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(0.9f)
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#3DFFFFFF")
    }
    private val specularRect = RectF()
    private val emblem: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_eclipse_keyhole)

    init {
        contentDescription = "sLock schwebendes Menü"
        alpha = 0.94f
    }

    fun setMenuOpen(open: Boolean) {
        if (menuOpen == open) return
        menuOpen = open
        val targetScale = if (open) 1.04f else 1.0f
        animate()
            .scaleX(targetScale)
            .scaleY(targetScale)
            .alpha(if (open) 1.0f else 0.94f)
            .setDuration(140L)
            .start()
        rebuildShaders(width.toFloat(), height.toFloat())
        invalidate()
    }

    fun setPressedVisual(pressed: Boolean) {
        if (pressedVisual == pressed) return
        pressedVisual = pressed
        val targetScale = when {
            pressed -> 0.92f
            menuOpen -> 1.04f
            else -> 1.0f
        }
        animate()
            .scaleX(targetScale)
            .scaleY(targetScale)
            .alpha(if (pressed || menuOpen) 1.0f else 0.94f)
            .setDuration(90L)
            .start()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaders(w.toFloat(), h.toFloat())
    }

    private fun rebuildShaders(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f

        // Layer 1a: dark shadow ring for bright/white backgrounds
        darkShadowPaint.shader = RadialGradient(
            cx,
            cy + dp(1.5f),
            dp(31.5f),
            intArrayOf(
                Color.parseColor("#88000000"),
                Color.parseColor("#33000000"),
                Color.parseColor("#00000000")
            ),
            floatArrayOf(0.68f, 0.85f, 1.0f),
            Shader.TileMode.CLAMP
        )

        // Layer 1b: luminous cyan-indigo corona for dark/YouTube backgrounds
        coronaPaint.shader = RadialGradient(
            cx,
            cy,
            dp(31f),
            intArrayOf(
                if (menuOpen) Color.parseColor("#8038BDF8") else Color.parseColor("#5C38BDF8"),
                Color.parseColor("#1F6366F1"),
                Color.parseColor("#0038BDF8")
            ),
            floatArrayOf(0.70f, 0.86f, 1.0f),
            Shader.TileMode.CLAMP
        )

        // Layer 3: eclipse gradient ring
        val r = dp(24.4f)
        ringPaint.shader = LinearGradient(
            cx - r,
            cy - r,
            cx + r,
            cy + r,
            if (menuOpen) {
                intArrayOf(
                    Color.parseColor("#E0F2FE"),
                    Color.parseColor("#7DD3FC"),
                    Color.parseColor("#6366F1"),
                    Color.parseColor("#A5B4FC")
                )
            } else {
                intArrayOf(
                    Color.parseColor("#A5F3FC"),
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#6366F1"),
                    Color.parseColor("#818CF8")
                )
            },
            floatArrayOf(0f, 0.32f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )

        // Layer 4: obsidian glass core
        corePaint.shader = RadialGradient(
            cx - dp(5f),
            cy - dp(6f),
            dp(28f),
            intArrayOf(
                Color.parseColor("#F51A2438"),
                Color.parseColor("#FC06080E")
            ),
            null,
            Shader.TileMode.CLAMP
        )

        val specR = dp(21.6f)
        specularRect.set(cx - specR, cy - specR, cx + specR, cy + specR)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f

        // 1. Dual-contrast outer halo
        canvas.drawCircle(cx, cy + dp(1.5f), dp(31.5f), darkShadowPaint)
        canvas.drawCircle(cx, cy, dp(31f), coronaPaint)

        // 2. Dark isolation hairline (prevents glow washout on white screens)
        canvas.drawCircle(cx, cy, dp(25.8f), isolationPaint)

        // 3. Obsidian glass core
        canvas.drawCircle(cx, cy, dp(23.1f), corePaint)

        // 4. Luminous gradient eclipse ring
        canvas.drawCircle(cx, cy, dp(24.4f), ringPaint)

        // 5. Top specular glass arc
        canvas.drawArc(specularRect, 215f, 110f, false, specularPaint)

        // 6. Crisp metallic Eclipse Keyhole emblem (22dp)
        val icon = emblem ?: return
        val half = (dp(22f) / 2f).toInt()
        icon.setBounds(cx.toInt() - half, cy.toInt() - half, cx.toInt() + half, cy.toInt() + half)
        icon.draw(canvas)
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)
}
