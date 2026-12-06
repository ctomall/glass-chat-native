package com.wa.beastclient.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
 * [translate] is injectable so the state machine can be tested without an
 * endpoint; in the app it defaults to the configured AI provider.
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
    if (!GlassxAi.bubbleTranslateEnabled(GlassxAi.prefs(context))) return
    val scope = rememberCoroutineScope()
    val runTranslate: suspend (String) -> String? = translate ?: { input ->
        runCatching { GlassxAi.translate(GlassxAi.prefs(context), input) }.getOrNull()
    }
    var state by remember(messageId) { mutableStateOf<AiLineState>(AiLineState.Idle) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        when (val current = state) {
            is AiLineState.Idle -> {
                TextButton(
                    onClick = {
                        state = AiLineState.Busy
                        scope.launch {
                            val out = runTranslate(text)
                            state = if (out.isNullOrBlank()) AiLineState.Failed else AiLineState.Done(out)
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Text(
                        appString(R.string.chat_ai_translate_action),
                        color = colors.accentGreen,
                        fontSize = WuppTextSize.Caption,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            is AiLineState.Busy -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
                    CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = colors.accentGreen)
                    Spacer(Modifier.width(6.dp))
                    Text(appString(R.string.chat_ai_translate_working), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                }
            }
            is AiLineState.Done -> {
                Text(
                    current.translation,
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                    modifier = Modifier
                        .padding(start = 2.dp, end = 2.dp)
                        .padding(vertical = 2.dp),
                )
            }
            is AiLineState.Failed -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        appString(R.string.chat_ai_translate_failed),
                        color = Color(0xFFD97757),
                        fontSize = WuppTextSize.Caption,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    TextButton(
                        onClick = {
                            state = AiLineState.Busy
                            scope.launch {
                                val out = runTranslate(text)
                                state = if (out.isNullOrBlank()) AiLineState.Failed else AiLineState.Done(out)
                            }
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    ) {
                        Text(appString(R.string.chat_ai_translate_retry), color = colors.accentGreen, fontSize = WuppTextSize.Caption)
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
