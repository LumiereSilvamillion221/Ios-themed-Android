package com.lumiere.iosglass.glass

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import com.lumiere.iosglass.design.dp

/**
 * Liquid Glass surface. Layers, bottom to top:
 *  1. blurred, saturated backdrop slice (aligned to what is really behind the view)
 *  2. refraction rim: the backdrop re-drawn magnified in a thin band along the edge
 *  3. material tint
 *  4. top-lit gradient (light falling from above)
 *  5. specular edge: bright top-left / bottom-right, dim in between
 *  6. soft inner glow along the bottom edge
 *  plus an elevation shadow outside the shape.
 */
class GlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    enum class Material { REGULAR, CLEAR, DARK }

    var cornerRadiusPx: Float = context.dp(26f)
        set(value) { field = value; rebuild(); invalidateOutline(); invalidate() }

    var material: Material = Material.REGULAR
        set(value) { field = value; invalidate() }

    /** When false (e.g. overlays above other apps) only tint/specular are drawn; blur comes from the window. */
    var useBackdrop: Boolean = true
        set(value) { field = value; invalidate() }

    private val shape = Path()
    private val inner = Path()
    private val rect = RectF()
    private val innerRect = RectF()
    private val loc = IntArray(2)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmp = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val rimBmp = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bottomGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val borderW = context.dp(1.1f)
    private val rimW = context.dp(9f)

    init {
        setWillNotDraw(false)
        clipChildren = false
        elevation = context.dp(8f)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx.coerceAtMost(minOf(view.width, view.height) / 2f))
                outline.alpha = 1f
            }
        }
        if (Build.VERSION.SDK_INT >= 28) {
            outlineAmbientShadowColor = Color.argb(40, 0, 0, 0)
            outlineSpotShadowColor = Color.argb(90, 0, 0, 20)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        GlassBackdrop.register(this)
    }

    override fun onDetachedFromWindow() {
        GlassBackdrop.unregister(this)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
        invalidateOutline()
    }

    private fun rebuild() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        rect.set(0f, 0f, w, h)
        Squircle.build(shape, rect, cornerRadiusPx)
        innerRect.set(rimW, rimW, w - rimW, h - rimW)
        Squircle.build(inner, innerRect, (cornerRadiusPx - rimW).coerceAtLeast(2f))

        val specular = when (material) {
            Material.CLEAR -> intArrayOf(argb(230), argb(14), argb(14), argb(150))
            Material.DARK -> intArrayOf(argb(170), argb(10), argb(10), argb(90))
            Material.REGULAR -> intArrayOf(argb(215), argb(18), argb(18), argb(130))
        }
        stroke.strokeWidth = borderW * 2f // half is clipped away -> visible inner border
        stroke.shader = LinearGradient(
            0f, 0f, w, h, specular, floatArrayOf(0f, 0.38f, 0.62f, 1f), Shader.TileMode.CLAMP
        )
        bottomGlow.strokeWidth = context.dp(6f)
        bottomGlow.shader = LinearGradient(
            0f, h * 0.55f, 0f, h,
            intArrayOf(Color.TRANSPARENT, Color.argb(34, 255, 255, 255)),
            null, Shader.TileMode.CLAMP
        )
    }

    private fun argb(a: Int) = Color.argb(a, 255, 255, 255)

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val w = width.toFloat()
        val h = height.toFloat()

        canvas.save()
        canvas.clipPath(shape)

        val bd = GlassBackdrop.bitmap
        val root = rootView
        if (useBackdrop && bd != null && root.width > 0) {
            getLocationInWindow(loc)
            val sw = root.width.toFloat()
            val sh = root.height.toFloat()
            val dst = RectF(0f, 0f, sw, sh)

            // 1. base backdrop slice
            canvas.save()
            canvas.translate(-loc[0].toFloat(), -loc[1].toFloat())
            canvas.drawBitmap(bd, null, dst, bmp)
            canvas.restore()

            // 2. refraction rim: magnified backdrop in a band near the edge
            if (inner.isEmpty.not()) {
                canvas.save()
                canvas.clipOutPath(inner)
                canvas.translate(-loc[0].toFloat(), -loc[1].toFloat())
                val cx = loc[0] + w / 2f
                val cy = loc[1] + h / 2f
                canvas.scale(1.10f, 1.10f, cx, cy)
                rimBmp.alpha = 235
                canvas.drawBitmap(bd, null, dst, rimBmp)
                canvas.restore()
            }
        } else {
            canvas.drawColor(if (material == Material.DARK) Color.argb(150, 20, 22, 30) else Color.argb(90, 120, 130, 150))
        }

        // 3. material tint
        fill.shader = null
        fill.color = when (material) {
            Material.REGULAR -> Color.argb(46, 255, 255, 255)
            Material.CLEAR -> Color.argb(22, 255, 255, 255)
            Material.DARK -> Color.argb(70, 10, 12, 20)
        }
        canvas.drawPath(shape, fill)

        // 4. top-lit gradient
        fill.shader = LinearGradient(
            0f, 0f, 0f, h * 0.65f,
            Color.argb(if (material == Material.CLEAR) 36 else 58, 255, 255, 255), Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(shape, fill)
        fill.shader = null

        // 5 + 6. specular border and bottom glow (clipped, so only the inner half shows)
        canvas.drawPath(shape, stroke)
        canvas.drawPath(shape, bottomGlow)

        canvas.restore()
    }
}
