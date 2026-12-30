package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MfthApplication
import com.example.data.prefs.UserPrefs
import com.example.util.SpeechTextUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsCard(
    prefs: UserPrefs,
    onTtsEnabledChange: (Boolean) -> Unit,
    onTtsAutoReadChange: (Boolean) -> Unit,
    onTtsStripMarkdownChange: (Boolean) -> Unit,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onTtsLanguageChange: (String) -> Unit,
    onSttLanguageChange: (String) -> Unit,
    onSttPreferOfflineChange: (Boolean) -> Unit,
    onSttAutoSendChange: (Boolean) -> Unit,
    onSttAppendModeChange: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as MfthApplication).container }
    val ttsController = container.ttsController
    val sttController = container.sttController
    val isSpeaking by ttsController.isSpeaking.collectAsStateWithLifecycle()
    val ttsStatus by ttsController.statusMessage.collectAsStateWithLifecycle()
    val isListening by sttController.isListening.collectAsStateWithLifecycle()
    val partialText by sttController.partialText.collectAsStateWithLifecycle()
    var lastMicSample by remember { mutableStateOf("") }

    var rateDraft by remember(prefs.ttsSpeechRate) { mutableFloatStateOf(prefs.ttsSpeechRate) }
    var pitchDraft by remember(prefs.ttsPitch) { mutableFloatStateOf(prefs.ttsPitch) }

    val triggerMicTest = rememberVoiceMicTrigger(
        sttController = sttController,
        prefs = prefs,
        onResult = { text -> lastMicSample = text },
        onNotice = onShowMessage,
    )

    LaunchedEffect(ttsStatus) {
        ttsStatus?.let {
            onShowMessage(it)
            ttsController.clearStatus()
        }
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.stop() }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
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
                        Icons.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text("Synthèse vocale (TTS natif)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Utilise le moteur Android sans clé API ni service externe.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = prefs.ttsEnabled,
                    onCheckedChange = onTtsEnabledChange,
                    modifier = Modifier.testTag("settings_tts_enabled_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Lire auto les réponses IA", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Énonce chaque nouvelle réponse reçue dans l'Assistant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prefs.ttsAutoReadReplies,
                    onCheckedChange = onTtsAutoReadChange,
                    enabled = prefs.ttsEnabled,
                    modifier = Modifier.testTag("settings_tts_auto_read_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Ignorer le Markdown / code", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Adoucit la lecture en remplaçant les blocs de code et symboles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prefs.ttsStripMarkdown,
                    onCheckedChange = onTtsStripMarkdownChange,
                    enabled = prefs.ttsEnabled,
                    modifier = Modifier.testTag("settings_tts_strip_md_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Vitesse : ${"%.2f".format(rateDraft)}×",
                    style = MaterialTheme.typography.labelMedium,
                )
                TextButton(
                    onClick = {
                        rateDraft = 1.0f
                        pitchDraft = 1.0f
                        onTtsRateChange(1.0f)
                        onTtsPitchChange(1.0f)
                    },
                    modifier = Modifier.testTag("settings_tts_reset_button"),
                ) {
                    Text("Par défaut")
                }
            }
            Slider(
                value = rateDraft,
                onValueChange = { rateDraft = ((it * 20).toInt() / 20f).coerceIn(0.6f, 1.8f) },
                onValueChangeFinished = { onTtsRateChange(rateDraft) },
                valueRange = 0.6f..1.8f,
                enabled = prefs.ttsEnabled,
                modifier = Modifier.testTag("settings_tts_rate_slider"),
            )

            Text(
                "Hauteur de voix (pitch) : ${"%.2f".format(pitchDraft)}",
                style = MaterialTheme.typography.labelMedium,
            )
            Slider(
                value = pitchDraft,
                onValueChange = { pitchDraft = ((it * 20).toInt() / 20f).coerceIn(0.6f, 1.5f) },
                onValueChangeFinished = { onTtsPitchChange(pitchDraft) },
                valueRange = 0.6f..1.5f,
                enabled = prefs.ttsEnabled,
                modifier = Modifier.testTag("settings_tts_pitch_slider"),
            )

            Text("Langue TTS", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpeechTextUtils.SUPPORTED_LANGUAGES.forEach { (tag, label) ->
                    FilterChip(
                        selected = prefs.ttsLanguageTag == tag,
                        onClick = { onTtsLanguageChange(tag) },
                        enabled = prefs.ttsEnabled,
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_tts_lang_${tag.ifBlank { "system" }.lowercase()}"),
                    )
                }
            }

            Button(
                onClick = {
                    if (isSpeaking) {
                        ttsController.stop()
                    } else {
                        ttsController.testVoice(
                            prefs.copy(
                                ttsSpeechRate = rateDraft,
                                ttsPitch = pitchDraft,
                            )
                        )
                    }
                },
                enabled = prefs.ttsEnabled || isSpeaking,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tts_test_button"),
            ) {
                Icon(
                    if (isSpeaking) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSpeaking) "Arrêter le test vocal" else "Tester la voix (TTS)")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text("Dictée vocale (STT natif)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Reconnaissance Android intégrée (avec repli système automatique).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text("Langue de dictée", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpeechTextUtils.SUPPORTED_LANGUAGES.forEach { (tag, label) ->
                    FilterChip(
                        selected = prefs.sttLanguageTag == tag,
                        onClick = { onSttLanguageChange(tag) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_stt_lang_${tag.ifBlank { "system" }.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Préférer la dictée hors ligne", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Demande au moteur Android d'utiliser les packs hors ligne si installés.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prefs.sttPreferOffline,
                    onCheckedChange = onSttPreferOfflineChange,
                    modifier = Modifier.testTag("settings_stt_offline_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Envoi auto dans l'Assistant", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Envoie directement le message dès la fin de votre phrase dictée.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prefs.sttAutoSendAssistant,
                    onCheckedChange = onSttAutoSendChange,
                    modifier = Modifier.testTag("settings_stt_auto_send_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Ajouter au texte existant", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Activé : ajoute la dictée à la suite · Désactivé : remplace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prefs.sttAppendMode,
                    onCheckedChange = onSttAppendModeChange,
                    modifier = Modifier.testTag("settings_stt_append_switch"),
                )
            }

            OutlinedButton(
                onClick = triggerMicTest,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_stt_test_button"),
            ) {
                Icon(
                    if (isListening) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isListening) "Arrêter l'écoute…" else "Tester le micro (STT)")
            }

            if (isListening || lastMicSample.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isListening) {
                            partialText.ifBlank { "Écoute en cours… parlez." }
                        } else {
                            "Dernier test : « $lastMicSample »"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}
