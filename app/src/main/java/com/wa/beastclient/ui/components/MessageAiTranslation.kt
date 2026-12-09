package com.wa.beastclient.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTextSize
import kotlinx.coroutines.launch

/**
 * The "translate this bubble" affordance. It sits right under an incoming
 * message so the button follows the bubble instead of hiding in a sheet.
 *
 * The chip is only drawn when an endpoint is configured and the switch in AI
 * settings is on; otherwise every bubble would carry a button that can only
 * fail. [translate] is injectable so the state machine can be tested without a
 * network.
 */
@Composable
fun MessageAiTranslationLine(
    messageId: String,
    text: String,
    modifier: Modifier = Modifier,
    translate: (suspend (String) -> String?)? = null,
) {
    val colors = LocalWaColors.current
    val context = LocalContext.current
    val prefs = remember { GlassxAi.prefs(context) }
    // An injected translator means the caller brings its own availability rules
    // (tests do this); only the production path checks the switches.
    if (translate == null && (!GlassxAi.bubbleTranslateEnabled(prefs) || !GlassxAi.configured(prefs))) return

    val scope = rememberCoroutineScope()
    // Where this message should land: the app language, or English/Chinese when the
    // message is already in the app language. Kept per message so re-tapping is cheap.
    val target = remember(text) {
        translationTargetFor(
            appLanguageTag = effectiveAppLanguage(context),
            sourceTag = com.wa.beastclient.ui.components.LanguageGuess.detect(text)?.code.orEmpty(),
        )
    }
    val cacheKey = remember(text, target) { target.promptLabel + "|" + text }
    val runTranslate: suspend (String) -> String? = translate ?: { input ->
        TranslationCache.get(cacheKey) ?: runCatching {
            GlassxAi.translateTo(prefs, input, target.promptLabel)
        }.getOrNull()?.also { TranslationCache.put(cacheKey, it) }
    }
    var state by remember(messageId) { mutableStateOf<AiLineState>(AiLineState.Idle) }
    var expanded by remember(messageId) { mutableStateOf(false) }

    fun start() {
        state = AiLineState.Busy
        scope.launch {
            val out = runTranslate(text)
            state = if (out.isNullOrBlank()) AiLineState.Failed else AiLineState.Done(out)
        }
    }

    // No chip when the bubble is already in the reader language.
    if (!showsBubbleTranslate(effectiveAppLanguage(context), com.wa.beastclient.ui.components.LanguageGuess.detect(text)?.code.orEmpty())) {
        return
    }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        when (val current = state) {
            is AiLineState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.brightGreen.copy(alpha = 0.10f),
                    border = BorderStroke(0.5.dp, colors.brightGreen.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .padding(start = 2.dp, top = 2.dp)
                        .clickable { start() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = colors.brightGreen,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            appString(R.string.chat_ai_translate_action),
                            color = colors.brightGreen,
                            fontSize = WuppTextSize.Caption,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            is AiLineState.Busy -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
                    CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                    Spacer(Modifier.width(6.dp))
                    Text(appString(R.string.chat_ai_translate_working), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                }
            }
            is AiLineState.Done -> {
                val long = current.translation.length > 90
                Column(modifier = Modifier.padding(start = 2.dp, end = 2.dp).padding(vertical = 2.dp)) {
                    Text(
                        appString(R.string.chat_ai_translate_into, target.displayLabel),
                        color = colors.brightGreen.copy(alpha = 0.8f),
                        fontSize = WuppTextSize.Caption,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                    Text(
                        current.translation,
                        color = colors.textSecondary,
                        fontSize = WuppTextSize.Caption,
                        maxLines = if (long && !expanded) 2 else Int.MAX_VALUE,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = long) { expanded = !expanded },
                    )
                    if (long) {
                        Text(
                            if (expanded) appString(R.string.chat_ai_translate_less) else appString(R.string.chat_ai_translate_more),
                            color = colors.brightGreen,
                            fontSize = WuppTextSize.Caption,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable { expanded = !expanded }
                                .padding(top = 2.dp),
                        )
                    }
                }
            }
            is AiLineState.Failed -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        appString(R.string.chat_ai_translate_failed),
                        color = colors.antiDeleteRed,
                        fontSize = WuppTextSize.Caption,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                    TextButton(
                        onClick = { start() },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    ) {
                        Text(appString(R.string.chat_ai_translate_retry), color = colors.brightGreen, fontSize = WuppTextSize.Caption)
                    }
                }
            }
        }
    }
}

private sealed interface AiLineState {
    data object Idle : AiLineState
    data object Busy : AiLineState
    data class Done(val translation: String) : AiLineState
    data object Failed : AiLineState
}
/** Small in-memory cache so the same bubble is not translated twice. */
internal object TranslationCache {
    private val entries = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 40
    }

    @Synchronized
    fun get(key: String): String? = entries[key]

    @Synchronized
    fun put(key: String, value: String) {
        entries[key] = value
    }
}
