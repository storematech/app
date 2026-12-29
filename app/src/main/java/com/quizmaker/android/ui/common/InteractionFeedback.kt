package com.quizmaker.android.ui.common

import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View

internal const val HAPTIC_FEEDBACK = "haptic_feedback"
internal const val COMPLETION_SOUNDS = "completion_sounds"

internal fun Context.interactionFeedbackPreferences() =
    getSharedPreferences("interaction_feedback", Context.MODE_PRIVATE)

internal fun View.playInteractionFeedback(confirmation: Boolean = false, sound: Boolean = false) {
    val preferences = context.interactionFeedbackPreferences()
    if (preferences.getBoolean(HAPTIC_FEEDBACK, true)) {
        val effect = when {
            confirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
            confirmation -> HapticFeedbackConstants.VIRTUAL_KEY
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> HapticFeedbackConstants.SEGMENT_TICK
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        performHapticFeedback(effect)
    }
    if (sound && preferences.getBoolean(COMPLETION_SOUNDS, false)) {
        playSoundEffect(SoundEffectConstants.CLICK)
    }
}
