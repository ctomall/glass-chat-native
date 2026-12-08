package com.wa.beastclient.ui.components

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.launch

/** Where the Odoo browser reads from; injectable so screens can be tested. */
interface OdooRepository {
    suspend fun chats(): Result<List<OdooBridge.Chat>>
    suspend fun messages(chatKey: String, since: String = ""): Result<List<OdooBridge.Message>>
    suspend fun send(chatKey: String, text: String): Result<String>
}

/** The real repository: reads and sends through [OdooBridge] with the stored settings. */
class OdooBridgeRepository(private val prefs: SharedPreferences) : OdooRepository {
    override suspend fun chats(): Result<List<OdooBridge.Chat>> = runCatching { OdooBridge.chats(prefs) }
    override suspend fun messages(chatKey: String, since: String): Result<List<OdooBridge.Message>> =
        runCatching { OdooBridge.messages(prefs, chatKey, since) }
    override suspend fun send(chatKey: String, text: String): Result<String> =
        runCatching { OdooBridge.send(prefs, chatKey, text) }
}

@Composable
internal fun CenterBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/** Time shown under a module message, in the phone's own format. */
internal fun formatOdooTime(timestamp: Long): String {
    val formatter = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
    return formatter.format(java.util.Date(timestamp))
}
/** Day bucket for the thread separators: Today / Yesterday / a short date. */
internal fun formatOdooDay(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    if (timestamp <= 0L) return ""
    val zone = java.util.TimeZone.getDefault()
    fun startOfDay(ts: Long): Long {
        val cal = java.util.Calendar.getInstance(zone)
        cal.timeInMillis = ts
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
    val day = startOfDay(timestamp)
    val today = startOfDay(now)
    val dayMs = 24L * 60L * 60L * 1000L
    return when {
        day == today -> com.wa.beastclient.core.i18n.appString(com.wa.beastclient.R.string.odoo_day_today)
        day == today - dayMs -> com.wa.beastclient.core.i18n.appString(com.wa.beastclient.R.string.odoo_day_yesterday)
        else -> java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(timestamp))
    }
}
/** One row in the thread: either a day separator or a message. */
internal sealed interface OdooThreadEntry {
    data class Day(val label: String) : OdooThreadEntry
    data class Msg(val message: OdooBridge.Message) : OdooThreadEntry
    data object Divider : OdooThreadEntry
}

@Composable
internal fun DayHeader(label: String, colors: com.wa.beastclient.ui.theme.WaColors) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = colors.textSecondary,
            fontSize = WuppTextSize.Caption,
            modifier = Modifier
                .background(colors.textSecondary.copy(alpha = 0.10f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}
/** Newest first, then by name, so the list order is stable between refreshes. */
internal fun sortOdooChats(chats: List<OdooBridge.Chat>): List<OdooBridge.Chat> =
    chats.sortedWith(
        compareByDescending<OdooBridge.Chat> { it.lastTimestamp }
            .thenBy { it.name.lowercase() }
    )
/**
 * The message that starts the unread run: the first incoming message after the
 * last one I sent. Null when the conversation ends with my own message.
 */
internal fun unreadDividerMessageId(messages: List<OdooBridge.Message>): String? {
    val lastMine = messages.indexOfLast { it.fromMe }
    if (lastMine < 0) return null
    return messages.drop(lastMine + 1).firstOrNull { !it.fromMe }?.id
}

@Composable
internal fun NewMessagesDivider(colors: com.wa.beastclient.ui.theme.WaColors) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = colors.brightGreen.copy(alpha = 0.5f),
        )
        Text(
            appString(R.string.odoo_new_messages),
            color = colors.brightGreen,
            fontSize = WuppTextSize.Caption,
            fontWeight = FontWeight.Medium,
        )
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = colors.brightGreen.copy(alpha = 0.5f),
        )
    }
}
/** A chat list row: a time bucket heading or a chat. */
internal sealed interface OdooChatGroup {
    val key: String
    data class Header(val label: String) : OdooChatGroup { override val key: String get() = "g-$label" }
    data class Row(val chat: OdooBridge.Chat) : OdooChatGroup { override val key: String get() = "c-${chat.key}" }
}

/**
 * Buckets the list into Today, Yesterday, This week and Earlier. Chats without
 * a timestamp go to the last bucket so they stay reachable.
 */
internal fun groupOdooChatsByDay(chats: List<OdooBridge.Chat>, now: Long = System.currentTimeMillis()): List<OdooChatGroup> {
    val out = ArrayList<OdooChatGroup>(chats.size + 4)
    var lastBucket = ""
    for (chat in sortOdooChats(chats)) {
        val bucket = when {
            chat.lastTimestamp <= 0L -> appString(R.string.odoo_group_earlier)
            sameDay(chat.lastTimestamp, now) -> appString(R.string.odoo_day_today)
            sameDay(chat.lastTimestamp, now - 86_400_000L) -> appString(R.string.odoo_day_yesterday)
            now - chat.lastTimestamp <= 7 * 86_400_000L -> appString(R.string.odoo_group_week)
            else -> appString(R.string.odoo_group_earlier)
        }
        if (bucket != lastBucket) {
            out.add(OdooChatGroup.Header(bucket))
            lastBucket = bucket
        }
        out.add(OdooChatGroup.Row(chat))
    }
    return out
}

/** True when both instants fall on the same calendar day in the device zone. */
internal fun sameDay(a: Long, b: Long): Boolean {
    val calA = java.util.Calendar.getInstance().apply { timeInMillis = a }
    val calB = java.util.Calendar.getInstance().apply { timeInMillis = b }
    return calA.get(java.util.Calendar.YEAR) == calB.get(java.util.Calendar.YEAR) &&
        calA.get(java.util.Calendar.DAY_OF_YEAR) == calB.get(java.util.Calendar.DAY_OF_YEAR)
}

@Composable
internal fun ChatGroupHeader(label: String, colors: com.wa.beastclient.ui.theme.WaColors) {
    Text(
        label,
        color = colors.textSecondary,
        fontSize = WuppTextSize.Caption,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            // A solid fill keeps the pinned heading readable over the cards below it.
            .fillMaxWidth()
            .background(colors.appSurface)
            .padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
    )
}

