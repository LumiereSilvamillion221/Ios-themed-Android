package com.lumiere.iosglass.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.Gravity
import android.text.TextUtils
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.lumiere.iosglass.design.dp
import com.lumiere.iosglass.design.iosText
import com.lumiere.iosglass.design.installPressSpring

/** One home-screen icon: squircle bitmap with an iOS-style label underneath. */
class AppIconView(
    context: Context,
    val app: AppInfo,
    bitmap: Bitmap?,
    iconPx: Int,
    showLabel: Boolean,
    unit: Float
) : LinearLayout(context) {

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
        installPressSpring(0.9f)
    }
}
