package com.wa.beastclient.ui.components

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Client for the self-hosted Odoo bridge module (Odoo 20 + a custom Rust
 * bridge behind it). The app talks to it over HTTP: a couple of JSON routes and
 * either an API key header or an Odoo session obtained from
 * /web/session/authenticate.
 *
 * The routes live in [Contract] so their module only has to match one file.
 */
object OdooBridge {

    data class Config(
        val base: String,
        val apiKey: String,
        val login: String,
        val password: String,
    ) {
        val configured: Boolean get() = base.isNotBlank() && (apiKey.isNotBlank() || (login.isNotBlank() && password.isNotBlank()))
    }

    data class Chat(
        val key: String,
        val name: String,
        val unread: Int,
        val lastText: String = "",
        val lastTimestamp: Long = 0L,
    /** Optional id of the first unread message, straight from the module. */
    val unreadFrom: String = "",
    )

    data class Message(
        val id: String,
        val chatKey: String,
        val fromMe: Boolean,
        val sender: String,
        val text: String,
        val timestamp: Long,
    )

    /**
     * Route and field names used against the Odoo module. Change them here (or
     * tell me the real ones) and the rest of the client follows.
     */
    object Contract {
        const val CHATS = "/api/glassx/chats"
        const val MESSAGES = "/api/glassx/messages"
        const val SEND = "/api/glassx/send"
        const val LOGIN = "/web/session/authenticate"
    }

    private const val PREFS = "glassx_odoo"
    private const val KEY_BASE = "base"
    private const val KEY_API = "api_key"
    private const val KEY_LOGIN = "login"
    private const val KEY_PASSWORD = "password"

    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun config(p: SharedPreferences): Config = Config(
        base = p.getString(KEY_BASE, "").orEmpty(),
        apiKey = p.getString(KEY_API, "").orEmpty(),
        login = p.getString(KEY_LOGIN, "").orEmpty(),
        password = p.getString(KEY_PASSWORD, "").orEmpty(),
    )

    fun save(p: SharedPreferences, config: Config) {
        p.edit()
            .putString(KEY_BASE, config.base.trim().trimEnd('/'))
            .putString(KEY_API, config.apiKey.trim())
            .putString(KEY_LOGIN, config.login.trim())
            .putString(KEY_PASSWORD, config.password)
            .apply()
    }

    fun clear(p: SharedPreferences) {
        p.edit().remove(KEY_BASE).remove(KEY_API).remove(KEY_LOGIN).remove(KEY_PASSWORD).apply()
    }

    /** Round trip against the chat list; the cheapest way to prove the setup. */
    suspend fun testConnection(p: SharedPreferences): Result<Long> = runCatching {
        val started = System.currentTimeMillis()
        chats(p)
        System.currentTimeMillis() - started
    }

    suspend fun chats(p: SharedPreferences): List<Chat> {
        val body = get(p, Contract.CHATS)
        return withContext(Dispatchers.Default) { parseChats(body) }
    }

    suspend fun messages(p: SharedPreferences, chatKey: String, sinceId: String = ""): List<Message> {
        val url = buildString {
            append(Contract.MESSAGES)
            append("?chat=").append(java.net.URLEncoder.encode(chatKey, "UTF-8"))
            if (sinceId.isNotBlank()) append("&since=").append(java.net.URLEncoder.encode(sinceId, "UTF-8"))
        }
        val body = get(p, url)
        return withContext(Dispatchers.Default) { parseMessages(body, chatKey) }
    }

    suspend fun send(p: SharedPreferences, chatKey: String, text: String): String {
        val payload = JSONObject().put("chat", chatKey).put("text", text)
        val body = postJson(p, Contract.SEND, payload.toString())
        return withContext(Dispatchers.Default) {
            runCatching { JSONObject(body).optString("id") }.getOrDefault("")
        }
    }

    // ---- transport -----------------------------------------------------------

    private class Session(val cookie: String, val base: String)

    private suspend fun authenticate(p: SharedPreferences): Session {
        val cfg = config(p)
        if (!cfg.configured) throw IOException("Odoo bridge is not configured")
        if (cfg.apiKey.isNotBlank()) return Session("", cfg.base)
        val payload = JSONObject()
            .put("jsonrpc", "2.0")
            .put("method", "call")
            .put(
                "params",
                JSONObject().put("db", "").put("login", cfg.login).put("password", cfg.password),
            )
        val request = Request.Builder()
            .url(cfg.base + Contract.LOGIN)
            .post(payload.toString().toRequestBody(JSON))
            .build()
        return withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                val text = response.body.string()
                if (!response.isSuccessful) throw IOException("Login failed: HTTP ${response.code}")
                val result = runCatching { JSONObject(text).optJSONObject("result") }.getOrNull()
                    ?: throw IOException("Login failed: $text")
                if (result.optBoolean("uid", false) == false && result.optInt("uid", 0) == 0) {
                    throw IOException("Login failed: check account and password")
                }
                val cookie = response.headers("Set-Cookie")
                    .map { it.substringBefore(';') }
                    .filter { it.contains("session_id") }
                    .joinToString("; ")
                Session(cookie, cfg.base)
            }
        }
    }

    private suspend fun get(p: SharedPreferences, path: String): String {
        val session = authenticate(p)
        val request = baseRequest(p, session, session.base + path).get().build()
        return execute(request)
    }

    private suspend fun postJson(p: SharedPreferences, path: String, body: String): String {
        val session = authenticate(p)
        val request = baseRequest(p, session, session.base + path)
            .post(body.toRequestBody(JSON))
            .build()
        return execute(request)
    }

    private fun baseRequest(p: SharedPreferences, session: Session, url: String): Request.Builder {
        val builder = Request.Builder().url(url)
        val cfg = config(p)
        if (cfg.apiKey.isNotBlank()) builder.header("X-Api-Key", cfg.apiKey)
        if (session.cookie.isNotBlank()) builder.header("Cookie", session.cookie)
        return builder
    }

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${text.take(160)}")
            text
        }
    }

    // ---- parsing -------------------------------------------------------------

    internal fun parseChats(body: String): List<Chat> {
        val array = runCatching {
            val root = JSONObject(body)
            root.optJSONArray("chats") ?: root.optJSONArray("data")
        }.getOrNull() ?: JSONArray(body)
        val out = ArrayList<Chat>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val key = item.optString("key").ifBlank { item.optString("jid") }.ifBlank { item.optString("id") }
            if (key.isBlank()) continue
            val preview = item.optString("last_text")
                .ifBlank { item.optString("last_message") }
                .ifBlank { item.optString("preview") }
            out.add(
                Chat(
                    key = key,
                    name = item.optString("name"),
                    unread = item.optInt("unread", 0),
                    lastText = preview,
                    lastTimestamp = item.optLong("last_ts", item.optLong("timestamp", 0L)),
            unreadFrom = item.optString("unread_from", item.optString("unreadFrom", "")),
                )
            )
        }
        return out
    }

    internal fun parseMessages(body: String, chatKey: String): List<Message> {
        val array = runCatching {
            val root = JSONObject(body)
            root.optJSONArray("messages") ?: root.optJSONArray("data")
        }.getOrNull() ?: JSONArray(body)
        val out = ArrayList<Message>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isBlank()) continue
            out.add(
                Message(
                    id = id,
                    chatKey = item.optString("chat").ifBlank { chatKey },
                    fromMe = item.optBoolean("from_me", item.optBoolean("fromMe", false)),
                    sender = item.optString("sender"),
                    text = item.optString("text").ifBlank { item.optString("body") },
                    timestamp = item.optLong("timestamp", 0L),
                ),
            )
        }
        return out
    }
}
