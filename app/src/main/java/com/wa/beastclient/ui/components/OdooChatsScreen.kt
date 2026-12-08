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

/**
 * Read-only list of the chats the Odoo module knows about. This is deliberately
 * separate from the local bridge chat list: nothing here writes to the Room
 * database, so the two modes cannot corrupt each other.
 */
@Composable
fun OdooChatsScreen(
    repo: OdooRepository,
    onBack: () -> Unit,
    syncToLocal: (suspend () -> Result<OdooSync.SyncResult>)? = null,
    onOpenLocalList: () -> Unit = {},
    configured: Boolean = true,
    onThreadOpened: (OdooBridge.Chat) -> Unit = {},
) {
    val colors = LocalWaColors.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var chats by remember { mutableStateOf<List<OdooBridge.Chat>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }
    var refreshedAt by remember { mutableStateOf("") }
    var syncedSomething by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    var syncStatus by remember { mutableStateOf<String?>(null) }

    fun runSync() {
        val job = syncToLocal ?: return
        if (syncing) return
        syncing = true
        syncStatus = null
        scope.launch {
            job().fold(
                onSuccess = { result ->
                    syncStatus = buildString {
                        syncedSomething = true
                        append(
                            appString(
                                R.string.odoo_sync_done_full,
                                com.wa.beastclient.core.i18n.AppStrings.getQuantity(R.plurals.odoo_sync_chats, result.chats),
                                com.wa.beastclient.core.i18n.AppStrings.getQuantity(R.plurals.odoo_sync_messages, result.messages),
                            )
                        )
                        if (result.failed.isNotEmpty()) {
                            append(" · ")
                            append(appString(R.string.odoo_sync_partial, result.failed.size, result.failed.joinToString(", ")))
                        }
                    }
                },
                onFailure = { err -> syncStatus = appString(R.string.odoo_sync_failed, err.message ?: err.javaClass.simpleName) },
            )
            syncing = false
        }
    }


    var openChat by remember { mutableStateOf<OdooBridge.Chat?>(null) }

    fun load() {
        loading = true
        error = null
        scope.launch {
            repo.chats().fold(
                onSuccess = { chats = it; refreshedAt = formatOdooTime(System.currentTimeMillis()) },
                onFailure = { error = it.message ?: it.javaClass.simpleName },
            )
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    openChat?.let { chat ->
        // Opening the thread clears its badge right away, and reports it so the
        // caller can persist the read state.
        LaunchedEffect(chat.key) {
            chats = chats.map { if (it.key == chat.key) it.copy(unread = 0) else it }
            onThreadOpened(chat)
        }
        OdooThreadScreen(
            chat = chat,
            repo = repo,
            onBack = { openChat = null },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = appString(R.string.odoo_back),
                tint = colors.textPrimary,
            )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    appString(R.string.odoo_chats_title),
                    color = colors.textPrimary,
                    fontSize = WuppTextSize.TitleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (refreshedAt.isBlank()) appString(R.string.odoo_chats_subtitle)
                    else appString(R.string.odoo_chats_subtitle) + " · " + appString(R.string.odoo_chats_updated, refreshedAt),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                )
            }
            IconButton(onClick = { load() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = appString(R.string.odoo_chats_refresh), tint = colors.brightGreen)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(appString(R.string.odoo_chats_search_hint), fontSize = WuppTextSize.BodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(WuppRadius.Large),
                modifier = Modifier.weight(1f),
            )
            FilterPill(appString(R.string.odoo_filter_all), active = !unreadOnly, colors = colors) { unreadOnly = false }
            FilterPill(appString(R.string.odoo_filter_unread), active = unreadOnly, colors = colors) { unreadOnly = true }
        }

        if (syncToLocal != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.material3.TextButton(onClick = { runSync() }, enabled = !syncing) {
                    Text(appString(R.string.odoo_sync_button), color = colors.brightGreen, fontSize = WuppTextSize.BodySmall)
                }
                if (syncing) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                }
                syncStatus?.let { Text(it, color = colors.textSecondary, fontSize = WuppTextSize.Caption) }
                if (syncedSomething) {
                    androidx.compose.material3.TextButton(onClick = onOpenLocalList) {
                        Text(
                            appString(R.string.odoo_sync_view),
                            color = colors.brightGreen,
                            fontSize = WuppTextSize.Caption,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }



    // Newest chat first; chats without a timestamp keep a stable name order.
    val orderedChats = sortOdooChats(chats)
    val visibleChats = orderedChats.filter { chat ->
        (chat.name.contains(query, ignoreCase = true) || chat.key.contains(query, ignoreCase = true)) &&
            (!unreadOnly || chat.unread > 0)
    }

    // Newest chat first; chats without a timestamp keep a stable name order.

    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            scope.launch {
                repo.chats().fold(
                    onSuccess = {
                        chats = it
                        error = null
                        refreshedAt = formatOdooTime(System.currentTimeMillis())
                    },
                    onFailure = { error = it.message ?: it.javaClass.simpleName },
                )
                refreshing = false
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            loading -> CenterBox {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.brightGreen)
            }
            error != null -> Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(error!!, color = Color(0xFFD96459), fontSize = WuppTextSize.BodySmall)
                Text(
                    appString(R.string.odoo_chats_retry),
                    color = colors.brightGreen,
                    fontSize = WuppTextSize.BodySmall,
                    modifier = Modifier.padding(top = 10.dp).clickable { load() },
                )
            }
            visibleChats.isEmpty() && !configured -> Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    appString(R.string.odoo_not_connected),
                    color = colors.textPrimary,
                    fontSize = WuppTextSize.BodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    appString(R.string.odoo_not_connected_hint),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.BodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
                androidx.compose.material3.TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) {
                    Text(appString(R.string.odoo_open_settings), color = colors.brightGreen, fontSize = WuppTextSize.BodySmall)
                }
            }
            visibleChats.isEmpty() -> CenterBox {
                Text(appString(R.string.odoo_chats_empty), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Sticky headings keep the current bucket visible while scrolling.
                for (entry in groupOdooChatsByDay(visibleChats)) {
                    when (entry) {
                        is OdooChatGroup.Header -> stickyHeader(key = entry.key) {
                            ChatGroupHeader(entry.label, colors)
                        }
                        is OdooChatGroup.Row -> item(key = entry.key) {
                            ChatRow(entry.chat, colors) { openChat = entry.chat }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun FilterPill(
    label: String,
    active: Boolean,
    colors: com.wa.beastclient.ui.theme.WaColors,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (active) colors.appSurface else colors.textSecondary,
        fontSize = WuppTextSize.Caption,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(
                if (active) colors.brightGreen else colors.textSecondary.copy(alpha = 0.12f),
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun ChatRow(
chat: OdooBridge.Chat, colors: com.wa.beastclient.ui.theme.WaColors, onClick: () -> Unit) {
    val cardColor = if (colors.isDark) Color(0xFF1A1B1E) else colors.elevatedBar
    Surface(
        shape = RoundedCornerShape(WuppRadius.XLarge),
        color = cardColor,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(38.dp).background(colors.brightGreen.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    chat.name.take(1).uppercase().ifBlank { "?" },
                    color = colors.brightGreen,
                    fontSize = WuppTextSize.BodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(chat.name.ifBlank { chat.key }, color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge)
                Text(
                    chat.lastText.ifBlank { chat.key },
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            if (chat.lastTimestamp > 0L) {
                Text(
                    formatOdooTime(chat.lastTimestamp),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                )
                Spacer(Modifier.width(8.dp))
            }

            if (chat.unread > 0) {
                Box(
                    modifier = Modifier.background(colors.brightGreen, CircleShape).padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(chat.unread.toString(), color = colors.appSurface, fontSize = WuppTextSize.Caption, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

