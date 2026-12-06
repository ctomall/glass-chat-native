package com.wa.beastclient.ui.components

/**
 * Cheap, offline language guess for a chat partner.
 *
 * The assistant needs a hint before it can offer "translate before sending",
 * and asking the model every time would cost a request per keystroke. This
 * looks at the scripts and the few words that carry the most signal, and says
 * "I do not know" when the text is too short or ambiguous.
 */
object LanguageGuess {

    data class Result(val code: String, val label: String, val confident: Boolean)

    private val latinMarkers: List<Triple<String, String, List<String>>> = listOf(
        Triple("pt", "Portuguese", listOf("você", "não", "obrigado", "obrigada", "pedido", "unidades", "prazo", "entrega", "olá", "tudo", "bom", "dia", "para")),
        Triple("es", "Spanish", listOf("hola", "gracias", "por", "favor", "pedido", "unidades", "plazo", "entrega", "usted", "nosotros", "mañana", "muy")),
        Triple("fr", "French", listOf("bonjour", "merci", "vous", "nous", "commande", "livraison", "délai", "s'il", "plaît", "très", "avec")),
        Triple("de", "German", listOf("hallo", "danke", "bitte", "bestellung", "lieferung", "wir", "nicht", "und", "sehr", "mit")),
        Triple("it", "Italian", listOf("ciao", "grazie", "prego", "ordine", "consegna", "tempo", "molto", "sono", "con")),
        Triple("en", "English", listOf("hello", "thanks", "please", "order", "delivery", "units", "the", "and", "with", "would")),
        Triple("tr", "Turkish", listOf("merhaba", "teşekkür", "sipariş", "teslimat", "lütfen", "bir", "için", "çok")),
        Triple("id", "Indonesian", listOf("halo", "terima", "kasih", "pesanan", "pengiriman", "untuk", "yang", "dengan")),
    )

    // Scripts give an answer from a single word.
    private val scriptRanges: List<Triple<CharRange, String, String>> = listOf(
        Triple('\u0600'..'\u06FF', "ar", "Arabic"),
        Triple('\u0900'..'\u097F', "hi", "Hindi"),
        Triple('\u0E00'..'\u0E7F', "th", "Thai"),
        Triple('\u0400'..'\u04FF', "ru", "Russian"),
        Triple('\uAC00'..'\uD7AF', "ko", "Korean"),
        Triple('\u3040'..'\u30FF', "ja", "Japanese"),
    )

    fun detect(text: String): Result? {
        val trimmed = text.trim()
        if (trimmed.length < 6) return null

        val letters = trimmed.count { it.isLetter() }
        if (letters < 4) return null

        // Non-Latin scripts win outright.
        for ((range, code, label) in scriptRanges) {
            val hits = trimmed.count { it in range }
            if (hits >= maxOf(2, letters / 3)) return Result(code, label, true)
        }

        // CJK: kana already handled above, so Han here means Chinese.
        val han = trimmed.count { it in '\u4E00'..'\u9FFF' }
        if (han >= 2 && han >= letters / 2) return Result("zh", "Chinese", true)

        val lower = trimmed.lowercase()
        val scores = latinMarkers.map { (code, label, words) ->
            Triple(code, label, words.count { word -> lower.contains(word) })
        }.sortedByDescending { it.third }

        val best = scores.first()
        val second = scores.getOrNull(1)
        if (best.third == 0) return null
        val confident = best.third >= 2 && (second == null || best.third > second.third)
        return Result(best.first, best.second, confident)
    }

    /** Language to offer as a translation target: only when we are reasonably sure. */
    fun confidentTarget(text: String): Result? = detect(text)?.takeIf { it.confident }
}
