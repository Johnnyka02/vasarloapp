package hu.hanizso.vasarlo

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun forint_formatum() {
        assertEquals("749 Ft", formatFt(749))
        assertEquals("1 549 Ft", formatFt(1549))
        assertEquals("17 976 Ft", formatFt(17976))
        assertEquals("1 000 000 Ft", formatFt(1_000_000))
        assertEquals("0 Ft", formatFt(0))
        assertEquals("-1 200 Ft", formatFt(-1200))
    }

    @Test fun karton_szam() {
        assertEquals("2", kartonSzam(24, 12))
        assertEquals("1,5", kartonSzam(18, 12))
        assertEquals("5", kartonSzam(5, 1))
        assertEquals("3", kartonSzam(3, 0)) // 0 darab/karton: 1-gyel számolunk
    }

    @Test fun kereso_szavak() {
        assertEquals(listOf("adidas", "ferfi"), splitQuery("Adidas  FÉRFI"))
        assertEquals(listOf("3616303424237"), splitQuery(" 3616303424237 "))
        assertEquals(listOf("a", "b", "c"), splitQuery("a b c d"))
        assertEquals(listOf("50"), splitQuery("50%_"))
        assertEquals(emptyList<String>(), splitQuery("  %% "))
    }

    @Test fun mennyiseg_szoveg() {
        assertEquals("16 db", mennyisegSzoveg(16, 1))
        assertEquals("2 karton (24 db)", mennyisegSzoveg(24, 12))
        assertEquals("1,5 karton (18 db)", mennyisegSzoveg(18, 12))
    }

    @Test fun kedvezmeny() {
        assertEquals(949L, kedvezmenyesAr(999, 5))   // 949,05
        assertEquals(1472L, kedvezmenyesAr(1549, 5)) // 1471,55 -> 1472
        assertEquals(0L, kedvezmenyesAr(0, 5))
        assertEquals(95L, kedvezmenyesAr(100, 5))
    }
}
