package com.wa.beastclient.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize

/**
 * The AI actions offered above the composer.
 */
enum class ComposerAiAction { SUMMARY, REPLIES, POLISH, TRANSLATE }

/**
 * A composer that behaves like a small sheet: the field grows when focused and
 * the AI chips slide in underneath it. The chips are the trigger for the
 * assistant sheet, which itself is a bottom sheet, so the panel always sits
 * attached to the composer instead of covering the screen from the middle.
 */
@Composable
fun AiComposerBar(
    draft: String,
    placeholder: String,
    sending: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onAiAction: (ComposerAiAction) -> Unit,
    modifier: Modifier = Modifier,
    expandWhen: Boolean = draft.isNotBlank(),
) {
    val colors = LocalWaColors.current
    var focused by remember { mutableStateOf(false) }
    val expanded = focused || expandWhen
    val shape = RoundedCornerShape(if (expanded) 22.dp else 26.dp)

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AiChip(appString(R.string.composer_ai_summary), Icons.Rounded.AutoAwesome, colors.brightGreen) {
                    onAiAction(ComposerAiAction.SUMMARY)
                }
                AiChip(appString(R.string.composer_ai_replies), Icons.Rounded.AutoAwesome, colors.brightGreen) {
                    onAiAction(ComposerAiAction.REPLIES)
                }
                AiChip(appString(R.string.composer_ai_translate), Icons.Rounded.Translate, colors.brightGreen) {
                    onAiAction(ComposerAiAction.TRANSLATE)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (colors.isDark) Color(0xFF1B1F24) else colors.elevatedBar,
                    shape,
                )
                .padding(start = 14.dp, end = 4.dp, top = if (expanded) 10.dp else 6.dp, bottom = if (expanded) 10.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (draft.isBlank()) {
                    Text(
                        placeholder,
                        color = colors.textSecondary,
                        fontSize = WuppTextSize.BodySmall,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge),
                    cursorBrush = SolidColor(colors.brightGreen),
                    maxLines = if (expanded) 5 else 1,
                    interactionSource = remember { MutableInteractionSource() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        if (draft.isNotBlank()) colors.brightGreen else colors.textSecondary.copy(alpha = 0.25f),
                        CircleShape,
                    )
                    .clickable(enabled = draft.isNotBlank() && !sending) { onSend() },
                contentAlignment = Alignment.Center,
            ) {
                if (sending) {
                    androidx.compose.material3.CircularProgressIndicator(
                        Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.appSurface,
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = appString(R.string.odoo_thread_send),
                        tint = colors.appSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = LocalWaColors.current
    Row(
        modifier = Modifier
            .background(tint.copy(alpha = 0.12f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = tint, fontSize = WuppTextSize.Caption, fontWeight = FontWeight.Medium)
    }
}
/** The three AI chips on their own, for screens that keep their own composer. */
@Composable
fun ComposerAiChips(
    visible: Boolean,
    onAction: (ComposerAiAction) -> Unit,
    hasDraft: Boolean = false,
    configured: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWaColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Row(
            modifier = modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AiChip(appString(R.string.composer_ai_summary), Icons.Rounded.AutoAwesome, colors.brightGreen) {
                onAction(ComposerAiAction.SUMMARY)
            }
            AiChip(appString(R.string.composer_ai_replies), Icons.Rounded.AutoAwesome, colors.brightGreen) {
                onAction(ComposerAiAction.REPLIES)
            }
            // Translate and Polish need the endpoint; the other two work on the phone.
            if (configured) {
                AiChip(appString(R.string.composer_ai_translate), Icons.Rounded.Translate, colors.brightGreen) {
                    onAction(ComposerAiAction.TRANSLATE)
                }
            }
            // Polish only makes sense when there is something to polish.
            if (hasDraft && configured) {
                AiChip(appString(R.string.composer_ai_polish), Icons.Rounded.AutoAwesome, colors.brightGreen) {
                    onAction(ComposerAiAction.POLISH)
                }
            }
        }
    }
}
