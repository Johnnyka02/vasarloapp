package hu.hanizso.vasarlo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeLogicTest {
    @Test fun ellenorzoszam_ervenyes() {
        assertTrue(checksumOk("4006381333931")) // EAN-13
        assertTrue(checksumOk("96385074"))      // EAN-8
        assertTrue(checksumOk("036000291452"))  // UPC-A
    }

    @Test fun ellenorzoszam_torz() {
        assertFalse(checksumOk("4006381333932"))
        assertFalse(checksumOk("4006381333"))
        assertFalse(checksumOk("40063813339X1"))
        assertFalse(checksumOk(""))
    }

    @Test fun tisztitas() {
        assertEquals("4006381333931", cleanCode(" 4006 3813\n33931 "))
        assertEquals("", cleanCode("  \n"))
    }

    @Test fun megerosites_ket_kepen() {
        var t = 1_000_000L
        val c = ScanConfirmer { t }
        assertNull(c.onFrame("A"))      // első kép: még nem
        t += 100
        assertEquals("A", c.onFrame("A")) // második kép: elfogadva
        t += 100
        assertNull(c.onFrame("A"))      // ugyanaz tovább a képen: nem számoljuk újra
    }

    @Test fun egyszeri_teves_olvasat_eldobva() {
        var t = 1_000_000L
        val c = ScanConfirmer { t }
        assertNull(c.onFrame("X"))
        t += 100
        assertNull(c.onFrame("Y"))      // más kód: újrakezd
        t += 100
        assertNull(c.onFrame(null))
    }

    @Test fun ketto_egyforma_termek_egymas_utan() {
        var t = 1_000_000L
        val c = ScanConfirmer { t }
        c.onFrame("A"); t += 100
        assertEquals("A", c.onFrame("A"))
        t += 3000                        // kikerült a képből, eltelt >2,5 mp
        assertNull(c.onFrame("A")); t += 100
        assertEquals("A", c.onFrame("A")) // újra elfogadva
    }

    @Test fun tul_gyors_ismetles_nem_szamit() {
        var t = 1_000_000L
        val c = ScanConfirmer { t }
        c.onFrame("A"); t += 100
        assertEquals("A", c.onFrame("A"))
        t += 1000                        // <1,2 mp és <2,5 mp
        assertNull(c.onFrame("A")); t += 100
        assertNull(c.onFrame("A"))
    }
}
