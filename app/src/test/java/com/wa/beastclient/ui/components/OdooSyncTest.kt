package com.wa.beastclient.ui.components

import android.app.Application
import androidx.room.Room
import com.wa.beastclient.data.db.ChatEntity
import com.wa.beastclient.data.db.WaUiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Odoo chats go into the same database as the on-phone bridge, so this guards
 * the two things that could break the local list: the jid prefix and the
 * provider value.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OdooSyncTest {

    private lateinit var db: WaUiDatabase

    private class FakeRepo(
        private val chats: List<OdooBridge.Chat>,
        private val messages: Map<String, List<OdooBridge.Message>>,
    ) : OdooRepository {
        override suspend fun chats() = Result.success(chats)
        override suspend fun messages(chatKey: String, since: String) = Result.success(messages[chatKey].orEmpty())
        override suspend fun send(chatKey: String, text: String) = Result.success("")
    }

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), WaUiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private val chatKey = "5511999999999@s.whatsapp.net"
    private val repo = FakeRepo(
        chats = listOf(OdooBridge.Chat(chatKey, "Cliente SP", 2)),
        messages = mapOf(
            chatKey to listOf(
                OdooBridge.Message("m1", chatKey, false, "Cliente SP", "Oi", 1000),
                OdooBridge.Message("m2", chatKey, true, "Me", "Olá", 2000),
            ),
        ),
    )

    @Test
    fun syncCopiesChatsWithPrefixAndProvider() = runBlocking {
        val dao = db.waDao()
        // A local chat that must survive untouched.
        dao.upsertChat(ChatEntity(jid = chatKey, name = "Local", provider = "local"))

        assertEquals(1, OdooSync.sync(dao, repo, now = 3000L).getOrThrow().chats)

        val odooJid = OdooSync.localJidFor(chatKey)
        val odooChat = dao.getChat(odooJid)
        assertNotNull(odooChat)
        assertEquals("odoo", odooChat!!.provider)
        assertEquals("Cliente SP", odooChat.name)
        assertEquals(2, odooChat.unreadCount)
        assertEquals("Olá", odooChat.lastMessagePreview)
        assertEquals(2000L, odooChat.lastMessageTimestamp)

        // The local chat with the same jid is still the local one.
        val local = dao.getChat(chatKey)
        assertEquals("local", local!!.provider)
        assertEquals("Local", local.name)
    }

    @Test
    fun syncCopiesMessagesIntoThePrefixedChat() = runBlocking {
        val dao = db.waDao()
        OdooSync.sync(dao, repo, now = 3000L).getOrThrow()

        val messages = dao.getMessagesForChat(OdooSync.localJidFor(chatKey))
        assertEquals(2, messages.size)
        assertTrue(messages.any { it.id == "odoo:m1" && !it.isFromMe && it.body == "Oi" })
        assertTrue(messages.any { it.id == "odoo:m2" && it.isFromMe && it.body == "Olá" })

        // Nothing was written under the raw key.
        assertTrue(dao.getMessagesForChat(chatKey).isEmpty())
        assertNull(dao.getChat("odoo:missing@s.whatsapp.net"))
    }
    @Test
    fun secondSyncOnlyAsksForMessagesAfterTheCursor() = runBlocking {
        val asked = mutableListOf<String>()
        val cursor = object : OdooSync.SyncCursor {
            val seen = HashMap<String, String>()
            override fun since(chatKey: String) = seen[chatKey] ?: ""
            override fun remember(chatKey: String, lastMessageId: String) {
                if (lastMessageId.isNotBlank()) seen[chatKey] = lastMessageId
            }
        }
        val incremental = object : OdooRepository {
            override suspend fun chats() = Result.success(listOf(OdooBridge.Chat(chatKey, "Cliente SP", 0)))
            override suspend fun messages(chatKey: String, since: String): Result<List<OdooBridge.Message>> {
                asked += since
                return Result.success(
                    if (since.isBlank()) {
                        listOf(
                            OdooBridge.Message("m1", chatKey, false, "Cliente", "Oi", 1000),
                            OdooBridge.Message("m2", chatKey, true, "Me", "Olá", 2000),
                        )
                    } else {
                        listOf(OdooBridge.Message("m3", chatKey, false, "Cliente", "Novo", 3000))
                    }
                )
            }
            override suspend fun send(chatKey: String, text: String) = Result.success("")
        }

        val dao = db.waDao()
        val first = OdooSync.sync(dao, incremental, now = 3000L, cursor = cursor).getOrThrow()
        val second = OdooSync.sync(dao, incremental, now = 4000L, cursor = cursor).getOrThrow()

        assertEquals(listOf("", "m2"), asked)
        assertEquals(2, first.messages)
        assertEquals(1, second.messages)
        assertEquals(3, dao.getMessagesForChat(OdooSync.localJidFor(chatKey)).size)
    }
    @Test
    fun markReadClearsTheUnreadBadgeForThatChatOnly() = runBlocking {
        val dao = db.waDao()
        val odooJid = OdooSync.localJidFor(chatKey)
        dao.upsertChat(ChatEntity(jid = odooJid, name = "Cliente SP", provider = "odoo", unreadCount = 5))
        dao.upsertChat(ChatEntity(jid = chatKey, name = "Local", provider = "local", unreadCount = 3))

        OdooSync.markRead(dao, chatKey)

        assertEquals(0, dao.getChat(odooJid)!!.unreadCount)
        // The local chat is a different row and keeps its own badge.
        assertEquals(3, dao.getChat(chatKey)!!.unreadCount)
    }
    @Test
    fun oneBrokenChatDoesNotAbortTheRest() = runBlocking {
        val good = OdooBridge.Chat("good@s.whatsapp.net", "Bom cliente", 0)
        val bad = OdooBridge.Chat("bad@s.whatsapp.net", "Quebrado", 0)
        val repo = object : OdooRepository {
            override suspend fun chats() = Result.success(listOf(good, bad))
            override suspend fun messages(chatKey: String, since: String): Result<List<OdooBridge.Message>> =
                if (chatKey == bad.key) {
                    Result.failure(IllegalStateException("HTTP 500"))
                } else {
                    Result.success(listOf(OdooBridge.Message("g1", chatKey, false, "Bom cliente", "oi", 1000)))
                }
            override suspend fun send(chatKey: String, text: String) = Result.success("")
        }

        val result = OdooSync.sync(db.waDao(), repo).getOrThrow()

        assertEquals(1, result.chats)
        assertEquals(1, result.messages)
        assertEquals(listOf("Quebrado"), result.failed)
        assertNotNull(db.waDao().getChat(OdooSync.localJidFor(good.key)))
        assertNull(db.waDao().getChat(OdooSync.localJidFor(bad.key)))
    }
}
