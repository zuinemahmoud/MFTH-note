package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiActionsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AiActionEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AiActionEntity?>(null) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(state.actions, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) state.actions
        else state.actions.filter { it.name.lowercase().contains(q) || it.instruction.lowercase().contains(q) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Actions IA (${state.actions.size})") },
                actions = {
                    IconButton(onClick = { editing = null; showDialog = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Nouvelle action")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Rechercher une action IA…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(filtered, key = { it.id }) { act ->
                    val slotLabel = AiActionSlot.entries.firstOrNull { it.key == act.preferredSlot }?.labelFr ?: "Par défaut"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editing = act; showDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(act.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = act.instruction,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (act.isBuiltIn) "Intégrée · $slotLabel" else "Personnalisée · $slotLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { viewModel.duplicateAction(act) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Dupliquer")
                            }
                            IconButton(onClick = { editing = act; showDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Modifier")
                            }
                            if (!act.isBuiltIn) {
                                IconButton(onClick = { pendingDelete = act }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
        var instruction by remember(editing?.id) { mutableStateOf(editing?.instruction.orEmpty()) }
        var slot by remember(editing?.id) {
            mutableStateOf(
                AiActionSlot.entries.firstOrNull { it.key == editing?.preferredSlot } ?: AiActionSlot.DEFAULT
            )
        }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) "Nouvelle action IA" else "Modifier l'action") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = instruction, onValueChange = { instruction = it }, label = { Text("Instruction envoyée à l'IA") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    Text("Type de modèle préféré", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiActionSlot.entries.forEach { s ->
                            FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(s.labelFr) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAction(editing?.id, name, instruction, slot)
                        showDialog = false
                    },
                    enabled = name.isNotBlank() && instruction.isNotBlank(),
                ) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Annuler") } },
        )
    }

    pendingDelete?.let { act ->
        ConfirmDangerDialog(
            title = "Supprimer cette action IA ?",
            message = "L'action « ${act.name} » sera supprimée définitivement.",
            confirmLabel = "Supprimer",
            onConfirm = {
                viewModel.deleteAction(act.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
