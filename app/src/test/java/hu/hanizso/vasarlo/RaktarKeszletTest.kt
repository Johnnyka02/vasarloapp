package hu.hanizso.vasarlo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaktarKeszletTest {
    @Test fun eanNorm_mint_a_hatterben() {
        assertEquals("5900000000012", eanNorm("5900000000012"))
        assertEquals("0123456789012", eanNorm("123456789012")) // 12 jegy
        assertEquals("0123456789012", eanNorm(" 0123 4567 89012 "))
        assertEquals("12345678", eanNorm("12345678"))
        assertEquals("", eanNorm(null))
        assertEquals("", eanNorm("abc"))
    }

    @Test fun uj_csak_ha_a_terkep_ismert() {
        val t = mapOf("5900000000012" to RaktarTetel(7.0, 2.0, "A"))
        assertFalse(ujARaktarhoz(t, "5900000000012"))
        assertTrue(ujARaktarhoz(t, "5900000000999"))
        assertFalse(ujARaktarhoz(null, "5900000000999")) // ismeretlen: nem színezünk
        assertFalse(ujARaktarhoz(t, "")) // nincs EAN: nem állítható
    }

    @Test fun parse_es_szoveg() {
        val m = parseKeszlet(JSONObject("""{"5900000000012":{"keszlet":7,"minimum":2,"nev":"A"},"1234":{"keszlet":null,"minimum":null,"nev":"B"}}"""))
        assertEquals("Raktár: 7 db (min. 2)", keszletSzoveg(m.getValue("5900000000012")))
        assertNull(m.getValue("1234").keszlet)
        assertEquals("Raktár: ? db", keszletSzoveg(m.getValue("1234")))
    }
}
