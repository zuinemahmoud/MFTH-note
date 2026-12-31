package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.ai.PrivateLmStatus
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.ui.theme.MfthThemeTokens

@Composable
fun PrivateLmAutoConnectCard(
    autoConnectEnabled: Boolean,
    savedHost: String,
    savedPort: Int,
    status: PrivateLmStatus,
    onAutoConnectChange: (Boolean) -> Unit,
    onConnectNow: (host: String, portText: String, apiKey: String) -> Unit,
) {
    val s = LocalStrings.current
    val lang = LocalAppLanguage.current
    var hostInput by remember(savedHost) { mutableStateOf(savedHost) }
    var portInput by remember(savedPort) { mutableStateOf(savedPort.toString()) }
    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    val (badgeLabel, badgeBg, badgeFg) = when (status) {
        is PrivateLmStatus.Connected -> Triple(
            CompanionCopy.t(
                lang,
                "Connecté · ${status.modelCount} mod.",
                "Connected · ${status.modelCount} mod.",
                "متصل · ${status.modelCount}",
            ),
            MfthThemeTokens.status.valid.container,
            MfthThemeTokens.status.valid.content,
        )
        is PrivateLmStatus.NeedsApiKey -> Triple(
            CompanionCopy.t(lang, "Clé requise", "Key required", "مفتاح مطلوب"),
            MfthThemeTokens.status.toVerify.container,
            MfthThemeTokens.status.toVerify.content,
        )
        is PrivateLmStatus.Checking -> Triple(
            CompanionCopy.t(lang, "Recherche…", "Checking…", "جارٍ الفحص…"),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        is PrivateLmStatus.Offline -> Triple(
            s.common.offline,
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrivateLmStatus.Idle -> Triple(
            CompanionCopy.t(lang, "En veille", "Idle", "في الانتظار"),
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(s.providers.privateLmTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            CompanionCopy.t(
                                lang,
                                "Détecte et relie automatiquement votre serveur local PrivateLM.",
                                "Automatically detects and links your local PrivateLM server.",
                                "يكتشف ويربط خادم PrivateLM المحلي تلقائياً.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    s.providers.privateLmAutoToggle,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Switch(
                    checked = autoConnectEnabled,
                    onCheckedChange = onAutoConnectChange,
                    modifier = Modifier.testTag("privatelm_auto_connect_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text(s.providers.privateLmHostHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("privatelm_host_input"),
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text(s.providers.privateLmPortHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("privatelm_port_input"),
                )
            }

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Clé API PrivateLM (optionnelle, chiffrée Keystore)",
                            "PrivateLM API key (optional, Keystore encrypted)",
                            "مفتاح PrivateLM API (اختياري، مشفر)",
                        )
                    )
                },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = CompanionCopy.t(lang, "Afficher ou masquer la clé", "Toggle key visibility", "إظهار أو إخفاء المفتاح"),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privatelm_apikey_input"),
            )

            val detailLine = when (status) {
                is PrivateLmStatus.Connected -> CompanionCopy.t(
                    lang,
                    "Actif sur ${status.baseUrl} (${status.label})",
                    "Active on ${status.baseUrl} (${status.label})",
                    "نشط على ${status.baseUrl} (${status.label})",
                )
                is PrivateLmStatus.NeedsApiKey -> CompanionCopy.t(
                    lang,
                    "Serveur trouvé sur ${status.baseUrl} : renseignez sa clé API locale.",
                    "Server found at ${status.baseUrl}: enter its local API key.",
                    "تم العثور على الخادم ${status.baseUrl}: أدخل مفتاح API المحلي.",
                )
                is PrivateLmStatus.Offline -> status.detail
                PrivateLmStatus.Checking -> CompanionCopy.t(
                    lang,
                    "Recherche rapide des ports PrivateLM…",
                    "Scanning PrivateLM ports…",
                    "جارٍ فحص منافذ PrivateLM…",
                )
                PrivateLmStatus.Idle -> CompanionCopy.t(
                    lang,
                    "Lancez le serveur dans PrivateLM puis appuyez sur Connecter.",
                    "Start your PrivateLM server then tap Connect.",
                    "شغّل الخادم في PrivateLM ثم اضغط اتصال.",
                )
            }
            Text(
                text = detailLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = {
                    onConnectNow(hostInput, portInput, apiKeyInput)
                    apiKeyInput = ""
                },
                enabled = status !is PrivateLmStatus.Checking,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privatelm_connect_now_button"),
            ) {
                if (status is PrivateLmStatus.Checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(CompanionCopy.t(lang, "Connexion à PrivateLM…", "Connecting to PrivateLM…", "جارٍ الاتصال بـ PrivateLM…"))
                } else {
                    Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.providers.privateLmConnectNow)
                }
            }
        }
    }
}
