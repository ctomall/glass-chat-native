package com.wa.beastclient.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize
import com.wa.beastclient.ui.theme.LocalWaColors
import kotlinx.coroutines.launch

/**
 * Settings page for the AI assistant: the OpenAI-compatible endpoint, the two
 * behaviour switches, a connection test and a way to forget everything.
 */
@Composable
fun AiSettingsScreen(
    onBack: () -> Unit,
    testConnection: (suspend () -> Result<Long>)? = null,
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
    var saved by remember { mutableStateOf(false) }

    fun save() {
        GlassxAi.save(prefs, base, key, model)
        GlassxAi.setBubbleTranslateEnabled(prefs, showBubble)
        GlassxAi.setAutoLanguageEnabled(prefs, autoLanguage)
        saved = true
        status = null
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
            }
            Text(
                appString(R.string.ai_settings_title),
                color = colors.textPrimary,
                fontSize = WuppTextSize.TitleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(appString(R.string.ai_settings_intro), color = colors.textSecondary, fontSize = WuppTextSize.BodySmall)

            OutlinedTextField(
                value = base,
                onValueChange = { base = it; saved = false },
                label = { Text(appString(R.string.glassx_ai_base)) },
                placeholder = { Text("https://api.openai.com/v1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it; saved = false },
                label = { Text(appString(R.string.glassx_ai_key)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it; saved = false },
                label = { Text(appString(R.string.glassx_ai_model)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            ToggleRow(
                title = appString(R.string.ai_settings_bubble_toggle),
                subtitle = appString(R.string.ai_settings_bubble_toggle_hint),
                checked = showBubble,
                colors = colors,
                onChange = { showBubble = it; saved = false },
            )
            ToggleRow(
                title = appString(R.string.ai_settings_language_toggle),
                subtitle = appString(R.string.ai_settings_language_toggle_hint),
                checked = autoLanguage,
                colors = colors,
                onChange = { autoLanguage = it; saved = false },
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(WuppRadius.Large),
                    color = colors.brightGreen,
                    modifier = Modifier.fillMaxWidth(0.55f),
                ) {
                    TextButton(
                        onClick = {
                            save()
                            testing = true
                            status = null
                            scope.launch {
                                val result = (testConnection ?: { GlassxAi.testConnection(prefs) }).invoke()
                                testing = false
                                status = result.fold(
                                    onSuccess = { ms -> appString(R.string.ai_settings_test_ok, ms) },
                                    onFailure = { err -> appString(R.string.ai_settings_test_failed, err.message ?: "error") },
                                )
                            }
                        },
                        enabled = !testing,
                    ) {
                        Text(
                            if (testing) appString(R.string.ai_settings_testing) else appString(R.string.ai_settings_test),
                            color = colors.textPrimary,
                            fontSize = WuppTextSize.BodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                TextButton(onClick = { save() }) {
                    Text(appString(R.string.glassx_ai_save), color = colors.brightGreen, fontSize = WuppTextSize.BodySmall)
                }
            }

            if (testing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp, color = colors.brightGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(appString(R.string.ai_settings_testing), color = colors.textSecondary, fontSize = WuppTextSize.Caption)
                }
            }
            status?.let { Text(it, color = colors.textSecondary, fontSize = WuppTextSize.BodySmall) }
            if (saved) Text(appString(R.string.ai_settings_saved), color = colors.brightGreen, fontSize = WuppTextSize.BodySmall)

            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = {
                    GlassxAi.clear(prefs)
                    base = ""
                    key = ""
                    model = GlassxAi.model(prefs)
                    saved = false
                    status = appString(R.string.ai_settings_cleared)
                },
            ) {
                Text(appString(R.string.ai_settings_clear), color = androidx.compose.ui.graphics.Color(0xFFD96459), fontSize = WuppTextSize.BodySmall)
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    colors: com.wa.beastclient.ui.theme.WaColors,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = WuppTextSize.BodyLarge)
            Text(subtitle, color = colors.textSecondary, fontSize = WuppTextSize.Caption)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
