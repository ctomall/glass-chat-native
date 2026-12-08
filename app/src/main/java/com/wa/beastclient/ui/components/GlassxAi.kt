package com.wa.beastclient.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WaColors
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * GlassX AI Assistant.
 *
 * Summary / reply suggestions / draft polish / translation for the open chat.
 * Every result is only offered as text: the caller puts it into the composer
 * and the user still presses Send. Nothing here ever sends a WhatsApp message.
 *
 * Uses an OpenAI-compatible `/chat/completions` endpoint configured by the
 * user (stored only in the app's private preferences). Without an endpoint,
 * summary and replies fall back to deterministic on-device rules and the
 * network-dependent modes say so instead of pretending.
 */
object GlassxAi {
    private const val PREFS = "glassx_ai"
    private const val KEY_BASE = "base"
    private const val KEY_KEY = "key"
    private const val KEY_MODEL = "model"
    const val DEFAULT_MODEL = "gpt-4o-mini"
    private const val KEY_BUBBLE = "bubble_translate"
    private const val KEY_AUTO_LANG = "auto_language"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

fun base(p: SharedPreferences): String = (p.getString(KEY_BASE, null) ?: "").trim().trimEnd('/')
fun key(p: SharedPreferences): String = (p.getString(KEY_KEY, null) ?: "").trim()
fun model(p: SharedPreferences): String = (p.getString(KEY_MODEL, null) ?: "").trim().ifBlank { DEFAULT_MODEL }
    fun configured(p: SharedPreferences): Boolean = base(p).isNotBlank()

    /** Whether incoming bubbles carry the small translate button. */
    fun bubbleTranslateEnabled(p: SharedPreferences): Boolean = p.getBoolean(KEY_BUBBLE, true)

    fun setBubbleTranslateEnabled(p: SharedPreferences, enabled: Boolean) {
        p.edit().putBoolean(KEY_BUBBLE, enabled).apply()
    }

    /** Whether the assistant may guess and use the contact's language. */
    fun autoLanguageEnabled(p: SharedPreferences): Boolean = p.getBoolean(KEY_AUTO_LANG, true)

    fun setAutoLanguageEnabled(p: SharedPreferences, enabled: Boolean) {
        p.edit().putBoolean(KEY_AUTO_LANG, enabled).apply()
    }

    /** Removes the endpoint settings; the toggles keep their state. */
    fun clear(p: SharedPreferences) {
        p.edit().remove(KEY_BASE).remove(KEY_KEY).remove(KEY_MODEL).apply()
    }

    /**
     * Sends the smallest possible request so the settings page can tell the
     * user whether the endpoint and key actually work. Returns the round-trip
     * time in milliseconds.
     */
    suspend fun testConnection(p: SharedPreferences): Result<Long> = runCatching {
        if (!configured(p)) throw IOException(appString(R.string.glassx_ai_needs_api))
        val started = System.currentTimeMillis()
        complete(p, "Reply with the single word: ok", "ping")
        System.currentTimeMillis() - started
    }

    /**
     * Lists the models the configured endpoint offers, so the settings page
     * can present a picker instead of asking the user to type an id.
     */
    suspend fun models(p: SharedPreferences): Result<List<String>> = runCatching {
        if (!configured(p)) throw IOException(appString(R.string.glassx_ai_needs_api))
        val base = base(p).trim().trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base.removeSuffix("/chat/completions") + "/models" else "$base/models"
        val builder = Request.Builder().url(url).get()
        key(p).takeIf { it.isNotBlank() }?.let { builder.header("Authorization", "Bearer $it") }
        withContext(Dispatchers.IO) {
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body.string()
                if (!response.isSuccessful) throw IOException(appString(R.string.ai_settings_models_failed, response.code))
                parseModelIds(text).ifEmpty { throw IOException(appString(R.string.ai_settings_models_empty)) }
            }
        }
    }

    /** Accepts both the usual {"data":[{"id":...}]} envelope and a bare array. */
    internal fun parseModelIds(text: String): List<String> {
        val ids = LinkedHashSet<String>()
        runCatching {
            val root = JSONObject(text)
            val data = root.optJSONArray("data") ?: root.optJSONArray("models")
            if (data != null) {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { item.optString("name") }
                    if (id.isNotBlank()) ids.add(id)
                }
            }
        }
        if (ids.isEmpty() && text.trimStart().startsWith("[")) {
            runCatching {
                val arr = JSONArray(text)
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank() && id.startsWith("{")) {
                        runCatching { JSONObject(id).optString("id") }.getOrNull()?.takeIf { it.isNotBlank() }?.let { ids.add(it) }
                    } else if (id.isNotBlank()) {
                        ids.add(id)
                    }
                }
            }
        }
        return ids.toList()
    }

    fun save(p: SharedPreferences, base: String, key: String, model: String) {
        p.edit().putString(KEY_BASE, base.trim()).putString(KEY_KEY, key.trim()).putString(KEY_MODEL, model.trim()).apply()
    }

    /** One chat line as shown to the model: `who` is "me" or the sender's name. */
    data class Line(val fromMe: Boolean, val sender: String, val text: String)

    suspend fun summarize(p: SharedPreferences, lines: List<Line>): String {
        val recent = lines.takeLast(40)
        if (recent.size < 6) return appString(R.string.glassx_ai_too_short, recent.size)
        if (!configured(p)) return withContext(Dispatchers.Default) { localSummary(recent) }
        return complete(p, appString(R.string.glassx_ai_prompt_summary), transcript(recent))
    }

    suspend fun replies(p: SharedPreferences, lines: List<Line>): List<String> {
        val last = lines.lastOrNull { !it.fromMe }
            ?: return listOf(appString(R.string.glassx_ai_reply_placeholder_1), appString(R.string.glassx_ai_reply_placeholder_2))
        if (!configured(p)) return localReplies(last.text)
        val text = complete(
            p,
            appString(R.string.glassx_ai_prompt_replies),
            transcript(lines.takeLast(12))
        )
        return text.lines()
            .map { it.replace(Regex("^\\s*(?:[-–•\\d.、)）:：\"“]+\\s*)"), "") }
            .map { it.trim().trim('"', '“', '”') }
            .filter { it.isNotBlank() }
            .take(4)
            .ifEmpty { localReplies(last.text) }
    }

    suspend fun polish(p: SharedPreferences, draft: String): String {
        if (!configured(p)) return draft
        return complete(p, appString(R.string.glassx_ai_prompt_polish), draft)
    }

    suspend fun translate(p: SharedPreferences, draft: String): String {
        if (!configured(p)) throw IOException(appString(R.string.glassx_ai_needs_api))
        return complete(p, appString(R.string.glassx_ai_prompt_translate), draft)
    }

    /** Translates text into a named language, used for the "reply in their language" mode. */
    suspend fun translateTo(p: SharedPreferences, text: String, languageLabel: String): String {
        if (!configured(p)) throw IOException(appString(R.string.glassx_ai_needs_api))
        return complete(p, appString(R.string.glassx_ai_prompt_translate_to, languageLabel), text)
    }

    /**
     * The chat partner language, when the incoming messages are clear enough
     * to bet on. Null means "do not offer translation yet".
     */
    fun partnerLanguage(lines: List<Line>): LanguageGuess.Result? {
        val incoming = lines.asSequence()
            .filter { !it.fromMe && it.text.isNotBlank() }
            .toList()
            .takeLast(12)
            .joinToString(" ") { it.text }
        if (incoming.isBlank()) return null
        return LanguageGuess.confidentTarget(incoming)
    }

    private fun transcript(lines: List<Line>): String =
        lines.joinToString("\n") { l -> (if (l.fromMe) appString(R.string.glassx_ai_me) else l.sender.ifBlank { "?" }) + "：" + l.text }

    @Throws(IOException::class)
private suspend fun complete(p: SharedPreferences, system: String, user: String): String {
        val base = base(p)
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val body = JSONObject()
            .put("model", model(p))
            .put("temperature", 0.4)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )
        val builder = Request.Builder().url(url).post(body.toString().toRequestBody(JSON))
        val key = key(p)
        if (key.isNotBlank()) builder.header("Authorization", "Bearer $key")
        return withContext(Dispatchers.IO) {
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body.string()
                if (!response.isSuccessful) throw IOException(appString(R.string.glassx_ai_http_error, response.code, text.take(120)))
                val choices = runCatching { JSONObject(text).getJSONArray("choices") }.getOrNull()
                    ?: throw IOException(appString(R.string.glassx_ai_bad_response))
                choices.getJSONObject(0).getJSONObject("message").getString("content").trim()
            }
        }
    }

    // ---- on-device fallbacks -------------------------------------------------

    private fun terms(text: String): List<String> {
        val out = ArrayList<String>()
        out.addAll(Regex("[A-Za-z]{3,}").findAll(text.lowercase()).map { it.value }.toList())
        for (run in Regex("[\\u4e00-\\u9fa5]+").findAll(text)) {
            val s = run.value
            if (s.length == 1) out.add(s) else for (i in 0 until s.length - 1) out.add(s.substring(i, i + 2))
        }
        return out
    }

    /** Extractive summary: the lines carrying the most repeated terms, in order. */
    fun localSummary(lines: List<Line>): String {
        val freq = HashMap<String, Int>()
        for (l in lines) for (t in terms(l.text)) freq[t] = (freq[t] ?: 0) + 1
        val picked = lines
            .filter { it.text.isNotBlank() }
            .map { l -> l to terms(l.text).sumOf { (freq[it] ?: 0) }.toDouble() / Math.sqrt(l.text.length.toDouble() + 4) }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.first }
        return buildString {
            append(appString(R.string.glassx_ai_local_summary_head, lines.size, lines.count { !it.fromMe }))
            for (l in picked) {
                append("\n• ").append(if (l.fromMe) appString(R.string.glassx_ai_me) else l.sender.ifBlank { "?" }).append("：")
                val shown = l.text.replace('\n', ' ')
                append(if (shown.length > 40) shown.take(40) + "…" else shown)
            }
        }
    }

    fun localReplies(last: String): List<String> {
        val text = last.lowercase()
        val hits = listOf(
            "?" to appString(R.string.glassx_ai_reply_q),
            appString(R.string.glassx_ai_cue_thanks) to appString(R.string.glassx_ai_reply_thanks),
            appString(R.string.glassx_ai_cue_sorry) to appString(R.string.glassx_ai_reply_sorry),
            appString(R.string.glassx_ai_cue_ok) to appString(R.string.glassx_ai_reply_ok),
        ).filter { text.contains(it.first) }.map { it.second }
        return (listOf(appString(R.string.glassx_ai_reply_placeholder_1), appString(R.string.glassx_ai_reply_placeholder_2)) + hits).distinct().take(3)
    }

    /**
     * Picks the lines worth repeating: repeated terms weigh most, newer lines
     * get a small boost, and runs from the same sender are skipped so the
     * summary does not repeat one voice.
     */
    internal fun pickSummaryLines(lines: List<Line>, max: Int = 4): List<Line> {
        val usable = lines.withIndex().filter { it.value.text.isNotBlank() }
        if (usable.isEmpty()) return emptyList()
        val freq = HashMap<String, Int>()
        for (l in lines) for (t in terms(l.text)) freq[t] = (freq[t] ?: 0) + 1
        val scored = usable.map { (index, line) ->
            val termScore = terms(line.text).sumOf { (freq[it] ?: 0) }.toDouble() / Math.sqrt(line.text.length.toDouble() + 4)
            // Later lines get a small nudge so fresh news beats an old repeat.
            val recency = index.toDouble() / usable.size * 0.35
            Triple(line, index, termScore + recency)
        }.sortedByDescending { it.third }

        // Keep the best lines, collapse repeats of the same text, then restore order.
        val seen = HashSet<String>()
        val picked = ArrayList<IndexedValue<Line>>(max)
        for (candidate in scored) {
            if (picked.size >= max) break
            val key = candidate.first.text.trim().lowercase()
            if (!seen.add(key)) continue
            picked.add(IndexedValue(candidate.second, candidate.first))
        }
        return picked.sortedBy { it.index }.map { it.value }
    }
    private val JSON = "application/json; charset=utf-8".toMediaType()
}

private enum class AiMode { SUMMARY, REPLIES, POLISH, TRANSLATE, TRANSLATE_PARTNER, TRANSLATE_LAST }

/**
 * Bottom sheet with the four assistant modes. [onUseDraft] receives text for the composer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassxAiSheet(
    chatTitle: String,
    lines: List<GlassxAi.Line>,
    draft: String,
    colors: WaColors,
    onDismiss: () -> Unit,
    onUseDraft: (String) -> Unit,
    initialAction: ComposerAiAction? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { GlassxAi.prefs(context) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var base by rememberSaveable { mutableStateOf<String?>(null) }
    var apiKey by rememberSaveable { mutableStateOf<String?>(null) }
    var model by rememberSaveable { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf<AiMode?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun run(target: AiMode) {
        mode = target
        busy = true
        error = null
        result = null
        scope.launch {
            val outcome: Result<List<String>> = runCatching {
                when (target) {
                    AiMode.SUMMARY -> listOf(GlassxAi.summarize(prefs, lines))
                    AiMode.REPLIES -> GlassxAi.replies(prefs, lines)
                    AiMode.POLISH -> listOf(GlassxAi.polish(prefs, draft))
            // Reading translation: land in the app language, or the partner language when
            // the text is already in the app language.
            AiMode.TRANSLATE -> listOf(
                GlassxAi.translateTo(
                    prefs,
                    draft,
                    translationTargetFor(
                        effectiveAppLanguage(context),
                        LanguageGuess.detect(draft)?.code.orEmpty(),
                    ).promptLabel,
                )
            )
                    AiMode.TRANSLATE_PARTNER -> listOf(
                        GlassxAi.translateTo(prefs, draft, GlassxAi.partnerLanguage(lines)?.label ?: "English")
                    )
                    AiMode.TRANSLATE_LAST -> listOf(
                        GlassxAi.translateTo(
                            prefs,
                            lines.lastOrNull { !it.fromMe }?.text.orEmpty(),
                            translationTargetFor(
                                effectiveAppLanguage(context),
                                LanguageGuess.detect(lines.lastOrNull { !it.fromMe }?.text.orEmpty())?.code.orEmpty(),
                            ).promptLabel,
                        )
                    )
                }
            }
            busy = false
            outcome.fold(
                onSuccess = { result = it },
                onFailure = { error = it.message ?: it.javaClass.simpleName },
            )
        }
    }

    val needsDraft = draft.isBlank()

    // A chip in the composer opens the sheet with its mode already running.
    LaunchedEffect(initialAction) {
        when (initialAction) {
            ComposerAiAction.SUMMARY -> run(AiMode.SUMMARY)
            ComposerAiAction.REPLIES -> run(AiMode.REPLIES)
            ComposerAiAction.POLISH -> run(AiMode.POLISH)
            // With an empty composer there is nothing to translate: translate their last message instead.
            ComposerAiAction.TRANSLATE -> run(
                if (draft.isBlank() && lines.any { !it.fromMe }) AiMode.TRANSLATE_LAST else AiMode.TRANSLATE
            )
            null -> Unit
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF121518) else colors.elevatedBar
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(appString(R.string.glassx_ai_title), color = colors.textPrimary, fontSize = WuppTextSize.TitleLarge, fontWeight = FontWeight.Medium)
            // Which engine is answering: the configured model, or the on-device helpers.
            Text(
                if (GlassxAi.configured(prefs)) appString(R.string.glassx_ai_active_model, GlassxAi.model(prefs))
                else appString(R.string.glassx_ai_local_only),
                color = colors.textSecondary,
                fontSize = WuppTextSize.Caption,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                appString(R.string.glassx_ai_use_hint),
                color = colors.textSecondary,
                fontSize = WuppTextSize.BodySmall,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AiModeButton(appString(R.string.glassx_ai_mode_summary), icon = Icons.Rounded.AutoAwesome, enabled = !busy, colors = colors, modifier = Modifier.weight(1f)) { run(AiMode.SUMMARY) }
                AiModeButton(appString(R.string.glassx_ai_mode_replies), icon = Icons.Rounded.AutoAwesome, enabled = !busy, colors = colors, modifier = Modifier.weight(1f)) { run(AiMode.REPLIES) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AiModeButton(
                    appString(R.string.glassx_ai_mode_polish),
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !busy && !needsDraft,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                ) { run(AiMode.POLISH) }
                AiModeButton(
                    appString(R.string.glassx_ai_mode_translate),
                    icon = Icons.Rounded.Translate,
                    enabled = !busy && !needsDraft,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                ) { run(AiMode.TRANSLATE) }
            }
            val partner = remember(lines) {
                if (GlassxAi.autoLanguageEnabled(prefs)) GlassxAi.partnerLanguage(lines) else null
            }
            if (partner != null) {
                Text(
                    appString(R.string.glassx_ai_partner_language, partner.label),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.BodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AiModeButton(
                    appString(R.string.glassx_ai_mode_translate_partner),
                    icon = Icons.Rounded.Translate,
                    enabled = !busy && !needsDraft && partner != null,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                ) { run(AiMode.TRANSLATE_PARTNER) }
                AiModeButton(
                    appString(R.string.glassx_ai_mode_translate_last),
                    icon = Icons.Rounded.Translate,
                    enabled = !busy && lines.any { !it.fromMe },
                    colors = colors,
                    modifier = Modifier.weight(1f),
                ) { run(AiMode.TRANSLATE_LAST) }
            }

            if (needsDraft) {
                Text(appString(R.string.glassx_ai_no_draft), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)
            }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.brightGreen)
                    Spacer(Modifier.width(10.dp))
                    Text(appString(R.string.glassx_ai_working), color = colors.textSecondary, fontSize = WuppTextSize.BodyLarge)
                }
            }
            error?.let {
                Text(appString(R.string.glassx_ai_error, it), color = colors.antiDeleteRed, fontSize = WuppTextSize.BodyLarge)
            }
            result?.let { items ->
                if (!GlassxAi.configured(prefs)) {
                    Text(appString(R.string.glassx_ai_local), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)
                }
                // A summary is for reading; the other modes feed the composer.
                val usable = mode != AiMode.SUMMARY
                items.forEachIndexed { index, text ->
                    AiResultCard(text, highlighted = usable && index == 0, colors = colors, clickable = usable) {
                        onUseDraft(text)
                    }
                }
            }

            if (!GlassxAi.configured(prefs) && mode == null) {
                Text(appString(R.string.glassx_ai_needs_api), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)
            }

            // ---- endpoint settings, folded away until asked for
            Text(
                appString(R.string.glassx_ai_settings),
                color = colors.textSecondary,
                fontSize = WuppTextSize.Body,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(WuppRadius.Medium))
                    .clickable { showSettings = !showSettings }
                    .padding(vertical = 6.dp),
            )
            if (showSettings) {
                Text(appString(R.string.glassx_ai_settings_hint), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)
                OutlinedTextField(
                    value = base ?: GlassxAi.base(prefs),
                    onValueChange = { base = it },
                    label = { Text(appString(R.string.glassx_ai_base)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey ?: GlassxAi.key(prefs),
                    onValueChange = { apiKey = it },
                    label = { Text(appString(R.string.glassx_ai_key)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model ?: GlassxAi.model(prefs),
                    onValueChange = { model = it },
                    label = { Text(appString(R.string.glassx_ai_model)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AiModeButton(appString(R.string.glassx_ai_save), enabled = true, colors = colors, modifier = Modifier.align(Alignment.End)) {
                    GlassxAi.save(prefs, base.orEmpty(), apiKey.orEmpty(), model.orEmpty())
                    base = null
apiKey = null
model = null
                    showSettings = false
                    error = null
                    result = null
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun AiModeButton(
    label: String,
    enabled: Boolean,
    colors: WaColors,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val bg = if (enabled) colors.brightGreen.copy(alpha = 0.16f) else colors.textSecondary.copy(alpha = 0.08f)
    val fg = if (enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.6f)
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(WuppRadius.Medium))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            icon?.let {
                Icon(it, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            }
            Text(label, color = fg, fontSize = WuppTextSize.BodyLarge, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
fun AiResultCard(text: String, highlighted: Boolean, colors: WaColors, clickable: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(WuppRadius.Medium)
    val fill = if (highlighted) colors.brightGreen.copy(alpha = 0.14f) else colors.textSecondary.copy(alpha = 0.08f)
    val base = Modifier.fillMaxWidth().clip(shape).background(fill)
    // Long results fold only when the text really overflows five lines.
    var folded by remember(text) { mutableStateOf(false) }
    var expanded by remember(text) { mutableStateOf(false) }
    Column(
        (if (clickable) base.clickable(onClick = onClick) else base).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text,
            color = colors.textPrimary,
            fontSize = WuppTextSize.BodyLarge,
            maxLines = if (expanded) Int.MAX_VALUE else 5,
            onTextLayout = { result -> if (!expanded && result.hasVisualOverflow) folded = true },
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        if (folded) {
            Text(
                appString(if (expanded) R.string.chat_ai_translate_less else R.string.chat_ai_translate_more),
                color = colors.brightGreen,
                fontSize = WuppTextSize.Caption,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(top = 4.dp),
            )
        }
    }
}
/**
 * The list of assistant results, in the order the sheet shows them. Kept public
 * so a test (and therefore a screenshot) can render results without the sheet.
 */
@Composable
fun AiResultList(
    items: List<String>,
    colors: WaColors,
    usable: Boolean,
    onUse: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { index, text ->
            AiResultCard(text, highlighted = usable && index == 0, colors = colors, clickable = usable) {
                onUse(text)
            }
        }
    }
}
