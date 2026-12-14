package com.lumiere.iosglass.design

import android.view.MotionEvent
import android.view.View
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

/** Global animation tuning, driven by the user's Animation settings. */
object Motion {
    var speed = 1f
        private set
    var stiffness = 380f
        private set
    var damping = 0.78f
        private set

    fun configure(cfg: Cfg) {
        speed = (cfg.animSpeed / 100f).coerceIn(0.4f, 2.5f)
        val (k, z) = when (cfg.spring) {
            0 -> 230f to 0.92f   // Smooth
            2 -> 300f to 0.55f   // Bouncy
            else -> 380f to 0.78f // Balanced
        }
        stiffness = k * speed * speed
        damping = z
    }

    fun ms(base: Long): Long = (base / speed).toLong().coerceAtLeast(60L)
}

private fun View.spring(prop: DynamicAnimation.ViewProperty, target: Float, k: Float = Motion.stiffness, z: Float = Motion.damping) {
    SpringAnimation(this, prop).apply {
        spring = SpringForce(target).apply {
            stiffness = k
            dampingRatio = z
        }
    }.start()
}

fun View.springScale(target: Float) {
    spring(DynamicAnimation.SCALE_X, target)
    spring(DynamicAnimation.SCALE_Y, target)
}

fun View.springTranslationY(target: Float) = spring(DynamicAnimation.TRANSLATION_Y, target, Motion.stiffness * 0.85f, 0.82f)

fun View.springTranslationX(target: Float) = spring(DynamicAnimation.TRANSLATION_X, target, Motion.stiffness * 0.85f, 0.85f)

fun View.springRotation(target: Float) = spring(DynamicAnimation.ROTATION, target, Motion.stiffness, 0.7f)

/** Press feedback: shrink on touch, spring back on release. Does not consume the event. */
fun View.installPressSpring(pressedScale: Float = 0.9f) {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.springScale(pressedScale)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.springScale(1f)
        }
        false
    }
}
