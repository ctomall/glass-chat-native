package com.wa.beastclient.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Translation targets follow the app language instead of a fixed pair. */
class TranslationTargetTest {

    @Test
    fun fallsBackToTheAppLanguage() {
        assertEquals("中文", translationTargetFor("zh-CN", "pt").displayLabel)
        assertEquals("Português", translationTargetFor("pt-BR", "en").displayLabel)
        assertEquals("Türkçe", translationTargetFor("tr", "en").displayLabel)
    }

    @Test
    fun swapsAwayWhenTheMessageIsAlreadyInTheAppLanguage() {
        // Chinese app reading a Chinese message: translate to English instead.
        assertEquals("English", translationTargetFor("zh", "zh").displayLabel)
        // English app reading an English message: go to Chinese.
        assertEquals("中文", translationTargetFor("en-US", "en").displayLabel)
    }

    @Test
    fun unknownLanguagesStillGetAReadableLabel() {
        val target = translationTargetFor("xx", "")
        assertEquals("Xx", target.displayLabel)
        assertEquals("Xx", target.promptLabel)
    }

    @Test
    fun thePromptLabelIsTheEnglishName() {
        assertEquals("Simplified Chinese", translationTargetFor("zh", "en").promptLabel)
        assertEquals("Portuguese", translationTargetFor("pt", "en").promptLabel)
    }
    @Test
    fun translateAndPolishRunInlineOnlyWhenThereIsADraft() {
        assertTrue(runsInlineFor(ComposerAiAction.TRANSLATE, "Bom dia"))
        assertTrue(runsInlineFor(ComposerAiAction.POLISH, "oi"))
        assertFalse(runsInlineFor(ComposerAiAction.TRANSLATE, "   "))
        assertFalse(runsInlineFor(ComposerAiAction.SUMMARY, "Bom dia"))
        assertFalse(runsInlineFor(ComposerAiAction.REPLIES, "Bom dia"))
    }

    @Test
    fun sendingGoesToThePartnerLanguage() {
        // They write Portuguese, so the draft lands in Portuguese.
        assertEquals("Português", sendingTargetFor("zh", "zh", "pt").displayLabel)
        // No hint: Chinese draft becomes English.
        assertEquals("English", sendingTargetFor("zh", "zh", "").displayLabel)
        // English draft with no hint becomes Chinese.
        assertEquals("中文", sendingTargetFor("en", "en", "").displayLabel)
        // Portuguese draft with no hint still goes to English, never to my own language.
        assertEquals("English", sendingTargetFor("zh", "pt", "").displayLabel)
    }

    @Test
    fun bubbleChipOnlyForOtherLanguages() {
        assertTrue(showsBubbleTranslate("zh", "pt"))
        assertFalse(showsBubbleTranslate("zh", "zh"))
        // Unknown source keeps the chip: better to offer it than to hide it.
        assertTrue(showsBubbleTranslate("zh", ""))
    }
}


