package hu.hanizso.vasarlo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Beállítások titkosítva (Keystore). Az URL és a kulcs csak itt él, a repóban és az APK-ban nincs. */
class SettingsStore(ctx: Context) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        ctx.applicationContext, "beallitasok",
        MasterKey.Builder(ctx.applicationContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var url: String
        get() = prefs.getString("url", "") ?: ""
        set(v) = prefs.edit().putString("url", v.trim()).apply()
    var key: String
        get() = prefs.getString("key", "") ?: ""
        set(v) = prefs.edit().putString("key", v.trim()).apply()
    var phoneName: String
        get() = prefs.getString("nev", "") ?: ""
        set(v) = prefs.edit().putString("nev", v.trim()).apply()
    var fontScale: Float
        get() = prefs.getFloat("betu", 1.0f)
        set(v) = prefs.edit().putFloat("betu", v).apply()

    /** Olvasás-visszajelzés: hang, rezgés, az app saját sípjának hangereje (10–100) és a hang fajtája. */
    var hangBe: Boolean
        get() = prefs.getBoolean("hangBe", true)
        set(v) = prefs.edit().putBoolean("hangBe", v).apply()
    var rezgesBe: Boolean
        get() = prefs.getBoolean("rezgesBe", true)
        set(v) = prefs.edit().putBoolean("rezgesBe", v).apply()
    var hangero: Int
        get() = prefs.getInt("hangero", 80)
        set(v) = prefs.edit().putInt("hangero", v).apply()
    var hangTipus: Int
        get() = prefs.getInt("hangTipus", 0)
        set(v) = prefs.edit().putInt("hangTipus", v).apply()

    /** A legutóbb letöltött SZERVER-sor módosítási ideje (a helyi szerkesztések nem számítanak). */
    var catalogSince: String
        get() = prefs.getString("katalogSince", "") ?: ""
        set(v) = prefs.edit().putString("katalogSince", v).apply()
    var arlistaInfo: String
        get() = prefs.getString("arlistaInfo", "") ?: ""
        set(v) = prefs.edit().putString("arlistaInfo", v).apply()

    /** A listából utoljára megkapott szerver-`rev` (a `listChanges` ettől kér különbséget). */
    var listRev: Long
        get() = prefs.getLong("listRev", 0L)
        set(v) = prefs.edit().putLong("listRev", v).apply()

    val configured get() = url.isNotEmpty() && key.isNotEmpty()
}
