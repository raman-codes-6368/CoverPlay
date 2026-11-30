package com.raman.CoverPlay.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView
import kotlin.math.roundToInt

object CoverPlayHaptics {
    const val PREFS_NAME = "coverplay_settings_v3"
    const val KEY_STRENGTH = "haptic_strength"
    const val DEFAULT_STRENGTH = 40

    private const val TAP_DURATION_MS = 12L
    private const val PRESS_DURATION_MS = 22L

    @Volatile private var cachedStrength: Int = -1

    fun strength(context: Context): Int {
        if (cachedStrength < 0) {
            cachedStrength = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_STRENGTH, DEFAULT_STRENGTH)
                .coerceIn(0, 100)
        }
        return cachedStrength
    }

    fun setStrength(context: Context, value: Int) {
        val clamped = value.coerceIn(0, 100)
        cachedStrength = clamped
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_STRENGTH, clamped).apply()
    }

    fun label(strength: Int): String = when {
        strength <= 0 -> "Off"
        strength < 34 -> "Light"
        strength < 67 -> "Medium"
        else -> "Strong"
    }

    /**
     * Fires a tap whose physical strength follows the user's setting on every kind of hardware:
     *  1. phones with haptic primitives (API 30+) get a click/tick scaled 0..1
     *  2. phones with amplitude control get a one-shot whose amplitude AND length scale
     *  3. everything else gets a pulse train whose duty cycle scales, so low/high still feel different
     * [force] ignores the system "touch feedback" switch; used for the live preview in Settings.
     */
    fun perform(view: View, firm: Boolean = false, force: Boolean = false) {
        val context = view.context
        val level = strength(context)
        if (level <= 0) return
        if (!force && !systemHapticsEnabled(context)) return

        val vibrator = vibratorOf(context)
        if (vibrator == null || !vibrator.hasVibrator()) {
            view.performHapticFeedback(if (firm) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.VIRTUAL_KEY)
            return
        }
        val f = (level / 100f).coerceIn(0.02f, 1f)
        val effect: VibrationEffect? = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsPrimitives(vibrator, firm) ->
                VibrationEffect.startComposition()
                    .addPrimitive(
                        if (firm) VibrationEffect.Composition.PRIMITIVE_CLICK else VibrationEffect.Composition.PRIMITIVE_TICK,
                        (0.12f + 0.88f * f).coerceIn(0f, 1f)
                    ).compose()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl() -> {
                val amplitude = (8 + 247 * f).roundToInt().coerceIn(1, 255)
                val base = if (firm) PRESS_DURATION_MS else TAP_DURATION_MS
                VibrationEffect.createOneShot((base * (0.6f + 0.9f * f)).roundToInt().toLong().coerceAtLeast(5L), amplitude)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> pulseTrain(f, firm)
            else -> null
        }
        if (effect != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(((if (firm) PRESS_DURATION_MS else TAP_DURATION_MS) * (0.5f + f)).roundToInt().toLong())
        }
    }

    /** A 0..1 "strength" on a motor that only has on/off: short pulses with a duty cycle of [f]. */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun pulseTrain(f: Float, firm: Boolean): VibrationEffect {
        val on = 5L
        val off = (on * (1f - f) / f).roundToInt().toLong().coerceIn(0L, 45L)
        val cycles = if (firm) 4 else 3
        if (off < 2L) return VibrationEffect.createOneShot(on * cycles + 4, VibrationEffect.DEFAULT_AMPLITUDE)
        val timings = LongArray(cycles * 2 + 1)
        for (i in 0 until cycles) {
            timings[1 + i * 2] = on
            timings[2 + i * 2] = if (i == cycles - 1) 0L else off
        }
        return VibrationEffect.createWaveform(timings, -1)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun supportsPrimitives(vibrator: Vibrator, firm: Boolean): Boolean = runCatching {
        vibrator.areAllPrimitivesSupported(
            if (firm) VibrationEffect.Composition.PRIMITIVE_CLICK else VibrationEffect.Composition.PRIMITIVE_TICK
        )
    }.getOrDefault(false)

    private fun supportsAmplitude(vibrator: Vibrator): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()

    private fun systemHapticsEnabled(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0

    private fun vibratorOf(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}

@Composable
fun rememberCoverPlayHaptic(type: HapticFeedbackType = HapticFeedbackType.TextHandleMove): () -> Unit {
    val view = LocalView.current
    return remember(view, type) {
        val firm = type == HapticFeedbackType.LongPress
        ({ CoverPlayHaptics.perform(view, firm) })
    }
}

@Composable
fun rememberCoverPlayHapticFeedback(): HapticFeedback {
    val view = LocalView.current
    return remember(view) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                CoverPlayHaptics.perform(view, firm = hapticFeedbackType == HapticFeedbackType.LongPress)
            }
        }
    }
}
