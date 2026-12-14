package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.lumiere.iosglass.design.IosTokens
import com.lumiere.iosglass.design.Motion
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.installPressSpring
import com.lumiere.iosglass.design.springScale
import com.lumiere.iosglass.glass.GlassView

/** iOS-style long-press menu: dimmed screen, lifted icon, glass menu that springs out of the icon. */
class ContextMenuOverlay(
    context: Context,
    screenW: Int,
    screenH: Int,
    private val unit: Float,
    anchor: RectF,
    iconBitmap: Bitmap?,
    items: List<Item>,
    private val onDismissed: () -> Unit
) : FrameLayout(context) {

    data class Item(val title: String, val destructive: Boolean = false, val action: () -> Unit)

    private val dim = View(context).apply { setBackgroundColor(Color.argb(110, 0, 0, 0)); alpha = 0f }
    private val menu = GlassView(context).apply { cornerPt = 16f; material = GlassView.Material.DARK }
    private var closing = false

    init {
        dim.setOnClickListener { dismiss() }
        addView(dim, LayoutParams(-1, -1))

        // lifted icon
        val ghost = ImageView(context).apply { iconBitmap?.let { setImageBitmap(it) } }
        addView(ghost, LayoutParams(anchor.width().toInt(), anchor.height().toInt()).apply {
            gravity = Gravity.TOP or Gravity.START
            leftMargin = anchor.left.toInt()
            topMargin = anchor.top.toInt()
        })

        val rowH = (46 * unit).toInt()
        val menuW = (236 * unit).toInt()
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        items.forEachIndexed { i, item ->
            if (i > 0) col.addView(
                View(context).apply { setBackgroundColor(Color.argb(40, 255, 255, 255)) },
                LinearLayout.LayoutParams(-1, 1)
            )
            val row = TextView(context).apply {
                text = item.title
                iosText(17f, 400, color = if (item.destructive) 0xFFFF453A.toInt() else IosTokens.TEXT_PRIMARY)
                gravity = Gravity.CENTER_VERTICAL
                setPadding((18 * unit).toInt(), 0, (18 * unit).toInt(), 0)
                setOnClickListener { dismissThen(item.action) }
                installPressSpring(0.97f)
            }
            col.addView(row, LinearLayout.LayoutParams(-1, rowH))
        }
        menu.addView(col, LayoutParams(-1, -2))

        val menuH = rowH * items.size + (items.size - 1)
        val margin = 16 * unit
        var top = anchor.bottom + 12 * unit
        if (top + menuH > screenH - 28 * unit) top = anchor.top - 12 * unit - menuH
        val left = (anchor.centerX() - menuW / 2f).coerceIn(margin, screenW - menuW - margin)
        addView(menu, LayoutParams(menuW, menuH).apply {
            gravity = Gravity.TOP or Gravity.START
            leftMargin = left.toInt()
            topMargin = top.toInt()
        })

        // entrance: menu springs out of the icon
        menu.pivotX = anchor.centerX() - left
        menu.pivotY = if (top > anchor.top) 0f else menuH.toFloat()
        menu.scaleX = 0.4f
        menu.scaleY = 0.4f
        menu.alpha = 0f
        dim.animate().alpha(1f).setDuration(Motion.ms(200)).start()
        menu.animate().alpha(1f).setDuration(Motion.ms(160)).start()
        menu.springScale(1f)
        ghost.springScale(1.1f)
    }

    fun dismiss() = dismissThen(null)

    private fun dismissThen(after: (() -> Unit)?) {
        if (closing) return
        closing = true
        dim.animate().alpha(0f).setDuration(Motion.ms(160)).start()
        menu.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(Motion.ms(150)).withEndAction {
            onDismissed()
            after?.invoke()
        }.start()
    }
}
