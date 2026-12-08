package com.sillyarcade.core.haptics

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

object HapticPattern {
    const val LIGHT_TAP = 0
    const val MEDIUM_TAP = 1
    const val HEAVY_TAP = 2
    const val SUCCESS = 3
    const val FAILURE = 4
    const val WARNING = 5
    const val COUNTDOWN_TICK = 6
    const val PERFECT = 7
    const val WOBBLE = 8
    const val CRASH = 9
    const val UI_SELECT = 10
}

class HapticsManager(private val context: Context) {
    private val vibrator: android.os.Vibrator? = if (android.os.Build.VERSION.SDK_INT >= 31) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.getDefaultVibrator()
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
    private var isEnabled = true

    fun trigger(pattern: Int) {
        if (!isEnabled || vibrator == null) return
        try {
            when (pattern) {
                HapticPattern.LIGHT_TAP -> vibrate(VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE))
                HapticPattern.MEDIUM_TAP -> vibrate(VibrationEffect.createOneShot(20, 120))
                HapticPattern.HEAVY_TAP -> vibrate(VibrationEffect.createOneShot(40, 180))
                HapticPattern.SUCCESS -> vibrate(VibrationEffect.createWaveform(longArrayOf(0, 30, 20, 30, 20, 50), -1))
                HapticPattern.FAILURE -> vibrate(VibrationEffect.createWaveform(longArrayOf(0, 100, 50, 100, 50, 100), -1))
                HapticPattern.WARNING -> vibrate(VibrationEffect.createWaveform(longArrayOf(0, 50, 100, 50), -1))
                HapticPattern.COUNTDOWN_TICK -> vibrate(VibrationEffect.createOneShot(8, 80))
                HapticPattern.PERFECT -> vibrate(VibrationEffect.createWaveform(longArrayOf(0, 20, 10, 20, 10, 20, 10, 40), -1))
                HapticPattern.WOBBLE -> vibrate(VibrationEffect.createWaveform(longArrayOf(0, 30, 20, 30, 20, 30, 20, 30), -1))
                HapticPattern.CRASH -> vibrate(VibrationEffect.createWaveform(longArrayOf(0, 50, 30, 50, 30, 50, 30, 100, 50, 200), -1))
                HapticPattern.UI_SELECT -> vibrate(VibrationEffect.createOneShot(5, 60))
            }
        } catch (e: Exception) {
            // Ignore haptic failures
        }
    }

    private fun vibrate(effect: VibrationEffect) {
        vibrator?.vibrate(effect)
    }

    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }

    fun isEnabled(): Boolean = isEnabled

    fun cancel() {
        vibrator?.cancel()
    }
}

@Composable
fun rememberHapticsManager(): HapticsManager {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember { HapticsManager(context) }
}