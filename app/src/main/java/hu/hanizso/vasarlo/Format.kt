package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.normalizeSearch
import java.util.Locale
import kotlin.math.abs

/** Pénz: egész forint, szóközös ezres tagolással (a belső érték Long, sosem Double). */
fun formatFt(v: Long): String {
    val g = abs(v).toString().reversed().chunked(3).joinToString(" ").reversed()
    return (if (v < 0) "-" else "") + g + " Ft"
}

/** "2" vagy "1,5": a darabszám hány karton (törtkarton megengedett). */
fun kartonSzam(db: Int, dbKarton: Int): String {
    val dk = if (dbKarton > 0) dbKarton else 1
    return if (db % dk == 0) (db / dk).toString() else String.format(Locale("hu", "HU"), "%.1f", db.toDouble() / dk)
}

/** Keresőkifejezés: legfeljebb 3 szó, ékezet- és kisbetű-független; a LIKE-speciális jeleket kiszűri. */
fun splitQuery(q: String): List<String> =
    normalizeSearch(q).split(' ')
        .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
        .filter { it.isNotEmpty() }
        .take(3)

/** Mennyiség szövegesen: darabáru (1 db/karton) esetén "16 db", egyébként "1,5 karton (18 db)". */
fun mennyisegSzoveg(db: Int, dbKarton: Int): String =
    if (dbKarton <= 1) "$db db" else "${kartonSzam(db, dbKarton)} karton ($db db)"

/** Kedvezmény százalékban, egész forintra kerekítve (fél felfelé): 999 Ft -5% = 949 Ft. */
fun kedvezmenyesAr(ar: Long, szazalek: Int): Long = (ar * (100 - szazalek) + 50) / 100

/** ISO időbélyeg (UTC) -> helyi "HH:mm"; érvénytelen vagy üres bemenetre üres szöveg. */
fun helyiIdo(iso: String, zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
    try {
        java.time.Instant.parse(iso).atZone(zona).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }
    } catch (e: Exception) { "" }

/** ISO időbélyeg (UTC) -> helyi "2026. 12. 18. 20:41"; érvénytelen bemenetre az eredeti szöveg. */
fun helyiDatumIdo(iso: String, zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
    try {
        val t = java.time.Instant.parse(iso).atZone(zona)
        "%04d. %02d. %02d. %02d:%02d".format(t.year, t.monthValue, t.dayOfMonth, t.hour, t.minute)
    } catch (e: Exception) { iso }
