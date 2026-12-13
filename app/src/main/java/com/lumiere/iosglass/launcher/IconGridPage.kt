package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup

/** One launcher page: lays icons on a fixed cols x rows grid with iOS-like spacing. */
class IconGridPage(
    context: Context,
    private val cols: Int,
    private val iconPx: Int,
    private val gap: Float,
    private val rowPitch: Float,
    private val unit: Float,
    private val icons: Map<String, Bitmap>,
    private val onLaunch: (AppInfo, View) -> Unit
) : ViewGroup(context) {

    private val cellW = (iconPx + gap * 0.72f).toInt()

    init { clipChildren = false; clipToPadding = false }

    fun bind(items: List<AppInfo>) {
        removeAllViews()
        for (app in items) {
            val v = AppIconView(context, app, icons[app.key], iconPx, true, unit)
            v.setOnClickListener { onLaunch(app, it) }
            addView(v)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val spec = MeasureSpec.makeMeasureSpec(cellW, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) getChildAt(i).measure(spec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            val col = i % cols
            val row = i / cols
            val centerX = gap + col * (iconPx + gap) + iconPx / 2f
            val left = (centerX - cellW / 2f).toInt()
            val top = (row * rowPitch).toInt()
            c.layout(left, top, left + c.measuredWidth, top + c.measuredHeight)
        }
    }
}
