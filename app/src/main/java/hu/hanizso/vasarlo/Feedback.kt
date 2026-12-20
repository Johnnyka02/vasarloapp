package hu.hanizso.vasarlo

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import hu.hanizso.vasarlo.data.SettingsStore

/** Hang + rezgés sikeres/sikertelen olvasáskor; a Beállításokban megadott értékeket minden lejátszáskor újra olvassa. */
class Feedback(private val ctx: Context, private val store: SettingsStore = SettingsStore(ctx)) {
    private var tone: ToneGenerator? = null
    private var toneVolume = -1

    private fun toneFor(volume: Int): ToneGenerator? {
        if (tone == null || toneVolume != volume) {
            try { tone?.release() } catch (_: Exception) {}
            tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, volume) } catch (_: Exception) { null }
            toneVolume = volume
        }
        return tone
    }

    fun play(ok: Boolean) {
        if (store.hangBe) {
            try {
                val t = HANGOK[hangTipusRendben(store.hangTipus)]
                toneFor(hangeroRendben(store.hangero))
                    ?.startTone(if (ok) t.tone else ToneGenerator.TONE_SUP_ERROR, if (ok) t.ms else 300)
            } catch (_: Exception) {}
        }
        if (store.rezgesBe) {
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
    }

    fun release() { try { tone?.release() } catch (_: Exception) {}; tone = null }
}
