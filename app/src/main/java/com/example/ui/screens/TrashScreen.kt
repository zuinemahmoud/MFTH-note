package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.BlockEntity
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.DateFormatHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var confirmEmpty by remember { mutableStateOf(false) }
    var pendingDeleteBlock by remember { mutableStateOf<BlockEntity?>(null) }
    var previewBlock by remember { mutableStateOf<BlockEntity?>(null) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(state.trashBlocks, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) state.trashBlocks
        else state.trashBlocks.filter { it.title.lowercase().contains(q) || it.content.lowercase().contains(q) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = { Text("${s.providers.trashTitle} (${state.trashBlocks.size})") },
                actions = {
                    if (state.trashBlocks.isNotEmpty()) {
                        TextButton(onClick = viewModel::restoreAllFromTrash) {
                            Text(s.providers.restoreAllBtn)
                        }
                        TextButton(onClick = { confirmEmpty = true }) {
                            Text(s.providers.emptyTrashBtn, color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (state.trashBlocks.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.DeleteOutline,
                title = s.providers.trashEmptyMsg,
                description = CompanionCopy.t(
                    lang,
                    "Les blocs supprimés sont conservés ici pour éviter toute perte accidentelle.",
                    "Deleted blocks are kept here to prevent accidental loss.",
                    "تُحفظ البطاقات المحذوفة هنا لتجنب فقدانها عن طريق الخطأ.",
                ),
                modifier = Modifier.padding(padding),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.trashBlocks.size > 2) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(CompanionCopy.t(lang, "Rechercher dans la corbeille…", "Search trash…", "ابحث في المهملات…")) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered, key = { it.id }) { block ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewBlock = block },
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(block.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(block.content, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = block.deletedAt?.let {
                                            CompanionCopy.t(
                                                lang,
                                                "Supprimé ${DateFormatHelper.formatShort(it, lang)}",
                                                "Deleted ${DateFormatHelper.formatShort(it, lang)}",
                                                "حُذف ${DateFormatHelper.formatShort(it, lang)}",
                                            )
                                        }.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row {
                                        TextButton(onClick = { viewModel.restoreFromTrash(block.id) }) {
                                            Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(CompanionCopy.t(lang, "Restaurer", "Restore", "استعادة"))
                                        }
                                        IconButton(onClick = { pendingDeleteBlock = block }) {
                                            Icon(Icons.Outlined.DeleteForever, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewBlock?.let { block ->
        AlertDialog(
            onDismissRequest = { previewBlock = null },
            title = { Text(block.title) },
            text = {
                SelectionContainer {
                    Text(
                        block.content,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.restoreFromTrash(block.id)
                    previewBlock = null
                }) { Text(CompanionCopy.t(lang, "Restaurer", "Restore", "استعادة")) }
            },
            dismissButton = {
                TextButton(onClick = { previewBlock = null }) { Text(s.common.close) }
            },
        )
    }

    pendingDeleteBlock?.let { block ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Supprimer définitivement ?", "Delete forever?", "حذف نهائي؟"),
            message = CompanionCopy.t(
                lang,
                "Le bloc « ${block.title} » sera effacé de manière irréversible.",
                "Block \"${block.title}\" will be permanently erased.",
                "سيُمسح « ${block.title} » نهائياً دون إمكانية الاسترجاع.",
            ),
            confirmLabel = s.common.delete,
            onConfirm = {
                viewModel.deleteForever(block.id)
                pendingDeleteBlock = null
            },
            onDismiss = { pendingDeleteBlock = null },
        )
    }

    if (confirmEmpty) {
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Vider définitivement la corbeille ?", "Permanently empty trash?", "إفراغ السلة نهائياً؟"),
            message = CompanionCopy.t(
                lang,
                "Tous les blocs dans la corbeille seront supprimés de manière irréversible.",
                "All blocks in Trash will be permanently deleted.",
                "ستُحذف جميع البطاقات في السلة نهائياً.",
            ),
            confirmLabel = s.providers.emptyTrashBtn,
            onConfirm = { viewModel.emptyTrash(); confirmEmpty = false },
            onDismiss = { confirmEmpty = false },
        )
    }
}
