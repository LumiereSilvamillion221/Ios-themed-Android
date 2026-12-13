package com.lumiere.iosglass.design

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.lumiere.iosglass.R

/** Design tokens modelled on iOS 26 proportions (iPhone 15 Pro: 393 x 852 pt reference). */
object IosTokens {
    const val REF_WIDTH_PT = 393f
    const val ICON_PT = 60f
    const val ICON_CORNER_RATIO = 0.2237f   // continuous corner radius / icon size
    const val DOCK_PAD_PT = 16f
    const val DOCK_RADIUS_PT = 38f
    const val GLASS_CARD_RADIUS_PT = 26f
    const val LABEL_SP = 11f

    // Spring parameters (UIKit-like: slightly under-damped, fast)
    const val SPRING_STIFFNESS = 380f
    const val SPRING_DAMPING = 0.78f

    const val TEXT_PRIMARY = 0xFFFFFFFF.toInt()
    const val TEXT_SECONDARY = 0x99EBEBF5.toInt()
    const val SYSTEM_BLUE = 0xFF0A84FF.toInt()
    const val SYSTEM_GREEN = 0xFF30D158.toInt()
}

/** Pixels per iOS point for this screen, clamped so tablets/unfolded screens do not blow up. */
fun Context.iosUnit(): Float {
    val dm = resources.displayMetrics
    val widthDp = dm.widthPixels / dm.density
    val unit = (widthDp / IosTokens.REF_WIDTH_PT).coerceIn(0.7f, 1.25f)
    return unit * dm.density
}

fun Context.dp(v: Float): Float = v * resources.displayMetrics.density

object IosFonts {
    fun family(ctx: Context): Typeface =
        ResourcesCompat.getFont(ctx, R.font.inter) ?: Typeface.DEFAULT

    fun weight(ctx: Context, weight: Int): Typeface {
        val res = when {
            weight >= 700 -> R.font.inter_700
            weight >= 600 -> R.font.inter_600
            weight >= 500 -> R.font.inter_500
            else -> R.font.inter_400
        }
        return ResourcesCompat.getFont(ctx, res) ?: Typeface.DEFAULT
    }
}

/** Applies iOS-like type styling. [tracking] is in em (SF tightens as size grows). */
fun TextView.iosText(sizeSp: Float, weight: Int = 400, tracking: Float = 0f, color: Int = IosTokens.TEXT_PRIMARY) {
    typeface = IosFonts.weight(context, weight)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    letterSpacing = tracking
    setTextColor(color)
    includeFontPadding = false
}
