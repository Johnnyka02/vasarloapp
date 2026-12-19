package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.ListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListaRendezTest {
    private fun t(id: String, sorrend: Long, pipalva: Boolean = false) = ListItem(
        id = id, cikkszam = null, nev = id, ean = "", dbKarton = 1, ar = null, rendeltDb = 1,
        pipalva = pipalva, sorrend = sorrend, modositva = "",
    )

    /** A megjelenített sorrend az adatbázis szerint: pipálatlan előbb, sorrend csökkenő. */
    private fun megjelenit(l: List<ListItem>) = l.sortedWith(compareBy<ListItem> { it.pipalva }.thenByDescending { it.sorrend }).map { it.id }

    @Test fun felfele_csere() {
        val l = listOf(t("a", 30), t("b", 20), t("c", 10))
        val ch = mozgat(l, "b", fel = true)
        assertEquals(2, ch.size)
        val uj = l.map { o -> ch.firstOrNull { it.id == o.id } ?: o }
        assertEquals(listOf("b", "a", "c"), megjelenit(uj))
    }

    @Test fun lefele_csere() {
        val l = listOf(t("a", 30), t("b", 20), t("c", 10))
        val uj = l.map { o -> mozgat(l, "b", fel = false).firstOrNull { it.id == o.id } ?: o }
        assertEquals(listOf("a", "c", "b"), megjelenit(uj))
    }

    @Test fun szelen_nincs_mozgas() {
        val l = listOf(t("a", 30), t("b", 20))
        assertTrue(mozgat(l, "a", fel = true).isEmpty())
        assertTrue(mozgat(l, "b", fel = false).isEmpty())
        assertTrue(mozgat(l, "nincs", fel = true).isEmpty())
    }

    @Test fun pipalt_csoport_hatara_nem_lepheto_at() {
        val l = listOf(t("a", 30), t("b", 20, pipalva = true))
        assertTrue(mozgat(l, "a", fel = false).isEmpty())
        assertTrue(mozgat(l, "b", fel = true).isEmpty())
    }

    @Test fun azonos_sorrend_eseten_is_atlep() {
        val l = listOf(t("a", 10), t("b", 10))
        val uj = l.map { o -> mozgat(l, "b", fel = true).firstOrNull { it.id == o.id } ?: o }
        assertEquals(listOf("b", "a"), megjelenit(uj))
        val uj2 = l.map { o -> mozgat(l, "a", fel = false).firstOrNull { it.id == o.id } ?: o }
        assertEquals(listOf("b", "a"), megjelenit(uj2))
    }
}
