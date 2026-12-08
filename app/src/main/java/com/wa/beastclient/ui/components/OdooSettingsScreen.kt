package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
 * Settings page for the Odoo bridge: base URL plus either an API key or an
 * Odoo account, and a connection test against the module's chat route.
 */
@Composable
fun OdooSettingsScreen(
    onBack: () -> Unit,
    testConnection: (suspend () -> Result<Long>)? = null,
) {
    val colors = LocalWaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { OdooBridge.prefs(context) }
    val stored = remember { OdooBridge.config(prefs) }

    var base by remember { mutableStateOf(stored.base) }
    var apiKey by remember { mutableStateOf(stored.apiKey) }
    var login by remember { mutableStateOf(stored.login) }
    var password by remember { mutableStateOf(stored.password) }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var configured by remember { mutableStateOf(stored.configured) }
    var browsing by remember { mutableStateOf(false) }

    val cardColor = if (colors.isDark) Color(0xFF17191C) else colors.elevatedBar
    val fieldShape = RoundedCornerShape(WuppRadius.Large)

    fun persist() {
        OdooBridge.save(prefs, OdooBridge.Config(base, apiKey, login, password))
        configured = OdooBridge.config(prefs).configured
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
                    appString(R.string.odoo_settings_title),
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
                        if (configured) appString(R.string.odoo_settings_status_ready) else appString(R.string.odoo_settings_status_missing),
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
            Text(appString(R.string.odoo_settings_section_connection).uppercase(), color = colors.textSecondary, fontSize = WuppTextSize.Caption)

            Surface(shape = RoundedCornerShape(WuppRadius.XLarge), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(appString(R.string.odoo_settings_intro), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                    OdooField(base, appString(R.string.glassx_ai_base), "https://odoo.example.com", fieldShape, colors) { base = it; saved = false }
                    OdooField(apiKey, appString(R.string.odoo_settings_apikey), "", fieldShape, colors, password = true) { apiKey = it; saved = false }
                    OdooField(login, appString(R.string.odoo_settings_login), "", fieldShape, colors) { login = it; saved = false }
                    OdooField(password, appString(R.string.odoo_settings_password), "", fieldShape, colors, password = true) { password = it; saved = false }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                persist()
                                testing = true
                                status = null
                                scope.launch {
                                    val result = (testConnection ?: { OdooBridge.testConnection(prefs) }).invoke()
                                    testing = false
                                    statusOk = result.isSuccess
                                    status = result.fold(
                                        onSuccess = { ms -> appString(R.string.odoo_settings_test_ok, ms) },
                                        onFailure = { err -> appString(R.string.odoo_settings_test_failed, err.message ?: "error") },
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
                                Text(appString(R.string.odoo_settings_testing), fontSize = WuppTextSize.BodySmall)
                            } else {
                                Text(appString(R.string.odoo_settings_test), fontSize = WuppTextSize.BodySmall, fontWeight = FontWeight.Medium)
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
                    if (configured) {
                        TextButton(onClick = { browsing = true }) {
                            Text(appString(R.string.odoo_chats_open), color = colors.brightGreen, fontSize = WuppTextSize.BodySmall)
                        }
                    }
                    if (saved) Text(appString(R.string.odoo_settings_saved), color = colors.brightGreen, fontSize = WuppTextSize.Caption)
                }
            }

            TextButton(
                onClick = {
                    OdooBridge.clear(prefs)
                    base = ""
                    apiKey = ""
                    login = ""
                    password = ""
                    configured = false
                    statusOk = false
                    saved = false
                    status = appString(R.string.odoo_settings_cleared)
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(appString(R.string.odoo_settings_clear), color = Color(0xFFD96459), fontSize = WuppTextSize.BodySmall)
            }
        }
    }
    if (browsing) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { browsing = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = colors.appSurface) {
                OdooChatsScreen(
                    repo = OdooBridgeRepository(prefs),
                    onBack = { browsing = false },
                    configured = OdooBridge.config(prefs).configured,
                    onThreadOpened = { chat ->
                        scope.launch {
                            OdooSync.markRead(OdooSync.dao(context), chat.key)
                        }
                    },
                    // After a sync the user can leave the module browser in one tap.
                    onOpenLocalList = {
                        com.wa.beastclient.ui.components.HomeSourceFilter.set(context, com.wa.beastclient.ui.components.SourceFilter.ODOO)
                        browsing = false
                        onBack()
                    },
                    syncToLocal = {
                        OdooSync.sync(
                            db = OdooSync.dao(context),
                            repo = OdooBridgeRepository(prefs),
                            cursor = OdooSync.PrefsSyncCursor(prefs),
                        )
                    },
                )
            }
        }
    }
}


@Composable
private fun OdooField(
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

/** The Settings row that opens [OdooSettingsScreen]; entry and dialog together. */
@Composable
fun OdooBridgeEntryCard(modifier: Modifier = Modifier) {
    val colors = LocalWaColors.current
    val context = LocalContext.current
    val prefs = remember { OdooBridge.prefs(context) }
    var open by remember { mutableStateOf(false) }
    var configured by remember { mutableStateOf(OdooBridge.config(prefs).configured) }
    var host by remember { mutableStateOf(odooBaseHost(OdooBridge.config(prefs).base)) }

    if (open) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { open = false; configured = OdooBridge.config(prefs).configured },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = colors.appSurface) {
                OdooSettingsScreen(onBack = {
                    open = false
                    configured = OdooBridge.config(prefs).configured
                    host = odooBaseHost(OdooBridge.config(prefs).base)
                })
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
            Icon(Icons.Rounded.Cloud, contentDescription = null, tint = colors.brightGreen, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(appString(R.string.odoo_settings_title), color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge)
                Text(
                    when {
                        !configured -> appString(R.string.odoo_settings_intro)
                        host.isNotBlank() -> appString(R.string.odoo_settings_entry_host, host)
                        else -> appString(R.string.odoo_settings_entry_configured)
                    },
                    color = colors.textSecondary,
                    fontSize = WuppTextSize.Caption,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}
/**
 * Host plus the first path segment, so a module mounted on a sub-path is still
 * recognisable in the settings row.
 */
internal fun odooBaseHost(base: String): String {
    val trimmed = base.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    val uri = runCatching { java.net.URI(trimmed) }.getOrNull()
    val authority = uri?.authority
    if (authority.isNullOrBlank()) return trimmed
    val firstSegment = uri.path.orEmpty().trim('/')
        .split('/')
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
    return if (firstSegment.isBlank()) authority else "$authority/$firstSegment"
}
