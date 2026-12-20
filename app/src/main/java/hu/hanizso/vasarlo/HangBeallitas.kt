package hu.hanizso.vasarlo

import android.media.ToneGenerator

/** Választható olvasás-hangok: név a Beállításokban + a ToneGenerator hangja és hossza (ms). */
data class HangTipus(val nev: String, val tone: Int, val ms: Int)

val HANGOK = listOf(
    HangTipus("Rövid sípszó", ToneGenerator.TONE_PROP_BEEP, 120),
    HangTipus("Dupla sípszó", ToneGenerator.TONE_PROP_BEEP2, 200),
    HangTipus("Magas csippanás", ToneGenerator.TONE_CDMA_PIP, 150),
    HangTipus("Visszaigazoló dallam", ToneGenerator.TONE_PROP_ACK, 250),
)

const val HANGERO_MIN = 10
const val HANGERO_MAX = 100
const val HANGERO_ALAP = 80

/** A mentett értékek védelme: hibás/régi érték sem okozhat összeomlást vagy néma hangot. */
fun hangeroRendben(v: Int): Int = v.coerceIn(HANGERO_MIN, HANGERO_MAX)
fun hangTipusRendben(v: Int): Int = if (v in HANGOK.indices) v else 0
