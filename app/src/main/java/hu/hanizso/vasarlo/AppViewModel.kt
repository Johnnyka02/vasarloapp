package hu.hanizso.vasarlo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import hu.hanizso.vasarlo.data.AppDb
import hu.hanizso.vasarlo.data.ArchiveParser
import hu.hanizso.vasarlo.data.ArchivedList
import hu.hanizso.vasarlo.data.SettingsStore
import hu.hanizso.vasarlo.data.groupArchive
import hu.hanizso.vasarlo.net.ApiClient
import hu.hanizso.vasarlo.net.ApiException
import hu.hanizso.vasarlo.net.NincsKapcsolat
import hu.hanizso.vasarlo.data.ListItem
import hu.hanizso.vasarlo.data.Product
import hu.hanizso.vasarlo.data.normalizeSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import hu.hanizso.vasarlo.data.arEltres
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

/** Mit szerkesszen a kártya: egy meglévő termék, vagy új (opcionálisan előtöltött EAN-nal). */
/** `item` megadva: a listán már lévő tételt szerkesztjük (nem új kártya). */
data class EditorTarget(val base: Product?, val ean: String = "", val item: ListItem? = null)

/** A kártyán szerkesztett értékek (szövegként, hogy a beírás közben ne vesszen el semmi). */
data class Draft(
    val base: Product?,
    val cikkszam: String,
    val nev: String,
    val ean: String,
    val dbKarton: String,
    val ar: String,
    val db: String,
    val mentesAdatbazisba: Boolean,
    /** Darabáru: darabra vásárol, nincs karton (a listatételen 1 db/karton). */
    val darabaru: Boolean = false,
    /** Az adatbázisba mentendő ár (a kedvezmény előtti); üres: az `ar` mező értéke. */
    val adatbazisAr: String? = null,
    /** Ha meg van adva, a listán lévő tételt módosítjuk; egyébként új kártya jön létre. */
    val itemId: String? = null,
)

/** A korábbi (archivált) bevásárlások képernyőjének állapota. */
data class ArchivUi(
    val betolt: Boolean = false,
    val hiba: String = "",
    val listak: List<ArchivedList> = emptyList(),
)

/** A vonalkód-olvasás eredménye a katalógusban. */
sealed interface Lookup {
    data class Talalatok(val lista: List<Product>) : Lookup
    data class NincsMeg(val ean: String) : Lookup
    /** A beolvasott termék már rajta van a listán: csak jelezzük (nem pipálunk). `termekek`: a katalógus-találatok. */
    data class ListanVan(val kod: String, val kartyak: List<ListItem>, val termekek: List<Product>) : Lookup
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDb.get(app)
    private val products = db.products()
    private val listDao = db.list()
    private val sync = SyncManager(app)
    val syncAllapot: StateFlow<SyncState> = sync.state

    private val _archiv = MutableStateFlow(ArchivUi())
    val archiv: StateFlow<ArchivUi> = _archiv.asStateFlow()

    /** Az archivált listák letöltése a Táblázatból (térerő kell hozzá). */
    fun archivBetolt() {
        viewModelScope.launch {
            _archiv.value = _archiv.value.copy(betolt = true, hiba = "")
            try {
                val st = SettingsStore(getApplication())
                if (!st.configured || !ApiClient.urlOk(st.url)) throw ApiException("Nincs beállítva a szinkron (Beállítások).")
                val r = ApiClient(st.url, st.key).call("listArchive") { put("limit", 1500) }
                _archiv.value = ArchivUi(listak = groupArchive(ArchiveParser.parse(r.getJSONArray("tetelek"))))
            } catch (e: ApiException) {
                _archiv.value = _archiv.value.copy(betolt = false, hiba = e.message ?: "Hiba")
            } catch (e: Exception) {
                _archiv.value = _archiv.value.copy(betolt = false, hiba = "Váratlan hiba: ${e.message}")
            }
        }
    }

    private val _keszlet = MutableStateFlow<Map<String, RaktarTetel>?>(null)
    /** Raktár-készlet a listán lévő EAN-okra (EAN normalizálva). null: még ismeretlen (nincs net / nincs beállítva). */
    val keszlet: StateFlow<Map<String, RaktarTetel>?> = _keszlet.asStateFlow()

    private val _keszletAllapot = MutableStateFlow("")
    /** Rövid állapotsor a Raktár-készlet lekéréséről (hibakereséshez és tájékoztatásra). */
    val keszletAllapot: StateFlow<String> = _keszletAllapot.asStateFlow()

    /** A Raktár készletének lekérése a listán lévő EAN-okra; hiba esetén a korábbi állapot marad (csendben). */
    suspend fun keszletFrissit(eanok: List<String>) {
        if (eanok.isEmpty()) return
        try {
            val st = SettingsStore(getApplication())
            if (!st.configured || !ApiClient.urlOk(st.url)) return
            val r = ApiClient(st.url, st.key).call("stock") { put("eans", org.json.JSONArray(eanok)) }
            val m = parseKeszlet(r.getJSONObject("keszlet"))
            _keszlet.value = m
            _keszletAllapot.value = "Raktár-készlet: ${m.size} tételhez van adat"
        } catch (e: ApiException) {
            _keszletAllapot.value = "Raktár-készlet nem érhető el: ${e.message}"
        } catch (e: Exception) {
            _keszletAllapot.value = "Raktár-készlet hiba: ${e.message}"
        }
    }

    private val feltoltesStore = FeltoltesStore(app)
    private val _feltoltesek = MutableStateFlow(feltoltesStore.all())
    /** Kártya-azonosító -> a raktárba-feltöltés állapota (várakozik / kész / hiba). */
    val feltoltesek: StateFlow<Map<String, FeltoltesRekord>> = _feltoltesek.asStateFlow()
    private val feltoltesMutex = kotlinx.coroutines.sync.Mutex()

    private fun feltoltesMent(r: FeltoltesRekord) {
        feltoltesStore.put(r)
        _feltoltesek.value = _feltoltesek.value + (r.itemId to r)
    }

    /** A kártya gombja: a megadott darabszám feltöltése a Raktárba. A beszerzési ár a katalógus listaára (nem a kézi, nem a kedvezményes). */
    fun raktarbaFeltolt(item: ListItem, db: Int) {
        viewModelScope.launch {
            val st = SettingsStore(getApplication())
            val listaAr = item.cikkszam?.let { products.byCikkszam(it)?.ar }
            feltoltesMent(
                FeltoltesRekord(
                    itemId = item.id, txId = UUID.randomUUID().toString(), ean = item.ean.trim(),
                    nev = item.nev, db = db, ar = listaAr ?: item.ar,
                    eszkoz = st.phoneName.ifEmpty { "Ismeretlen" },
                )
            )
            raktarSor()
        }
    }

    /** Hibás (pl. kikapcsolt írás) feltöltés újrapróbálása ugyanazzal az azonosítóval. */
    fun feltoltesUjra(itemId: String) {
        val r = _feltoltesek.value[itemId] ?: return
        feltoltesMent(r.copy(allapot = FeltoltesAllapot.VARAKOZIK, uzenet = ""))
        viewModelScope.launch { raktarSor() }
    }

    /** A kártya feltöltési jelzésének törlése (újra feltölthető, pl. ha tévedésből ment el). */
    fun feltoltesTorol(itemId: String) {
        feltoltesStore.remove(itemId)
        _feltoltesek.value = _feltoltesek.value - itemId
    }

    /** A várakozó feltöltések elküldése sorban. Hálózati hibánál a sor áll és később folytatódik; a háttér hibaüzenete a kártyán marad. */
    suspend fun raktarSor() {
        if (!feltoltesMutex.tryLock()) return
        try {
            val st = SettingsStore(getApplication())
            if (!st.configured || !ApiClient.urlOk(st.url)) return
            val api = ApiClient(st.url, st.key)
            for (r in _feltoltesek.value.values.filter { it.allapot == FeltoltesAllapot.VARAKOZIK }) {
                try {
                    val res = api.call("stockReceive") {
                        put("tetel", org.json.JSONObject().apply {
                            put("txId", r.txId); put("ean", r.ean); put("nev", r.nev); put("db", r.db)
                            if (r.ar != null) put("ar", r.ar)
                            put("eszkoz", r.eszkoz)
                        })
                    }
                    feltoltesMent(r.copy(allapot = FeltoltesAllapot.KESZ, uzenet = res.optString("eredmeny"), cel = res.optString("cel")))
                } catch (e: NincsKapcsolat) {
                    return // térerő nélkül: marad a sorban
                } catch (e: ApiException) {
                    feltoltesMent(r.copy(allapot = FeltoltesAllapot.HIBA, uzenet = e.message ?: "Hiba"))
                }
            }
        } finally {
            feltoltesMutex.unlock()
        }
    }

    /** Egy szinkron-kör azonnal (helyi változtatás után). */
    private fun kick() { viewModelScope.launch { sync.syncOnce() } }

    /** A Lista képernyő hívja 3 mp-enként, amíg látszik. */
    suspend fun szinkronKor() = sync.syncOnce()

    val query = MutableStateFlow("")
    val results: StateFlow<List<Product>> = query.mapLatest { q ->
        val t = splitQuery(q)
        if (t.isEmpty()) emptyList() else products.search(t[0], t.getOrElse(1) { "" }, t.getOrElse(2) { "" })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lista: StateFlow<List<ListItem>> = listDao.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Listatétel-azonosító -> a katalógusban most szereplő ár, ha eltér a listán lévőtől. */
    val arJelzes: StateFlow<Map<String, Long>> = combine(lista, products.maxModositvaFlow()) { items, _ -> items }
        .mapLatest { items ->
            buildMap {
                for (i in items) {
                    val cs = i.cikkszam ?: continue
                    val p = products.byCikkszam(cs) ?: continue
                    arEltres(i.ar, i.dbKarton, p.arEff)?.let { put(i.id, it) }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Cikkszám -> termékkép címe (csak a képpel rendelkező termékek). */
    val kepek: StateFlow<Map<String, String>> = products.kepekFlow()
        .map { l -> l.associate { it.cikkszam to it.kep } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _editor = MutableStateFlow<EditorTarget?>(null)
    val editor: StateFlow<EditorTarget?> = _editor.asStateFlow()
    private val _lookup = MutableStateFlow<Lookup?>(null)
    val lookup: StateFlow<Lookup?> = _lookup.asStateFlow()

    fun setQuery(q: String) { query.value = q }
    fun openEditor(t: EditorTarget?) { _editor.value = t }

    /** Listakártyára koppintás: a tétel szerkesztése (a katalógusból előkeresi az eredeti terméket). */
    fun editItem(item: ListItem) {
        viewModelScope.launch {
            val base = item.cikkszam?.let { products.byCikkszam(it) }
            _editor.value = EditorTarget(base, item = item)
        }
    }
    fun closeLookup() { _lookup.value = null }

    /** Kamerás/kézi/Bluetooth kód: katalógus-keresés EAN alapján. Nyitott ablak alatt új olvasatot nem fogad. */
    fun onScanned(code: String) {
        if (_editor.value != null || _lookup.value != null) return
        viewModelScope.launch {
            val found = products.byEan(code)
            val ottVan = listanVan(lista.value, found, code)
            if (ottVan.isNotEmpty()) { _lookup.value = Lookup.ListanVan(code, ottVan, found); return@launch }
            when (found.size) {
                0 -> _lookup.value = Lookup.NincsMeg(code)
                1 -> _editor.value = EditorTarget(found[0])
                else -> _lookup.value = Lookup.Talalatok(found) // dupla EAN: a felhasználó választ
            }
        }
    }

    fun setQty(item: ListItem, db: Int) {
        if (db < 1) return
        viewModelScope.launch {
            listDao.update(item.copy(rendeltDb = db, modositva = now()))
            sync.enqueue("UPSERT", item.id); kick()
        }
    }

    /**
     * Új bevásárlás: a mostani lista eltűnik, a szerver archiválja (`Lista_archiv` lap), és a másik telefon
     * is üres listát kap. Térerő nélkül a sorba kerül, és később megy el.
     */
    fun ujBevasarlas() {
        viewModelScope.launch {
            listDao.torolMindet(now())
            sync.enqueue("CLEAR", "")
            kick()
        }
    }

    fun delete(item: ListItem) {
        viewModelScope.launch {
            listDao.update(item.copy(torolve = true, modositva = now()))
            sync.enqueue("DELETE", item.id); kick()
        }
    }

    /**
     * Törlés visszavonása: a törölt sor a szerveren törölt marad, ezért a tétel új azonosítóval, ugyanazzal
     * a tartalommal és sorrenddel kerül vissza (backend-változtatás nélkül, mindkét telefonra eljut).
     */
    fun visszaallit(item: ListItem) {
        viewModelScope.launch {
            val uj = item.copy(id = UUID.randomUUID().toString(), torolve = false, modositva = now())
            listDao.insert(uj)
            sync.enqueue("UPSERT", uj.id)
            if (uj.pipalva) sync.enqueue("CHECK", uj.id)
            kick()
        }
    }

    /** Tétel mozgatása eggyel feljebb/lejjebb a megjelenített listában (lásd [mozgat]). */
    fun mozgatTetel(id: String, fel: Boolean) {
        viewModelScope.launch {
            val valtozott = mozgat(lista.value, id, fel)
            if (valtozott.isEmpty()) return@launch
            val t = now()
            valtozott.forEach {
                listDao.update(it.copy(modositva = t))
                sync.enqueue("UPSERT", it.id)
            }
            kick()
        }
    }

    fun togglePipa(item: ListItem, phoneName: String) {
        viewModelScope.launch {
            val ki = !item.pipalva
            listDao.update(
                item.copy(
                    pipalva = ki, pipalta = if (ki) phoneName else "",
                    pipaltaIdo = if (ki) now() else "", modositva = now(),
                )
            )
            sync.enqueue("CHECK", item.id); kick()
        }
    }

    /** Hozzáadás a listához; ha a termék már rajta van, a mennyiséget növeli. */
    fun hozzaad(d: Draft) {
        viewModelScope.launch {
            val dbKartonAdat = d.dbKarton.trim().toIntOrNull()?.takeIf { it > 0 } ?: 1
            val dbK = if (d.darabaru) 1 else dbKartonAdat
            val ar = parseFt(d.ar)
            val mennyiseg = d.db.trim().toIntOrNull()?.takeIf { it > 0 } ?: dbK
            val cs = d.cikkszam.trim().ifEmpty { null }

            if (d.mentesAdatbazisba && cs != null) {
                mentTermek(d, cs, dbKartonAdat, parseFt(d.adatbazisAr ?: d.ar))
                sync.enqueue("PRODUCT", cs) // feltöltés a Táblázatba (a másik telefon is megkapja)
            }

            val t = now()
            val meglevo = d.itemId?.let { listDao.get(it) }
            if (meglevo != null) {
                // Szerkesztés: ugyanaz a kártya marad, csak az adatai változnak.
                listDao.update(
                    meglevo.copy(
                        cikkszam = cs, nev = d.nev.trim().ifEmpty { "(névtelen)" }, ean = d.ean.trim(),
                        dbKarton = dbK, ar = ar, rendeltDb = mennyiseg, modositva = t,
                    )
                )
                sync.enqueue("UPSERT", meglevo.id)
            } else {
                // Új kártya: ugyanaz a termék többször is felkerülhet (pl. darabáras kedvezményes és kartonos alapáras).
                val uj = ListItem(
                    id = UUID.randomUUID().toString(), cikkszam = cs, nev = d.nev.trim().ifEmpty { "(névtelen)" },
                    ean = d.ean.trim(), dbKarton = dbK, ar = ar, rendeltDb = mennyiseg,
                    sorrend = System.currentTimeMillis(), modositva = t,
                )
                listDao.insert(uj)
                sync.enqueue("UPSERT", uj.id)
            }
            kick()
            _editor.value = null
        }
    }

    /** A kártyán javított adatot a termék kézi felülírás-mezőibe (kezi_*) tesszük; a feltöltést a szinkron-sor végzi (PRODUCT). */
    private suspend fun mentTermek(d: Draft, cs: String, dbK: Int, ar: Long?) {
        val nev = d.nev.trim()
        val ean = d.ean.trim()
        val t = now()
        val b = d.base
        val p = if (b == null) {
            Product(
                cikkszam = cs, nev = nev, ean = ean, dbKarton = dbK, kartonRaklap = null, ar = ar, keszlet = "",
                keziNev = null, keziEan = null, keziDbKarton = null, keziAr = null, elozoAr = null,
                aktualis = true, utolsoArlista = "", forras = "kezi", modositva = t,
                kereso = normalizeSearch("$cs $nev $ean"),
            )
        } else {
            val np = b.copy(
                keziNev = if (nev != b.nevEff) nev else b.keziNev,
                keziEan = if (ean != b.eanEff) ean else b.keziEan,
                keziDbKarton = if (dbK != b.dbKartonEff) dbK else b.keziDbKarton,
                keziAr = if (ar != null && ar != b.arEff) ar else b.keziAr,
                modositva = t,
            )
            np.copy(kereso = normalizeSearch("${np.cikkszam} ${np.nevEff} ${np.eanEff} ${np.nev} ${np.ean}"))
        }
        products.upsertAll(listOf(p))
    }

    private fun now(): String = Instant.now().toString()
}

/** "1 549", "1549 Ft", "1549,4" -> 1549; üres vagy érvénytelen -> null. */
fun parseFt(s: String): Long? {
    val t = s.replace(Regex("[\\s ]|Ft", RegexOption.IGNORE_CASE), "").replace(',', '.')
    return t.toDoubleOrNull()?.let { Math.round(it) }
}
