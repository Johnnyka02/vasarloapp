package hu.hanizso.vasarlo.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

open class ApiException(message: String) : Exception(message)

/** Hálózati hiba (nincs térerő): a küldés később megismételhető. A háttér saját hibaüzenete sima ApiException. */
class NincsKapcsolat(message: String) : ApiException(message)

/** Az Apps Script webalkalmazás hívója (egyetlen `doPost`, JSON). Az URL és a kulcs a Beállításokból jön. */
class ApiClient(private val url: String, private val key: String) {
    suspend fun call(op: String, params: JSONObject.() -> Unit = {}): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("key", key); put("op", op); params() }
        val req = Request.Builder().url(url)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        val text = try {
            http.newCall(req).execute().use { it.body?.string().orEmpty() }
        } catch (e: java.io.IOException) {
            throw NincsKapcsolat("Nincs kapcsolat (térerő vagy hibás URL?)")
        }
        parseResponse(text)
    }

    companion object {
        // Egy közös kliens (kapcsolat-újrahasznosítás): a lista 3 mp-enként kérdez.
        private val http = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()

        /** A válasz értelmezése; külön függvény, hogy tesztelhető legyen. */
        fun parseResponse(text: String): JSONObject {
            val o = try { JSONObject(text) } catch (e: Exception) {
                throw ApiException("Nem érvényes válasz érkezett (hibás URL?)")
            }
            // Hibás kulcsnál a script üres objektumot ad.
            if (!o.has("ok")) throw ApiException("A kulcs vagy az URL hibás (a script nem válaszolt)")
            if (!o.optBoolean("ok")) throw ApiException(o.optString("hiba", "Ismeretlen hiba a háttérben"))
            return o
        }

        fun urlOk(url: String) = Regex("^https://script\\.google\\.com/\\S+$").matches(url.trim())
    }
}
