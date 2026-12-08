package com.wa.beastclient.ui.components

import java.util.Locale

/**
 * Where a translation should land. The prompt label is the English name the
 * model understands; the display label is what the user sees under the bubble.
 */
internal data class TranslationTarget(val promptLabel: String, val displayLabel: String)

/** Language tags the app ships UI translations for, plus a few common partners. */
private val knownLanguages: Map<String, Pair<String, String>> = mapOf(
    "zh" to ("Simplified Chinese" to "中文"),
    "en" to ("English" to "English"),
    "pt" to ("Portuguese" to "Português"),
    "es" to ("Spanish" to "Español"),
    "fr" to ("French" to "Français"),
    "it" to ("Italian" to "Italiano"),
    "tr" to ("Turkish" to "Türkçe"),
    "ar" to ("Arabic" to "العربية"),
    "de" to ("German" to "Deutsch"),
    "ru" to ("Russian" to "Русский"),
    "hi" to ("Hindi" to "हिन्दी"),
    "ja" to ("Japanese" to "日本語"),
    "ko" to ("Korean" to "한국어"),
    "id" to ("Indonesian" to "Bahasa Indonesia"),
    "vi" to ("Vietnamese" to "Tiếng Việt"),
    "th" to ("Thai" to "ไทย"),
    "nl" to ("Dutch" to "Nederlands"),
    "pl" to ("Polish" to "Polski"),
)

private fun base(tag: String): String = tag.trim().lowercase(Locale.ROOT)
    .replace('_', '-')
    .substringBefore('-')

/**
 * Picks the translation target for reading a message: the app language, unless
 * the message is already in that language, in which case English (or Chinese
 * when the app language is English) keeps the result useful.
 */
internal fun translationTargetFor(appLanguageTag: String, sourceTag: String = ""): TranslationTarget {
    val app = base(appLanguageTag).ifBlank { "en" }
    val source = base(sourceTag)
    val target = if (source.isNotBlank() && source == app) {
        if (app == "en") "zh" else "en"
    } else {
        app
    }
    val (prompt, display) = knownLanguages[target]
        ?: target.replaceFirstChar { it.uppercase(Locale.ROOT) }.let { it to it }
    return TranslationTarget(promptLabel = prompt, displayLabel = display)
}
/** The language the app is currently showing, resolving the "system" sentinel. */
internal fun effectiveAppLanguage(context: android.content.Context): String {
    val saved = com.wa.beastclient.ui.theme.LocaleHelper.getSavedLanguage(context)
    return if (saved.isBlank() || saved.equals("system", ignoreCase = true)) {
        Locale.getDefault().toLanguageTag()
    } else {
        saved
    }
}
/**
 * Translate and Polish act on the draft, so tapping them should rewrite the
 * composer in place instead of opening the whole assistant sheet.
 */
internal fun runsInlineFor(action: ComposerAiAction, text: String): Boolean =
    text.isNotBlank() && (action == ComposerAiAction.TRANSLATE || action == ComposerAiAction.POLISH)