package com.example.dakadaka.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** 设置页里关闭触觉反馈后，所有界面的震动都会跳过。 */
val LocalDakaHapticsEnabled = staticCompositionLocalOf { true }

/**
 * 把常用的触觉反馈收拢到一处。
 *
 * 直接使用系统 Vibrator 而不是 Compose 的 HapticFeedbackType：后者在高版本 Android
 * 映射到较新的 HapticFeedbackConstants（部分旧系统或定制 ROM 上无声失败），
 * 且是否生效还受系统「触感反馈」开关影响。这里用短促的 VibrationEffect，
 * 只受应用内「触觉反馈」开关控制，兼容性更稳。
 */
class DakaHaptic(
    private val vibrator: Vibrator?,
    private val enabled: Boolean = true
) {
    /** 打卡 / 取消打卡：开、关两种不同手感。 */
    fun toggle(nowChecked: Boolean) {
        if (nowChecked) {
            vibrateWaveform(longArrayOf(0, 14, 26, 18), amplitude = 190)
        } else {
            vibrateOneShot(durationMs = 12, amplitude = 120)
        }
    }

    fun confirm() {
        vibrateWaveform(longArrayOf(0, 16, 30, 20), amplitude = 200)
    }

    fun tick() {
        vibrateOneShot(durationMs = 12, amplitude = 130)
    }

    fun reject() {
        vibrateWaveform(longArrayOf(0, 18, 42, 18), amplitude = 190)
    }

    /** 设置页刚打开「触觉反馈」时立刻震一下作为确认（此时 enabled 还是旧值 false）。 */
    fun enablePreview() {
        vibrateOneShot(durationMs = 18, amplitude = 180, force = true)
    }

    private fun vibrateOneShot(
        durationMs: Long,
        amplitude: Int,
        force: Boolean = false
    ) {
        if (!enabled && !force) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching {
            val effect = if (v.hasAmplitudeControl()) {
                VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255))
            } else {
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            v.vibrate(effect)
        }
    }

    private fun vibrateWaveform(timings: LongArray, amplitude: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching {
            val effect = if (v.hasAmplitudeControl()) {
                val amplitudes = IntArray(timings.size) { index ->
                    if (index % 2 == 0) 0 else amplitude.coerceIn(1, 255)
                }
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            v.vibrate(effect)
        }
    }
}

@Composable
fun rememberDakaHaptic(): DakaHaptic {
    val context = LocalContext.current
    val enabled = LocalDakaHapticsEnabled.current
    val vibrator = remember(context) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    return remember(vibrator, enabled) { DakaHaptic(vibrator, enabled) }
}