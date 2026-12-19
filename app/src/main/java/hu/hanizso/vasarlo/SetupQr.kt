package hu.hanizso.vasarlo

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLDecoder
import java.net.URLEncoder

/** A másik telefonra átvihető beállítás (Apps Script URL + kulcs). A telefon nevét nem visszük át. */
data class SetupAdat(val url: String, val key: String)

private const val ELOTAG = "vasarlo://setup?"
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

/** A QR-kód szövege: `vasarlo://setup?u=<URL>&k=<kulcs>` (mindkettő URL-kódolva). */
fun setupSzoveg(url: String, key: String): String = "${ELOTAG}u=${enc(url.trim())}&k=${enc(key.trim())}"

/**
 * A beolvasott QR szövegének értelmezése. `null`, ha nem a mi formátumunk, hiányos,
 * vagy az URL nem https://script.google.com/… alakú (idegen QR-kód nem írhatja felül a beállítást).
 */
fun setupBeolvas(szoveg: String): SetupAdat? {
    val s = szoveg.trim()
    if (!s.startsWith(ELOTAG)) return null
    val params = try {
        s.removePrefix(ELOTAG).split('&').filter { it.contains('=') }
            .associate { it.substringBefore('=') to dec(it.substringAfter('=')) }
    } catch (_: IllegalArgumentException) { return null }
    val url = params["u"]?.trim().orEmpty()
    val key = params["k"]?.trim().orEmpty()
    if (!hu.hanizso.vasarlo.net.ApiClient.urlOk(url) || key.isEmpty()) return null
    return SetupAdat(url, key)
}

/** QR-mátrix (true = sötét modul) a megjelenítéshez; alap 1 modul csendes zónával. */
fun qrMatrix(szoveg: String): Array<BooleanArray> {
    val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1, EncodeHintType.CHARACTER_SET to "UTF-8")
    val m = QRCodeWriter().encode(szoveg, BarcodeFormat.QR_CODE, 0, 0, hints)
    return Array(m.height) { y -> BooleanArray(m.width) { x -> m.get(x, y) } }
}
