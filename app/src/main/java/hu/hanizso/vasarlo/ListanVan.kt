package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.ListItem
import hu.hanizso.vasarlo.data.Product

/**
 * Egy beolvasott kódhoz tartozó, a listán MÁR szereplő kártyák (a törölt tételek nélkül; a hívó csak az aktív listát adja át).
 * Egyezés: a kártya saját EAN-ja a kóddal, vagy a kártya cikkszáma a kódhoz talált katalógus-termékek egyike.
 * A pipálást ez nem érinti: a listán a pipálás kézi marad.
 */
fun listanVan(lista: List<ListItem>, termekek: List<Product>, kod: String): List<ListItem> {
    val cikkszamok = termekek.map { it.cikkszam }.toSet()
    return lista.filter { !it.torolve && (it.ean == kod || (it.cikkszam != null && it.cikkszam in cikkszamok)) }
}
