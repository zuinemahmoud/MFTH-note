package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.ClipboardHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenAiActions: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenTrash: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showImportDialog by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Réglages & sauvegarde") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Apparence", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.prefs.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.labelFr) },
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Marquer « Envoyé » auto après copie", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Désactivé : propose un raccourci après chaque copie.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.prefs.autoMarkSentOnCopy,
                        onCheckedChange = viewModel::setAutoMarkSent,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "Délai d'attente IA : ${state.prefs.defaultTimeoutSec} s",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Slider(
                        value = state.prefs.defaultTimeoutSec.toFloat(),
                        onValueChange = { viewModel.setTimeoutSec(it.toInt()) },
                        valueRange = 15f..180f,
                        steps = 10,
                    )
                }
            }

            HorizontalDivider()
            Text("Configuration", style = MaterialTheme.typography.titleMedium)

            SettingsNavRow(
                icon = Icons.Outlined.Key,
                title = "Fournisseurs & modèles IA",
                subtitle = "${state.providers.size} fournisseur(s), ${state.models.size} modèle(s)",
                onClick = onOpenProviders,
                testTag = "settings_providers_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.AutoAwesome,
                title = "Actions IA",
                subtitle = "${state.actions.size} action(s) (modifiables & personnalisables)",
                onClick = onOpenAiActions,
                testTag = "settings_actions_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.DashboardCustomize,
                title = "Modèles de projet",
                subtitle = "${state.templates.size} modèle(s)",
                onClick = onOpenTemplates,
                testTag = "settings_templates_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.DeleteOutline,
                title = "Corbeille",
                subtitle = "${state.trashBlocks.size} bloc(s) récupérable(s)",
                onClick = onOpenTrash,
                testTag = "settings_trash_row",
            )

            HorizontalDivider()
            Text("Sauvegarde & export (sans aucune clé API)", style = MaterialTheme.typography.titleMedium)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val json = viewModel.exportAllJson()
                            ClipboardHelper.shareText(context, "mfth-planner-backup.json", json)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JSON")
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val md = viewModel.exportAllMarkdown()
                            ClipboardHelper.shareText(context, "mfth-planner-export.md", md)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Markdown")
                }
                Button(
                    onClick = { showImportDialog = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Upload, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importer")
                }
            }

            Spacer(modifier = Modifier.padding(bottom = 16.dp))
        }
    }

    if (showImportDialog) {
        val context = LocalContext.current
        var jsonInput by remember { mutableStateOf(ClipboardHelper.readText(context).orEmpty()) }
        var replaceAll by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importer une sauvegarde JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text("Collez le contenu JSON") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !replaceAll, onClick = { replaceAll = false }, label = { Text("Fusionner") })
                        FilterChip(selected = replaceAll, onClick = { replaceAll = true }, label = { Text("Remplacer tout") })
                    }
                    if (replaceAll) {
                        Text(
                            "Attention : « Remplacer tout » effacera les projets actuels avant l'import.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importBackupJson(jsonInput, replaceAll) { msg ->
                            showImportDialog = false
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    enabled = jsonInput.isNotBlank(),
                ) { Text("Importer") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
