package hu.hanizso.vasarlo

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Hang + rezgés sikeres/sikertelen olvasáskor. */
class Feedback(private val ctx: Context) {
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    } catch (_: Exception) { null }

    fun play(ok: Boolean) {
        try {
            tone?.startTone(if (ok) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_SUP_ERROR, if (ok) 120 else 300)
        } catch (_: Exception) {}
        try {
            val vib: Vibrator = if (Build.VERSION.SDK_INT >= 31)
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            vib.vibrate(
                if (ok) VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE)
                else VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1)
            )
        } catch (_: Exception) {}
    }

    fun release() { try { tone?.release() } catch (_: Exception) {} }
}
