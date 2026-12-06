package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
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