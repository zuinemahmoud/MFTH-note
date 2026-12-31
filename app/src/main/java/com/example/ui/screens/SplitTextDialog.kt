package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.BlockType
import com.example.ui.viewmodel.ProjectViewModel
import com.example.util.ClipboardHelper
import com.example.util.TokenEstimator

@Composable
fun SplitTextDialog(
    viewModel: ProjectViewModel,
    onDismiss: () -> Unit,
    onImported: (Int) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var rawText by remember { mutableStateOf(ClipboardHelper.readText(context).orEmpty()) }

    fun safeDismiss() {
        viewModel.clearSplitState()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = ::safeDismiss,
        title = { Text(s.project.splitTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.splitProposals.isEmpty()) {
                    Text(
                        s.project.splitSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            ClipboardHelper.readText(context)?.let { rawText = it }
                        }) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.common.paste)
                        }
                        if (rawText.isNotEmpty()) {
                            TextButton(onClick = { rawText = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.common.clear)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text(s.project.splitInputHint) },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (rawText.isNotBlank()) {
                        Text(
                            TokenEstimator.formatStats(rawText, lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.isSplitting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                CompanionCopy.t(
                                    lang,
                                    "Analyse et classement en cours…",
                                    "Analyzing and organizing…",
                                    "جارٍ التحليل والتصنيف…",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    state.splitError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    val selectedCount = state.splitProposals.count { it.selected }
                    val allSelected = selectedCount == state.splitProposals.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            CompanionCopy.t(
                                lang,
                                "$selectedCount/${state.splitProposals.size} bloc(s) sélectionnés",
                                "$selectedCount/${state.splitProposals.size} block(s) selected",
                                "$selectedCount/${state.splitProposals.size} بطاقة محددة",
                            ),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        TextButton(onClick = { viewModel.toggleAllSplitProposals(!allSelected) }) {
                            Text(
                                if (allSelected) s.common.none
                                else CompanionCopy.t(lang, "Tout cocher", "Select all", "تحديد الكل")
                            )
                        }
                    }
                    state.splitProposals.forEachIndexed { idx, p ->
                        val typeEnum = BlockType.entries.firstOrNull { it.name.equals(p.type, ignoreCase = true) } ?: BlockType.NOTE
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleSplitProposal(idx) },
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.Top) {
                                Checkbox(checked = p.selected, onCheckedChange = { viewModel.toggleSplitProposal(idx) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${p.sectionName} · ${typeEnum.label(lang)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        p.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state.splitProposals.isEmpty()) {
                Button(
                    onClick = { viewModel.runSplitText(rawText) },
                    enabled = rawText.isNotBlank() && !state.isSplitting,
                ) { Text(CompanionCopy.t(lang, "Proposer", "Propose", "اقتراح")) }
            } else {
                Button(
                    onClick = { viewModel.importSplitProposals(onImported) },
                    enabled = state.splitProposals.any { it.selected },
                ) { Text(s.common.importLabel) }
            }
        },
        dismissButton = {
            Row {
                if (state.splitProposals.isNotEmpty()) {
                    OutlinedButton(onClick = viewModel::clearSplitState) { Text(s.common.edit) }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                TextButton(onClick = ::safeDismiss) { Text(s.common.cancel) }
            }
        },
    )
}
