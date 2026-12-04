package com.ctomall.glassx.data

import org.json.JSONArray
import org.json.JSONObject

/** Snapshot of the embedded bridge, mirrors `/api/session`. */
data class Session(
    val status: String,
    val hasQr: Boolean,
    val net: String,
    val linked: Boolean,
    val storeBytes: Long,
    val chats: Int,
    val messageCount: Int,
) {
    val open: Boolean get() = status == "open"
    val failed: Boolean get() = status.contains("failed") || status.startsWith("bind")
}

/** One conversation row in the list. `name` comes from the history sync or push names. */
data class Chat(
    val jid: String,
    val name: String?,
    val lastAt: Long,
    val lastText: String,
    val unread: Int,
    val count: Int,
    val lastFromMe: Boolean,
    val lastStatus: String,
) {
    val isGroup: Boolean get() = jid.endsWith("@g.us")
    val number: String get() = jid.substringBefore('@')
    val label: String get() = name?.takeIf { it.isNotBlank() } ?: number
}

data class Message(
    val id: String,
    val chat: String,
    val from: String,
    val fromMe: Boolean,
    val ts: Long,
    val text: String,
    val media: String?,
    val mediaUrl: String?,
    val name: String?,
    val status: String,
    val reactions: List<String>,
) {
    val isImage: Boolean get() = media?.startsWith("image/") == true && mediaUrl != null
    val senderLabel: String get() = name ?: from.substringBefore('@')
}

data class GroupMember(val jid: String, val label: String, val role: String) {
    val admin: Boolean get() = role.contains("Admin")
}

data class GroupInfo(val jid: String, val subject: String, val description: String, val members: List<GroupMember>)

/** The three privacy switches the bridge understands. */
data class Privacy(val ghost: Boolean = false, val hideTicks: Boolean = false, val hideTyping: Boolean = false)

internal fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key)

internal fun parseSession(json: JSONObject): Session {
    val s = json.getJSONObject("session")
    return Session(
        status = s.optString("status"),
        hasQr = s.optBoolean("hasQr"),
        net = s.optString("net"),
        linked = s.optBoolean("linked"),
        storeBytes = s.optLong("storeBytes"),
        chats = json.optInt("chats"),
        messageCount = json.optInt("messages"),
    )
}

internal fun parsePrivacy(json: JSONObject) = Privacy(
    ghost = json.optBoolean("ghost"),
    hideTicks = json.optBoolean("hideTicks"),
    hideTyping = json.optBoolean("hideTyping"),
)

internal fun parseMessages(array: JSONArray): List<Message> = List(array.length()) { i ->
    val m = array.getJSONObject(i)
    Message(
        id = m.getString("id"),
        chat = m.str("chat").orEmpty(),
        from = m.str("from").orEmpty(),
        fromMe = m.optBoolean("fromMe"),
        ts = m.optLong("ts"),
        text = m.str("text").orEmpty(),
        media = m.str("media"),
        mediaUrl = m.str("mediaUrl"),
        name = m.str("name"),
        status = m.str("status").orEmpty(),
        reactions = m.optJSONArray("reactions")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList(),
    )
}

internal fun parseGroup(json: JSONObject): GroupInfo? {
    if (!json.optBoolean("ok")) return null
    val array = json.optJSONArray("participants") ?: JSONArray()
    return GroupInfo(
        jid = json.str("jid").orEmpty(),
        subject = json.str("subject").orEmpty(),
        description = json.str("description").orEmpty(),
        members = List(array.length()) { i ->
            val p = array.getJSONObject(i)
            val jid = p.str("jid").orEmpty()
            GroupMember(jid, p.str("username") ?: jid.substringBefore('@'), p.str("role").orEmpty())
        },
    )
}
