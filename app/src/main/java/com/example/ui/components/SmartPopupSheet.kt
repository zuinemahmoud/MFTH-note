package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiRoutingMode
import com.example.data.model.ProjectEntity
import com.example.ui.theme.MfthThemeTokens
import com.example.ui.theme.MonoFontFamily
import com.example.util.ClipboardClassifier
import com.example.util.ClipboardHelper
import com.example.util.TokenEstimator

data class SmartInsight(
    val label: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val containerColor: Color? = null,
    val onClick: (() -> Unit)? = null,
)

/**
 * Popup intelligent contextuel :
 * analyse instantanément le presse-papiers actuel (hors ligne),
 * propose des diagnostics / raccourcis contextuels, la copie nettoyée
 * et un accès direct aux thèmes et actions rapides.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartPopupSheet(
    title: String = "Popup intelligent",
    subtitle: String = "Accès rapides & détection instantanée",
    insights: List<SmartInsight> = emptyList(),
    quickProjects: List<ProjectEntity> = emptyList(),
    onOpenProject: ((String) -> Unit)? = null,
    onPasteClipAsBlock: ((String) -> Unit)? = null,
    onPasteClipIntoProject: ((String, String) -> Unit)? = null,
    onOpenClipboard: (() -> Unit)? = null,
    onSplitClipWithAi: ((String) -> Unit)? = null,
    onConfigureAi: (() -> Unit)? = null,
    onOpenTheme: (() -> Unit)? = null,
    isOnline: Boolean = true,
    activeModelCount: Int = 0,
    aiRoutingMode: AiRoutingMode? = null,
    vibrateOnCopy: Boolean = true,
    playSoundOnAction: Boolean = false,
    actions: List<QuickActionItem>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val clipSnapshot = remember(refreshTick) { ClipboardHelper.readClipSnapshot(context) }
    val classified = remember(clipSnapshot?.text, clipSnapshot?.isOsSensitive) {
        clipSnapshot?.let { ClipboardClassifier.classify(it.text, it.isOsSensitive) }
    }
    val clipTokens = remember(clipSnapshot?.text) {
        clipSnapshot?.text?.let { TokenEstimator.estimateTokens(it) } ?: 0
    }
    var cleanedFeedback by remember(refreshTick) { mutableStateOf(false) }
    val statusColors = MfthThemeTokens.status

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // En-tête intelligent
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onOpenTheme != null) {
                    IconButton(
                        onClick = {
                            onDismiss()
                            onOpenTheme()
                        },
                        modifier = Modifier.testTag("smart_popup_theme_button"),
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = "Changer de thème", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(
                    onClick = { refreshTick++ },
                    modifier = Modifier.testTag("smart_popup_refresh_clipboard"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Actualiser le presse-papiers")
                }
            }

            // Barre d'état IA + diagnostic en temps réel
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AiStatusChip(
                    isOnline = isOnline,
                    activeModelCount = activeModelCount,
                    onClick = {
                        onDismiss()
                        onConfigureAi?.invoke()
                    },
                )
                if (aiRoutingMode != null && activeModelCount > 0) {
                    StatusPill(
                        label = aiRoutingMode.labelFr,
                        icon = Icons.Outlined.AutoAwesome,
                        contentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        onClick = onConfigureAi?.let { cb ->
                            {
                                onDismiss()
                                cb()
                            }
                        },
                    )
                }
                insights.forEach { insight ->
                    StatusPill(
                        label = insight.label,
                        icon = insight.icon,
                        contentColor = insight.tint ?: statusColors.neutral.content,
                        containerColor = insight.containerColor ?: statusColors.neutral.container,
                        onClick = insight.onClick?.let { cb ->
                            {
                                onDismiss()
                                cb()
                            }
                        },
                    )
                }
            }

            // Carte d'analyse intelligente du presse-papiers actuel
            if (clipSnapshot != null && classified != null) {
                val accent = Color(classified.category.colorHex)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_popup_clipboard_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                if (classified.isLikelySensitive) Icons.Outlined.Security
                                else iconForClipboardCategory(classified.category),
                                contentDescription = classified.category.labelFr,
                                tint = if (classified.isLikelySensitive) statusColors.toVerify.content else accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (classified.isLikelySensitive) "Presse-papiers : contenu sensible détecté"
                                else "Détecté : ${classified.category.labelFr}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (classified.isLikelySensitive) statusColors.toVerify.content else accent,
                                modifier = Modifier.weight(1f),
                            )
                            if (!classified.isLikelySensitive) {
                                Text(
                                    text = "~$clipTokens tok.",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (classified.isLikelySensitive) {
                            Text(
                                text = "Par sécurité, l'aperçu est masqué automatiquement (mot de passe ou clé API détecté).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = classified.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = clipSnapshot.text.trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (classified.autoTags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    classified.autoTags.take(4).forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = accent.copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        var selectedTargetProjectId by remember(quickProjects) {
                            mutableStateOf(quickProjects.firstOrNull()?.id)
                        }
                        if (!classified.isLikelySensitive && onPasteClipIntoProject != null && quickProjects.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(quickProjects.take(6), key = { "dest_${it.id}" }) { proj ->
                                    val sel = proj.id == selectedTargetProjectId
                                    val pColor = Color(proj.colorHex)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) pColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                        border = BorderStroke(
                                            if (sel) 1.5.dp else 0.5.dp,
                                            if (sel) pColor else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { selectedTargetProjectId = proj.id },
                                    ) {
                                        Text(
                                            text = proj.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }

                        val cleanedText = remember(clipSnapshot.text) {
                            ClipboardHelper.cleanClipText(clipSnapshot.text)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!classified.isLikelySensitive && (onPasteClipIntoProject != null || onPasteClipAsBlock != null)) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        val dest = selectedTargetProjectId
                                        if (onPasteClipIntoProject != null && dest != null) {
                                            onPasteClipIntoProject(dest, clipSnapshot.text)
                                        } else {
                                            onPasteClipAsBlock?.invoke(clipSnapshot.text)
                                        }
                                    },
                                    modifier = Modifier.testTag("smart_popup_paste_block"),
                                ) {
                                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Créer bloc")
                                }
                            }
                            if (!classified.isLikelySensitive && cleanedText != clipSnapshot.text) {
                                OutlinedButton(
                                    onClick = {
                                        ClipboardHelper.copyText(
                                            context = context,
                                            label = "Texte nettoyé",
                                            text = cleanedText,
                                            vibrate = vibrateOnCopy,
                                            playSound = playSoundOnAction,
                                        )
                                        cleanedFeedback = true
                                    },
                                    modifier = Modifier.testTag("smart_popup_clean_copy"),
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (cleanedFeedback) "Nettoyé !" else "Nettoyer")
                                }
                            }
                            if (onOpenClipboard != null) {
                                FilledTonalButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenClipboard()
                                    },
                                    modifier = Modifier.testTag("smart_popup_open_clipboard"),
                                ) {
                                    Text("Historique")
                                }
                            }
                            if (onSplitClipWithAi != null && !classified.isLikelySensitive && clipSnapshot.text.length >= 220) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onSplitClipWithAi(clipSnapshot.text)
                                    },
                                    modifier = Modifier.testTag("smart_popup_split_ai"),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Découper IA")
                                }
                            }
                        }
                    }
                }
            }

            // Accès direct aux projets (si sur l'accueil)
            if (quickProjects.isNotEmpty() && onOpenProject != null) {
                Text("Accès direct aux projets", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickProjects.take(8), key = { it.id }) { proj ->
                        val pColor = Color(proj.colorHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = pColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.75.dp, pColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onDismiss()
                                    onOpenProject(proj.id)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(iconForKey(proj.iconKey), contentDescription = proj.name, tint = pColor, modifier = Modifier.size(16.dp))
                                Text(
                                    proj.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Invitation rapide à configurer l'IA si aucun modèle actif
            if (activeModelCount == 0 && onConfigureAi != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onConfigureAi()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Text(
                            "Ajoutez un fournisseur IA (OpenAI, Anthropic, Groq, Ollama…) pour activer le découpage et le prompt final IA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                Text("Actions rapides", style = MaterialTheme.typography.labelLarge)
            }

            actions.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEach { item ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onDismiss()
                                    item.onClick()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.tint ?: MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
