package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.TemplateSectionDef
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val json = remember { Json { ignoreUnknownKeys = true } }
    var editing by remember { mutableStateOf<ProjectTemplateEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProjectTemplateEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Modèles de projet (${state.templates.size})") },
                actions = {
                    IconButton(onClick = { showCreate = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Nouveau modèle")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(state.templates, key = { it.id }) { tpl ->
                val sections = remember(tpl.sectionsJson) {
                    runCatching { json.decodeFromString<List<TemplateSectionDef>>(tpl.sectionsJson) }.getOrDefault(emptyList())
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                            if (tpl.description.isNotBlank()) {
                                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = sections.joinToString(" · ") { it.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { viewModel.duplicateTemplate(tpl) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Dupliquer en modèle perso")
                        }
                        IconButton(onClick = { editing = tpl }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Modifier")
                        }
                        if (!tpl.isBuiltIn) {
                            IconButton(onClick = { pendingDelete = tpl }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        val current = editing
        val initialSections = remember(current?.id, current?.sectionsJson) {
            if (current == null) "Boîte de réception\nIdées\nÀ faire\nPrompts finaux"
            else runCatching { json.decodeFromString<List<TemplateSectionDef>>(current.sectionsJson) }
                .getOrDefault(emptyList())
                .joinToString("\n") { it.name }
        }
        var name by remember(current?.id) { mutableStateOf(current?.name.orEmpty()) }
        var desc by remember(current?.id) { mutableStateOf(current?.description.orEmpty()) }
        var sectionsText by remember(current?.id) { mutableStateOf(initialSections) }

        AlertDialog(
            onDismissRequest = { editing = null; showCreate = false },
            title = { Text(if (current == null) "Nouveau modèle" else "Modifier le modèle") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = sectionsText,
                        onValueChange = { sectionsText = it },
                        label = { Text("Rubriques (une par ligne)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createOrUpdateTemplate(
                            id = current?.id,
                            name = name,
                            description = desc,
                            sectionNames = sectionsText.lines(),
                        )
                        editing = null
                        showCreate = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editing = null; showCreate = false }) { Text("Annuler") } },
        )
    }

    pendingDelete?.let { tpl ->
        ConfirmDangerDialog(
            title = "Supprimer ce modèle ?",
            message = "Le modèle « ${tpl.name} » sera supprimé. Les projets déjà créés avec ne seront pas affectés.",
            confirmLabel = "Supprimer",
            onConfirm = {
                viewModel.deleteTemplate(tpl.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
