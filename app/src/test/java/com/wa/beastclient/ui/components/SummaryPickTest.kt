package com.wa.beastclient.ui.components

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The on-device summary picks repeated topics, prefers newer lines and folds duplicates. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SummaryPickTest {

    private fun line(text: String, fromMe: Boolean = false, sender: String = "Cliente") =
        GlassxAi.Line(fromMe, sender, text)

    @Test
    fun repeatedTopicsWin() {
        val lines = listOf(
            line("bom dia"),
            line("o pedido de 500 unidades chega amanhã"),
            line("ok"),
            line("o pedido de 500 unidades foi confirmado"),
            line("obrigado"),
            line("o pedido saiu hoje"),
        )
        val picked = GlassxAi.pickSummaryLines(lines)

        assertEquals(4, picked.size)
        assertTrue(picked.any { it.text.contains("500 unidades") })
        assertTrue(picked.none { it.text == "ok" })
    }

    @Test
    fun newerLineWinsATie() {
        val lines = listOf(
            line("entrega confirmada para amanhã"),
            line("entrega confirmada para amanhã mesmo"),
        )
        val picked = GlassxAi.pickSummaryLines(lines, max = 1)
        assertEquals("entrega confirmada para amanhã mesmo", picked.single().text)
    }

    @Test
    fun identicalLinesCollapse() {
        val lines = listOf(
            line("pedido 500 unidades"),
            line("pedido 500 unidades"),
            line("pedido 500 unidades"),
        )
        assertEquals(1, GlassxAi.pickSummaryLines(lines, max = 4).size)
    }
}