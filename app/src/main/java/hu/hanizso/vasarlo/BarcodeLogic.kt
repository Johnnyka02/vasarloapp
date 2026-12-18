package hu.hanizso.vasarlo

/**
 * EAN-13 / EAN-8 / UPC-A ellenőrzőszám-vizsgálat (a torz olvasatot kiszűri).
 * A hívó dönti el, melyik formátumnál van értelme; ez csak a számjegyeket vizsgálja.
 */
fun checksumOk(raw: String): Boolean {
    if (raw.isEmpty() || !raw.all { it in '0'..'9' }) return false
    val digits = raw.map { it - '0' }
    val body = digits.dropLast(1).reversed()
    val sum = body.mapIndexed { i, d -> if (i % 2 == 0) d * 3 else d }.sum()
    return (10 - sum % 10) % 10 == digits.last()
}

/** Beviteli kód tisztítása: szóközök, sortörések törlése (kézi és Bluetooth/USB bevitelnél is). */
fun cleanCode(raw: String): String = raw.trim().replace(Regex("\\s+"), "")

/**
 * A kamera egy kódot csak akkor fogad el, ha két egymás utáni képen is ugyanazt olvasta
 * (800 ms-on belül), és csak akkor jelzi újra, ha legalább 1,2 mp-ig nem volt a képen
 * és az előző számolás óta ≥ 2,5 mp telt el. Így két egyforma termék egymás után is
 * beolvasható (elveszed, majd újra odatartod). A Raktár app bevált módszere.
 */
class ScanConfirmer(private val now: () -> Long = System::currentTimeMillis) {
    private val seen = HashMap<String, Long>()
    private val counted = HashMap<String, Long>()
    private var cand: String? = null
    private var candAt = 0L
    private var candHits = 0
    private var candEligible = false

    /** Egy kamerakép eredménye (null: nem volt érvényes kód). Elfogadott kódnál visszaadja azt. */
    fun onFrame(code: String?): String? {
        if (code == null) return null
        val t = now()
        if (code == cand && t - candAt < 800) {
            candHits++
        } else {
            cand = code
            candHits = 1
            candEligible = t - (seen[code] ?: 0L) > 1200 && t - (counted[code] ?: 0L) > 2500
        }
        candAt = t
        seen[code] = t
        if (candHits >= 2 && candEligible) {
            candEligible = false
            counted[code] = t
            return code
        }
        return null
    }
}
