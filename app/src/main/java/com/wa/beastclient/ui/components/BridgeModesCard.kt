package com.wa.beastclient.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize

/**
 * Shows the two ways this app can talk to WhatsApp: the on-phone bridge, and the
 * Odoo module. Both can be configured at once; this card is where the user sees
 * which ones are live.
 */
@Composable
fun BridgeModesCard(
    localJid: String,
    odooConfigured: Boolean,
    localCount: Int = 0,
    odooCount: Int = 0,
    onOpenOdoo: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWaColors.current
    val cardColor = if (colors.isDark) Color(0xFF1A1B1E) else colors.elevatedBar
    val localReady = localJid.isNotBlank()
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(WuppRadius.XLarge),
        color = cardColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                appString(R.string.bridge_modes_title),
                color = colors.textPrimary,
                fontSize = WuppTextSize.BodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                appString(R.string.bridge_modes_hint),
                color = colors.textSecondary,
                fontSize = WuppTextSize.Caption,
            )
            Spacer(modifier = Modifier.padding(top = 8.dp))
            ModeRow(
                name = appString(R.string.bridge_modes_local),
                detail = buildString {
                    append(if (localReady) localJid else appString(R.string.bridge_modes_local_off))
                    if (localCount > 0) append(" · ").append(appString(R.string.bridge_modes_counts, localCount))
                },
                ready = localReady,
                colors = colors,
            )
            Spacer(modifier = Modifier.padding(top = 6.dp))
            ModeRow(
                name = appString(R.string.bridge_modes_odoo),
                detail = buildString {
                    append(if (odooConfigured) appString(R.string.bridge_modes_odoo_on) else appString(R.string.bridge_modes_odoo_off))
                    if (odooCount > 0) append(" · ").append(appString(R.string.bridge_modes_counts, odooCount))
                },
                ready = odooConfigured,
                colors = colors,
                onClick = onOpenOdoo,
            )
        }
    }
}

@Composable
private fun ModeRow(
    name: String,
    detail: String,
    ready: Boolean,
    colors: com.wa.beastclient.ui.theme.WaColors,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(if (ready) colors.brightGreen else colors.textSecondary.copy(alpha = 0.35f), CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = colors.textPrimary, fontSize = WuppTextSize.BodySmall, fontWeight = FontWeight.Medium)
            Text(detail, color = colors.textSecondary, fontSize = WuppTextSize.Caption)
        }
    }
}
