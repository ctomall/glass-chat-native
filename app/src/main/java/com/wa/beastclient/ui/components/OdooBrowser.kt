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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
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

/** The messages of one Odoo chat, newest last, with the same direction rules. */
@Composable
fun OdooThreadScreen(
    chat: OdooBridge.Chat,
    repo: OdooRepository,
    onBack: () -> Unit,
) {
    val colors = LocalWaColors.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<OdooBridge.Message>>(emptyList()) }
    var pageSize by remember { mutableStateOf(50) }
    val messageListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val jumpScope = rememberCoroutineScope()
    // The thread shows the newest window first; earlier messages load on demand.
    val visibleMessages = messages.takeLast(pageSize)

    // Group into day headers so a long thread stays readable.
    val threadEntries = remember(visibleMessages) {
        val out = ArrayList<OdooThreadEntry>(visibleMessages.size + 4)
        val dividerBefore = unreadDividerMessageId(visibleMessages)
        var lastDay = ""
        visibleMessages.forEach { message ->
            val day = formatOdooDay(message.timestamp)
            if (day.isNotBlank() && day != lastDay) {
                out.add(OdooThreadEntry.Day(day))
                lastDay = day
            }
            if (message.id == dividerBefore) out.add(OdooThreadEntry.Divider)
            out.add(OdooThreadEntry.Msg(message))
        }
        out
    }
    var draft by remember { mutableStateOf("") }
    var aiAction by remember { mutableStateOf<ComposerAiAction?>(null) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var jidCopied by remember { mutableStateOf(false) }
    var menuMessage by remember { mutableStateOf<OdooBridge.Message?>(null) }
    // Flash the "copied" label briefly, then go back to the count.
    LaunchedEffect(jidCopied) {
        if (jidCopied) {
            kotlinx.coroutines.delay(1500)
            jidCopied = false
        }
    }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    // Kept so a failed send can be retried without retyping.
    var failedText by remember { mutableStateOf<String?>(null) }

    fun load() {
        loading = true
        error = null
        scope.launch {
            repo.messages(chat.key).fold(
                onSuccess = { messages = it.sortedBy { m -> m.timestamp } },
                onFailure = { error = it.message ?: it.javaClass.simpleName },
            )
            loading = false
        }
    }

    fun send() {
        val text = draft.trim()
        if (text.isBlank() || sending) return
        sending = true
        sendError = null
        scope.launch {
            repo.send(chat.key, text).fold(
                onSuccess = { id ->
                    messages = messages + OdooBridge.Message(
                        id = id.ifBlank { "local-${System.currentTimeMillis()}" },
                        chatKey = chat.key,
                        fromMe = true,
                        sender = "",
                        text = text,
                        timestamp = System.currentTimeMillis(),
                    )
                    failedText = null
                    draft = ""
                },
                onFailure = {
                    sendError = it.message ?: it.javaClass.simpleName
                    failedText = text
                },
            )
            sending = false
        }
    }

    LaunchedEffect(chat.key) { load() }

    // Reply ideas come from the on-device helper, so they cost nothing and work offline.
    LaunchedEffect(messages) {
        val lastIncoming = messages.lastOrNull { !it.fromMe }?.text.orEmpty()
        suggestions = if (lastIncoming.isBlank()) emptyList() else GlassxAi.localReplies(lastIncoming)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(chat.name.ifBlank { chat.key }, color = colors.textPrimary, fontSize = WuppTextSize.TitleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        jidCopied -> appString(R.string.odoo_jid_copied)
                        messages.isEmpty() -> chat.key
                        else -> com.wa.beastclient.core.i18n.AppStrings.getQuantity(R.plurals.odoo_thread_message_count, messages.size)
                    },
                    modifier = Modifier.clickable {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(chat.key))
                        jidCopied = true
                    },
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                )
            }
            IconButton(onClick = { load() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = appString(R.string.odoo_chats_refresh), tint = colors.brightGreen)
            }
        }

        Box(modifier = Modifier.weight(1f)) {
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
                messages.isEmpty() -> CenterBox {
                    Text(appString(R.string.odoo_thread_empty), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)
                }
                else -> LazyColumn(
                    state = messageListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                item(key = "load_earlier") {
                    if (messages.size > pageSize) {
                        androidx.compose.material3.TextButton(
                            onClick = { pageSize += 50 },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                appString(R.string.odoo_thread_load_earlier),
                                color = colors.brightGreen,
                                fontSize = WuppTextSize.BodySmall,
                            )
                        }
                    }
                }
                items(threadEntries, key = { entry ->
                    when (entry) {
                        is OdooThreadEntry.Day -> "day-${entry.label}"
                        is OdooThreadEntry.Divider -> "new-messages"
                        is OdooThreadEntry.Msg -> entry.message.id
                    }
                }) { entry ->
                    when (entry) {
                        is OdooThreadEntry.Day -> DayHeader(entry.label, colors)
                        is OdooThreadEntry.Divider -> NewMessagesDivider(colors)
                        is OdooThreadEntry.Msg -> MessageRow(entry.message, colors) { msg ->
                            menuMessage = msg
                        }
                    }
                }
                }
            }

            // A long thread starts at the top; this brings you back to the newest message.
            if (messages.isNotEmpty() && messageListState.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.brightGreen)
                        .clickable {
                            jumpScope.launch {
                                messageListState.animateScrollToItem(threadEntries.size)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "↓",
                        modifier = Modifier.semantics { contentDescription = appString(R.string.odoo_jump_latest) },
                        color = colors.appSurface,
                    )
                }
            }
        }

        sendError?.let { message ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(message, color = Color(0xFFD96459), fontSize = WuppTextSize.Caption, modifier = Modifier.weight(1f))
                failedText?.let { retry ->
                    Text(
                        appString(R.string.odoo_send_retry),
                        color = colors.brightGreen,
                        fontSize = WuppTextSize.Caption,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .background(colors.brightGreen.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .clickable {
                                draft = retry
                                sendError = null
                                send()
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (draft.isBlank() && suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.take(3).forEach { idea ->
                    Text(
                        idea,
                        color = colors.brightGreen,
                        fontSize = WuppTextSize.Caption,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier
                            .background(colors.brightGreen.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .clickable { draft = idea }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        AiComposerBar(
            draft = draft,
            placeholder = appString(R.string.odoo_thread_hint),
            sending = sending,
            onDraftChange = { draft = it },
            onSend = { send() },
            onAiAction = { aiAction = it },
        )

        if (aiAction != null) {
            GlassxAiSheet(
                chatTitle = chat.name.ifBlank { chat.key },
                lines = messages.map { m -> GlassxAi.Line(m.fromMe, if (m.fromMe) "" else m.sender, m.text) },
                draft = draft,
                colors = colors,
                onDismiss = { aiAction = null },
                onUseDraft = { picked -> draft = picked; aiAction = null },
                initialAction = aiAction,
            )

        }

        // Long press opens a small menu: copy the text or drop it in the composer.
        menuMessage?.let { msg ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { menuMessage = null },
                title = {
                    Text(
                        msg.text.replace('\n', ' ').let { if (it.length > 60) it.take(60) + "…" else it },
                        color = colors.textPrimary,
                        fontSize = WuppTextSize.BodyLarge,
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(msg.text))
                        jidCopied = true
                        menuMessage = null
                    }) {
                        Text(appString(R.string.odoo_message_copy), color = colors.brightGreen)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        draft = msg.text
                        menuMessage = null
                    }) {
                        Text(appString(R.string.odoo_message_use), color = colors.brightGreen)
                    }
                },
            )
        }
    }
}
@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: OdooBridge.Message,
    colors: com.wa.beastclient.ui.theme.WaColors,
    onLongPress: (OdooBridge.Message) -> Unit = {},
) {
    val bubble = if (message.fromMe) colors.outgoingBubble else colors.incomingBubble
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(WuppRadius.Large),
            color = bubble,
            // Long press copies the text; the header flashes the confirmation.
            modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { onLongPress(message) }),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!message.fromMe && message.sender.isNotBlank()) {
                    Text(message.sender, color = colors.brightGreen, fontSize = WuppTextSize.Caption, fontWeight = FontWeight.Medium)
                }
                Text(message.text, color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge)
                if (message.timestamp > 0L) {
                    Text(
                        formatOdooTime(message.timestamp),
                        color = colors.textSecondary,
                        fontSize = WuppTextSize.Caption,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
    }
}
@Composable
private fun CenterBox(content: @Composable () -> Unit) {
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
private fun DayHeader(label: String, colors: com.wa.beastclient.ui.theme.WaColors) {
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
private fun NewMessagesDivider(colors: com.wa.beastclient.ui.theme.WaColors) {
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
private fun ChatGroupHeader(label: String, colors: com.wa.beastclient.ui.theme.WaColors) {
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
