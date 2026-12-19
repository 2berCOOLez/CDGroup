package com.example.cdgroup.ui.haptics

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView

@Composable
internal actual fun rememberHapticDriver(): HapticDriver {
    val view = LocalView.current
    return remember(view) {
        val context = view.context.applicationContext
        val preferences = context.getSharedPreferences("haptics", 0)
        val vibrator = context.getSystemService(Vibrator::class.java)
        object : HapticDriver {
            override val supportsVibration = true
            override fun readEnabled() = preferences.getBoolean("enabled", true)
            override fun writeEnabled(enabled: Boolean) { preferences.edit().putBoolean("enabled", enabled).apply() }
            override fun play(cue: HapticCue) {
                if (!view.isAttachedToWindow || !view.hasWindowFocus() || !view.isHapticFeedbackEnabled ||
                    Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
                if (vibrator != null && vibrator.hasVibrator()) {
                    val pattern = when (cue) {
                        HapticCue.Success -> longArrayOf(0, 32, 130, 42) to intArrayOf(0, 140, 0, 180)
                        HapticCue.Reward -> longArrayOf(0, 38, 130, 52) to intArrayOf(0, 175, 0, 220)
                        // Explicit duration and gentle rise/fall; no dependency on optional primitives.
                        HapticCue.LongPress -> longArrayOf(0, 35, 45, 80, 45, 35) to
                            intArrayOf(0, 55, 85, 110, 85, 55)
                        else -> null
                    }
                    if (pattern != null) {
                        val (timings, amplitudes) = pattern
                        val vibration = if (vibrator.hasAmplitudeControl()) {
                            VibrationEffect.createWaveform(timings, amplitudes, -1)
                        } else if (cue == HapticCue.LongPress) {
                            // This motor cannot vary strength: preserve the extended duration.
                            VibrationEffect.createWaveform(longArrayOf(0, 180), -1)
                        } else {
                            // Preserve both pulses even on motors without amplitude control.
                            VibrationEffect.createWaveform(timings, -1)
                        }
                        vibrator.vibrate(vibration, AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        return
                    }
                }
                val effect = when (cue) {
                    HapticCue.Selection -> HapticFeedbackConstants.CLOCK_TICK
                    HapticCue.LongPress -> HapticFeedbackConstants.LONG_PRESS
                    HapticCue.Success, HapticCue.Reward -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
                    HapticCue.Warning -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
                    HapticCue.Important -> HapticFeedbackConstants.CONTEXT_CLICK
                }
                view.performHapticFeedback(effect)
            }
        }
    }
}
