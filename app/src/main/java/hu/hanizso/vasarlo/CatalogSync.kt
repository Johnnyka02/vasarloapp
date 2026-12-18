package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.KatalogusParser
import hu.hanizso.vasarlo.data.PendingOpDao
import hu.hanizso.vasarlo.data.ProductDao
import hu.hanizso.vasarlo.data.SettingsStore
import hu.hanizso.vasarlo.net.ApiClient

/** A katalógus letöltésének eredménye: hány termék változott, és teljes volt-e a letöltés. */
data class KatalogEredmeny(val valtozott: Int, val teljes: Boolean)

/**
 * Teljes (első alkalommal) vagy inkrementális katalógus-letöltés a Táblázatból.
 * Az olyan terméket, amelynek még el nem küldött helyi módosítása van, nem írjuk felül;
 * a küldés után a szerver újabb módosítási ideje miatt a következő letöltés visszahozza.
 */
suspend fun katalogLetolt(api: ApiClient, dao: ProductDao, pending: PendingOpDao, store: SettingsStore): KatalogEredmeny {
    val since = if (dao.count() == 0) null else store.catalogSince.ifEmpty { null }
    val r = api.call("catalog") { if (since != null) put("since", since) }
    val lista = KatalogusParser.parse(r.getJSONArray("termekek"))
    val vedett = pending.pendingProductIds().toSet()
    lista.filter { it.cikkszam !in vedett }.chunked(500).forEach { dao.upsertAll(it) }
    lista.maxOfOrNull { it.modositva }?.let { if (it > store.catalogSince) store.catalogSince = it }
    return KatalogEredmeny(lista.size, since == null)
}
