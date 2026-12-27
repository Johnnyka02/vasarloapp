package hu.hanizso.vasarlo

import org.json.JSONObject

/** Egy termék a Raktár alkalmazásból (csak tájékoztatás; az app nem módosítja). */
data class RaktarTetel(val keszlet: Double?, val minimum: Double?, val nev: String)

/** EAN normalizálás a háttérrel azonosan: csak számjegy; 9–12 jegyűt 13 jegyre nulláz, a rövidet (1–8) érintetlenül hagyja. */
fun eanNorm(s: String?): String {
    val t = (s ?: "").filter { it.isDigit() }
    return if (t.length in 9..12) t.padStart(13, '0') else t
}

fun parseKeszlet(o: JSONObject): Map<String, RaktarTetel> = buildMap {
    for (k in o.keys()) {
        val t = o.getJSONObject(k)
        put(k, RaktarTetel(
            keszlet = if (t.isNull("keszlet")) null else t.optDouble("keszlet"),
            minimum = if (t.isNull("minimum")) null else t.optDouble("minimum"),
            nev = t.optString("nev"),
        ))
    }
}

/**
 * Új termék a Raktárhoz képest: a készlettérkép ismert (nem null), a tételnek van EAN-ja, és az nincs a Raktárban.
 * Ismeretlen térkép (még nem töltődött be, nincs net, hibás háttér) esetén soha nem „új”: nem színezünk tévesen.
 */
fun ujARaktarhoz(terkep: Map<String, RaktarTetel>?, ean: String): Boolean {
    val k = eanNorm(ean)
    return terkep != null && k.isNotEmpty() && k !in terkep
}

fun keszletSzoveg(t: RaktarTetel): String {
    fun f(d: Double?) = d?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
    return "Raktár: ${f(t.keszlet) ?: "?"} db" + (f(t.minimum)?.let { " (min. $it)" } ?: "")
}
