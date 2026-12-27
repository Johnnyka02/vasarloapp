package hu.hanizso.vasarlo

import android.content.Context
import org.json.JSONObject

/** Egy kártya raktárba-feltöltésének állapota. A txId a kérés azonosítója: a háttér ez alapján nem ír kétszer. */
enum class FeltoltesAllapot { VARAKOZIK, KESZ, HIBA }

data class FeltoltesRekord(
    val itemId: String,
    val txId: String,
    val ean: String,
    val nev: String,
    val db: Int,
    /** Beszerzési ár: a katalógus listaára (Ft/db), kedvezmény és kézi ár nélkül; null: nincs ár. */
    val ar: Long?,
    val eszkoz: String,
    val allapot: FeltoltesAllapot = FeltoltesAllapot.VARAKOZIK,
    val uzenet: String = "",
    /** A céltáblázat neve, amelybe a háttér írt (a kártyán látszik: teszt vagy éles). */
    val cel: String = "",
)

fun FeltoltesRekord.toJson(): JSONObject = JSONObject().apply {
    put("itemId", itemId); put("txId", txId); put("ean", ean); put("nev", nev); put("db", db)
    if (ar != null) put("ar", ar)
    put("eszkoz", eszkoz); put("allapot", allapot.name); put("uzenet", uzenet); put("cel", cel)
}

fun feltoltesRekord(o: JSONObject): FeltoltesRekord = FeltoltesRekord(
    itemId = o.getString("itemId"), txId = o.getString("txId"), ean = o.getString("ean"),
    nev = o.getString("nev"), db = o.getInt("db"),
    ar = if (o.has("ar")) o.getLong("ar") else null,
    eszkoz = o.optString("eszkoz"),
    allapot = runCatching { FeltoltesAllapot.valueOf(o.optString("allapot")) }.getOrDefault(FeltoltesAllapot.VARAKOZIK),
    uzenet = o.optString("uzenet"), cel = o.optString("cel"),
)

/** „Mix karton”: a megnevezésben szerepel a „mix” szó; a listán 1 db, de a kartonban több van, ezért rákérdezünk a darabszámra. */
fun mixKarton(nev: String): Boolean = Regex("(?i)\\bmix").containsMatchIn(nev)

/** A felugró ablak előtöltött darabszáma: a kártyán lévő mennyiség (a tulajdonos átírhatja); mixnél nincs előtöltés. */
fun feltoltesAlapDb(rendeltDb: Int, nev: String): String = if (mixKarton(nev)) "" else rendeltDb.toString()

/** A feltöltendő darabszám a beírt szövegből: pozitív egész, különben null. */
fun feltoltesDb(szoveg: String): Int? = szoveg.trim().toIntOrNull()?.takeIf { it in 1..100000 }

/** A feltöltések helyi tárolója (az offline sorhoz és a „feltöltve” jelzéshez); kártyánként egy rekord. */
class FeltoltesStore(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("raktar_feltoltes", Context.MODE_PRIVATE)

    fun all(): Map<String, FeltoltesRekord> = buildMap {
        for ((k, v) in prefs.all) {
            val s = v as? String ?: continue
            runCatching { put(k, feltoltesRekord(JSONObject(s))) }
        }
    }

    fun put(r: FeltoltesRekord) { prefs.edit().putString(r.itemId, r.toJson().toString()).apply() }
    fun remove(itemId: String) { prefs.edit().remove(itemId).apply() }
}
