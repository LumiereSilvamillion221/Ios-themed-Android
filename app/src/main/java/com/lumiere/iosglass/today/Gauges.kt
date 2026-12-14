package com.lumiere.iosglass.today

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.lumiere.iosglass.design.Motion

/** Circular progress ring (battery). */
class RingView(context: Context, private val strokePx: Float) : View(context) {
    var color: Int = 0xFF30D158.toInt()
        set(value) { field = value; invalidate() }
    private var progress = 0f
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = strokePx; this.color = 0x33FFFFFF
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = strokePx
    }
    private val box = RectF()

    fun setProgress(value: Float, animate: Boolean = true) {
        val target = value.coerceIn(0f, 1f)
        if (!animate) { progress = target; invalidate(); return }
        ValueAnimator.ofFloat(progress, target).apply {
            duration = Motion.ms(700)
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val pad = strokePx / 2f + 1f
        box.set(pad, pad, width - pad, height - pad)
        canvas.drawArc(box, 0f, 360f, false, track)
        arc.color = color
        canvas.drawArc(box, -90f, 360f * progress, false, arc)
    }
}

/** Horizontal rounded progress bar (storage). */
class BarView(context: Context, private val heightPx: Float) : View(context) {
    var color: Int = 0xFF0A84FF.toInt()
    private var progress = 0f
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x33FFFFFF }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    fun setProgress(value: Float) {
        val target = value.coerceIn(0f, 1f)
        ValueAnimator.ofFloat(progress, target).apply {
            duration = Motion.ms(700)
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), heightPx.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(box, r, r, track)
        fill.color = color
        box.set(0f, 0f, (width * progress).coerceAtLeast(height.toFloat()), height.toFloat())
        canvas.drawRoundRect(box, r, r, fill)
    }
}
