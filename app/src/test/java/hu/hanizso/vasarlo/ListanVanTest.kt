package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.ListItem
import hu.hanizso.vasarlo.data.Product
import org.junit.Assert.assertEquals
import org.junit.Test

class ListanVanTest {
    private fun k(id: String, cs: String?, ean: String, torolve: Boolean = false, pipalva: Boolean = false) = ListItem(
        id = id, cikkszam = cs, nev = id, ean = ean, dbKarton = 1, ar = null, rendeltDb = 1,
        pipalva = pipalva, sorrend = 1, modositva = "", torolve = torolve,
    )
    private fun t(cs: String) = Product(
        cikkszam = cs, nev = cs, ean = "", dbKarton = 1, kartonRaklap = null, ar = null, keszlet = "",
        keziNev = null, keziEan = null, keziDbKarton = null, keziAr = null, elozoAr = null,
        aktualis = true, utolsoArlista = "", forras = "", modositva = "", kereso = "",
    )

    @Test fun cikkszam_alapjan() {
        val l = listOf(k("a", "100", "1"), k("b", "200", "2"))
        assertEquals(listOf("a"), listanVan(l, listOf(t("100")), "999").map { it.id })
    }

    @Test fun sajat_ean_alapjan_katalogus_nelkul() {
        val l = listOf(k("a", null, "555"), k("b", "200", "2"))
        assertEquals(listOf("a"), listanVan(l, emptyList(), "555").map { it.id })
    }

    @Test fun tobb_kartya_ugyanarra_a_termekre() {
        val l = listOf(k("a", "100", "1"), k("b", "100", "1", pipalva = true))
        assertEquals(listOf("a", "b"), listanVan(l, listOf(t("100")), "1").map { it.id })
    }

    @Test fun torolt_es_masik_termek_nem_szamit() {
        val l = listOf(k("a", "100", "1", torolve = true), k("b", "200", "2"))
        assertEquals(emptyList<String>(), listanVan(l, listOf(t("100")), "1").map { it.id })
        assertEquals(emptyList<String>(), listanVan(emptyList(), listOf(t("100")), "1").map { it.id })
    }
}
