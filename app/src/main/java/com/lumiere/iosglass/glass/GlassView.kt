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
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import com.lumiere.iosglass.design.dp
import com.lumiere.iosglass.design.iosUnit
import kotlin.math.min

/**
 * Soft Liquid Glass surface. Layers, bottom to top:
 *  1. blurred, saturated backdrop slice aligned to what is really behind the view
 *  2. refraction rim: backdrop re-drawn magnified in a band along the edge
 *  3. material tint
 *  4. frosted top light (diffuse, not a hard highlight)
 *  5. specular border, bright top-left / bottom-right, soft in between
 *  6. gentle inner glow along the bottom edge
 * plus a wide, low-contrast elevation shadow. All strengths come from [GlassStyle].
 */
class GlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    enum class Material { REGULAR, CLEAR, DARK }

    /** Corner radius in iOS points (scaled by screen and the user's corner setting). */
    var cornerPt: Float = 26f
        set(value) { field = value; styleStamp = -1; invalidate() }

    var capsule: Boolean = false
        set(value) { field = value; styleStamp = -1; invalidate() }

    /** null = follow the global tone chosen in Settings. */
    var material: Material? = null
        set(value) { field = value; invalidate() }

    /** When false only tint/specular are drawn (e.g. overlays where the window provides the blur). */
    var useBackdrop: Boolean = true
        set(value) { field = value; invalidate() }

    private val shape = Path()
    private val inner = Path()
    private val rect = RectF()
    private val innerRect = RectF()
    private val loc = IntArray(2)
    private val lastLoc = intArrayOf(Int.MIN_VALUE, Int.MIN_VALUE)
    private var styleStamp = -1
    private var radiusPx = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmp = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val rimBmp = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val rimW = context.dp(10f)

    /** Re-record whenever our on-screen position changes, so the backdrop slice follows scroll and swipes. */
    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        getLocationInWindow(loc)
        if (loc[0] != lastLoc[0] || loc[1] != lastLoc[1]) {
            lastLoc[0] = loc[0]
            lastLoc[1] = loc[1]
            invalidate()
        }
        true
    }

    init {
        setWillNotDraw(false)
        clipChildren = false
        elevation = context.dp(10f)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val r = currentRadius().coerceAtMost(min(view.width, view.height) / 2f)
                outline.setRoundRect(0, 0, view.width, view.height, r)
                outline.alpha = 1f
            }
        }
    }

    private fun currentRadius(): Float =
        if (capsule) min(width, height) / 2f else cornerPt * context.iosUnit() * GlassStyle.cornerScale

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        GlassBackdrop.register(this)
        viewTreeObserver.addOnPreDrawListener(preDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDraw)
        GlassBackdrop.unregister(this)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        styleStamp = -1
        invalidateOutline()
    }

    private fun effectiveMaterial(): Material = material ?: when (GlassStyle.tone) {
        1 -> Material.DARK
        2 -> Material.CLEAR
        else -> Material.REGULAR
    }

    private fun rebuild() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        styleStamp = GlassStyle.version
        radiusPx = currentRadius()
        rect.set(0f, 0f, w, h)
        Squircle.build(shape, rect, radiusPx)
        innerRect.set(rimW, rimW, w - rimW, h - rimW)
        Squircle.build(inner, innerRect, (radiusPx - rimW).coerceAtLeast(2f))
        invalidateOutline()

        val m = effectiveMaterial()
        val s = GlassStyle.borderScale
        val base = when (m) {
            Material.CLEAR -> intArrayOf(230, 14, 14, 150)
            Material.DARK -> intArrayOf(170, 10, 10, 90)
            Material.REGULAR -> intArrayOf(215, 18, 18, 130)
        }
        val a = IntArray(4) { (base[it] * s).toInt() }
        stroke.strokeWidth = context.dp(1.0f + 0.8f * GlassStyle.frost) * 2f
        stroke.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(GlassStyle.white(a[0]), GlassStyle.white(a[1]), GlassStyle.white(a[2]), GlassStyle.white(a[3])),
            floatArrayOf(0f, 0.40f, 0.60f, 1f), Shader.TileMode.CLAMP
        )
        glow.strokeWidth = context.dp(8f)
        glow.shader = LinearGradient(
            0f, h * 0.5f, 0f, h,
            Color.TRANSPARENT, GlassStyle.white((22 + 20 * GlassStyle.frost).toInt()),
            Shader.TileMode.CLAMP
        )
        outlineSpotShadowColor = Color.argb(GlassStyle.shadowSpot, 0, 0, 20)
        outlineAmbientShadowColor = Color.argb(28, 0, 0, 0)
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        if (styleStamp != GlassStyle.version) rebuild()
        val w = width.toFloat()
        val h = height.toFloat()
        val m = effectiveMaterial()

        canvas.save()
        canvas.clipPath(shape)

        val bd = GlassBackdrop.bitmap
        val root = rootView
        if (useBackdrop && bd != null && root.width > 0) {
            getLocationInWindow(loc)
            val dst = RectF(0f, 0f, root.width.toFloat(), root.height.toFloat())

            canvas.save()
            canvas.translate(-loc[0].toFloat(), -loc[1].toFloat())
            canvas.drawBitmap(bd, null, dst, bmp)
            canvas.restore()

            if (GlassStyle.rimScale > 0.04f) {
                canvas.save()
                canvas.clipOutPath(inner)
                canvas.translate(-loc[0].toFloat(), -loc[1].toFloat())
                val cx = loc[0] + w / 2f
                val cy = loc[1] + h / 2f
                val mag = GlassStyle.rimMagnify
                canvas.scale(mag, mag, cx, cy)
                rimBmp.alpha = (255 * GlassStyle.rimScale).toInt().coerceIn(0, 255)
                canvas.drawBitmap(bd, null, dst, rimBmp)
                canvas.restore()
            }
        } else {
            canvas.drawColor(if (m == Material.DARK) Color.argb(150, 20, 22, 30) else Color.argb(90, 120, 130, 150))
        }

        // material tint
        fill.shader = null
        val ta = GlassStyle.tintAlpha
        fill.color = when (m) {
            Material.REGULAR -> Color.argb(ta, 255, 255, 255)
            Material.CLEAR -> Color.argb(ta / 2, 255, 255, 255)
            Material.DARK -> Color.argb((ta + 40).coerceAtMost(255), 12, 14, 24)
        }
        canvas.drawPath(shape, fill)

        // diffuse frosted light from above: taller and softer the "softer" the glass
        val lightH = h * (0.55f + 0.35f * GlassStyle.frost)
        fill.shader = LinearGradient(
            0f, 0f, 0f, lightH,
            GlassStyle.white(if (m == Material.CLEAR) GlassStyle.topLight / 2 else GlassStyle.topLight),
            Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawPath(shape, fill)
        fill.shader = null

        canvas.drawPath(shape, stroke)
        canvas.drawPath(shape, glow)
        canvas.restore()
    }
}
