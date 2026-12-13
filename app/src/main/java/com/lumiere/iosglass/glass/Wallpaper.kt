package com.lumiere.iosglass.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import java.io.File

/** Wallpaper source for the launcher and glass backdrop: user image if chosen, else a generated mesh. */
object Wallpaper {
    private const val FILE = "wallpaper.img"

    fun file(ctx: Context) = File(ctx.filesDir, FILE)

    fun stamp(ctx: Context): Long = file(ctx).let { if (it.exists()) it.lastModified() else 0L }

    fun saveFrom(ctx: Context, uri: Uri): Boolean = try {
        val tmp = File(ctx.filesDir, "$FILE.tmp")
        val ok = ctx.contentResolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { out -> input.copyTo(out) }
            true
        } ?: false
        if (ok) { file(ctx).delete(); tmp.renameTo(file(ctx)) } else false
    } catch (e: Exception) {
        false
    }

    fun clearCustom(ctx: Context) { file(ctx).delete() }

    fun load(ctx: Context, w: Int, h: Int): Bitmap {
        val f = file(ctx)
        if (f.exists()) decodeSampled(f.absolutePath, w, h)?.let { return it }
        return generate(w, h)
    }

    private fun decodeSampled(path: String, w: Int, h: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun generate(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val fw = w.toFloat()
        val fh = h.toFloat()
        p.shader = LinearGradient(
            0f, 0f, 0f, fh,
            intArrayOf(0xFF0B1030.toInt(), 0xFF1B1B4B.toInt(), 0xFF3A1C5C.toInt()), null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, fw, fh, p)
        fun blob(cx: Float, cy: Float, r: Float, color: Int) {
            p.shader = RadialGradient(cx * fw, cy * fh, r * fw, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, p)
        }
        blob(0.15f, 0.18f, 0.85f, 0xCC0A84FF.toInt())
        blob(0.92f, 0.35f, 0.80f, 0xCCFF375F.toInt())
        blob(0.30f, 0.75f, 0.90f, 0xCC5E5CE6.toInt())
        blob(0.85f, 0.93f, 0.70f, 0xB3FF9F0A.toInt())
        return bmp
    }
}
