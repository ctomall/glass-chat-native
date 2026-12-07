package com.wa.beastclient.ui.components

import android.content.Context
import android.content.SharedPreferences
import com.wa.beastclient.data.db.ChatEntity
import com.wa.beastclient.data.db.MessageEntity
import com.wa.beastclient.data.db.WaDao

/**
 * Copies the Odoo module's chats into the local database so they can appear in
 * the normal chat list next to the on-phone bridge.
 *
 * Odoo chats get an "odoo:" prefix on their jid. Without it a module chat could
 * collide with a real WhatsApp jid and overwrite the local one.
 */
object OdooSync {

    const val JID_PREFIX = "odoo:"

    /** How far each chat has been synced, so the next pass only asks for new messages. */
    interface SyncCursor {
        fun since(chatKey: String): String
        fun remember(chatKey: String, lastMessageId: String)
    }

    /** No cursor: every pass asks for the whole chat. */
    object FullSyncCursor : SyncCursor {
        override fun since(chatKey: String): String = ""
        override fun remember(chatKey: String, lastMessageId: String) = Unit
    }

    /** Cursor kept in SharedPreferences, one key per chat. */
    class PrefsSyncCursor(private val prefs: SharedPreferences) : SyncCursor {
        override fun since(chatKey: String): String = prefs.getString(key(chatKey), "").orEmpty()

        override fun remember(chatKey: String, lastMessageId: String) {
            if (lastMessageId.isNotBlank()) prefs.edit().putString(key(chatKey), lastMessageId).apply()
        }

        private fun key(chatKey: String) = "since:$chatKey"
    }

    /**
     * [chats] and [messages] count what was stored; [failed] names the chats
     * whose messages could not be fetched, so a partial sync can say so.
     */
    data class SyncResult(
        val chats: Int,
        val messages: Int,
        val failed: List<String> = emptyList(),
    )

    fun localJidFor(chatKey: String): String = JID_PREFIX + chatKey

    suspend fun sync(
        db: WaDao,
        repo: OdooRepository,
        now: Long = System.currentTimeMillis(),
        cursor: SyncCursor = FullSyncCursor,
    ): Result<SyncResult> = runCatching {
        val chats = repo.chats().getOrThrow()
        var chatsSynced = 0
        var messagesWritten = 0
        val failed = ArrayList<String>()

        for (chat in chats) {
            val jid = localJidFor(chat.key)
            val since = cursor.since(chat.key)
            // One broken chat should not stop the rest of the sync.
            val messages = runCatching { repo.messages(chat.key, since).getOrThrow() }.getOrNull()
            if (messages == null) {
                failed.add(chat.name.ifBlank { chat.key })
                continue
            }
            val newest = messages.maxByOrNull { it.timestamp }
            db.upsertChat(
                ChatEntity(
                    jid = jid,
                    name = chat.name.ifBlank { chat.key },
                    unreadCount = chat.unread,
                    provider = "odoo",
                    lastMessageTimestamp = newest?.timestamp ?: now,
                    lastMessagePreview = newest?.text.orEmpty(),
                    lastMessageType = "TEXT",
                    lastMessageFromMe = newest?.fromMe ?: false,
                )
            )
            for (message in messages) {
                db.upsertMessage(
                    MessageEntity(
                        id = "$JID_PREFIX${message.id}",
                        chatJid = jid,
                        senderJid = if (message.fromMe) "me" else chat.key,
                        senderName = message.sender,
                        isFromMe = message.fromMe,
                        timestamp = message.timestamp,
                        body = message.text,
                        msgType = "TEXT",
                    )
                )
                messagesWritten++
            }
            // Only move the cursor when we actually got something back.
            if (newest != null) cursor.remember(chat.key, newest.id)
            chatsSynced++
        }
        SyncResult(chats = chatsSynced, messages = messagesWritten, failed = failed)
    }

    /** Opening a thread clears its unread badge in the local list. */
    suspend fun markRead(db: WaDao, chatKey: String) {
        val jid = localJidFor(chatKey)
        val chat = db.getChat(jid) ?: return
        if (chat.unreadCount != 0) db.upsertChat(chat.copy(unreadCount = 0))
    }

    fun dao(context: Context): WaDao =
        com.wa.beastclient.data.db.WaUiDatabase.getInstance(context).waDao()
}
