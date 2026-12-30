package com.vitalsoft.vanish.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Raw reply: [err] is a protocol error code ("network", "not_found", ...) or null, [data] is JSONObject/JSONArray/null. */
class ApiReply(val err: String?, val data: Any?)

/**
 * Talks to the Apps Script web app. Everything except admin goes out as GET with the JSON in ?p= (a POST would be
 * re-sent by some clients after Apps Script's 302 and the reply lost; see doGet in backend/Code.gs).
 * Nothing here logs the URL or the payload on purpose.
 */
object Api {
    private val MESSAGES = mapOf(
        "not_found" to "No chat with that code.",
        "expired" to "This chat has expired.",
        "full" to "This chat is full.",
        "banned" to "This device is blocked.",
        "slow_down" to "Slow down a little.",
        "not_member" to "You are no longer in this chat.",
        "bad_input" to "Please check the name and code.",
        "network" to "Can't reach the server. Check your connection and backend URL.",
        "no_backend" to "Backend URL is not set. Add it in Settings.",
        "forbidden" to "Not allowed."
    )

    fun friendly(code: String?): String = MESSAGES[code] ?: "Something went wrong ($code)."

    /** Blocking; call from a background dispatcher. */
    fun call(baseUrl: String, body: JSONObject): ApiReply {
        if (baseUrl.isBlank()) return ApiReply("no_backend", null)
        var conn: HttpURLConnection? = null
        try {
            val q = "p=" + URLEncoder.encode(body.toString(), "UTF-8") + "&_=" + System.currentTimeMillis()
            val full = baseUrl.trim() + (if (baseUrl.contains("?")) "&" else "?") + q
            conn = (URL(full).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                useCaches = false
            }
            if (conn.responseCode !in 200..299) return ApiReply("network", null)
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val res = JSONObject(text)
            return if (res.optBoolean("ok", false)) ApiReply(null, res.opt("data"))
            else ApiReply(res.optString("error", "unknown").ifEmpty { "unknown" }, null)
        } catch (e: Exception) {          // IO errors, malformed URL, HTML error pages (not JSON)
            return ApiReply("network", null)
        } finally {
            conn?.disconnect()
        }
    }
}
