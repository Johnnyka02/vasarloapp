package hu.hanizso.vasarlo.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Ékezet- és kisbetű-független alak a kereséshez. */
fun normalizeSearch(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().trim()

private fun JSONObject.str(k: String): String = if (isNull(k)) "" else opt(k)?.toString()?.trim() ?: ""

private fun JSONObject.dbl(k: String): Double? {
    val t = str(k).replace(" ", "").replace(',', '.')
    return t.toDoubleOrNull()
}
private fun JSONObject.int(k: String): Int? = dbl(k)?.toInt()
private fun JSONObject.ft(k: String): Long? = dbl(k)?.let { Math.round(it) }
private fun JSONObject.strOrNull(k: String): String? = str(k).ifEmpty { null }

/** A `catalog` válasz `termekek` tömbjét alakítja helyi termékekké. A cikkszám nélküli sort kihagyja. */
object KatalogusParser {
    fun parse(arr: JSONArray): List<Product> {
        val out = ArrayList<Product>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val cs = o.str("cikkszam")
            if (cs.isEmpty()) continue
            val nev = o.str("nev")
            val ean = o.str("ean")
            out.add(
                Product(
                    cikkszam = cs, nev = nev, ean = ean,
                    dbKarton = o.int("dbKarton"), kartonRaklap = o.int("kartonRaklap"), ar = o.ft("ar"),
                    keszlet = o.str("keszlet"),
                    keziNev = o.strOrNull("kezi_nev"), keziEan = o.strOrNull("kezi_ean"),
                    keziDbKarton = o.int("kezi_dbKarton"), keziAr = o.ft("kezi_ar"),
                    elozoAr = o.ft("elozo_ar"),
                    aktualis = o.str("aktualis") != "NEM",
                    utolsoArlista = o.str("utolso_arlista"), forras = o.str("forras"),
                    modositva = o.str("modositva"),
                    kereso = normalizeSearch("$cs $nev $ean ${o.str("kezi_nev")} ${o.str("kezi_ean")}"),
                    kep = o.str("kep").takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: "",
                )
            )
        }
        return out
    }
}

/** "Árlista - 2026-12-18.xlsx" -> "2026-12-18" (vagy null). */
fun datumFajlnevbol(nev: String): String? =
    Regex("(\\d{4})-(\\d{2})-(\\d{2})").find(nev)?.value

/**
 * Van-e újabb árlista a Drive-on, mint a beolvasott? A beolvasott dátumot a fájlnévből vesszük,
 * mert a Táblázat a Meta lapon a dátumot időzóna-eltolással is visszaadhatja.
 */
fun ujabbArlistaVan(driveDatum: String, beolvasottFajl: String): Boolean {
    val beolvasott = datumFajlnevbol(beolvasottFajl)
    if (driveDatum.isEmpty()) return false
    return beolvasott == null || driveDatum > beolvasott
}
