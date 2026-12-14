package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.glass.Squircle

/** Redraws any Android icon inside an iOS continuous-corner squircle with a soft sheen and edge. */
object IconRenderer {

    fun render(ctx: Context, d: Drawable, size: Int, cornerRatio: Float = IosTokens.ICON_CORNER_RATIO): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        val rect = RectF(0f, 0f, s, s)
        val path = Path()
        Squircle.build(path, rect, s * cornerRatio)

        c.save()
        c.clipPath(path)

        if (d is AdaptiveIconDrawable) {
            // Adaptive icons are 108dp with a 72dp safe zone; fill the squircle with the full layers.
            val layer = (size * 108f / 72f).toInt()
            val off = (size - layer) / 2
            d.background?.let { it.setBounds(off, off, off + layer, off + layer); it.draw(c) }
            d.foreground?.let { it.setBounds(off, off, off + layer, off + layer); it.draw(c) }
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = LinearGradient(
                0f, 0f, 0f, s, 0xFFF4F4F8.toInt(), 0xFFD6D6DC.toInt(), Shader.TileMode.CLAMP
            )
            c.drawRect(rect, p)
            val inset = (s * 0.15f).toInt()
            d.setBounds(inset, inset, size - inset, size - inset)
            d.draw(c)
        }

        // Sheen: light from above
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        sheen.shader = LinearGradient(
            0f, 0f, 0f, s * 0.55f, Color.argb(46, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        c.drawRect(rect, sheen)

        // Hairline edge (inner half of a clipped stroke)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.025f).coerceAtLeast(2f)
            shader = LinearGradient(
                0f, 0f, 0f, s,
                intArrayOf(Color.argb(95, 255, 255, 255), Color.argb(10, 255, 255, 255), Color.argb(45, 255, 255, 255)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        }
        c.drawPath(path, edge)
        c.restore()
        return bmp
    }
}
