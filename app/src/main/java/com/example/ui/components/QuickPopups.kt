package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.ProgressStatus
import com.example.data.model.SendStatus
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.data.model.ValidityStatus
import com.example.ui.theme.MfthThemeTokens
import com.example.ui.theme.MonoFontFamily
import com.example.util.TokenEstimator

@Composable
fun AiStatusChip(
    isOnline: Boolean,
    activeModelCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MfthThemeTokens.status
    val (label, icon, pair) = when {
        !isOnline -> Triple("Hors ligne", Icons.Outlined.WifiOff, colors.toVerify)
        activeModelCount == 0 -> Triple("IA à configurer", Icons.Outlined.Key, colors.neutral)
        else -> Triple("IA · $activeModelCount modèle(s)", Icons.Outlined.AutoAwesome, colors.valid)
    }
    StatusPill(
        label = label,
        icon = icon,
        contentColor = pair.content,
        containerColor = pair.container,
        onClick = onClick,
        modifier = modifier,
        testTag = "ai_status_chip",
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickThemeSheet(
    currentMode: ThemeMode,
    currentPalette: ThemePalette,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectPalette: (ThemePalette) -> Unit,
    onDismiss: () -> Unit,
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Thème & couleurs", style = MaterialTheme.typography.titleLarge)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("theme_sheet_close_button"),
                ) { Text("Fermer") }
            }

            Text("Mode d'affichage", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == currentMode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.labelFr) },
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Text("Palette visuelle (${ThemePalette.entries.size})", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePalette.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { palette ->
                            val selected = palette == currentPalette
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelectPalette(palette) }
                                    .testTag("theme_palette_${palette.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    if (selected) 2.dp else 0.75.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PaletteTriDotSwatch(palette = palette, selected = selected)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(palette.labelFr, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        Text(
                                            palette.subtitleFr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun PaletteTriDotSwatch(palette: ThemePalette, selected: Boolean) {
    Box(
        modifier = Modifier
            .width(36.dp)
            .height(26.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 16.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color(palette.previewTertiaryHex)),
        )
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color(palette.previewSecondaryHex)),
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(palette.previewHex)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

data class QuickActionItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val tint: Color? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsSheet(
    title: String = "Actions rapides",
    actions: List<QuickActionItem>,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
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
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.tint ?: MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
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

@Composable
fun QuickHelpDialog(
    onDismiss: () -> Unit,
    onOpenWiki: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Guide & raccourcis") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HelpRow(Icons.Outlined.Bolt, "Popup intelligent", "Touchez l'éclair en haut pour analyser instantanément votre presse-papiers, voir vos alertes et lancer vos raccourcis.")
                HelpRow(Icons.Outlined.ContentPaste, "Presse-papiers auto", "Récupère et classe automatiquement vos copies dès le retour sur l'app, hors ligne et sans permission sensible.")
                HelpRow(Icons.Outlined.TouchApp, "Sélection multiple", "Appui long sur un bloc ou un extrait pour copier ensemble, fusionner, changer les statuts, déplacer ou lancer une action IA.")
                HelpRow(Icons.Outlined.CheckCircle, "3 statuts indépendants", "Touchez chaque pastille (Envoi, Validité, Avancement) pour changer son état en un seul geste.")
                HelpRow(Icons.Outlined.ContentCopy, "Après chaque copie", "Vibration légère et raccourci pour marquer « Envoyé » (ou mode auto dans Réglages).")
                HelpRow(Icons.Outlined.AutoAwesome, "IA Mode A / Mode B & hors ligne", "Connectez une API perso (Mode A) ou un serveur local (Mode B : Ollama, LM Studio). Même sans IA, assemblez un prompt Markdown brut.")
                HelpRow(Icons.Outlined.Palette, "${ThemePalette.entries.size} thèmes clair / sombre", "Changez de palette ou de taille de texte à tout moment.")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Compris") }
        },
        dismissButton = onOpenWiki?.let { openWiki ->
            {
                TextButton(onClick = {
                    onDismiss()
                    openWiki()
                }) {
                    Text("Ouvrir le Wiki")
                }
            }
        },
    )
}

@Composable
private fun HelpRow(icon: ImageVector, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ProjectStatsDialog(
    projectName: String,
    blocks: List<BlockEntity>,
    onDismiss: () -> Unit,
) {
    val total = blocks.size
    val totalChars = blocks.sumOf { it.content.length }
    val totalWords = blocks.sumOf {
        it.content.trim().takeIf { s -> s.isNotEmpty() }?.split(Regex("\\s+"))?.size ?: 0
    }
    val totalTokens = blocks.sumOf { TokenEstimator.estimateTokens(it.content) }
    val sentCount = blocks.count { it.sendStatus == SendStatus.SENT }
    val validCount = blocks.count { it.validityStatus == ValidityStatus.VALID }
    val invalidCount = blocks.count { it.validityStatus == ValidityStatus.INVALID }
    val toVerifyCount = blocks.count { it.validityStatus == ValidityStatus.TO_VERIFY }
    val doneCount = blocks.count { it.progressStatus == ProgressStatus.DONE }
    val inProgCount = blocks.count { it.progressStatus == ProgressStatus.IN_PROGRESS }
    val modifiedCount = blocks.count { it.isModifiedSinceSent }
    val colors = MfthThemeTokens.status

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Statistiques — $projectName") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatMini("Blocs", "$total")
                        StatMini("Mots", "$totalWords")
                        StatMini("Car.", "$totalChars")
                        StatMini("Tokens", "~$totalTokens")
                    }
                }

                StatBar("Envoyés", sentCount, total, colors.sent.content)
                StatBar("Valides", validCount, total, colors.valid.content)
                StatBar("À vérifier", toVerifyCount, total, colors.toVerify.content)
                StatBar("Non valides", invalidCount, total, colors.invalid.content)
                StatBar("Faits", doneCount, total, colors.valid.content)
                StatBar("En cours", inProgCount, total, colors.inProgress.content)
                if (modifiedCount > 0) {
                    Text(
                        text = "$modifiedCount bloc(s) modifié(s) depuis leur dernier envoi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.toVerify.content,
                    )
                }

                HorizontalDivider()
                Text("Répartition par type", style = MaterialTheme.typography.labelLarge)
                BlockType.entries.forEach { t ->
                    val c = blocks.count { it.type == t }
                    if (c > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t.labelFr, style = MaterialTheme.typography.bodySmall)
                            Text("$c", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        },
    )
}

@Composable
private fun StatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = MonoFontFamily, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatBar(label: String, count: Int, total: Int, barColor: Color) {
    val ratio = if (total == 0) 0f else count.toFloat() / total.toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$count / $total", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
        }
        LinearProgressIndicator(
            progress = { ratio },
            color = barColor,
            trackColor = barColor.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    }
}
