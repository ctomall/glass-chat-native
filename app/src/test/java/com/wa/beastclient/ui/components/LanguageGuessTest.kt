package com.wa.beastclient.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageGuessTest {

    @Test
    fun detectsPortuguese() {
        val guess = LanguageGuess.detect("Olá! Posso ter mais informações sobre o pedido de 500 unidades?")
        assertEquals("pt", guess?.code)
        assertTrue(guess!!.confident)
    }

    @Test
    fun detectsSpanish() {
        assertEquals("es", LanguageGuess.detect("Hola, gracias por su pedido, el plazo de entrega es mañana")?.code)
    }

    @Test
    fun detectsArabicFromScript() {
        val guess = LanguageGuess.detect("مرحبا، هل يمكنك تأكيد الطلب؟")
        assertEquals("ar", guess?.code)
    }

    @Test
    fun detectsChinese() {
        assertEquals("zh", LanguageGuess.detect("你好，我想确认一下订单的交货时间")?.code)
    }

    @Test
    fun ignoresTooShortText() {
        assertNull(LanguageGuess.detect("ok"))
        assertNull(LanguageGuess.detect("12345"))
    }

    @Test
    fun returnsNullWhenNoMarkerMatches() {
        assertNull(LanguageGuess.detect("zxqv bnmt"))
    }

    @Test
    fun confidentTargetNeedsTwoMarkers() {
        // One marker word only: guessed, but not confident enough to offer translation.
        val guess = LanguageGuess.detect("thanks")
        assertEquals("en", guess?.code)
        assertEquals(false, guess?.confident)
        assertNull(LanguageGuess.confidentTarget("thanks"))

        val twoMarkers = LanguageGuess.detect("thanks, please check the order")
        assertEquals("en", twoMarkers?.code)
        assertTrue(twoMarkers!!.confident)
        assertTrue(LanguageGuess.confidentTarget("thanks, please check the order") != null)
    }
}
