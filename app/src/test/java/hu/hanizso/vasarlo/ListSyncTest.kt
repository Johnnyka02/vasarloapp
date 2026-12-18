package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.ListeParser
import hu.hanizso.vasarlo.data.arEltres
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

    @Test fun archivum_csoportositas_es_osszeg() {
        val arr = JSONArray("""[
          {"archivalva":"2026-12-18T19:00:00.000Z","id":"a","cikkszam":"001780","nev":"Dezodor","ean":"1","dbKarton":"12","ar":"1000","rendeltDb":"12","pipalva":"true","pipalta":"Apa"},
          {"archivalva":"2026-12-18T19:00:00.000Z","id":"b","cikkszam":"","nev":"Szappan","ean":"","dbKarton":"1","ar":"","rendeltDb":"3","pipalva":"false"},
          {"archivalva":"2026-12-10T10:00:00.000Z","id":"c","nev":"Régi","ean":"","dbKarton":"6","ar":"500","rendeltDb":"6","pipalva":"false"},
          {"id":"x","nev":"időbélyeg nélkül"}
        ]""")
        val l = hu.hanizso.vasarlo.data.groupArchive(hu.hanizso.vasarlo.data.ArchiveParser.parse(arr))
        assertEquals(2, l.size)
        assertEquals("2026-12-18T19:00:00.000Z", l[0].archivalva) // legfrissebb elöl
        assertEquals(2, l[0].tetelek.size)
        assertEquals(12_000L, l[0].osszeg)     // az ár nélküli tétel nem számít bele
        assertEquals(1, l[0].megvan)
        assertEquals("001780", l[0].tetelek[0].cikkszam)
        assertEquals(3_000L, l[1].osszeg)
    }

    @Test fun datum_formatum() {
        assertEquals("2026. 12. 18. 20:41", helyiDatumIdo("2026-12-18T19:41:00.000Z", ZoneId.of("Europe/Budapest")))
        assertEquals("nem idő", helyiDatumIdo("nem idő"))
    }

    @Test fun arlista_eredmeny_szoveg() {
        val ok = org.json.JSONObject("""{"rendben":true,"uzenet":"Beolvasott árlista: X (2917 sor).","figyelmeztetes":{"ures_dbKarton":["1","2"],"ures_ar":[],"dupla_ean":["e"],"dupla_cikkszam":[]}}""")
        val (t, r) = hu.hanizso.vasarlo.data.arlistaEredmeny(ok)
        assertTrue(r)
        assertTrue(t.startsWith("Beolvasott árlista: X"))
        assertTrue(t.contains("2 termék DB/karton nélkül"))
        assertTrue(t.contains("1 dupla EAN"))
        assertFalse(t.contains("ár nélkül"))
        val hiba = org.json.JSONObject("""{"rendben":false,"uzenet":"Ellenőrzés: HIBA, hiányzó cikkszámok: 5"}""")
        assertFalse(hu.hanizso.vasarlo.data.arlistaEredmeny(hiba).second)
    }

    @Test fun ar_eltres_jelzes() {
        val f = ::arEltres
        assertEquals(799L, f(749, 12, 799))          // az árlistában megváltozott
        assertNull(f(749, 12, 749))                  // nincs változás
        assertNull(f(null, 12, 799))                 // nincs ár a listán
        assertNull(f(949, 1, 999))                   // darabáru −5%: szándékos eltérés
        assertEquals(1000L, f(949, 12, 1000))        // kartonos tételnél ez már eltérés
    }
}
