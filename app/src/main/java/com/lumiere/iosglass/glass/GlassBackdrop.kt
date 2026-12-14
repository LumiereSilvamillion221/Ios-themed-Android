package com.lumiere.iosglass.glass

import android.graphics.Bitmap

/**
 * Shared blurred copy of the wallpaper, stretched over the whole window. Every [GlassView] draws
 * the slice of it that sits behind itself, which is what makes the glass look like it is really
 * refracting the content underneath instead of just being a translucent rectangle.
 */
object GlassBackdrop {
    @Volatile
    var bitmap: Bitmap? = null
        private set

    private val views = LinkedHashSet<GlassView>()

    fun set(blurred: Bitmap?) {
        bitmap = blurred
        invalidateAll()
    }

    fun invalidateAll() {
        views.toList().forEach { it.invalidate(); it.invalidateOutline() }
    }

    internal fun register(v: GlassView) { views.add(v) }
    internal fun unregister(v: GlassView) { views.remove(v) }
}
