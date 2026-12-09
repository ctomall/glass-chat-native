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

    // When the module points at an unread message outside the window, grow it so the
    // divider can be drawn instead of silently falling back to a guess.
    LaunchedEffect(messages, chat.unreadFrom) {
        val idx = messages.indexOfFirst { it.id == chat.unreadFrom }
        if (idx >= 0) {
            val needed = messages.size - idx + 4
            if (needed > pageSize) pageSize = needed
        }
    }

    // Group into day headers so a long thread stays readable.
    val threadEntries = remember(visibleMessages) {
        val out = ArrayList<OdooThreadEntry>(visibleMessages.size + 4)
        // Prefer the module pointer when it matches a loaded message; otherwise guess locally.
        val moduleDivider = chat.unreadFrom.takeIf { id -> visibleMessages.any { it.id == id } }
        val dividerBefore = moduleDivider ?: unreadDividerMessageId(visibleMessages)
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
    val context = androidx.compose.ui.platform.LocalContext.current
    var menuTranslation by remember { mutableStateOf("") }
    var menuBusy by remember { mutableStateOf(false) }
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
                Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = appString(R.string.odoo_back),
                tint = colors.textPrimary,
            )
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
                    Text(error!!, color = colors.antiDeleteRed, fontSize = WuppTextSize.BodySmall)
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
                Text(message, color = colors.antiDeleteRed, fontSize = WuppTextSize.Caption, modifier = Modifier.weight(1f))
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

        // Long press opens a short action list: copy, reuse, or translate this message.
        menuMessage?.let { msg ->
            val prefs = remember { GlassxAi.prefs(context) }
            val canTranslate = GlassxAi.configured(prefs)
            val target = remember(msg.text) {
                translationTargetFor(
                    appLanguageTag = effectiveAppLanguage(context),
                    sourceTag = LanguageGuess.detect(msg.text)?.code.orEmpty(),
                )
            }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { menuMessage = null },
                title = {
                    Text(
                        msg.text.replace('\n', ' ').let { if (it.length > 60) it.take(60) + "…" else it },
                        color = colors.textPrimary,
                        fontSize = WuppTextSize.BodyLarge,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // One tap per action, each row full width so it is easy to hit.
                        MessageActionRow(
                            label = appString(R.string.odoo_message_copy),
                            colors = colors,
                        ) {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(msg.text))
                            jidCopied = true
                            menuMessage = null
                        }
                        MessageActionRow(
                            label = appString(R.string.odoo_message_use),
                            colors = colors,
                        ) {
                            draft = msg.text
                            menuMessage = null
                        }
                        if (canTranslate) {
                            if (menuBusy) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 6.dp),
                                ) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                                    Text(
                                        appString(R.string.chat_ai_translate_working),
                                        color = colors.textSecondary,
                                        fontSize = WuppTextSize.Caption,
                                    )
                                }
                            } else {
                                MessageActionRow(
                                    label = appString(R.string.odoo_message_translate),
                                    colors = colors,
                                ) {
                                    menuBusy = true
                                    scope.launch {
                                        menuTranslation = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            runCatching {
                                                GlassxAi.translateTo(prefs, msg.text, target.promptLabel)
                                            }.getOrDefault("")
                                        }
                                        menuBusy = false
                                    }
                                }
                            }
                        }
                        menuTranslation.takeIf { it.isNotBlank() }?.let { translated ->
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                Text(
                                    appString(R.string.chat_ai_translate_into, target.displayLabel),
                                    color = colors.brightGreen.copy(alpha = 0.8f),
                                    fontSize = WuppTextSize.Caption,
                                )
                                Text(
                                    translated,
                                    color = colors.textSecondary,
                                    fontSize = WuppTextSize.Body,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        menuMessage = null
                        menuTranslation = ""
                        menuBusy = false
                    }) {
                        Text(appString(R.string.common_close), color = colors.brightGreen)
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
/** One full-width action inside the message dialog, easy to hit with a thumb. */
@Composable
private fun MessageActionRow(label: String, colors: com.wa.beastclient.ui.theme.WaColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WuppRadius.Medium))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.brightGreen, fontSize = WuppTextSize.BodyLarge)
    }
}
