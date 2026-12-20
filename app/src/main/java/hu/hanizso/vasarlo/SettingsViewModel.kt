package hu.hanizso.vasarlo

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import hu.hanizso.vasarlo.data.AppDb
import hu.hanizso.vasarlo.data.SettingsStore
import hu.hanizso.vasarlo.data.arlistaEredmeny
import hu.hanizso.vasarlo.data.ujabbArlistaVan
import hu.hanizso.vasarlo.net.ApiClient
import hu.hanizso.vasarlo.net.ApiException
import hu.hanizso.vasarlo.net.Release
import hu.hanizso.vasarlo.net.Updater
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
    val hangBe: Boolean = true,
    val rezgesBe: Boolean = true,
    val hangero: Int = HANGERO_ALAP,
    val hangTipus: Int = 0,
    val busy: Boolean = false,
    /** Az utolsó művelet eredménye magyarul; a hibát `hiba` jelzi. */
    val status: String = "",
    val hiba: Boolean = false,
    /** A `ping` által jelentett árlista-adatok. */
    val arlista: String = "",
    val ujabbArlista: String = "",
    val termekSzam: Int = 0,
    /** App-frissítés. */
    val verzio: String = "",
    val frissStatus: String = "",
    val frissHiba: Boolean = false,
    val frissBusy: Boolean = false,
    val ujRelease: Release? = null,
    /** Árlista-frissítés (syncPriceList) eredménye. */
    val arFrissStatus: String = "",
    val arFrissHiba: Boolean = false,
)

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val dao = AppDb.get(app).products()
    private val _ui = MutableStateFlow(
        SettingsUi(
            url = store.url, key = store.key, phoneName = store.phoneName, fontScale = store.fontScale,
            hangBe = store.hangBe, rezgesBe = store.rezgesBe,
            hangero = hangeroRendben(store.hangero), hangTipus = hangTipusRendben(store.hangTipus),
            arlista = store.arlistaInfo,
        )
    )
    val ui: StateFlow<SettingsUi> = _ui.asStateFlow()

    private val updater = Updater()
    private val appCtx get() = getApplication<Application>()

    private fun pkgInfo() = appCtx.packageManager.getPackageInfo(appCtx.packageName, 0)
    private fun telepitettBuild(): Int = pkgInfo().longVersionCode.toInt()

    init {
        _ui.update { it.copy(verzio = pkgInfo().versionName ?: "?") }
        viewModelScope.launch { dao.countFlow().collect { n -> _ui.update { it.copy(termekSzam = n) } } }
    }

    fun setUrl(v: String) = _ui.update { it.copy(url = v) }
    fun setKey(v: String) = _ui.update { it.copy(key = v) }
    fun setPhoneName(v: String) = _ui.update { it.copy(phoneName = v) }
    fun setFontScale(v: Float) = _ui.update { it.copy(fontScale = v) }
    fun saveFontScale() { store.fontScale = _ui.value.fontScale }

    private val probaHang by lazy { Feedback(appCtx, store) }
    fun setHangBe(v: Boolean) { store.hangBe = v; _ui.update { it.copy(hangBe = v) } }
    fun setRezgesBe(v: Boolean) { store.rezgesBe = v; _ui.update { it.copy(rezgesBe = v) } }
    fun setHangero(v: Int) = _ui.update { it.copy(hangero = hangeroRendben(v)) }
    fun saveHangero() { store.hangero = _ui.value.hangero; probaHang.play(true) }
    fun setHangTipus(v: Int) {
        val t = hangTipusRendben(v)
        store.hangTipus = t; _ui.update { it.copy(hangTipus = t) }
        probaHang.play(true)
    }
    /** „Próbahang” gomb: az éppen beállított hang és rezgés. */
    fun proba() = probaHang.play(true)

    /** Csendes mentés (hálózati műveletek előtt): nem írja ki a „elmentve” üzenetet. */
    private fun persist() {
        val u = _ui.value
        store.url = u.url; store.key = u.key; store.phoneName = u.phoneName
    }

    fun save() {
        persist()
        _ui.update { it.copy(status = "Beállítások elmentve.", hiba = false) }
    }

    /** QR-ból beolvasott beállítás alkalmazása: URL + kulcs mentése, majd kapcsolat-ellenőrzés. */
    fun setupQrAlkalmaz(szoveg: String): Boolean {
        val a = setupBeolvas(szoveg)
        if (a == null) {
            _ui.update { it.copy(status = "Ez a QR-kód nem a vásárlóapp beállítása.", hiba = true) }
            return false
        }
        _ui.update { it.copy(url = a.url, key = a.key) }
        ping()
        return true
    }

    fun hianyosBeallitas() = _ui.update {
        it.copy(status = "Előbb add meg és mentsd el az URL-t és a kulcsot ezen a telefonon.", hiba = true)
    }

    /** A jelenlegi beállításból épített QR-szöveg, vagy null, ha nincs érvényes URL/kulcs. */
    fun setupQrSzoveg(): String? {
        val u = _ui.value
        return if (ApiClient.urlOk(u.url) && u.key.isNotBlank()) setupSzoveg(u.url, u.key) else null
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
        persist()
        return ApiClient(u.url.trim(), u.key.trim())
    }

    private fun run(block: suspend (ApiClient) -> Unit) {
        val c = client() ?: return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try { block(c) }
            catch (e: ApiException) { _ui.update { it.copy(status = e.message ?: "Hiba", hiba = true, arFrissStatus = if (it.arFrissStatus.startsWith("Az árlista beolvasása")) (e.message ?: "Hiba") else it.arFrissStatus, arFrissHiba = it.arFrissStatus.startsWith("Az árlista beolvasása") || it.arFrissHiba) } }
            catch (e: Exception) { _ui.update { it.copy(status = "Váratlan hiba: ${e.message}", hiba = true, arFrissStatus = if (it.arFrissStatus.startsWith("Az árlista beolvasása")) "Váratlan hiba: ${e.message}" else it.arFrissStatus, arFrissHiba = it.arFrissStatus.startsWith("Az árlista beolvasása") || it.arFrissHiba) } }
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
        val e = katalogLetolt(c, dao, AppDb.get(appCtx).pending(), store)
        _ui.update {
            it.copy(
                status = if (e.teljes) "Katalógus letöltve: ${e.valtozott} termék ✓" else "Katalógus frissítve: ${e.valtozott} változott termék ✓",
                hiba = false,
            )
        }
    }

    /**
     * „Árlista adatbázis frissítése”: a script beolvassa a Drive legfrissebb árlistáját a Táblázatba
     * (kb. fél perc), majd az app letölti a változásokat. A kézi javítások (kezi_*) megmaradnak.
     */
    fun arlistaFrissit() = run { c ->
        _ui.update { it.copy(arFrissStatus = "Az árlista beolvasása folyamatban… (fél percig is eltarthat)", arFrissHiba = false) }
        val r = c.call("syncPriceList")
        val (szoveg, rendben) = arlistaEredmeny(r)
        katalogLetolt(c, dao, AppDb.get(appCtx).pending(), store)
        // Az „Árlista: …” sor és az „újabb árlista” figyelmeztetés frissítése
        val p = c.call("ping")
        val fajl = p.optString("arlistaFajl")
        val info = if (fajl.isEmpty()) "Még nincs beolvasott árlista." else "Árlista: $fajl · beolvasva: ${p.optString("beolvasasIdeje").take(16).replace('T', ' ')} (UTC)"
        store.arlistaInfo = info
        _ui.update { it.copy(arFrissStatus = szoveg, arFrissHiba = !rendben, arlista = info, ujabbArlista = "") }
    }

    // ---------- App-frissítés (GitHub Releases) ----------

    fun frissitesKeres() {
        viewModelScope.launch {
            _ui.update { it.copy(frissBusy = true, frissStatus = "Keresem az új verziót…", frissHiba = false, ujRelease = null) }
            try {
                val r = updater.legfrissebb()
                _ui.update {
                    when {
                        r == null -> it.copy(frissStatus = "Még nincs kiadott verzió.", frissHiba = false)
                        r.build > telepitettBuild() -> it.copy(
                            ujRelease = r,
                            frissStatus = "Új verzió érhető el: ${r.tag} (${r.meret / 1_000_000} MB).",
                        )
                        else -> it.copy(frissStatus = "A legfrissebb verziót használod (${r.tag}) ✓")
                    }
                }
            } catch (e: ApiException) {
                _ui.update { it.copy(frissStatus = e.message ?: "Hiba", frissHiba = true) }
            } catch (e: Exception) {
                _ui.update { it.copy(frissStatus = "Váratlan hiba: ${e.message}", frissHiba = true) }
            } finally {
                _ui.update { it.copy(frissBusy = false) }
            }
        }
    }

    fun frissitesTelepit() {
        val r = _ui.value.ujRelease ?: return
        // Az Android csak akkor enged telepíteni, ha az app kapott engedélyt az ismeretlen forrásból telepítésre.
        if (!appCtx.packageManager.canRequestPackageInstalls()) {
            _ui.update {
                it.copy(
                    frissStatus = "Engedélyezd a telepítést ennél az appnál a megnyíló beállításokban, majd térj vissza, és nyomd meg újra a gombot.",
                    frissHiba = true,
                )
            }
            appCtx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${appCtx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(frissBusy = true, frissHiba = false, frissStatus = "Letöltés: 0%") }
            try {
                val f = updater.letolt(r, File(appCtx.cacheDir, "updates/vasarloapp.apk")) { p ->
                    _ui.update { it.copy(frissStatus = "Letöltés: $p%") }
                }
                val uri = FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", f)
                appCtx.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
                _ui.update { it.copy(frissStatus = "A telepítés elindult: hagyd jóvá a megjelenő ablakban.") }
            } catch (e: ApiException) {
                _ui.update { it.copy(frissStatus = e.message ?: "Hiba", frissHiba = true) }
            } catch (e: Exception) {
                _ui.update { it.copy(frissStatus = "Váratlan hiba: ${e.message}", frissHiba = true) }
            } finally {
                _ui.update { it.copy(frissBusy = false) }
            }
        }
    }
}
