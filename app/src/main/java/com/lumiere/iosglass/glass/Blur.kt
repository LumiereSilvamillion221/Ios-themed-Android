package com.lumiere.iosglass.glass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.max

/**
 * CPU blur used to build the shared glass backdrop. It runs once per wallpaper change on a heavily
 * downscaled copy, so the cost is negligible, and it works on every Android version (API 29+).
 */
object Blur {

    fun makeBackdrop(
        src: Bitmap,
        screenW: Int,
        screenH: Int,
        scaleDown: Int = 10,
        radius: Int = 3,
        passes: Int = 3,
        saturation: Float = 1.65f,
        brightness: Float = 1.0f
    ): Bitmap {
        val w = max(8, screenW / scaleDown)
        val h = max(8, screenH / scaleDown)
        val small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(small)

        // Centre-crop the source to the screen aspect ratio.
        val srcRatio = src.width.toFloat() / src.height
        val dstRatio = w.toFloat() / h
        val srcRect = if (srcRatio > dstRatio) {
            val nw = (src.height * dstRatio).toInt()
            Rect((src.width - nw) / 2, 0, (src.width + nw) / 2, src.height)
        } else {
            val nh = (src.width / dstRatio).toInt()
            Rect(0, (src.height - nh) / 2, src.width, (src.height + nh) / 2)
        }
        canvas.drawBitmap(src, srcRect, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))

        val a = IntArray(w * h)
        val b = IntArray(w * h)
        small.getPixels(a, 0, w, 0, 0, w, h)
        repeat(passes) {
            blurH(a, b, w, h, radius)
            blurV(b, a, w, h, radius)
        }
        small.setPixels(a, 0, w, 0, 0, w, h)

        // Boost saturation (glass over a colourful wallpaper looks vivid on iOS).
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cm = ColorMatrix().apply { setSaturation(saturation) }
        if (brightness != 1.0f) {
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        brightness, 0f, 0f, 0f, 0f,
                        0f, brightness, 0f, 0f, 0f,
                        0f, 0f, brightness, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        Canvas(out).drawBitmap(small, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        small.recycle()
        return out
    }

    private fun blurH(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val p = src[row + i.coerceIn(0, w - 1)]
                sa += p ushr 24; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255
            }
            for (x in 0 until w) {
                dst[row + x] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val o = src[row + (x - r).coerceIn(0, w - 1)]
                val n = src[row + (x + r + 1).coerceIn(0, w - 1)]
                sa += (n ushr 24) - (o ushr 24)
                sr += ((n shr 16) and 255) - ((o shr 16) and 255)
                sg += ((n shr 8) and 255) - ((o shr 8) and 255)
                sb += (n and 255) - (o and 255)
            }
        }
    }

    private fun blurV(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (x in 0 until w) {
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val p = src[i.coerceIn(0, h - 1) * w + x]
                sa += p ushr 24; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255
            }
            for (y in 0 until h) {
                dst[y * w + x] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val o = src[(y - r).coerceIn(0, h - 1) * w + x]
                val n = src[(y + r + 1).coerceIn(0, h - 1) * w + x]
                sa += (n ushr 24) - (o ushr 24)
                sr += ((n shr 16) and 255) - ((o shr 16) and 255)
                sg += ((n shr 8) and 255) - ((o shr 8) and 255)
                sb += (n and 255) - (o and 255)
            }
        }
    }
}
