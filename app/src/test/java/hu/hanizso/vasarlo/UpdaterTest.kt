package hu.hanizso.vasarlo

import hu.hanizso.vasarlo.net.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdaterTest {
    private val repo = "Johnnyka02/vasarloapp"
    private fun json(tag: String, url: String, name: String = "vasarloapp.apk") =
        """{"tag_name":"$tag","assets":[{"name":"$name","size":15000000,"browser_download_url":"$url"}]}"""

    @Test fun kiadas_ertelmezes() {
        val r = Updater.parseRelease(json("v0.1.7", "https://github.com/$repo/releases/download/v0.1.7/vasarloapp.apk"), repo)!!
        assertEquals(7, r.build)
        assertEquals("v0.1.7", r.tag)
        assertEquals(15_000_000L, r.meret)
    }

    @Test fun idegen_vagy_hibas_kiadas_elutasitva() {
        assertNull(Updater.parseRelease(json("v0.1.7", "https://evil.example.com/vasarloapp.apk"), repo))
        assertNull(Updater.parseRelease(json("v0.1.7", "https://github.com/other/repo/releases/download/x/a.apk"), repo))
        assertNull(Updater.parseRelease(json("latest", "https://github.com/$repo/releases/download/x/a.apk"), repo))
        assertNull(Updater.parseRelease(json("v0.1.7", "https://github.com/$repo/releases/download/x/a.zip", "a.zip"), repo))
        assertNull(Updater.parseRelease("nem json", repo))
        assertNull(Updater.parseRelease("""{"tag_name":"v0.1.7"}""", repo))
    }
}
