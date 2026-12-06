package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize
import com.wa.beastclient.ui.theme.WaColors
import kotlinx.coroutines.launch

/**
 * Settings page for the AI assistant. Grouped into "connection" and
 * "behaviour" cards, with one primary action per card so the page scans top to
 * bottom instead of reading as one long form.
 */
@Composable
fun AiSettingsScreen(
    onBack: () -> Unit,
    testConnection: (suspend () -> Result<Long>)? = null,
    fetchModels: (suspend () -> Result<List<String>>)? = null,
) {
    val colors = LocalWaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { GlassxAi.prefs(context) }

    var base by remember { mutableStateOf(GlassxAi.base(prefs)) }
    var key by remember { mutableStateOf(GlassxAi.key(prefs)) }
    var model by remember { mutableStateOf(GlassxAi.model(prefs)) }
    var showBubble by remember { mutableStateOf(GlassxAi.bubbleTranslateEnabled(prefs)) }
    var autoLanguage by remember { mutableStateOf(GlassxAi.autoLanguageEnabled(prefs)) }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var configured by remember { mutableStateOf(GlassxAi.configured(prefs)) }

    val cardColor = if (colors.isDark) Color(0xFF17191C) else colors.elevatedBar
    val fieldShape = RoundedCornerShape(WuppRadius.Large)

    fun persist() {
        GlassxAi.save(prefs, base, key, model)
        GlassxAi.setBubbleTranslateEnabled(prefs, showBubble)
        GlassxAi.setAutoLanguageEnabled(prefs, autoLanguage)
        saved = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    appString(R.string.ai_settings_title),
                    color = colors.textPrimary,
                    fontSize = WuppTextSize.TitleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (configured) Icons.Rounded.CheckCircle else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (configured) colors.brightGreen else colors.textSecondary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (configured) appString(R.string.ai_settings_status_ready) else appString(R.string.ai_settings_status_missing),
                        color = colors.textSecondary,
                        fontSize = WuppTextSize.Caption,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionLabel(appString(R.string.ai_settings_section_connection), colors)

            Surface(shape = RoundedCornerShape(WuppRadius.XLarge), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(appString(R.string.ai_settings_intro), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                    Field(base, appString(R.string.glassx_ai_base), "https://api.openai.com/v1", fieldShape, colors) { base = it; saved = false }
                    Field(key, appString(R.string.glassx_ai_key), "", fieldShape, colors, password = true) { key = it; saved = false }
                    ModelPicker(
                        model = model,
                        colors = colors,
                        fetch = fetchModels ?: { GlassxAi.models(prefs) },
                        onPick = { picked ->
                            model = picked
                            GlassxAi.save(prefs, base, key, picked)
                            saved = true
                        },
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                persist()
                                testing = true
                                status = null
                                scope.launch {
                                    val result = (testConnection ?: { GlassxAi.testConnection(prefs) }).invoke()
                                    testing = false
                                    statusOk = result.isSuccess
                                    status = result.fold(
                                        onSuccess = { ms -> appString(R.string.ai_settings_test_ok, ms) },
                                        onFailure = { err -> appString(R.string.ai_settings_test_failed, err.message ?: "error") },
                                    )
                                }
                            },
                            enabled = !testing,
                            shape = RoundedCornerShape(WuppRadius.Large),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.brightGreen, contentColor = colors.appSurface),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (testing) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp, color = colors.appSurface)
                                Spacer(Modifier.width(8.dp))
                                Text(appString(R.string.ai_settings_testing), fontSize = WuppTextSize.BodySmall)
                            } else {
                                Text(appString(R.string.ai_settings_test), fontSize = WuppTextSize.BodySmall, fontWeight = FontWeight.Medium)
                            }
                        }
                        Button(
                            onClick = { persist() },
                            shape = RoundedCornerShape(WuppRadius.Large),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.textPrimary.copy(alpha = 0.10f), contentColor = colors.textPrimary),
                            modifier = Modifier.weight(0.7f),
                        ) {
                            Text(appString(R.string.glassx_ai_save), fontSize = WuppTextSize.BodySmall)
                        }
                    }

                    status?.let { message ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(if (statusOk) colors.brightGreen else Color(0xFFD96459), CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(message, color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                        }
                    }
                    if (saved) {
                        Text(appString(R.string.ai_settings_saved), color = colors.brightGreen, fontSize = WuppTextSize.Caption)
                    }
                }
            }

            SectionLabel(appString(R.string.ai_settings_section_behaviour), colors)

            Surface(shape = RoundedCornerShape(WuppRadius.XLarge), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ToggleRow(
                        title = appString(R.string.ai_settings_bubble_toggle),
                        subtitle = appString(R.string.ai_settings_bubble_toggle_hint),
                        checked = showBubble,
                        colors = colors,
                    ) { showBubble = it; saved = false }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp)
                            .height(0.5.dp)
                            .background(colors.divider)
                    )
                    ToggleRow(
                        title = appString(R.string.ai_settings_language_toggle),
                        subtitle = appString(R.string.ai_settings_language_toggle_hint),
                        checked = autoLanguage,
                        colors = colors,
                    ) { autoLanguage = it; saved = false }
                }
            }

            TextButton(
                onClick = {
                    GlassxAi.clear(prefs)
                    base = ""
                    key = ""
                    model = GlassxAi.DEFAULT_MODEL
                    saved = false
                    statusOk = false
                    status = appString(R.string.ai_settings_cleared)
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(appString(R.string.ai_settings_clear), color = Color(0xFFD96459), fontSize = WuppTextSize.BodySmall)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, colors: WaColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Translate, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text.uppercase(),
            color = colors.textSecondary,
            fontSize = WuppTextSize.Caption,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun Field(
    value: String,
    label: String,
    placeholder: String,
    shape: RoundedCornerShape,
    colors: WaColors,
    password: Boolean = false,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = WuppTextSize.Caption) },
        placeholder = { if (placeholder.isNotBlank()) Text(placeholder, fontSize = WuppTextSize.Caption, color = colors.textSecondary) },
        singleLine = true,
        shape = shape,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    colors: WaColors,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge)
            Text(subtitle, color = colors.textSecondary, fontSize = WuppTextSize.Caption)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.brightGreen,
                checkedThumbColor = colors.appSurface,
                uncheckedTrackColor = colors.textSecondary.copy(alpha = 0.25f),
                uncheckedThumbColor = colors.appSurface,
            ),
        )
    }
}
/**
 * The row in Settings that opens [AiSettingsScreen]. The card and its dialog
 * live in one composable on purpose: when the entry and the dialog were wired
 * through separate states, the dialog ended up nested in an unrelated branch
 * and tapping did nothing.
 */
@Composable
fun AiSettingsEntryCard(modifier: Modifier = Modifier) {
    val colors = LocalWaColors.current
    val context = LocalContext.current
    val prefs = remember { GlassxAi.prefs(context) }
    var open by remember { mutableStateOf(false) }
    // Re-read after closing the page so a newly picked model shows up here.
    var model by remember { mutableStateOf(GlassxAi.model(prefs)) }
    var configured by remember { mutableStateOf(GlassxAi.configured(prefs)) }

    if (open) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { open = false; model = GlassxAi.model(prefs); configured = GlassxAi.configured(prefs) },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = colors.appSurface) {
                AiSettingsScreen(onBack = { open = false; model = GlassxAi.model(prefs); configured = GlassxAi.configured(prefs) })
            }
        }
    }

    val cardColor = if (colors.isDark) Color(0xFF1A1B1E) else colors.elevatedBar
    Surface(
        shape = RoundedCornerShape(WuppRadius.XLarge),
        color = cardColor,
        modifier = modifier.fillMaxWidth().clickable { open = true },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Rounded.Translate,
                contentDescription = null,
                tint = colors.brightGreen,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    appString(R.string.ai_settings_title),
                    color = colors.textPrimary,
                    fontSize = WuppTextSize.BodyLarge,
                )
                Text(
                    if (configured) appString(R.string.ai_settings_entry_configured, model)
                    else appString(R.string.ai_settings_intro),
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                )
            }
            Icon(
                androidx.compose.material.icons.Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
/**
 * Model picker: the list comes from the endpoint's /models route, so the user
 * chooses instead of typing an id that may not exist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPicker(
    model: String,
    colors: WaColors,
    fetch: suspend () -> Result<List<String>>,
    onPick: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            fetch().fold(
                onSuccess = { options = it },
                onFailure = { error = it.message ?: it.javaClass.simpleName },
            )
            loading = false
        }
    }

    Surface(
        shape = RoundedCornerShape(WuppRadius.Large),
        color = androidx.compose.ui.graphics.Color.Transparent,
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier.fillMaxWidth().clickable { open = true; if (options.isEmpty()) load() },
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(appString(R.string.ai_settings_model_label), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                Text(model.ifBlank { appString(R.string.ai_settings_models_empty) }, color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge)
            }
            IconButton(onClick = { open = true; load() }) {
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.Refresh,
                    contentDescription = appString(R.string.ai_settings_models_refresh),
                    tint = colors.brightGreen,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false },
            containerColor = if (colors.isDark) Color(0xFF121518) else colors.elevatedBar,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        appString(R.string.ai_settings_models_title),
                        color = colors.textPrimary,
                        fontSize = WuppTextSize.TitleLarge,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { load() }, enabled = !loading) {
                        Text(appString(R.string.ai_settings_models_refresh), color = colors.brightGreen, fontSize = WuppTextSize.BodySmall)
                    }
                }
                if (loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(appString(R.string.ai_settings_models_loading), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                    }
                }
                error?.let { Text(it, color = Color(0xFFD96459), fontSize = WuppTextSize.Caption) }
                options.forEach { id ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(id); open = false }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            id,
                            color = if (id == model) colors.brightGreen else colors.textPrimary,
                            fontSize = WuppTextSize.BodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (id == model) {
                            Icon(
                                androidx.compose.material.icons.Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.brightGreen,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
