package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.ListeParser
import hu.hanizso.vasarlo.data.applyServerItem
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ListSyncTest {
    // A Táblázat szövegként is adhatja vissza a számokat és a logikai értékeket.
    private val json = """[
      {"id":"a1","cikkszam":"000080","nev":"Dezodor","ean":"361","dbKarton":"12","ar":"1549","rendeltDb":"24","pipalva":"TRUE","pipalta":"Feleség","pipaltaIdo":"2026-12-18T18:30:00.000Z","sorrend":"1766000000000","modositva":"2026-12-18T18:30:00.000Z","torolve":"FALSE","rev":"5"},
      {"id":"b2","cikkszam":"","nev":"Saját","ean":"","dbKarton":"","ar":"","rendeltDb":3,"pipalva":false,"torolve":true,"rev":6},
      {"nev":"id nélkül"}
    ]"""

    @Test fun beolvasas_szoveges_cellakkal() {
        val l = ListeParser.parse(JSONArray(json))
        assertEquals(2, l.size)
        val a = l[0]
        assertEquals("000080", a.cikkszam)
        assertEquals(12, a.dbKarton)
        assertEquals(1549L, a.ar)
        assertEquals(24, a.rendeltDb)
        assertTrue(a.pipalva)
        assertEquals("Feleség", a.pipalta)
        assertFalse(a.torolve)
        assertEquals(5L, a.rev)
    }

    @Test fun ures_mezok_alapertekei() {
        val b = ListeParser.parse(JSONArray(json))[1]
        assertNull(b.cikkszam)
        assertEquals(1, b.dbKarton)       // üres DB/karton -> 1
        assertNull(b.ar)
        assertEquals(3, b.rendeltDb)
        assertTrue(b.torolve)
        assertEquals(6L, b.rev)
    }

    @Test fun szerver_sor_beepitese() {
        val s = ListeParser.parse(JSONArray(json))[0]
        val item = applyServerItem(s, hasPending = false)!!
        assertEquals("a1", item.id)
        assertTrue(item.pipalva)
        assertEquals("Feleség", item.pipalta)
        // El nem küldött helyi változtatás mellett a helyi állapot marad.
        assertNull(applyServerItem(s, hasPending = true))
    }

    @Test fun helyi_ido() {
        assertEquals("19:30", helyiIdo("2026-12-18T18:30:00.000Z", ZoneId.of("Europe/Budapest")))
        assertEquals("", helyiIdo(""))
        assertEquals("", helyiIdo("nem idő"))
    }
}
