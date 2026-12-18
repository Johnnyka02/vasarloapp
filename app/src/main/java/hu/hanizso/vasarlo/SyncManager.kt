package hu.hanizso.vasarlo

import android.content.Context
import hu.hanizso.vasarlo.data.AppDb
import hu.hanizso.vasarlo.data.ListItem
import hu.hanizso.vasarlo.data.ListeParser
import hu.hanizso.vasarlo.data.PendingOp
import hu.hanizso.vasarlo.data.SettingsStore
import hu.hanizso.vasarlo.data.applyServerItem
import hu.hanizso.vasarlo.data.productPayload
import hu.hanizso.vasarlo.net.ApiClient
import hu.hanizso.vasarlo.net.ApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** A szinkron állapota a képernyőn: „Szinkronizálva ✓ / Várakozik (3 változás) / Nincs kapcsolat…”. */
data class SyncState(val uzenet: String = "", val rendben: Boolean = false)

/**
 * Offline-first szinkron az Apps Script háttérrel: a helyi változtatások a `pending_op` sorba kerülnek,
 * onnan megy el sorrendben; utána a `listChanges` a másik telefon változásait hozza.
 */
class SyncManager(ctx: Context) {
    private val store = SettingsStore(ctx)
    private val db = AppDb.get(ctx)
    private val mutex = Mutex()
    private var utolsoKatalog = 0L
    private var feltoltott = false
    private val _state = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = _state.asStateFlow()

    suspend fun enqueue(typ: String, itemId: String) {
        db.pending().insert(PendingOp(typ = typ, itemId = itemId, letrehozva = Instant.now().toString()))
    }

    /** Egy kör: küldés, majd lekérdezés. Hibánál a sor megmarad, a következő kör újrapróbálja. */
    suspend fun syncOnce() = mutex.withLock {
        if (!store.configured || !ApiClient.urlOk(store.url)) {
            _state.value = SyncState("Nincs beállítva a szinkron (Beállítások)", false)
            return
        }
        val api = ApiClient(store.url, store.key)
        try {
            flush(api)
            pull(api)
            // A másik telefon termékjavításai: percenként (vagy a saját feltöltés után azonnal) frissítjük a katalógust.
            val most = System.currentTimeMillis()
            if (feltoltott || most - utolsoKatalog > 60_000) {
                katalogLetolt(api, db.products(), db.pending(), store)
                utolsoKatalog = most
                feltoltott = false
            }
            val n = db.pending().all().size
            _state.value = if (n == 0) SyncState("Szinkronizálva ✓", true) else SyncState("Várakozik ($n változás)", false)
        } catch (e: ApiException) {
            val n = db.pending().all().size
            _state.value = SyncState(
                (if (n > 0) "Várakozik ($n változás): " else "Nincs szinkron: ") + (e.message ?: "hiba"), false,
            )
        } catch (e: Exception) {
            _state.value = SyncState("Nincs szinkron: ${e.message}", false)
        }
    }

    private suspend fun flush(api: ApiClient) {
        val ops = db.pending().all()
        for (op in ops) {
            val item = db.list().get(op.itemId)
            when (op.typ) {
                "UPSERT" -> if (item != null && !item.torolve) api.call("listUpsert") { put("tetelek", JSONArray().put(itemJson(item))) }
                "CHECK" -> if (item != null) api.call("listCheck") {
                    put("id", item.id); put("pipalva", item.pipalva); put("pipalta", item.pipalta)
                }
                "DELETE" -> api.call("listDelete") { put("ids", JSONArray().put(op.itemId)) }
                "CLEAR" -> api.call("listClear")
                "PRODUCT" -> db.products().byCikkszam(op.itemId)?.let { api.call("productUpsert") { put("termek", productPayload(it)) } }
            }
            if (op.typ == "PRODUCT") feltoltott = true
            // Siker: ez és az ennél régebbi, azonos típusú és tételű műveletek elintézettek.
            db.pending().deleteUpTo(op.typ, op.itemId, op.id)
        }
    }

    private fun itemJson(i: ListItem) = JSONObject().apply {
        put("id", i.id)
        put("cikkszam", i.cikkszam ?: "")
        put("nev", i.nev); put("ean", i.ean); put("dbKarton", i.dbKarton)
        put("ar", i.ar ?: ""); put("rendeltDb", i.rendeltDb); put("sorrend", i.sorrend)
    }

    private suspend fun pull(api: ApiClient) {
        val r = api.call("listChanges") { put("rev", store.listRev) }
        for (s in ListeParser.parse(r.getJSONArray("tetelek"))) {
            val hasPending = db.pending().countFor(s.id) > 0
            applyServerItem(s, hasPending)?.let { db.list().insert(it) }
        }
        store.listRev = r.optLong("rev", store.listRev)
    }
}
