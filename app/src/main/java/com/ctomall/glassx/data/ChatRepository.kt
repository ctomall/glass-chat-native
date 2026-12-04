package com.ctomall.glassx.data

import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single source of truth on top of the bridge's local HTTP API.
 *
 * The bridge keeps at most 2000 messages and already persists them to disk, so
 * the app polls that list instead of keeping its own database: one short request
 * per tick, and everything (list, previews, unread counts) derives from it.
 */
class ChatRepository(
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val prefs: SharedPreferences,
    private val api: BridgeApi = BridgeApi(),
) {
    val session = MutableStateFlow<Session?>(null)
    val bridgeUp = MutableStateFlow(false)
    val privacy = MutableStateFlow(Privacy())
    val messages = MutableStateFlow<List<Message>>(emptyList())

    private val names = MutableStateFlow<Map<String, String>>(emptyMap())
    private val seen = MutableStateFlow<Map<String, Long>>(prefs.getString(KEY_SEEN, null)?.let(::decodeSeen) ?: emptyMap())
    private val groups = MutableStateFlow<Map<String, GroupInfo>>(emptyMap())
    private val gate = Mutex()

    /** Short user-facing notices ("已发送", failures). */
    val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Called for each new incoming message while the app is in the background. */
    var onBackgroundMessage: ((Chat, Message) -> Unit)? = null

    @Volatile
    private var foreground = false
    private var tick = 0
    private val known = HashSet<String>()
    private var primed = false

    val chatList: StateFlow<List<Chat>> = combine(messages, names, seen, ::buildChats)
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val amoled = MutableStateFlow(prefs.getBoolean("amoled", false))

    fun start() {
        scope.launch {
            while (isActive) {
                poll()
                // While the bridge is still booting, retry quickly instead of waiting for the background interval.
                delay(if (!bridgeUp.value) 1_000 else if (foreground) 2_000 else 12_000)
            }
        }
    }

    fun setForeground(value: Boolean) {
        foreground = value
    }

    fun thread(jid: String): Flow<List<Message>> = messages
        .map { list -> list.filter { it.chat == jid } }
        .distinctUntilChanged()

    fun group(jid: String): Flow<GroupInfo?> = groups.map { it[jid] }.distinctUntilChanged()

    /** Re-reads everything right away (after sending, reacting, ...). */
    fun refresh() {
        scope.launch { poll() }
    }

    fun markSeen(jid: String) {
        val now = System.currentTimeMillis()
        if ((seen.value[jid] ?: 0L) >= now - 1_000) return
        seen.value = seen.value + (jid to now)
        prefs.edit().putString(KEY_SEEN, encodeSeen(seen.value)).apply()
    }

    fun setAmoled(value: Boolean) {
        amoled.value = value
        prefs.edit().putBoolean("amoled", value).apply()
    }

    // ---------------------------------------------------------------- actions

    fun sendText(jid: String, text: String) = launchIo {
        val body = JSONObject().put("to", jid).put("text", text)
        api.post("/api/send", body)
        refresh()
    }

    fun sendQuote(jid: String, text: String, quoted: Message) = launchIo {
        val body = JSONObject()
            .put("chat", jid)
            .put("text", text)
            .put("quotedId", quoted.id)
            .put("quotedText", quoted.text.take(400))
            .put("quotedSender", if (quoted.fromMe) "" else quoted.from)
        api.post("/api/quote", body)
        refresh()
    }

    fun setReaction(chat: String, message: Message, emoji: String) = launchIo {
        val body = JSONObject()
            .put("chat", chat)
            .put("id", message.id)
            .put("emoji", emoji)
            .put("sender", if (message.fromMe) "" else message.from)
        api.post("/api/react", body)
        refresh()
    }

    fun sendTyping(chat: String) = launchIo {
        if (!privacy.value.hideTyping) api.post("/api/typing", JSONObject().put("chat", chat))
    }

    fun setPrivacy(value: Privacy) = launchIo {
        val body = JSONObject()
            .put("ghost", value.ghost)
            .put("hideTicks", value.hideTicks)
            .put("hideTyping", value.hideTyping)
        val settings = api.post("/api/settings", body).getJSONObject("settings")
        privacy.value = parsePrivacy(settings)
    }

    fun loadGroup(jid: String) = launchIo {
        if (!jid.endsWith("@g.us")) return@launchIo
        val info = parseGroup(api.getJson("/api/group?jid=${BridgeApi.encode(jid)}"))
        groups.value = if (info == null) groups.value - jid else groups.value + (jid to info)
    }

    suspend fun logs(): List<String> = withContext(Dispatchers.IO) {
        api.getJson("/api/logs").optJSONArray("lines")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
    }

    suspend fun qrPng(): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { api.bytes("/api/qr.png") }.getOrNull()
    }

    // ---------------------------------------------------------------- polling

    private suspend fun poll() {
        val ok = gate.lock()
        try {
            val json = api.getJson("/api/session")
            session.value = parseSession(json)
            if (tick++ % 3 == 0) {
                privacy.value = parsePrivacy(api.getJson("/api/settings").getJSONObject("settings"))
                names.value = readNames()
            }
            val incoming = parseMessages(api.getJson("/api/messages").getJSONArray("messages"))
            accept(incoming)
            bridgeUp.value = true
        } catch (error: Exception) {
            bridgeUp.value = false
            Log.d(TAG, "bridge poll failed: $error")
        } finally {
            gate.unlock()
        }
    }

    private fun readNames(): Map<String, String> {
        val array = api.getJson("/api/chats").getJSONArray("chats")
        val result = HashMap<String, String>()
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val jid = item.str("jid") ?: continue
            val name = item.str("name")?.takeIf { it.isNotBlank() } ?: continue
            result[jid] = name
        }
        return result
    }

    private fun accept(incoming: List<Message>) {
        val fresh = incoming.filter { it.id !in known }
        known.addAll(incoming.map { it.id })
        val notify = primed && !foreground
        primed = true
        messages.value = incoming
        if (!notify) return
        val list = chatList.value.associateBy { it.jid }
        for (m in fresh) {
            if (m.fromMe) continue
            val chat = list[m.chat] ?: Chat(m.chat, m.name, m.ts, m.text, 0, 1, false, "")
            onBackgroundMessage?.invoke(chat, m)
        }
    }

    private fun buildChats(
        all: List<Message>,
        names: Map<String, String>,
        seen: Map<String, Long>,
    ): List<Chat> {
        val latest = HashMap<String, Message>()
        val counts = HashMap<String, Int>()
        val unread = HashMap<String, Int>()
        for (m in all) {
            if (m.ts >= (latest[m.chat]?.ts ?: 0)) latest[m.chat] = m
            counts[m.chat] = (counts[m.chat] ?: 0) + 1
            if (!m.fromMe && m.ts > (seen[m.chat] ?: 0)) unread[m.chat] = (unread[m.chat] ?: 0) + 1
        }
        val jids = LinkedHashSet<String>(names.keys)
        jids.addAll(latest.keys)
        return jids.map { jid ->
            val last = latest[jid]
            Chat(
                jid = jid,
                name = names[jid] ?: last?.name,
                lastAt = last?.ts ?: 0L,
                lastText = last?.text.orEmpty(),
                unread = unread[jid] ?: 0,
                count = counts[jid] ?: 0,
                lastFromMe = last?.fromMe ?: false,
                lastStatus = last?.status.orEmpty(),
            )
        }.sortedWith(compareByDescending<Chat> { it.lastAt }.thenByDescending { it.count })
    }

    private fun launchIo(block: suspend () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (error: Exception) {
                Log.w(TAG, "action failed: $error")
                events.tryEmit(error.message?.let { "操作失败：$it" } ?: "操作失败，桥没有响应")
            }
        }
    }

    companion object {
        private const val TAG = "GlassX"
        private const val KEY_SEEN = "seen"

        fun formatTime(ts: Long): String =
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))

        fun formatDay(ts: Long): String {
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            return when {
                now - ts < day && sameDay(now, ts) -> "今天"
                now - ts < 2 * day && sameDay(now - day, ts) -> "昨天"
                else -> SimpleDateFormat("M月d日", Locale.getDefault()).format(Date(ts))
            }
        }

        fun formatClock(ts: Long): String =
            SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ts))

        fun bytes(size: Long): String = when {
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", size / 1024.0)
            else -> String.format(Locale.getDefault(), "%.1f MB", size / 1048576.0)
        }

        private fun sameDay(a: Long, b: Long): Boolean = (a + 8 * 3_600_000) / 86_400_000 == (b + 8 * 3_600_000) / 86_400_000

        private fun encodeSeen(map: Map<String, Long>): String =
            map.entries.joinToString(",") { "${it.key}=${it.value}" }

        private fun decodeSeen(text: String): Map<String, Long> = buildMap {
            for (part in text.split(',')) {
                val split = part.indexOf('=')
                if (split <= 0) continue
                val stamp = part.substring(split + 1).toLongOrNull() ?: continue
                val jid = part.substring(0, split)
                if (jid.contains('@')) put(jid, stamp)
            }
        }
    }
}
