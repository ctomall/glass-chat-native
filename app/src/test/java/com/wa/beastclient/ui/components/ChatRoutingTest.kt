package com.wa.beastclient.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRoutingTest {

    @Test
    fun odooChatsOpenTheModuleThread() {
        assertTrue(ChatRouting.opensOdooThread("odoo"))
    }

    @Test
    fun localChatsOpenTheLocalPage() {
        assertFalse(ChatRouting.opensOdooThread("local"))
        assertFalse(ChatRouting.opensOdooThread(""))
    }

    @Test
    fun theStoredJidIsTrimmedBackToTheModuleKey() {
        assertEquals("5511@s.whatsapp.net", ChatRouting.odooChatKey("odoo:5511@s.whatsapp.net"))
        // A local jid is left alone; the prefix is the only thing stripped.
        assertEquals("5511@s.whatsapp.net", ChatRouting.odooChatKey("5511@s.whatsapp.net"))
    }
}