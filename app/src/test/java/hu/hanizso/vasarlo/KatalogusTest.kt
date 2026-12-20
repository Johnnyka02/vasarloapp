package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.data.KatalogusParser
import hu.hanizso.vasarlo.data.normalizeSearch
import hu.hanizso.vasarlo.net.ApiClient
import hu.hanizso.vasarlo.net.ApiException
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class KatalogusTest {
    private val json = """[
      {"cikkszam":"000080","nev":"Adidas dezodor férfi","ean":"3616303424237","dbKarton":"12","kartonRaklap":0,"ar":"1549","keszlet":">3000","aktualis":"IGEN","utolso_arlista":"2026-12-18","forras":"arlista","modositva":"2026-12-18T15:37:08Z"},
      {"cikkszam":"21239","nev":"Szappan","ean":"","dbKarton":"","ar":749.4,"kezi_ar":"799","kezi_dbKarton":"6","kezi_nev":"Saját név","elozo_ar":"700","aktualis":"NEM","modositva":"2026-12-18T15:37:08Z"},
      {"cikkszam":"","nev":"nincs cikkszám"},
      {"cikkszam":"5","nev":"Nulla karton","dbKarton":"0","ar":""}
    ]"""

    @Test fun beolvasas_szamok_szovegek() {
        val l = KatalogusParser.parse(JSONArray(json))
        assertEquals(3, l.size) // a cikkszám nélküli kimarad
        val a = l[0]
        assertEquals("000080", a.cikkszam) // vezető nulla megmarad
        assertEquals(12, a.dbKarton)
        assertEquals(1549L, a.ar)
        assertEquals(">3000", a.keszlet)
        assertTrue(a.aktualis)
    }

    @Test fun kezi_felulirasok_ervenyesek() {
        val b = KatalogusParser.parse(JSONArray(json))[1]
        assertEquals(799L, b.arEff)         // kézi ár nyer
        assertEquals(749L, b.ar)            // az árlistás megmarad
        assertEquals(6, b.dbKartonEff)
        assertEquals("Saját név", b.nevEff)
        assertEquals(700L, b.elozoAr)
        assertFalse(b.aktualis)
    }

    @Test fun db_karton_ures_vagy_nulla_egy() {
        val c = KatalogusParser.parse(JSONArray(json))[2]
        assertEquals(1, c.dbKartonEff)
        assertTrue(c.dbKartonHianyzik)
        assertNull(c.ar)
        assertFalse(KatalogusParser.parse(JSONArray(json))[0].dbKartonHianyzik)
    }

    @Test fun kereso_ekezet_es_kisbetu_fuggetlen() {
        assertEquals("adidas dezodor ferfi", normalizeSearch("Adidas Dezodor FÉRFI"))
        val a = KatalogusParser.parse(JSONArray(json))[0]
        assertTrue(a.kereso.contains(normalizeSearch("férfi")))
        assertTrue(a.kereso.contains("3616303424237"))
    }

    @Test fun valasz_ertelmezes() {
        assertTrue(ApiClient.parseResponse("""{"ok":true,"x":1}""").optBoolean("ok"))
        try { ApiClient.parseResponse("{}"); fail() } catch (e: ApiException) { assertTrue(e.message!!.contains("kulcs")) }
        try { ApiClient.parseResponse("<html>"); fail() } catch (e: ApiException) {}
        try { ApiClient.parseResponse("""{"ok":false,"hiba":"Nincs árlista"}"""); fail() } catch (e: ApiException) { assertEquals("Nincs árlista", e.message) }
    }

    @Test fun url_ellenorzes() {
        assertTrue(ApiClient.urlOk("https://script.google.com/macros/s/ABC/exec"))
        assertFalse(ApiClient.urlOk("http://script.google.com/macros/s/ABC/exec"))
        assertFalse(ApiClient.urlOk("https://example.com/x"))
        assertFalse(ApiClient.urlOk(""))
    }

    @Test fun ujabb_arlista_a_fajlnev_datumabol() {
        assertEquals("2026-12-18", hu.hanizso.vasarlo.data.datumFajlnevbol("Árlista - 2026-12-18.xlsx"))
        assertFalse(hu.hanizso.vasarlo.data.ujabbArlistaVan("2026-12-18", "Árlista - 2026-12-18.xlsx")) // ugyanaz
        assertTrue(hu.hanizso.vasarlo.data.ujabbArlistaVan("2026-12-20", "Árlista - 2026-12-18.xlsx"))
        assertFalse(hu.hanizso.vasarlo.data.ujabbArlistaVan("2026-11-04", "Árlista - 2026-12-18.xlsx"))
        assertFalse(hu.hanizso.vasarlo.data.ujabbArlistaVan("", "x"))
    }

    @Test fun feltoltes_tartalma() {
        val l = KatalogusParser.parse(JSONArray(json))
        // Árlistás termék: csak a kézi felülírások mennek (a második termékben van kezi_ár, kezi_név, kezi_dbKarton).
        val b = hu.hanizso.vasarlo.data.productPayload(l[1])
        assertEquals("21239", b.getString("cikkszam"))
        assertEquals(799L, b.getLong("ar"))
        assertEquals(6, b.getInt("dbKarton"))
        assertEquals("Saját név", b.getString("nev"))
        assertFalse(b.has("ean"))
        // Kézi forrású (app-ban felvett) termék: az érvényes értékek.
        val k = l[0].copy(forras = "kezi", keziAr = 1700L)
        val kb = hu.hanizso.vasarlo.data.productPayload(k)
        assertEquals(1700L, kb.getLong("ar"))
        assertEquals("3616303424237", kb.getString("ean"))
        assertEquals(12, kb.getInt("dbKarton"))
        // Árlistás termék kézi felülírás nélkül: csak a cikkszám.
        assertFalse(hu.hanizso.vasarlo.data.productPayload(l[0]).has("ar"))
    }
}

class KatalogusKepTest {
    private fun sor(kep: String?) = org.json.JSONArray().put(
        org.json.JSONObject().put("cikkszam", "1").put("nev", "a").apply { if (kep != null) put("kep", kep) }
    )

    @org.junit.Test fun kep_cim_atvetele_es_szures() {
        org.junit.Assert.assertEquals("https://k.example/a.jpg", KatalogusParser.parse(sor("https://k.example/a.jpg"))[0].kep)
        org.junit.Assert.assertEquals("", KatalogusParser.parse(sor(null))[0].kep)
        org.junit.Assert.assertEquals("", KatalogusParser.parse(sor("Termékkép elölről"))[0].kep)
        org.junit.Assert.assertEquals("", KatalogusParser.parse(sor("javascript:alert(1)"))[0].kep)
    }
}
