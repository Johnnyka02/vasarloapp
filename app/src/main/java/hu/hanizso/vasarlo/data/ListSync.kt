package hu.hanizso.vasarlo.data

import org.json.JSONArray
import org.json.JSONObject

/** A Táblázat `Lista` lapjának egy sora, ahogy a `listChanges` visszaadja (a cellák szövegként is jöhetnek). */
data class ServerItem(
    val id: String,
    val cikkszam: String?,
    val nev: String,
    val ean: String,
    val dbKarton: Int,
    val ar: Long?,
    val rendeltDb: Int,
    val pipalva: Boolean,
    val pipalta: String,
    val pipaltaIdo: String,
    val sorrend: Long,
    val modositva: String,
    val torolve: Boolean,
    val rev: Long,
)

private fun JSONObject.s(k: String) = if (isNull(k)) "" else opt(k)?.toString()?.trim() ?: ""
private fun JSONObject.num(k: String): Double? = s(k).replace(',', '.').toDoubleOrNull()
private fun JSONObject.bool(k: String) = s(k).equals("true", ignoreCase = true)

object ListeParser {
    fun parse(arr: JSONArray): List<ServerItem> {
        val out = ArrayList<ServerItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.s("id")
            if (id.isEmpty()) continue
            out.add(
                ServerItem(
                    id = id,
                    cikkszam = o.s("cikkszam").ifEmpty { null },
                    nev = o.s("nev"),
                    ean = o.s("ean"),
                    dbKarton = o.num("dbKarton")?.toInt()?.takeIf { it > 0 } ?: 1,
                    ar = o.num("ar")?.let { Math.round(it) },
                    rendeltDb = o.num("rendeltDb")?.toInt()?.takeIf { it > 0 } ?: 1,
                    pipalva = o.bool("pipalva"),
                    pipalta = o.s("pipalta"),
                    pipaltaIdo = o.s("pipaltaIdo"),
                    sorrend = o.num("sorrend")?.toLong() ?: 0L,
                    modositva = o.s("modositva"),
                    torolve = o.bool("torolve"),
                    rev = o.num("rev")?.toLong() ?: 0L,
                )
            )
        }
        return out
    }
}

/**
 * Egy szerverről jött sor beépítése a helyi listába. Ha a tételhez még van el nem küldött helyi
 * változtatás, a helyi állapot marad (a küldés után a következő lekérdezés úgyis visszahozza).
 * Visszatérés: a helyben eltárolandó tétel, vagy null (nincs teendő).
 */
fun applyServerItem(server: ServerItem, hasPending: Boolean): ListItem? {
    if (hasPending) return null
    return ListItem(
        id = server.id, cikkszam = server.cikkszam, nev = server.nev, ean = server.ean,
        dbKarton = server.dbKarton, ar = server.ar, rendeltDb = server.rendeltDb,
        pipalva = server.pipalva, pipalta = server.pipalta, pipaltaIdo = server.pipaltaIdo,
        sorrend = server.sorrend, modositva = server.modositva, torolve = server.torolve,
    )
}

/** Egy tétel az archivált listából (a Táblázat `Lista_archiv` lapja). */
data class ArchivedItem(
    val archivalva: String,
    val cikkszam: String?,
    val nev: String,
    val ean: String,
    val dbKarton: Int,
    val ar: Long?,
    val rendeltDb: Int,
    val pipalva: Boolean,
    val pipalta: String,
)

/** Egy archivált bevásárlás: az azonos időpontban archivált tételek. */
data class ArchivedList(val archivalva: String, val tetelek: List<ArchivedItem>) {
    val osszeg: Long get() = tetelek.sumOf { (it.ar ?: 0L) * it.rendeltDb }
    val megvan: Int get() = tetelek.count { it.pipalva }
}

object ArchiveParser {
    fun parse(arr: JSONArray): List<ArchivedItem> {
        val out = ArrayList<ArchivedItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val t = o.s("archivalva")
            if (t.isEmpty() || o.s("id").isEmpty()) continue
            out.add(
                ArchivedItem(
                    archivalva = t, cikkszam = o.s("cikkszam").ifEmpty { null }, nev = o.s("nev"), ean = o.s("ean"),
                    dbKarton = o.num("dbKarton")?.toInt()?.takeIf { it > 0 } ?: 1,
                    ar = o.num("ar")?.let { Math.round(it) },
                    rendeltDb = o.num("rendeltDb")?.toInt()?.takeIf { it > 0 } ?: 1,
                    pipalva = o.bool("pipalva"), pipalta = o.s("pipalta"),
                )
            )
        }
        return out
    }
}

/** Archivált tételek csoportosítása bevásárlásonként, a legfrissebb elöl. */
fun groupArchive(items: List<ArchivedItem>): List<ArchivedList> =
    items.groupBy { it.archivalva }
        .map { (k, v) -> ArchivedList(k, v) }
        .sortedByDescending { it.archivalva }

/**
 * A `productUpsert` tartalma. Árlistás terméknél csak a kézi felülírásokat küldjük (a `kezi_*` mezők),
 * az app-ban felvett (kézi) terméknél az érvényes értékeket, mert annak nincs árlistás adata.
 */
fun productPayload(p: Product): JSONObject = JSONObject().apply {
    put("cikkszam", p.cikkszam)
    if (p.forras == "kezi") {
        put("nev", p.nevEff)
        put("ean", p.eanEff)
        put("dbKarton", p.keziDbKarton ?: p.dbKarton ?: "")
        put("ar", p.arEff ?: "")
    } else {
        p.keziNev?.let { put("nev", it) }
        p.keziEan?.let { put("ean", it) }
        p.keziDbKarton?.let { put("dbKarton", it) }
        p.keziAr?.let { put("ar", it) }
    }
}
