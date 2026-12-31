package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.i18n.subtitle
import com.example.data.model.HomeQuickAction

fun iconForHomeQuickAction(action: HomeQuickAction): ImageVector = when (action) {
    HomeQuickAction.COMPANION -> Icons.Outlined.Face
    HomeQuickAction.QUICK_PASTE -> Icons.Outlined.ContentPaste
    HomeQuickAction.NEW_PROJECT -> Icons.Outlined.Add
    HomeQuickAction.CLIPBOARD -> Icons.Outlined.ContentPaste
    HomeQuickAction.SMART_POPUP -> Icons.Outlined.Bolt
    HomeQuickAction.THEMES -> Icons.Outlined.Palette
    HomeQuickAction.PROVIDERS -> Icons.Outlined.Key
    HomeQuickAction.WIKI -> Icons.AutoMirrored.Outlined.MenuBook
    HomeQuickAction.TRASH -> Icons.Outlined.DeleteOutline
    HomeQuickAction.SETTINGS -> Icons.Outlined.Settings
    HomeQuickAction.OVERLAY_HUB -> Icons.Outlined.Layers
    HomeQuickAction.TEMPLATES -> Icons.Outlined.ViewKanban
    HomeQuickAction.PROMPT_PRESETS -> Icons.Outlined.Terminal
}

@Composable
fun QuickActionsCustomizerDialog(
    enabledIds: List<String>,
    onToggle: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val orderedEnabled = enabledIds.mapNotNull { HomeQuickAction.fromId(it) }
    val disabledActions = HomeQuickAction.entries.filter { it.id !in enabledIds }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.home.customizeActions) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    s.home.customizeActionsDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                orderedEnabled.forEachIndexed { idx, action ->
                    val actionLabel = action.label(lang)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = orderedEnabled.size > 1) { onToggle(action.id) }
                            .testTag("quick_action_toggle_${action.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = true,
                                enabled = orderedEnabled.size > 1,
                                onCheckedChange = { onToggle(action.id) },
                            )
                            Icon(
                                imageVector = iconForHomeQuickAction(action),
                                contentDescription = actionLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                            ) {
                                Text(actionLabel, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    action.subtitle(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            IconButton(
                                onClick = { onMove(action.id, -1) },
                                enabled = idx > 0,
                            ) {
                                Icon(
                                    Icons.Outlined.ArrowUpward,
                                    contentDescription = CompanionCopy.t(
                                        lang,
                                        "Monter $actionLabel",
                                        "Move $actionLabel up",
                                        "تحريك $actionLabel لأعلى",
                                    ),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onMove(action.id, 1) },
                                enabled = idx < orderedEnabled.lastIndex,
                            ) {
                                Icon(
                                    Icons.Outlined.ArrowDownward,
                                    contentDescription = CompanionCopy.t(
                                        lang,
                                        "Descendre $actionLabel",
                                        "Move $actionLabel down",
                                        "تحريك $actionLabel لأسفل",
                                    ),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                if (disabledActions.isNotEmpty()) {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Autres actions disponibles",
                            "Other available actions",
                            "إجراءات أخرى متاحة",
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    disabledActions.forEach { action ->
                        val actionLabel = action.label(lang)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(action.id) }
                                .testTag("quick_action_toggle_${action.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = false,
                                    onCheckedChange = { onToggle(action.id) },
                                )
                                Icon(
                                    imageVector = iconForHomeQuickAction(action),
                                    contentDescription = actionLabel,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                ) {
                                    Text(actionLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        action.subtitle(lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("quick_actions_done_button"),
            ) { Text(s.common.finish) }
        },
        dismissButton = {
            TextButton(
                onClick = onReset,
                modifier = Modifier.testTag("quick_actions_reset_button"),
            ) { Text(CompanionCopy.t(lang, "Par défaut", "Default", "افتراضي")) }
        },
    )
}
