package com.lumiere.iosglass.design

import android.view.View
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

/** iOS-style spring (slightly under-damped, quick settle). */
fun View.springScale(target: Float) {
    for (prop in arrayOf(DynamicAnimation.SCALE_X, DynamicAnimation.SCALE_Y)) {
        SpringAnimation(this, prop).apply {
            spring = SpringForce(target).apply {
                stiffness = IosTokens.SPRING_STIFFNESS
                dampingRatio = IosTokens.SPRING_DAMPING
            }
        }.start()
    }
}

fun View.springTranslationY(target: Float) {
    SpringAnimation(this, DynamicAnimation.TRANSLATION_Y).apply {
        spring = SpringForce(target).apply {
            stiffness = 320f
            dampingRatio = 0.82f
        }
    }.start()
}

/** Press feedback: shrink on touch, spring back on release. Does not consume the event. */
fun View.installPressSpring(pressedScale: Float = 0.9f) {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> v.springScale(pressedScale)
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> v.springScale(1f)
        }
        false
    }
}
