package hu.hanizso.vasarlo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupQrTest {
    private val url = "https://script.google.com/macros/s/AKfycb-ABC_123/exec"
    private val key = "kulcs+/=&ű 42"

    @Test fun korbejar() {
        val v = setupBeolvas(setupSzoveg(url, key))
        assertEquals(SetupAdat(url, key), v)
    }

    @Test fun szokozok_levagva() {
        assertEquals(SetupAdat(url, "k"), setupBeolvas(setupSzoveg("  $url ", " k ")))
    }

    @Test fun idegen_qr_elutasitva() {
        assertNull(setupBeolvas("https://example.com"))
        assertNull(setupBeolvas("5997001234567"))
        assertNull(setupBeolvas(""))
    }

    @Test fun hianyos_vagy_rossz_elutasitva() {
        assertNull(setupBeolvas("vasarlo://setup?u=${java.net.URLEncoder.encode(url, "UTF-8")}"))
        assertNull(setupBeolvas("vasarlo://setup?k=abc"))
        assertNull(setupBeolvas(setupSzoveg("http://script.google.com/x", "k")))
        assertNull(setupBeolvas(setupSzoveg("https://evil.example/exec", "k")))
        assertNull(setupBeolvas(setupSzoveg(url, "")))
        assertNull(setupBeolvas("vasarlo://setup?u=%ZZ&k=a"))
    }

    @Test fun qr_matrix_negyzet_es_nem_ures() {
        val m = qrMatrix(setupSzoveg(url, "x".repeat(40)))
        assertTrue(m.size >= 21)
        assertTrue(m.all { it.size == m.size })
        assertNotNull(m.firstOrNull { row -> row.any { it } })
    }
}
