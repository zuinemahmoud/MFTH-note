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
import com.example.data.ai.PrivateLmStatus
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
    var hostInput by remember(savedHost) { mutableStateOf(savedHost) }
    var portInput by remember(savedPort) { mutableStateOf(savedPort.toString()) }
    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    val (badgeLabel, badgeBg, badgeFg) = when (status) {
        is PrivateLmStatus.Connected -> Triple(
            "Connecté · ${status.modelCount} mod.",
            MfthThemeTokens.status.valid.container,
            MfthThemeTokens.status.valid.content,
        )
        is PrivateLmStatus.NeedsApiKey -> Triple(
            "Clé requise",
            MfthThemeTokens.status.toVerify.container,
            MfthThemeTokens.status.toVerify.content,
        )
        is PrivateLmStatus.Checking -> Triple(
            "Recherche…",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        is PrivateLmStatus.Offline -> Triple(
            "Hors ligne",
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrivateLmStatus.Idle -> Triple(
            "En veille",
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
                        Text("PrivateLM — Connexion auto", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Détecte et relie automatiquement votre serveur local PrivateLM.",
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
                    "Connecter automatiquement au retour dans l'app",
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
                    label = { Text("Hôte / IP PrivateLM") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("privatelm_host_input"),
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("privatelm_port_input"),
                )
            }

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text("Clé API PrivateLM (optionnelle, chiffrée Keystore)") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showKey) "Masquer la clé" else "Afficher la clé",
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privatelm_apikey_input"),
            )

            val detailLine = when (status) {
                is PrivateLmStatus.Connected -> "Actif sur ${status.baseUrl} (${status.label})"
                is PrivateLmStatus.NeedsApiKey -> "Serveur trouvé sur ${status.baseUrl} : renseignez sa clé API locale."
                is PrivateLmStatus.Offline -> status.detail
                PrivateLmStatus.Checking -> "Recherche rapide des ports PrivateLM…"
                PrivateLmStatus.Idle -> "Lancez le serveur dans PrivateLM puis appuyez sur Connecter."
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
                    Text("Connexion à PrivateLM…")
                } else {
                    Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connecter PrivateLM maintenant")
                }
            }
        }
    }
}
