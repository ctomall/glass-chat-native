package com.wa.beastclient.ui.components

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Parsing and storing the Odoo bridge settings, without touching a server. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OdooBridgeTest {

    private val prefs by lazy { OdooBridge.prefs(RuntimeEnvironment.getApplication()) }

    @Test
    fun configRoundTripsAndTrims() {
        OdooBridge.clear(prefs)
        OdooBridge.save(prefs, OdooBridge.Config(" https://odoo.test/ ", " abc ", " user ", " pass "))
        val loaded = OdooBridge.config(prefs)
        assertEquals("https://odoo.test", loaded.base)
        assertEquals("abc", loaded.apiKey)
        assertEquals("user", loaded.login)
        assertEquals(" pass ", loaded.password)
        assertTrue(loaded.configured)
    }

    @Test
    fun configuredNeedsBaseAndEitherKeyOrAccount() {
        assertFalse(OdooBridge.Config("", "", "", "").configured)
        assertFalse(OdooBridge.Config("https://x", "", "", "").configured)
        assertTrue(OdooBridge.Config("https://x", "key", "", "").configured)
        assertTrue(OdooBridge.Config("https://x", "", "user", "pass").configured)
    }

    @Test
    fun parsesChatsFromTheChatsEnvelope() {
        val body = """{"chats":[{"key":"5511@s.whatsapp.net","name":"Cliente","unread":3}]}"""
        val chats = OdooBridge.parseChats(body)
        assertEquals(1, chats.size)
        assertEquals("5511@s.whatsapp.net", chats[0].key)
        assertEquals("Cliente", chats[0].name)
        assertEquals(3, chats[0].unread)
    }

    @Test
    fun parsesChatsFromABareArrayWithJidField() {
        val body = """[{"jid":"x@s.whatsapp.net","name":"A"}]"""
        assertEquals("x@s.whatsapp.net", OdooBridge.parseChats(body).single().key)
    }

    @Test
    fun parsesMessagesAndKeepsDirectionAndTimestamp() {
        val body = """{"messages":[{"id":"m1","chat":"c1","from_me":false,"sender":"Ana","text":"Oi","timestamp":1700},{"id":"m2","chat":"c1","from_me":true,"body":"Ola","timestamp":1800}]}"""
        val messages = OdooBridge.parseMessages(body, "c1")
        assertEquals(2, messages.size)
        assertEquals("Oi", messages[0].text)
        assertFalse(messages[0].fromMe)
        assertTrue(messages[1].fromMe)
        assertEquals("Ola", messages[1].text)
        assertEquals(1800L, messages[1].timestamp)
    }
    @Test
    fun messageTimesUseThePhonesClockFormat() {
        val shown = formatOdooTime(1_800_000_000_000)
        assertTrue(shown, Regex("^\\d{2}:\\d{2}$").matches(shown))
    }
    @Test
    fun chatsCarryTheLastMessagePreviewWhenTheModuleSendsIt() {
        val body = """{"chats":[{"key":"c1","name":"Cliente","unread":1,"last_text":"Oi","last_ts":1800}]}"""
        val chat = OdooBridge.parseChats(body).single()
        assertEquals("Oi", chat.lastText)
        assertEquals(1800L, chat.lastTimestamp)
    }
    @Test
    fun daysSplitIntoTodayYesterdayAndDates() {
        val day = 24L * 60L * 60L * 1000L
        val now = 1_800_000_000_000L
        assertEquals("Today", formatOdooDay(now, now))
        assertEquals("Yesterday", formatOdooDay(now - day, now))
        val older = formatOdooDay(now - 5 * day, now)
        assertTrue(older.isNotBlank())
        assertTrue(older != "Today" && older != "Yesterday")
    }
    @Test
    fun chatsSortNewestFirstAndDontShuffleOnTies() {
        val older = OdooBridge.Chat("a@s.whatsapp.net", "Ana", 0, lastText = "oi", lastTimestamp = 1000)
        val newer = OdooBridge.Chat("b@s.whatsapp.net", "Bruno", 0, lastText = "oi", lastTimestamp = 3000)
        val tieB = OdooBridge.Chat("c@s.whatsapp.net", "Carla", 0, lastText = "oi", lastTimestamp = 2000)
        val tieA = OdooBridge.Chat("d@s.whatsapp.net", "Bia", 0, lastText = "oi", lastTimestamp = 2000)
        val noTime = OdooBridge.Chat("e@s.whatsapp.net", "Zeca", 0)

        val ordered = sortOdooChats(listOf(older, tieB, newer, tieA, noTime))

        assertEquals(listOf("Bruno", "Bia", "Carla", "Ana", "Zeca"), ordered.map { it.name })
    }
    @Test
    fun chatCanCarryTheModuleUnreadPointer() {
        val withPointer = OdooBridge.parseChats(
            """{"chats":[{"key":"a@s.whatsapp.net","name":"Ana","unread":2,"unread_from":"m7"}]}"""
        )
        assertEquals("m7", withPointer.single().unreadFrom)

        val camel = OdooBridge.parseChats(
            """{"chats":[{"key":"b@s.whatsapp.net","name":"Bia","unreadFrom":"m9"}]}"""
        )
        assertEquals("m9", camel.single().unreadFrom)

        val none = OdooBridge.parseChats(
            """{"chats":[{"key":"c@s.whatsapp.net","name":"Caio"}]}"""
        )
        assertEquals("", none.single().unreadFrom)
    }
}

