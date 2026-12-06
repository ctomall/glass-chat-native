package com.wa.beastclient.ui.components

import android.content.Context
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

    fun localJidFor(chatKey: String): String = JID_PREFIX + chatKey

    suspend fun sync(
        db: WaDao,
        repo: OdooRepository,
        now: Long = System.currentTimeMillis(),
    ): Result<Int> = runCatching {
        val chats = repo.chats().getOrThrow()
        var synced = 0
        for (chat in chats) {
            val jid = localJidFor(chat.key)
            val messages = repo.messages(chat.key).getOrThrow()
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
            }
            synced++
        }
        synced
    }

    fun dao(context: Context): WaDao =
        com.wa.beastclient.data.db.WaUiDatabase.getInstance(context).waDao()
}
