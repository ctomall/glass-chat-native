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

    data class SyncResult(val chats: Int, val messages: Int)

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
        for (chat in chats) {
            val jid = localJidFor(chat.key)
            val since = cursor.since(chat.key)
            val messages = repo.messages(chat.key, since).getOrThrow()
            db.upsertChat(
                ChatEntity(
                    jid = jid,
                    name = chat.name.ifBlank { chat.key },
                    unreadCount = chat.unread,
                    provider = "odoo",
                    lastMessageTimestamp = messages.maxOfOrNull { it.timestamp } ?: now,
                    lastMessagePreview = messages.maxByOrNull { it.timestamp }?.text.orEmpty(),
                    lastMessageType = "TEXT",
                    lastMessageFromMe = messages.maxByOrNull { it.timestamp }?.fromMe ?: false,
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
            cursor.remember(chat.key, messages.maxByOrNull { it.timestamp }?.id.orEmpty())
            chatsSynced++
        }
        SyncResult(chats = chatsSynced, messages = messagesWritten)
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
