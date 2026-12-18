package hu.hanizso.vasarlo.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** A GitHub Releases `latest` kiadása. A verziószám a címke utolsó száma (v0.1.N -> N = a CI futásszáma). */
data class Release(val tag: String, val build: Int, val apkUrl: String, val meret: Long)

/** App-frissítés a publikus GitHub Releases-ről. Az APK-ban és a repóban nincs adat vagy kulcs. */
class Updater(private val repo: String = "Johnnyka02/vasarloapp") {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun legfrissebb(): Release? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json").build()
        val text = try {
            http.newCall(req).execute().use {
                if (it.code == 404) return@withContext null
                if (!it.isSuccessful) throw ApiException("A GitHub nem válaszolt (${it.code}). Próbáld később.")
                it.body?.string().orEmpty()
            }
        } catch (e: java.io.IOException) {
            throw ApiException("Nincs kapcsolat a GitHubbal (térerő?)")
        }
        parseRelease(text, repo)
    }

    /** Letölti az APK-t; a `haladas` 0..100 közötti százalékot kap. */
    suspend fun letolt(r: Release, cel: File, haladas: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        cel.parentFile?.mkdirs()
        cel.delete()
        val req = Request.Builder().url(r.apkUrl).build()
        try {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw ApiException("A letöltés nem sikerült (${resp.code}).")
                val body = resp.body ?: throw ApiException("Üres letöltés.")
                val total = body.contentLength().takeIf { it > 0 } ?: r.meret
                var done = 0L
                var last = -1
                body.byteStream().use { input ->
                    cel.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val p = (done * 100 / total).toInt().coerceIn(0, 100)
                                if (p != last) { last = p; haladas(p) }
                            }
                        }
                    }
                }
            }
        } catch (e: java.io.IOException) {
            cel.delete()
            throw ApiException("A letöltés megszakadt (térerő?). Próbáld újra.")
        }
        if (cel.length() < 1_000_000) { cel.delete(); throw ApiException("A letöltött fájl hibás.") }
        cel
    }

    companion object {
        /** A GitHub-válasz értelmezése; csak a saját tároló kiadás-letöltési címét fogadja el. */
        fun parseRelease(json: String, repo: String): Release? {
            val o = try { JSONObject(json) } catch (e: Exception) { return null }
            val tag = o.optString("tag_name")
            val build = Regex("^v\\d+\\.\\d+\\.(\\d+)$").find(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val assets = o.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val url = a.optString("browser_download_url")
                if (a.optString("name").endsWith(".apk") && url.startsWith("https://github.com/$repo/releases/download/")) {
                    return Release(tag, build, url, a.optLong("size"))
                }
            }
            return null
        }
    }
}
