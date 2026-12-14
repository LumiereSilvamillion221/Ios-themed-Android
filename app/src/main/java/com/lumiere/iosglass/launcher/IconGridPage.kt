package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.lumiere.iosglass.design.Motion
import com.lumiere.iosglass.design.springScale

/** What the home screen provides to its pages. */
interface GridHost {
    fun isEditing(): Boolean
    fun onAppClick(app: AppInfo, view: View)
    fun onAppLongPress(app: AppInfo, view: View)
    fun dragForwarder(app: AppInfo, view: AppIconView): (MotionEvent) -> Boolean
}

/** One launcher page: lays icons on a fixed cols x rows grid with iOS-like spacing. */
class IconGridPage(
    context: Context,
    private val cols: Int,
    private val iconPx: Int,
    private val gap: Float,
    private val rowPitch: Float,
    private val topOffset: Float,
    private val unit: Float,
    private val showLabels: Boolean,
    private val icons: Map<String, Bitmap>,
    private val host: GridHost
) : ViewGroup(context) {

    private val cellW = (iconPx + gap * 0.72f).toInt()

    init { clipChildren = false; clipToPadding = false }

    fun bind(items: List<AppInfo>) {
        removeAllViews()
        for (app in items) {
            val v = AppIconView(context, app, icons[app.key], iconPx, showLabels, unit)
            v.setOnClickListener { if (!host.isEditing()) host.onAppClick(app, it) }
            v.setOnLongClickListener {
                if (host.isEditing()) false else { host.onAppLongPress(app, it); true }
            }
            addView(v)
        }
        setEditMode(host.isEditing())
    }

    fun setEditMode(on: Boolean) {
        for (i in 0 until childCount) {
            val c = getChildAt(i) as? AppIconView ?: continue
            c.setJiggle(on)
            c.dragForward = if (on) host.dragForwarder(c.app, c) else null
        }
    }

    /** Icons pop in one after another on springs. */
    fun playEntrance() {
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            c.scaleX = 0.55f
            c.scaleY = 0.55f
            c.alpha = 0f
            c.postDelayed({
                c.animate().alpha(1f).setDuration(Motion.ms(240)).start()
                c.springScale(1f)
            }, (i * 24 / Motion.speed).toLong())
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
            val top = (topOffset + row * rowPitch).toInt()
            c.layout(left, top, left + c.measuredWidth, top + c.measuredHeight)
        }
    }
}
