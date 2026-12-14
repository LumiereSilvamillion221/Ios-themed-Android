package com.lumiere.iosglass.design

import android.content.Context

object Keys {
    const val GLASS_BLUR = "glass_blur"
    const val GLASS_TINT = "glass_tint"
    const val GLASS_SOFT = "glass_soft"
    const val CORNER = "corner"
    const val TONE = "tone"
    const val ICON_SIZE = "icon_size"
    const val COLS = "cols"
    const val LABELS = "labels"
    const val TODAY = "today"
    const val W_CLOCK = "w_clock"
    const val W_BATTERY = "w_battery"
    const val W_STORAGE = "w_storage"
    const val W_NOTES = "w_notes"
    const val ANIM_SPEED = "anim_speed"
    const val SPRING = "spring"
    const val PAGE_FX = "page_fx"
    const val PARALLAX = "parallax"
    const val LAUNCH_ANIM = "launch_anim"
    const val ORDER = "order"
    const val DOCK = "dock"
    const val NOTE = "note"
}

object Prefs {
    private const val STAMP = "_stamp"
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("iosglass", Context.MODE_PRIVATE)

    fun getInt(c: Context, k: String, d: Int): Int = sp(c).getInt(k, d)
    fun getBool(c: Context, k: String, d: Boolean): Boolean = sp(c).getBoolean(k, d)
    fun getString(c: Context, k: String, d: String): String = sp(c).getString(k, d) ?: d

    fun putInt(c: Context, k: String, v: Int) {
        sp(c).edit().putInt(k, v).putLong(STAMP, System.nanoTime()).apply()
    }

    fun putBool(c: Context, k: String, v: Boolean) {
        sp(c).edit().putBoolean(k, v).putLong(STAMP, System.nanoTime()).apply()
    }

    fun putString(c: Context, k: String, v: String, bump: Boolean = true) {
        val e = sp(c).edit().putString(k, v)
        if (bump) e.putLong(STAMP, System.nanoTime())
        e.apply()
    }

    /** Changes whenever a setting that affects layout/appearance changes. */
    fun stamp(c: Context): Long = sp(c).getLong(STAMP, 0L)

    /** Resets appearance/animation settings (keeps the note, icon order and dock). */
    fun resetCustomization(c: Context) {
        val keep = setOf(Keys.NOTE, Keys.ORDER, Keys.DOCK)
        val e = sp(c).edit()
        for (k in sp(c).all.keys) if (k !in keep) e.remove(k)
        e.putLong(STAMP, System.nanoTime()).apply()
    }

    fun resetLayout(c: Context) {
        sp(c).edit().remove(Keys.ORDER).remove(Keys.DOCK).putLong(STAMP, System.nanoTime()).apply()
    }
}

/** Immutable snapshot of every customization option. */
data class Cfg(
    val glassBlur: Int,
    val glassTint: Int,
    val glassSoft: Int,
    val corner: Int,
    val tone: Int,
    val iconSize: Int,
    val cols: Int,
    val labels: Boolean,
    val today: Boolean,
    val wClock: Boolean,
    val wBattery: Boolean,
    val wStorage: Boolean,
    val wNotes: Boolean,
    val animSpeed: Int,
    val spring: Int,
    val pageFx: Int,
    val parallax: Boolean,
    val launchAnim: Boolean
) {
    companion object {
        fun load(c: Context) = Cfg(
            glassBlur = Prefs.getInt(c, Keys.GLASS_BLUR, 60),
            glassTint = Prefs.getInt(c, Keys.GLASS_TINT, 35),
            glassSoft = Prefs.getInt(c, Keys.GLASS_SOFT, 70),
            corner = Prefs.getInt(c, Keys.CORNER, 100),
            tone = Prefs.getInt(c, Keys.TONE, 0),
            iconSize = Prefs.getInt(c, Keys.ICON_SIZE, 100),
            cols = Prefs.getInt(c, Keys.COLS, 4).coerceIn(4, 5),
            labels = Prefs.getBool(c, Keys.LABELS, true),
            today = Prefs.getBool(c, Keys.TODAY, true),
            wClock = Prefs.getBool(c, Keys.W_CLOCK, true),
            wBattery = Prefs.getBool(c, Keys.W_BATTERY, true),
            wStorage = Prefs.getBool(c, Keys.W_STORAGE, true),
            wNotes = Prefs.getBool(c, Keys.W_NOTES, true),
            animSpeed = Prefs.getInt(c, Keys.ANIM_SPEED, 100),
            spring = Prefs.getInt(c, Keys.SPRING, 1),
            pageFx = Prefs.getInt(c, Keys.PAGE_FX, 0),
            parallax = Prefs.getBool(c, Keys.PARALLAX, true),
            launchAnim = Prefs.getBool(c, Keys.LAUNCH_ANIM, true)
        )
    }
}
