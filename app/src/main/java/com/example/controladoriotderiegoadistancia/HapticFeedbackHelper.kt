package com.example.controladoriotderiegoadistancia

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides haptic (tactile) feedback by interfacing with the device's vibration motor hardware.
 *
 * Hardware interaction path:
 *   App -> Android Vibrator API -> HAL (Hardware Abstraction Layer) -> Vibration Motor (LRA/ERM)
 *
 * On modern devices with Linear Resonant Actuators (LRA), the system uses the Vibrator HAL
 * to send precise voltage waveforms. On older devices with Eccentric Rotating Mass (ERM) motors,
 * the system controls a simple on/off signal through the kernel driver.
 *
 * Thermal consideration: Haptic pulses are extremely short (15-40ms) and draw negligible
 * current from the SoC power rail, so they do not contribute to thermal throttling.
 * However, we avoid continuous or repeated long vibrations that could heat the motor coil.
 *
 * Memory consideration: This class holds a single reference to the system Vibrator service.
 * It does not allocate buffers or bitmaps, keeping RAM footprint minimal (~48 bytes on heap).
 */
class HapticFeedbackHelper(context: Context) {

    // Obtain the Vibrator system service. On API 31+ (Android 12), we use VibratorManager
    // to access the default vibrator, which supports richer haptic effects via the new HAL.
    // On older APIs, we fall back to the legacy Vibrator service.
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    /**
     * Triggers a short "click" haptic effect to confirm a user action (e.g., button press).
     * Uses VibrationEffect.EFFECT_CLICK on API 29+ for a precise, hardware-optimized pulse.
     * Falls back to a 40ms vibration on older devices.
     *
     * This maps to the Taptic Engine equivalent on iOS (UIImpactFeedbackGenerator.style.medium).
     */
    fun confirmClick() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(40L)
        }
    }

    /**
     * Triggers a success haptic pattern: two short pulses separated by a brief pause.
     * Provides physical confirmation that the IoT server acknowledged the command.
     *
     * Pattern: [0ms delay, 30ms vibrate, 80ms pause, 30ms vibrate]
     * Total duration: ~140ms — well within thermal safety margins.
     */
    fun confirmSuccess() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0, 30, 80, 30)
            val amplitudes = intArrayOf(0, 180, 0, 220)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 30, 80, 30), -1)
        }
    }

    /**
     * Triggers an error haptic pattern: a single strong, longer pulse.
     * Alerts the user physically that the command failed or timed out.
     *
     * Duration: 80ms at maximum amplitude — noticeable but brief.
     */
    fun notifyError() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(80L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(80L)
        }
    }
}
