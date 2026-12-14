package com.lumiere.iosglass.setup

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.lumiere.iosglass.design.IosFonts
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.iosUnit
import kotlin.math.roundToInt

/** Glass-styled slider with a thumb that grows while dragged. */
class GlassSlider(
    context: Context,
    private val min: Int,
    private val max: Int,
    value: Int,
    private val onChange: (Int) -> Unit
) : View(context) {

    var value: Int = value.coerceIn(min, max)
        private set

    private val u = context.iosUnit()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val thumb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(6f * u, 0f, 2f * u, Color.argb(90, 0, 0, 0))
    }
    private val box = RectF()
    private var thumbScale = 1f
    private val pad = 18f * u

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) } // shadow layer needs software on some devices

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (40 * u).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val cy = height / 2f
        val left = pad
        val right = width - pad
        val th = 6f * u
        val frac = (value - min) / (max - min).toFloat()
        val x = left + frac * (right - left)
        box.set(left, cy - th / 2, right, cy + th / 2)
        canvas.drawRoundRect(box, th / 2, th / 2, track)
        box.set(left, cy - th / 2, x, cy + th / 2)
        canvas.drawRoundRect(box, th / 2, th / 2, fill)
        canvas.drawCircle(x, cy, 13f * u * thumbScale, thumb)
    }

    private fun scaleTo(target: Float) {
        ValueAnimator.ofFloat(thumbScale, target).apply {
            duration = 140
            addUpdateListener { thumbScale = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                scaleTo(1.18f)
                update(e.x)
            }
            MotionEvent.ACTION_MOVE -> update(e.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> scaleTo(1f)
        }
        return true
    }

    private fun update(x: Float) {
        val f = ((x - pad) / (width - 2 * pad)).coerceIn(0f, 1f)
        val nv = (min + f * (max - min)).roundToInt()
        if (nv != value) {
            value = nv
            onChange(nv)
        }
        invalidate()
    }
}

/** iOS toggle with a spring-driven knob. */
class IosSwitch(
    context: Context,
    checked: Boolean,
    private val onChange: (Boolean) -> Unit
) : View(context) {

    private var on = checked
    private var progress = if (checked) 1f else 0f
    private val u = context.iosUnit()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(4f * u, 0f, 2f * u, Color.argb(80, 0, 0, 0))
    }
    private val box = RectF()
    private val anim = SpringAnimation(FloatValueHolder(progress)).apply {
        spring = SpringForce(progress).apply { stiffness = 520f; dampingRatio = 0.68f }
        addUpdateListener { _, v, _ -> progress = v; invalidate() }
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        setOnClickListener {
            on = !on
            anim.animateToFinalPosition(if (on) 1f else 0f)
            onChange(on)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension((51 * u).toInt(), (31 * u).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val p = progress.coerceIn(0f, 1f)
        val offC = Color.argb(90, 255, 255, 255)
        val onC = 0xFF34C759.toInt()
        track.color = blend(offC, onC, p)
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(box, height / 2f, height / 2f, track)
        val r = height / 2f - 2f * u
        val cx = height / 2f + progress * (width - height)
        canvas.drawCircle(cx, height / 2f, r, knob)
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.argb(ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
}

/** Segmented control whose selection pill glides on a spring. */
class Segmented(
    context: Context,
    private val options: List<String>,
    selected: Int,
    private val onSelect: (Int) -> Unit
) : View(context) {

    private var index = selected.coerceIn(0, options.size - 1)
    private var pos = index.toFloat()
    private val u = context.iosUnit()
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 255, 255, 255) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 14f * context.resources.displayMetrics.scaledDensity
    }
    private val box = RectF()
    private val anim = SpringAnimation(FloatValueHolder(pos)).apply {
        spring = SpringForce(pos).apply { stiffness = 480f; dampingRatio = 0.75f }
        addUpdateListener { _, v, _ -> pos = v; invalidate() }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (34 * u).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        box.set(0f, 0f, w, h)
        canvas.drawRoundRect(box, h / 2, h / 2, bg)
        val seg = w / options.size
        val inset = 3f * u
        box.set(pos * seg + inset, inset, (pos + 1) * seg - inset, h - inset)
        canvas.drawRoundRect(box, box.height() / 2, box.height() / 2, pill)
        options.forEachIndexed { i, label ->
            val selectedNow = i == index
            text.typeface = IosFonts.weight(context, if (selectedNow) 600 else 500)
            text.color = if (selectedNow) IosTokens.TEXT_PRIMARY else IosTokens.TEXT_SECONDARY
            val fm = text.fontMetrics
            canvas.drawText(label, seg * i + seg / 2, h / 2 - (fm.ascent + fm.descent) / 2, text)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); return true }
            MotionEvent.ACTION_UP -> {
                val i = (e.x / (width / options.size.toFloat())).toInt().coerceIn(0, options.size - 1)
                if (i != index) {
                    index = i
                    anim.animateToFinalPosition(i.toFloat())
                    onSelect(i)
                }
                invalidate()
                return true
            }
        }
        return true
    }
}
