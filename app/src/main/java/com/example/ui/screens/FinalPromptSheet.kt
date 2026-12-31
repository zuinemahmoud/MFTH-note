package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.ai.AiPrompts
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.FinalPromptDestination
import com.example.data.model.FinalPromptLength
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus
import com.example.ui.components.OfflineBanner
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ProjectUiState
import com.example.ui.viewmodel.ProjectViewModel
import com.example.util.ClipboardHelper
import com.example.util.TokenEstimator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FinalPromptSheet(
    state: ProjectUiState,
    viewModel: ProjectViewModel,
    onOpenProviders: (() -> Unit)? = null,
    onCopiedRaw: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var sourceMode by remember { mutableStateOf("project") } // project | sections | selection
    var isUpdateMode by remember { mutableStateOf(false) }
    var length by remember { mutableStateOf(FinalPromptLength.DETAILED) }
    var destination by remember { mutableStateOf(FinalPromptDestination.GEMINI_STUDIO) }
    var selectedSectionIds by remember {
        mutableStateOf(state.sections.filter { !it.isFinalPrompts }.map { it.id }.toSet())
    }
    val answers = remember { mutableStateMapOf<Int, String>() }

    val sourceBlocks = remember(sourceMode, isUpdateMode, selectedSectionIds, state.blocks, state.selectedBlockIds) {
        val base = when (sourceMode) {
            "selection" -> state.blocks.filter { it.id in state.selectedBlockIds }
            "sections" -> state.blocks.filter { it.sectionId in selectedSectionIds }
            else -> state.blocks.filter { it.versionNumber == null }
        }
        val valid = base.filter { it.validityStatus != ValidityStatus.INVALID }
        if (isUpdateMode) valid.filter { it.sendStatus == SendStatus.NOT_SENT || it.isModifiedSinceSent }
        else valid
    }

    val totalTokens = remember(sourceBlocks) {
        sourceBlocks.sumOf { TokenEstimator.estimateTokens(it.content) }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.project.finalPromptTitle, style = MaterialTheme.typography.titleLarge)
            }

            if (!state.isOnline) OfflineBanner()

            if (state.activeModelCount == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (onOpenProviders != null) {
                                onDismiss()
                                onOpenProviders()
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Aucun modèle IA actif : utilisez « Copier brut (hors ligne) » ci-dessous ou touchez ici pour configurer un fournisseur.",
                                "No active AI model: use \"Copy raw (offline)\" below or tap here to configure a provider.",
                                "لا يوجد نموذج ذكاء نشط: استخدم «نسخ خام (دون إنترنت)» أدناه أو اضغط هنا لإعداد مزوّد.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            Text(
                CompanionCopy.t(lang, "Mode", "Mode", "الوضع"),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isUpdateMode,
                    onClick = { isUpdateMode = false },
                    label = { Text(CompanionCopy.t(lang, "Prompt complet", "Full prompt", "أمر كامل")) },
                )
                FilterChip(
                    selected = isUpdateMode,
                    onClick = { isUpdateMode = true },
                    label = { Text(CompanionCopy.t(lang, "Mise à jour (nouveautés)", "Update (changes only)", "تحديث (المستجدات فقط)")) },
                )
            }

            Text(
                CompanionCopy.t(lang, "Sources (hors « Non valide »)", "Sources (excluding \"Invalid\")", "المصادر (باستثناء «غير صالح»)"),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sourceMode == "project",
                    onClick = { sourceMode = "project" },
                    label = { Text(CompanionCopy.t(lang, "Projet entier", "Entire project", "المشروع بالكامل")) },
                )
                FilterChip(
                    selected = sourceMode == "sections",
                    onClick = { sourceMode = "sections" },
                    label = { Text(s.project.sectionsTitle) },
                )
                FilterChip(
                    selected = sourceMode == "selection",
                    onClick = { sourceMode = "selection" },
                    enabled = state.selectedBlockIds.isNotEmpty(),
                    label = {
                        Text(
                            CompanionCopy.t(
                                lang,
                                "Sélection (${state.selectedBlockIds.size})",
                                "Selection (${state.selectedBlockIds.size})",
                                "التحديد (${state.selectedBlockIds.size})",
                            )
                        )
                    },
                )
            }

            if (sourceMode == "sections") {
                val eligibleSections = state.sections.filter { !it.isFinalPrompts }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    FilterChip(
                        selected = selectedSectionIds.size == eligibleSections.size && eligibleSections.isNotEmpty(),
                        onClick = {
                            selectedSectionIds = if (selectedSectionIds.size == eligibleSections.size) emptySet()
                            else eligibleSections.map { it.id }.toSet()
                        },
                        label = {
                            Text(
                                if (selectedSectionIds.size == eligibleSections.size) {
                                    CompanionCopy.t(lang, "Aucune rubrique", "No sections", "لا أقسام")
                                } else {
                                    CompanionCopy.t(lang, "Toutes les rubriques", "All sections", "كل الأقسام")
                                }
                            )
                        },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    eligibleSections.forEach { sec ->
                        FilterChip(
                            selected = sec.id in selectedSectionIds,
                            onClick = {
                                selectedSectionIds = if (sec.id in selectedSectionIds) selectedSectionIds - sec.id
                                else selectedSectionIds + sec.id
                            },
                            label = { Text(sec.name) },
                        )
                    }
                }
            }

            Text(s.project.finalPromptLengthLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FinalPromptLength.entries.forEach { l ->
                    FilterChip(selected = length == l, onClick = { length = l }, label = { Text(l.label(lang)) })
                }
            }

            Text(s.project.finalPromptDestLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FinalPromptDestination.entries.forEach { d ->
                    FilterChip(selected = destination == d, onClick = { destination = d }, label = { Text(d.label(lang)) })
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val baseCountText = CompanionCopy.t(
                    lang,
                    "${sourceBlocks.size} bloc(s) retenu(s) · ~$totalTokens tokens",
                    "${sourceBlocks.size} block(s) selected · ~$totalTokens tokens",
                    "${sourceBlocks.size} بطاقة محددة · ~$totalTokens رمز",
                )
                val chunkNote = if (totalTokens > 7000) {
                    CompanionCopy.t(
                        lang,
                        " (assemblage automatique par morceaux)",
                        " (automatic chunked assembly)",
                        " (تجميع تلقائي على أجزاء)",
                    )
                } else ""
                Text(
                    text = baseCountText + chunkNote,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = MonoFontFamily,
                    modifier = Modifier.padding(10.dp),
                )
            }

            // Détection de contradictions avant génération
            if (state.contradictions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            CompanionCopy.t(
                                lang,
                                "Contradictions détectées — votre arbitrage :",
                                "Contradictions detected — your decision:",
                                "تم رصد تعارضات — قرارك:",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        state.contradictions.forEachIndexed { idx, item ->
                            Text("${idx + 1}. ${item.question}", style = MaterialTheme.typography.bodySmall)
                            if (item.options.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item.options.forEach { opt ->
                                        FilterChip(
                                            selected = answers[idx] == opt,
                                            onClick = { answers[idx] = opt },
                                            label = { Text(opt) },
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = answers[idx].orEmpty(),
                                onValueChange = { answers[idx] = it },
                                placeholder = {
                                    Text(CompanionCopy.t(lang, "Votre choix…", "Your choice…", "اختيارك…"))
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            } else if (state.contradictionError != null) {
                Text(state.contradictionError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = {
                    val raw = AiPrompts.buildRawMarkdownPrompt(
                        projectName = state.project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع"),
                        objective = state.project?.objective.orEmpty(),
                        sections = state.sections,
                        blocks = sourceBlocks,
                        isUpdateMode = isUpdateMode,
                        lang = lang,
                    )
                    ClipboardHelper.copyText(
                        context = context,
                        label = CompanionCopy.t(lang, "Prompt brut MFTH", "Raw MFTH prompt", "أمر MFTH خام"),
                        text = raw,
                        vibrate = state.prefs.vibrateOnCopy,
                        playSound = state.prefs.soundFeedbackEnabled,
                    )
                    onDismiss()
                    onCopiedRaw?.invoke(sourceBlocks.size)
                },
                enabled = sourceBlocks.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_raw_final_prompt_button"),
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.project.finalPromptLocalBuild)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { viewModel.checkContradictionsForFinalPrompt(sourceBlocks) },
                    enabled = sourceBlocks.size >= 2 && !state.isCheckingContradictions && state.activeModelCount > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    if (state.isCheckingContradictions) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.FindReplace, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CompanionCopy.t(lang, "Vérifier", "Check", "فحص"))
                }
                Button(
                    onClick = {
                        val guidance = state.contradictions.mapIndexedNotNull { idx, item ->
                            val ans = answers[idx]?.trim()
                            if (ans.isNullOrBlank()) null else "- ${item.question} → $ans"
                        }.joinToString("\n")
                        onDismiss()
                        viewModel.launchFinalPromptGeneration(sourceBlocks, length, destination, isUpdateMode, guidance)
                    },
                    enabled = sourceBlocks.isNotEmpty() && state.activeModelCount > 0,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("launch_final_prompt_button"),
                ) {
                    Text(
                        if (isUpdateMode) {
                            CompanionCopy.t(lang, "Générer mise à jour", "Generate update", "توليد التحديث")
                        } else {
                            s.project.finalPromptGenerateAi
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
