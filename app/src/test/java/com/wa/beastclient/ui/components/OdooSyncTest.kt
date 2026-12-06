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
        override suspend fun messages(chatKey: String) = Result.success(messages[chatKey].orEmpty())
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

        assertEquals(1, OdooSync.sync(dao, repo, now = 3000L).getOrThrow())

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
}
