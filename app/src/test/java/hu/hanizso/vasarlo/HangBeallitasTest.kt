package hu.hanizso.vasarlo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HangBeallitasTest {
    @Test fun hangero_korlatozva() {
        assertEquals(HANGERO_MIN, hangeroRendben(0))
        assertEquals(HANGERO_MIN, hangeroRendben(-5))
        assertEquals(55, hangeroRendben(55))
        assertEquals(HANGERO_MAX, hangeroRendben(400))
    }

    @Test fun hangtipus_ervenytelen_alapra_esik() {
        assertEquals(0, hangTipusRendben(-1))
        assertEquals(0, hangTipusRendben(HANGOK.size))
        assertEquals(HANGOK.lastIndex, hangTipusRendben(HANGOK.lastIndex))
    }

    @Test fun hangok_nevei_egyediek_es_hasznalhatok() {
        assertTrue(HANGOK.size >= 3)
        assertEquals(HANGOK.size, HANGOK.map { it.nev }.toSet().size)
        assertTrue(HANGOK.all { it.ms in 50..500 })
    }
}
