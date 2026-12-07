package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTextSize

/**
 * Small label on a chat row that says which bridge the chat came from. Local
 * chats have no label; only the odd one out is marked.
 */
@Composable
fun SourceBadge(provider: String, modifier: Modifier = Modifier) {
    if (provider == "local" || provider.isBlank()) return
    val colors = LocalWaColors.current
    Text(
        text = provider.uppercase(),
        color = colors.brightGreen,
        fontSize = WuppTextSize.Caption,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(colors.brightGreen.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}
/**
 * Which page a chat row should open. Kept out of HomeScreen so the rule is
 * testable: Odoo chats never open the local chat page, because the local page
 * would try to speak the on-phone protocol for a chat it cannot reach.
 */
object ChatRouting {
    fun opensOdooThread(provider: String): Boolean = provider == "odoo"

    fun odooChatKey(jid: String): String = jid.removePrefix(OdooSync.JID_PREFIX)
}
/** Which bridge a chat came from, for the home list filter. */
enum class SourceFilter { ALL, LOCAL, ODOO }

/** Pure filter so the rule can be tested without composing the list. */
fun filterBySource(
    chats: List<com.wa.beastclient.data.db.ChatEntity>,
    filter: SourceFilter,
): List<com.wa.beastclient.data.db.ChatEntity> = when (filter) {
    SourceFilter.ALL -> chats
    SourceFilter.LOCAL -> chats.filter { it.provider != "odoo" }
    SourceFilter.ODOO -> chats.filter { it.provider == "odoo" }
}
/** All / Local / Odoo selector shown above the home chat list. */
@androidx.compose.runtime.Composable
fun SourceFilterRow(
    selected: SourceFilter,
    onSelect: (SourceFilter) -> Unit,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    allCount: Int? = null,
    localCount: Int? = null,
    odooCount: Int? = null,
) {
    val colors = LocalWaColors.current
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            // Long labels scroll sideways instead of squeezing every chip.
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            Triple(SourceFilter.ALL, com.wa.beastclient.R.string.odoo_filter_all, allCount),
            Triple(SourceFilter.LOCAL, com.wa.beastclient.R.string.bridge_modes_local, localCount),
            Triple(SourceFilter.ODOO, com.wa.beastclient.R.string.bridge_modes_odoo, odooCount),
        ).forEach { (filter, labelRes, count) ->
            val active = filter == selected
            val label = com.wa.beastclient.core.i18n.appString(labelRes)
            Text(
                text = if (count == null) label else "$label · $count",
                color = if (active) colors.appSurface else colors.textSecondary,
                fontSize = WuppTextSize.Caption,
                fontWeight = FontWeight.Medium,
                modifier = androidx.compose.ui.Modifier
                    .background(
                        if (active) colors.brightGreen else colors.textSecondary.copy(alpha = 0.12f),
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable { onSelect(filter) },
            )
        }
    }
}
