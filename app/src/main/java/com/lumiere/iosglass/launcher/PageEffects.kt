package com.lumiere.iosglass.launcher

import android.view.View
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs

/** Selectable page-swipe animations. */
object PageEffects {
    const val WAVE = 0
    const val CUBE = 1
    const val ZOOM = 2
    const val SLIDE = 3

    val names = listOf("Wave", "Cube", "Zoom", "Slide")

    fun transformer(fx: Int, cols: Int): ViewPager2.PageTransformer = ViewPager2.PageTransformer { page, pos ->
        val a = abs(pos).coerceAtMost(1f)
        when (fx) {
            WAVE -> {
                if (page is IconGridPage) {
                    for (i in 0 until page.childCount) {
                        val c = page.getChildAt(i)
                        val col = i % cols
                        val row = i / cols
                        c.translationX = -pos * page.width * (0.06f + 0.05f * col + 0.02f * row)
                        c.alpha = (1f - 0.85f * a).coerceIn(0f, 1f)
                        val s = 1f - 0.2f * a
                        c.scaleX = s
                        c.scaleY = s
                    }
                } else {
                    page.alpha = 1f - 0.6f * a
                    val s = 1f - 0.06f * a
                    page.scaleX = s
                    page.scaleY = s
                }
            }
            CUBE -> {
                page.cameraDistance = page.width * 9f
                page.pivotX = if (pos < 0f) page.width.toFloat() else 0f
                page.pivotY = page.height * 0.5f
                page.rotationY = 75f * pos
                page.alpha = 1f - 0.5f * a
            }
            ZOOM -> {
                val s = 0.82f + 0.18f * (1f - a)
                page.scaleX = s
                page.scaleY = s
                page.alpha = 1f - 0.7f * a
            }
            else -> Unit
        }
    }

    /** Clears any leftover transform so a page recycled mid-swipe looks normal. */
    fun reset(page: View) {
        page.alpha = 1f
        page.scaleX = 1f
        page.scaleY = 1f
        page.rotationY = 0f
        if (page is IconGridPage) {
            for (i in 0 until page.childCount) {
                val c = page.getChildAt(i)
                c.translationX = 0f
                c.alpha = 1f
                c.scaleX = 1f
                c.scaleY = 1f
            }
        }
    }
}
