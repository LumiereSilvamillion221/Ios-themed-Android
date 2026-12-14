package com.lumiere.iosglass.glass

import android.graphics.Color
import com.lumiere.iosglass.design.Cfg

/**
 * Global "material" parameters. Defaults give the soft, frosted look: wide blur, gentle edges,
 * diffuse light. Sliders in Settings move these values live.
 */
object GlassStyle {
    var version = 0
        private set

    var tone = 0                // 0 light, 1 dark, 2 clear
    var tintAlpha = 30
    var borderScale = 0.5f      // specular border strength
    var rimScale = 0.45f        // refraction rim strength
    var rimMagnify = 1.07f
    var topLight = 55
    var frost = 0.7f            // 0 crisp .. 1 very soft
    var shadowSpot = 55
    var cornerScale = 1f
    var blurScaleDown = 12
    var saturation = 1.5f

    fun update(cfg: Cfg) {
        val soft = cfg.glassSoft / 100f
        tone = cfg.tone
        frost = soft
        tintAlpha = (6 + cfg.glassTint * 0.6f).toInt()
        borderScale = 1f - 0.72f * soft
        rimScale = 1f - 0.78f * soft
        rimMagnify = 1.10f - 0.045f * soft
        topLight = (38 + 34 * soft).toInt()
        shadowSpot = (95 - 50 * soft).toInt()
        cornerScale = (cfg.corner / 100f).coerceIn(0.5f, 1.6f)
        blurScaleDown = (18 - 10 * cfg.glassBlur / 100f).toInt().coerceIn(7, 20)
        saturation = 1.3f + 0.45f * (1f - soft * 0.4f)
        version++
    }

    fun white(a: Int) = Color.argb(a.coerceIn(0, 255), 255, 255, 255)
}
