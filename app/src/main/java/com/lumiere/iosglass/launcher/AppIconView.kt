package com.lumiere.iosglass.launcher

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.lumiere.iosglass.design.Motion
import com.lumiere.iosglass.design.dp
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.springRotation
import com.lumiere.iosglass.design.springScale
import kotlin.random.Random

/** One home-screen icon: squircle bitmap with an iOS-style label, press spring, jiggle and drag hooks. */
class AppIconView(
    context: Context,
    val app: AppInfo,
    bitmap: Bitmap?,
    iconPx: Int,
    showLabel: Boolean,
    unit: Float
) : LinearLayout(context) {

    /** When set (edit mode) it receives all touches instead of the press spring. */
    var dragForward: ((MotionEvent) -> Boolean)? = null

    private var jiggler: ObjectAnimator? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        clipChildren = false

        val image = ImageView(context).apply {
            if (bitmap != null) setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
        }
        addView(image, LayoutParams(iconPx, iconPx))

        if (showLabel) {
            val label = TextView(context).apply {
                text = app.label
                iosText(11f, weight = 500, tracking = 0.01f)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setShadowLayer(context.dp(3f), 0f, context.dp(1f), Color.argb(110, 0, 0, 0))
            }
            addView(label, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = (6f * unit).toInt()
            })
        }

        setOnTouchListener { v, e ->
            val f = dragForward
            if (f != null) {
                f(e)
            } else {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.springScale(0.9f)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.springScale(1f)
                }
                false
            }
        }
    }

    fun setJiggle(on: Boolean) {
        jiggler?.cancel()
        jiggler = null
        if (on) {
            rotation = -2.2f
            jiggler = ObjectAnimator.ofFloat(this, View.ROTATION, -2.2f, 2.2f).apply {
                duration = Motion.ms(Random.nextLong(105, 145))
                repeatMode = ObjectAnimator.REVERSE
                repeatCount = ObjectAnimator.INFINITE
                interpolator = LinearInterpolator()
                startDelay = Random.nextLong(0, 90)
                start()
            }
        } else {
            springRotation(0f)
        }
    }

    override fun onDetachedFromWindow() {
        jiggler?.cancel()
        super.onDetachedFromWindow()
    }
}
