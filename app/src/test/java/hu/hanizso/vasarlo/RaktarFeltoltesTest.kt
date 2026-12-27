package hu.hanizso.vasarlo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaktarFeltoltesTest {
    @Test fun mix_a_megnevezesben() {
        assertTrue(mixKarton("Gillette mix karton"))
        assertTrue(mixKarton("MIX szett"))
        assertFalse(mixKarton("Nivea after shave balzsam"))
        assertFalse(mixKarton("Premixed")) // csak szó eleji „mix”
    }

    @Test fun alapDb_es_beiras() {
        assertEquals("12", feltoltesAlapDb(12, "Nivea"))
        assertEquals("", feltoltesAlapDb(1, "Valami MIX"))
        assertEquals(6, feltoltesDb(" 6 "))
        assertNull(feltoltesDb(""))
        assertNull(feltoltesDb("0"))
        assertNull(feltoltesDb("abc"))
    }

    @Test fun rekord_json_koruljar() {
        val r = FeltoltesRekord("i1", "tx", "5900000000012", "Név", 12, 869L, "Zsolt", FeltoltesAllapot.KESZ, "noveles", "Raktár")
        assertEquals(r, feltoltesRekord(JSONObject(r.toJson().toString())))
        val b = r.copy(ar = null, allapot = FeltoltesAllapot.VARAKOZIK)
        assertEquals(b, feltoltesRekord(JSONObject(b.toJson().toString())))
    }
}
