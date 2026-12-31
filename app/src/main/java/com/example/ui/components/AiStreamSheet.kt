package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MfthApplication
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.AttemptLogEntry
import com.example.data.prefs.UserPrefs
import com.example.ui.theme.MfthThemeTokens
import com.example.util.TokenEstimator

data class AiStreamUiState(
    val isVisible: Boolean = false,
    val title: String = "",
    val originalText: String = "",
    val streamedText: String = "",
    val statusLine: String = "",
    val modelUsedLabel: String = "",
    val lastModelEntityId: String = "",
    val attemptLog: List<AttemptLogEntry> = emptyList(),
    val isStreaming: Boolean = false,
    val isPartialCut: Boolean = false,
    val errorFr: String? = null,
    val targetBlockIds: List<String> = emptyList(),
    val isFinalPrompt: Boolean = false,
    val isUpdateMode: Boolean = false,
    val finalPromptLengthLabel: String = "",
    val fallbackNotice: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiStreamBottomSheet(
    state: AiStreamUiState,
    onStop: () -> Unit,
    onReplace: (String) -> Unit,
    onSaveAsNew: (String) -> Unit,
    onCopy: (String) -> Unit,
    onRetryNext: () -> Unit,
    onRetrySame: () -> Unit,
    onOpenProviders: (() -> Unit)? = null,
    onShare: ((String) -> Unit)? = null,
    ttsPrefs: UserPrefs = UserPrefs(),
    onDismiss: () -> Unit,
) {
    if (!state.isVisible) return
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val ttsController = remember(context) {
        (context.applicationContext as MfthApplication).container.ttsController
    }
    val isSpeaking by ttsController.isSpeaking.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember(state.isVisible, state.originalText) { mutableIntStateOf(0) }
    var isEditingResult by remember(state.isVisible, state.isStreaming) { mutableStateOf(false) }
    var editableText by remember(state.isVisible, state.isStreaming) { mutableStateOf(state.streamedText) }
    var elapsedSec by remember(state.isVisible, state.isStreaming) { mutableIntStateOf(0) }
    val streamScroll = rememberScrollState()

    DisposableEffect(ttsController) {
        onDispose { ttsController.stop() }
    }

    LaunchedEffect(state.isVisible, state.isStreaming) {
        if (state.isVisible && state.isStreaming) {
            elapsedSec = 0
            while (true) {
                delay(1000L)
                elapsedSec++
            }
        }
    }

    LaunchedEffect(state.streamedText.length, state.isStreaming) {
        if (state.isStreaming && tabIndex == 0 && !isEditingResult) {
            streamScroll.scrollTo(streamScroll.maxValue)
        }
    }

    val effectiveText = if (isEditingResult) editableText else state.streamedText

    ModalBottomSheet(
        onDismissRequest = {
            if (!state.isStreaming) {
                ttsController.stop()
                onDismiss()
            }
        },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.modelUsedLabel.isNotBlank()) {
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Modèle : ${state.modelUsedLabel}",
                                "Model: ${state.modelUsedLabel}",
                                "النموذج: ${state.modelUsedLabel}",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else if (state.statusLine.isNotBlank()) {
                        Text(
                            text = state.statusLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.fallbackNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                if (!state.isStreaming && state.streamedText.isNotBlank()) {
                    IconButton(onClick = {
                        if (!isEditingResult) editableText = state.streamedText
                        isEditingResult = !isEditingResult
                    }) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = CompanionCopy.t(lang, "Ajuster la réponse", "Edit reply", "تعديل الرد"),
                            tint = if (isEditingResult) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = { if (state.isStreaming) onStop() else onDismiss() }) {
                    Icon(Icons.Outlined.Close, contentDescription = s.common.close)
                }
            }

            if (state.isStreaming) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            append(state.statusLine.ifBlank { s.project.aiStreamGenerating })
                            if (elapsedSec > 0) append(CompanionCopy.t(lang, " (${elapsedSec} s)", " (${elapsedSec}s)", " (${elapsedSec} ث)"))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("ai_stop_button"),
                    ) {
                        Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.common.stop)
                    }
                }
            }

            if (state.errorFr != null) {
                val errColors = if (state.isPartialCut) MfthThemeTokens.status.toVerify else MfthThemeTokens.status.invalid
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = errColors.container,
                    border = BorderStroke(0.5.dp, errColors.content.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = errColors.content, modifier = Modifier.size(18.dp))
                            Text(
                                text = state.errorFr,
                                style = MaterialTheme.typography.bodySmall,
                                color = errColors.content,
                            )
                        }
                        if (onOpenProviders != null && (state.errorFr.contains("Aucun modèle", true) || state.errorFr.contains("clé API", true) || state.errorFr.contains("fournisseur", true) || state.errorFr.contains("No active", true) || state.errorFr.contains("model", true))) {
                            OutlinedButton(onClick = { onDismiss(); onOpenProviders() }) {
                                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.common.openAiProviders)
                            }
                        }
                    }
                }
            }

            if (state.originalText.isNotBlank() && !state.isFinalPrompt) {
                PrimaryTabRow(selectedTabIndex = tabIndex) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        text = {
                            Text(
                                if (isEditingResult) {
                                    CompanionCopy.t(lang, "Après (édité)", "After (edited)", "بعد (معدّل)")
                                } else {
                                    CompanionCopy.t(lang, "Après (IA)", "After (AI)", "بعد (ذكاء)")
                                },
                            )
                        },
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        text = { Text(CompanionCopy.t(lang, "Avant", "Before", "قبل")) },
                    )
                }
            }

            if (isEditingResult && tabIndex == 0) {
                OutlinedTextField(
                    value = editableText,
                    onValueChange = { editableText = it },
                    label = { Text(CompanionCopy.t(lang, "Ajustez la réponse avant d'enregistrer", "Adjust reply before saving", "عدّل الرد قبل الحفظ")) },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 320.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    SelectionContainer {
                        val displayed = if (tabIndex == 1 && state.originalText.isNotBlank()) state.originalText
                        else effectiveText.ifBlank {
                            if (state.isStreaming) {
                                CompanionCopy.t(lang, "En attente du premier mot…", "Waiting for first token…", "بانتظار الكلمة الأولى…")
                            } else {
                                CompanionCopy.t(lang, "Aucun texte reçu.", "No text received.", "لم يُستلم أي نص.")
                            }
                        }
                        Text(
                            text = displayed,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .verticalScroll(streamScroll)
                                .padding(14.dp),
                        )
                    }
                }
            }

            if (effectiveText.isNotBlank()) {
                val origTok = remember(state.originalText) {
                    if (state.originalText.isBlank()) 0 else TokenEstimator.estimateTokens(state.originalText)
                }
                val newTok = TokenEstimator.estimateTokens(effectiveText)
                val deltaText = if (origTok > 0 && !state.isFinalPrompt) {
                    val diff = newTok - origTok
                    if (diff >= 0) " · +$diff tok." else " · $diff tok."
                } else ""
                Text(
                    text = TokenEstimator.formatStats(effectiveText) + deltaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = state.attemptLog.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${s.project.aiStreamAttempts} (${state.attemptLog.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        state.attemptLog.forEach { entry ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (entry.succeeded) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (entry.succeeded) MfthThemeTokens.status.valid.content else MfthThemeTokens.status.invalid.content,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = buildString {
                                        append("${entry.modelLabel} (${entry.providerName})")
                                        if (entry.retried429) append(" [x2]")
                                        if (entry.succeeded) append(" · ${entry.durationMs} ms")
                                        else entry.errorFr?.let { append(" : ${it.take(70)}") }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            if (!state.isStreaming) {
                if (state.isPartialCut) {
                    Button(
                        onClick = onRetryNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_retry_next_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(CompanionCopy.t(lang, "Relancer avec le modèle suivant", "Retry with next model", "إعادة المحاولة بالنموذج التالي"))
                    }
                }
                if (effectiveText.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!state.isFinalPrompt && state.targetBlockIds.size == 1) {
                            Button(
                                onClick = { onReplace(effectiveText) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_replace_button"),
                            ) {
                                Text(s.editor.replaceContent)
                            }
                        }
                        FilledTonalButton(
                            onClick = { onSaveAsNew(effectiveText) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_save_new_button"),
                        ) {
                            Text(if (state.isFinalPrompt) s.common.save else s.project.newBlock)
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    TextButton(onClick = { onCopy(effectiveText) }, enabled = effectiveText.isNotBlank()) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.common.copy)
                    }
                    if (onShare != null) {
                        TextButton(onClick = { onShare(effectiveText) }, enabled = effectiveText.isNotBlank()) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.common.share)
                        }
                    }
                    TextButton(
                        onClick = {
                            if (isSpeaking) ttsController.stop() else ttsController.speak(effectiveText, ttsPrefs)
                        },
                        enabled = effectiveText.isNotBlank(),
                        modifier = Modifier.testTag("ai_stream_tts_button"),
                    ) {
                        Icon(
                            if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isSpeaking) s.common.stop else s.project.aiStreamReadAloud)
                    }
                    TextButton(onClick = onRetrySame) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(CompanionCopy.t(lang, "Relancer", "Retry", "إعادة"))
                    }
                    TextButton(onClick = {
                        ttsController.stop()
                        onDismiss()
                    }) {
                        Text(s.common.close)
                    }
                }
            }
        }
    }
}
