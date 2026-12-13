package com.lumiere.iosglass.glass

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * iOS "continuous corner" rounded rectangle (the curve Apple uses for app icons and glass panels).
 * Unlike a circular-arc round rect, curvature eases in over ~1.53x the radius.
 */
object Squircle {
    private const val K = 1.52866483f

    fun build(out: Path, rect: RectF, radius: Float) {
        out.reset()
        val w = rect.width()
        val h = rect.height()
        // Capsule or near-capsule: a plain round rect looks identical and is exact.
        if (radius >= min(w, h) / 2f - 0.5f) {
            val r = min(w, h) / 2f
            out.addRoundRect(rect, r, r, Path.Direction.CW)
            return
        }
        val l = min(radius, min(w, h) / 2f / K)

        // Each corner: anchor, direction back along incoming edge (u), direction along outgoing edge (v).
        data class Corner(val cx: Float, val cy: Float, val ux: Float, val uy: Float, val vx: Float, val vy: Float)

        val corners = listOf(
            Corner(rect.right, rect.top, -1f, 0f, 0f, 1f),     // top-right
            Corner(rect.right, rect.bottom, 0f, -1f, -1f, 0f), // bottom-right
            Corner(rect.left, rect.bottom, 1f, 0f, 0f, -1f),   // bottom-left
            Corner(rect.left, rect.top, 0f, 1f, 1f, 0f)        // top-left
        )

        fun px(c: Corner, a: Float, b: Float) = c.cx + c.ux * a * l + c.vx * b * l
        fun py(c: Corner, a: Float, b: Float) = c.cy + c.uy * a * l + c.vy * b * l

        val tl = corners[3]
        out.moveTo(px(tl, 0f, K), py(tl, 0f, K))
        for (c in corners) {
            out.lineTo(px(c, K, 0f), py(c, K, 0f))
            out.cubicTo(
                px(c, 1.08849323f, 0f), py(c, 1.08849323f, 0f),
                px(c, 0.86840689f, 0f), py(c, 0.86840689f, 0f),
                px(c, 0.63149399f, 0.07491100f), py(c, 0.63149399f, 0.07491100f)
            )
            out.cubicTo(
                px(c, 0.37282392f, 0.16905899f), py(c, 0.37282392f, 0.16905899f),
                px(c, 0.16906013f, 0.37282401f), py(c, 0.16906013f, 0.37282401f),
                px(c, 0.07491176f, 0.63149399f), py(c, 0.07491176f, 0.63149399f)
            )
            out.cubicTo(
                px(c, 0f, 0.86840689f), py(c, 0f, 0.86840689f),
                px(c, 0f, 1.08849296f), py(c, 0f, 1.08849296f),
                px(c, 0f, K), py(c, 0f, K)
            )
        }
        out.close()
    }
}
