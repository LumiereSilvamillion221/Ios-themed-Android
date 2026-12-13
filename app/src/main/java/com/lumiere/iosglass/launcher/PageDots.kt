package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.abs
import kotlin.math.min

class PageDots(context: Context, private val radius: Float, private val spacing: Float) : View(context) {
    var count: Int = 1
        set(value) { field = value.coerceAtLeast(1); requestLayout(); invalidate() }
    var position: Float = 0f
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (count * 2 * radius + (count - 1) * spacing).toInt() + 2
        setMeasuredDimension(w, (radius * 2).toInt() + 2)
    }

    override fun onDraw(canvas: Canvas) {
        for (i in 0 until count) {
            val near = 1f - min(1f, abs(i - position))
            paint.color = Color.argb((255 * (0.38f + 0.62f * near)).toInt(), 255, 255, 255)
            canvas.drawCircle(radius + 1f + i * (2 * radius + spacing), height / 2f, radius, paint)
        }
    }
}
