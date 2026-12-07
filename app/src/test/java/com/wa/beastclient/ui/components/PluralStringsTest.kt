package com.wa.beastclient.ui.components

import android.app.Application
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Counts use plurals, so a single chat does not read "1 chats". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PluralStringsTest {

    @Before
    fun init() {
        AppStrings.init(RuntimeEnvironment.getApplication())
    }

    @Test
    fun englishPluralForms() {
        assertEquals("1 chat", AppStrings.getQuantity(R.plurals.odoo_sync_chats, 1))
        assertEquals("2 chats", AppStrings.getQuantity(R.plurals.odoo_sync_chats, 2))
        assertEquals("1 message", AppStrings.getQuantity(R.plurals.odoo_sync_messages, 1))
        assertEquals("5 messages", AppStrings.getQuantity(R.plurals.odoo_sync_messages, 5))
    }
}