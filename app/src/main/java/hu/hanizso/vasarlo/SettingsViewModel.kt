package hu.hanizso.vasarlo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import hu.hanizso.vasarlo.data.AppDb
import hu.hanizso.vasarlo.data.KatalogusParser
import hu.hanizso.vasarlo.data.SettingsStore
import hu.hanizso.vasarlo.data.ujabbArlistaVan
import hu.hanizso.vasarlo.net.ApiClient
import hu.hanizso.vasarlo.net.ApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUi(
    val url: String = "",
    val key: String = "",
    val phoneName: String = "",
    val fontScale: Float = 1f,
    val busy: Boolean = false,
    /** Az utolsó művelet eredménye magyarul; a hibát `hiba` jelzi. */
    val status: String = "",
    val hiba: Boolean = false,
    /** A `ping` által jelentett árlista-adatok. */
    val arlista: String = "",
    val ujabbArlista: String = "",
    val termekSzam: Int = 0,
)

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val dao = AppDb.get(app).products()
    private val _ui = MutableStateFlow(
        SettingsUi(
            url = store.url, key = store.key, phoneName = store.phoneName, fontScale = store.fontScale,
            arlista = store.arlistaInfo,
        )
    )
    val ui: StateFlow<SettingsUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch { dao.countFlow().collect { n -> _ui.update { it.copy(termekSzam = n) } } }
    }

    fun setUrl(v: String) = _ui.update { it.copy(url = v) }
    fun setKey(v: String) = _ui.update { it.copy(key = v) }
    fun setPhoneName(v: String) = _ui.update { it.copy(phoneName = v) }
    fun setFontScale(v: Float) = _ui.update { it.copy(fontScale = v) }
    fun saveFontScale() { store.fontScale = _ui.value.fontScale }

    fun save() {
        val u = _ui.value
        store.url = u.url; store.key = u.key; store.phoneName = u.phoneName
        _ui.update { it.copy(status = "Beállítások elmentve.", hiba = false) }
    }

    private fun client(): ApiClient? {
        val u = _ui.value
        if (!ApiClient.urlOk(u.url)) {
            _ui.update { it.copy(status = "Az URL-nek https://script.google.com/… alakúnak kell lennie.", hiba = true) }
            return null
        }
        if (u.key.isBlank()) {
            _ui.update { it.copy(status = "Add meg a kulcsot.", hiba = true) }
            return null
        }
        save()
        return ApiClient(u.url.trim(), u.key.trim())
    }

    private fun run(block: suspend (ApiClient) -> Unit) {
        val c = client() ?: return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try { block(c) }
            catch (e: ApiException) { _ui.update { it.copy(status = e.message ?: "Hiba", hiba = true) } }
            catch (e: Exception) { _ui.update { it.copy(status = "Váratlan hiba: ${e.message}", hiba = true) } }
            finally { _ui.update { it.copy(busy = false) } }
        }
    }

    fun ping() = run { c ->
        val r = c.call("ping")
        val fajl = r.optString("arlistaFajl")
        val ideje = r.optString("beolvasasIdeje")
        val drive = r.optJSONObject("driveLegfrissebb")
        val ujabb = if (drive != null && fajl.isNotEmpty() && ujabbArlistaVan(drive.optString("datum"), fajl))
            "Újabb árlista van a Drive-on (${drive.optString("datum")}), még nincs beolvasva." else ""
        val info = if (fajl.isEmpty()) "Még nincs beolvasott árlista." else "Árlista: $fajl · beolvasva: ${ideje.take(16).replace('T', ' ')} (UTC)"
        store.arlistaInfo = info
        _ui.update { it.copy(status = "Kapcsolat rendben ✓", hiba = false, arlista = info, ujabbArlista = ujabb) }
    }

    /** Teljes (első alkalommal) vagy inkrementális katalógus-letöltés a Táblázatból. */
    fun katalogFrissit() = run { c ->
        val since = if (dao.count() == 0) null else store.catalogSince.ifEmpty { null }
        val r = c.call("catalog") { if (since != null) put("since", since) }
        val lista = KatalogusParser.parse(r.getJSONArray("termekek"))
        lista.chunked(500).forEach { dao.upsertAll(it) }
        lista.maxOfOrNull { it.modositva }?.let { if (it > store.catalogSince) store.catalogSince = it }
        _ui.update {
            it.copy(
                status = if (since == null) "Katalógus letöltve: ${lista.size} termék ✓" else "Katalógus frissítve: ${lista.size} változott termék ✓",
                hiba = false,
            )
        }
    }
}
