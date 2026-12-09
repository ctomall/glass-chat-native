package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize
import com.wa.beastclient.ui.theme.contrastingContentColor

/**
 * Sits under the composer once the field is active: the translated draft, a
 * button to translate again, and one to put the translation into the box.
 * Colours and type come from the app theme, buttons use the app's pill shape.
 */
@Composable
fun ComposerTranslateBar(
    preview: String,
    targetLabel: String,
    busy: Boolean,
    failed: Boolean,
    canReplace: Boolean,
    onTranslate: () -> Unit,
    onReplace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWaColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp)
            .clip(RoundedCornerShape(WuppRadius.Medium))
            .background(colors.elevatedBar.copy(alpha = if (colors.isDark) 0.55f else 0.9f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = colors.brightGreen,
                modifier = Modifier.size(14.dp),
            )
            Text(
                buildString {
                    append(appString(R.string.chat_ai_translate_action))
                    if (targetLabel.isNotBlank()) append(" · ").append(targetLabel)
                },
                color = colors.textSecondary,
                fontSize = WuppTextSize.Caption,
            )
        }

        when {
            busy -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                Text(
                    appString(R.string.chat_ai_translate_working),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.BodySmall,
                )
            }
            failed -> Text(
                appString(R.string.chat_ai_translate_failed),
                color = colors.textSecondary,
                fontSize = WuppTextSize.BodySmall,
            )
            preview.isBlank() -> Text(
                appString(R.string.composer_ai_hint_tap_translate),
                color = colors.textSecondary,
                fontSize = WuppTextSize.BodySmall,
            )
            else -> Text(
                preview,
                color = colors.textPrimary,
                fontSize = WuppTextSize.Body,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarPill(
                label = appString(R.string.chat_ai_translate_action),
                enabled = !busy,
                active = false,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = onTranslate,
            )
            BarPill(
                label = appString(R.string.composer_ai_replace),
                enabled = canReplace && !busy,
                active = true,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = onReplace,
            )
        }
    }
}

@Composable
private fun BarPill(
    label: String,
    enabled: Boolean,
    active: Boolean,
    colors: com.wa.beastclient.ui.theme.WaColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        !enabled -> colors.textSecondary.copy(alpha = 0.08f)
        active -> colors.brightGreen
        else -> colors.textSecondary.copy(alpha = 0.12f)
    }
    val fg = when {
        !enabled -> colors.textSecondary.copy(alpha = 0.5f)
        active -> colors.brightGreen.contrastingContentColor()
        else -> colors.textPrimary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = WuppTextSize.BodySmall, fontWeight = FontWeight.Medium)
    }
}
