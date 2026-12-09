package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize
import com.wa.beastclient.ui.theme.contrastingContentColor

/**
 * The translate drawer: same docked look as the attachment tray (full width,
 * dark sheet, rounded top corners, pill buttons) with the preview inside a tile
 * so long text stays readable.
 */
@Composable
fun TranslateDock(
    targetLabel: String,
    preview: String,
    busy: Boolean,
    failed: Boolean,
    onUndo: () -> Unit,
    onReplace: () -> Unit,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    val colors = LocalWaColors.current
    val sheetBg = if (colors.isDark) Color(0xFF0A0C0E) else colors.appSurface
    val tileBg = if (colors.isDark) Color(0xFF161A1D) else Color(0xFFF0F3F6)
    val labelColor = if (colors.isDark) Color(0xFFB8C0C7) else colors.textSecondary

    Column(
        modifier = modifier
            .then(if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(sheetBg)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = colors.brightGreen,
                modifier = Modifier.size(16.dp),
            )
            Text(
                buildString {
                    append(appString(R.string.chat_ai_translate_action))
                    if (targetLabel.isNotBlank()) append(" · ").append(targetLabel)
                },
                color = labelColor,
                fontSize = WuppTextSize.Body,
                fontWeight = FontWeight.Medium,
            )
        }

        Box(
            modifier = Modifier
                .then(if (fillHeight) Modifier.weight(1f) else Modifier.heightIn(min = 64.dp, max = 200.dp))
                .fillMaxWidth()
                .clip(RoundedCornerShape(WuppRadius.Medium))
                .background(tileBg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            when {
                busy -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                    Text(
                        appString(R.string.chat_ai_translate_working),
                        color = colors.textSecondary,
                        fontSize = WuppTextSize.BodySmall,
                    )
                }
                failed || preview.isBlank() -> Text(
                    appString(R.string.chat_ai_translate_failed),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.BodySmall,
                )
                else -> Text(
                    preview,
                    color = colors.textPrimary,
                    fontSize = WuppTextSize.BodyLarge,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DockPill(
                label = appString(R.string.composer_ai_undo),
                active = false,
                enabled = true,
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = onUndo,
            )
            DockPill(
                label = appString(R.string.composer_ai_replace),
                active = true,
                enabled = !busy && preview.isNotBlank(),
                colors = colors,
                modifier = Modifier.weight(1f),
                onClick = onReplace,
            )
        }
    }
}

@Composable
private fun DockPill(
    label: String,
    active: Boolean,
    enabled: Boolean,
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
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = WuppTextSize.Body, fontWeight = FontWeight.Medium)
    }
}
