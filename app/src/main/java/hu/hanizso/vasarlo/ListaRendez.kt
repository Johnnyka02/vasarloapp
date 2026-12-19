package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.ListItem

/**
 * Egy tétel mozgatása a megjelenített listában eggyel feljebb/lejjebb. A lista sorrendje: pipálatlanok
 * előbb, azon belül a nagyobb `sorrend` van feljebb. A mozgatás a szomszéddal cseréli a `sorrend`-et
 * (így a backend változtatása nélkül, sima UPSERT-tel megy át a másik telefonra).
 * Visszatérés: a módosítandó tételek (2 db), vagy üres lista, ha nincs hová mozdulni
 * (a lista szélén vagy a pipált/pipálatlan csoport határán).
 */
fun mozgat(lista: List<ListItem>, id: String, fel: Boolean): List<ListItem> {
    val i = lista.indexOfFirst { it.id == id }
    if (i < 0) return emptyList()
    val j = if (fel) i - 1 else i + 1
    if (j !in lista.indices) return emptyList()
    val a = lista[i]
    val b = lista[j]
    if (a.pipalva != b.pipalva) return emptyList()
    var sa = b.sorrend
    val sb = a.sorrend
    if (sa == sb) sa = if (fel) sb + 1 else sb - 1 // azonos érték: a mozgatott tételnek mégis át kell lépnie
    return listOf(a.copy(sorrend = sa), b.copy(sorrend = sb))
}
