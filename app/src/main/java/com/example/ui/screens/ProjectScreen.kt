package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BlockEntity
import com.example.data.model.BlockFilter
import com.example.data.model.BlockType
import com.example.data.model.ProgressStatus
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus
import com.example.ui.components.AiStreamBottomSheet
import com.example.ui.components.BlockCard
import com.example.ui.components.ColorDotPicker
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ProjectStatsDialog
import com.example.ui.components.QuickActionItem
import com.example.ui.components.QuickActionsSheet
import com.example.ui.components.QuickHelpDialog
import com.example.ui.components.QuickThemeSheet
import com.example.ui.components.SectionDotHeader
import com.example.ui.components.SmartInsight
import com.example.ui.components.SmartPopupSheet
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.MfthThemeTokens
import com.example.ui.viewmodel.ProjectViewModel
import com.example.util.ClipboardHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(
    viewModel: ProjectViewModel,
    onBack: () -> Unit,
    onEditBlock: (String) -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenProviders: () -> Unit = {},
    onOpenClipboard: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSearch by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showNewBlockDialog by remember { mutableStateOf(false) }
    var showNewSectionDialog by remember { mutableStateOf(false) }
    var sectionToEdit by remember { mutableStateOf<SectionEntity?>(null) }
    var showMoveTargets by remember { mutableStateOf<Set<String>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf<Set<String>?>(null) }
    var showAiPickerFor by remember { mutableStateOf<List<BlockEntity>?>(null) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var showFinalPromptSheet by remember { mutableStateOf(false) }
    var showSendDestFor by remember { mutableStateOf<BlockEntity?>(null) }
    var showBulkStatusSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showQuickActions by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showEditProject by remember { mutableStateOf(false) }
    var duplicatePendingText by remember { mutableStateOf<String?>(null) }

    val isSelectionMode = state.selectedBlockIds.isNotEmpty()
    val project = state.project

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun copySingleBlock(block: BlockEntity) {
        ClipboardHelper.copyText(
            context = context,
            label = block.title,
            text = block.content,
            vibrate = state.prefs.vibrateOnCopy,
            playSound = state.prefs.soundFeedbackEnabled,
        )
        if (state.autoMarkSentOnCopy) {
            viewModel.markSent(block, true)
            showToast("Copié et marqué comme envoyé.")
        } else {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Copié. Marquer comme envoyé ?",
                    actionLabel = "Envoyé",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.markSent(block, true)
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = { Text("${state.selectedBlockIds.size} sélectionné(s)") },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = "Annuler la sélection")
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::selectAllVisible) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Tout sélectionner")
                        }
                        IconButton(onClick = {
                            val chosen = state.blocks.filter { it.id in state.selectedBlockIds }
                            ClipboardHelper.copyText(context, "Sélection", viewModel.formatBlocksForCopy(chosen), vibrate = state.prefs.vibrateOnCopy, playSound = state.prefs.soundFeedbackEnabled)
                            showToast("${chosen.size} bloc(s) copiés ensemble.")
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier ensemble")
                        }
                        IconButton(onClick = {
                            val chosen = state.blocks.filter { it.id in state.selectedBlockIds }
                            showAiPickerFor = chosen
                        }) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = "Action IA", tint = MaterialTheme.colorScheme.secondary)
                        }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("project_back_button")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                        }
                    },
                    title = {
                        Column(modifier = Modifier.clickable { showEditProject = true }) {
                            Text(
                                text = project?.name ?: "Projet",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${state.allBlocksUnfiltered.size} bloc(s) · ${state.sections.size} rubrique(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showQuickActions = true }, modifier = Modifier.testTag("project_quick_actions_button")) {
                            Icon(Icons.Outlined.Bolt, contentDescription = "Actions rapides", tint = MaterialTheme.colorScheme.tertiary)
                        }
                        IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("project_search_toggle")) {
                            Icon(Icons.Outlined.Search, contentDescription = "Rechercher")
                        }
                        IconButton(onClick = { showFilterSheet = true }, modifier = Modifier.testTag("project_filter_button")) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = "Filtres",
                                tint = if (state.filter.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Plus d'options")
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Modifier le projet") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showEditProject = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Statistiques") },
                                    leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showStatsDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Tout réduire") },
                                    leadingIcon = { Icon(Icons.Outlined.UnfoldLess, contentDescription = null) },
                                    onClick = { showMoreMenu = false; viewModel.setAllCollapsed(true) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Tout agrandir") },
                                    leadingIcon = { Icon(Icons.Outlined.UnfoldMore, contentDescription = null) },
                                    onClick = { showMoreMenu = false; viewModel.setAllCollapsed(false) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Nouvelle rubrique") },
                                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showNewSectionDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Découper avec l'IA") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.CallSplit, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showSplitDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Tout copier (projet)") },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        ClipboardHelper.copyText(context, project?.name ?: "Projet", viewModel.formatProjectForCopy(), vibrate = state.prefs.vibrateOnCopy, playSound = state.prefs.soundFeedbackEnabled)
                                        showToast("Projet copié.")
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Exporter JSON (sans clés)") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        scope.launch {
                                            ClipboardHelper.shareText(context, "${project?.name}.json", viewModel.exportProjectJson())
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Exporter Markdown") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        scope.launch {
                                            ClipboardHelper.shareText(context, "${project?.name}.md", viewModel.exportProjectMarkdown())
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Enregistrer comme modèle") },
                                    leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showSaveTemplateDialog = true },
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (isSelectionMode) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { viewModel.mergeSelected(); showToast("Blocs fusionnés.") },
                            enabled = state.selectedBlockIds.size >= 2,
                        ) {
                            Icon(Icons.Outlined.Merge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Fusionner")
                        }
                        TextButton(onClick = { showBulkStatusSheet = true }) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Statuts")
                        }
                        TextButton(onClick = { showMoveTargets = state.selectedBlockIds }) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Déplacer")
                        }
                        IconButton(onClick = { showDeleteConfirm = state.selectedBlockIds }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                val text = ClipboardHelper.readText(context)
                                if (text.isNullOrBlank()) {
                                    showToast("Presse-papiers vide.")
                                } else {
                                    viewModel.checkDuplicate(text) { isDup ->
                                        if (isDup) duplicatePendingText = text
                                        else {
                                            viewModel.createBlock(null, "", text, BlockType.NOTE, emptyList())
                                            showToast("Collé dans Boîte de réception !")
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("big_paste_button"),
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Coller")
                        }
                        FilledTonalButton(
                            onClick = { showFinalPromptSheet = true },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("final_prompt_button"),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Prompt final", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(
                            onClick = onOpenAssistant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_assistant_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = "Assistant IA", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(
                            onClick = { showNewBlockDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("new_block_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Nouveau bloc")
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
        ) {
            if (!state.isOnline) {
                OfflineBanner(modifier = Modifier.padding(bottom = 8.dp))
            }

            if (showSearch || state.searchQuery.isNotBlank()) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchChange,
                    placeholder = { Text("Filtrer par titre, contenu ou tag…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { viewModel.onSearchChange(""); showSearch = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Fermer recherche")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .testTag("project_search_input"),
                )
            }

            // Puces de filtres rapides en 1 toucher
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                item {
                    FilterChip(
                        selected = !state.filter.isActive,
                        onClick = viewModel::clearFilters,
                        label = { Text("Tous (${state.allBlocksUnfiltered.size})") },
                    )
                }
                item {
                    val active = state.filter.sendStatuses == setOf(SendStatus.NOT_SENT)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(sendStatuses = setOf(SendStatus.NOT_SENT)))
                        },
                        label = { Text("Non envoyés") },
                    )
                }
                item {
                    val active = state.filter.validityStatuses == setOf(ValidityStatus.TO_VERIFY)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(validityStatuses = setOf(ValidityStatus.TO_VERIFY)))
                        },
                        label = { Text("À vérifier") },
                    )
                }
                item {
                    val active = state.filter.onlyModifiedSinceSent
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(onlyModifiedSinceSent = true))
                        },
                        label = { Text("Modifiés") },
                    )
                }
                item {
                    val active = state.filter.validityStatuses == setOf(ValidityStatus.VALID)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(validityStatuses = setOf(ValidityStatus.VALID)))
                        },
                        label = { Text("Valides") },
                    )
                }
                item {
                    val active = state.filter.progressStatuses == setOf(ProgressStatus.TODO)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(progressStatuses = setOf(ProgressStatus.TODO)))
                        },
                        label = { Text("À faire") },
                    )
                }
            }

            val groupedBySection = state.blocks.groupBy { it.sectionId }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
            ) {
                if (state.blocks.isEmpty() && state.filter.isActive) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.FilterList,
                            title = "Aucun bloc ne correspond",
                            description = "Ajustez ou réinitialisez les filtres actifs.",
                            actionLabel = "Effacer les filtres",
                            onAction = viewModel::clearFilters,
                        )
                    }
                }

                state.sections.forEach { section ->
                    val secBlocks = groupedBySection[section.id].orEmpty()
                    if (secBlocks.isEmpty() && (state.filter.isActive || state.searchQuery.isNotBlank())) return@forEach

                    item(key = "sec_${section.id}") {
                        SectionDotHeader(
                            title = section.name,
                            colorHex = section.colorHex,
                            count = secBlocks.size,
                            trailing = {
                                Row {
                                    if (secBlocks.isNotEmpty()) {
                                        IconButton(onClick = {
                                            ClipboardHelper.copyText(context, section.name, viewModel.formatSectionForCopy(section.id), vibrate = state.prefs.vibrateOnCopy, playSound = state.prefs.soundFeedbackEnabled)
                                            showToast("Rubrique « ${section.name} » copiée.")
                                        }) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier la rubrique", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (!section.isInbox) {
                                        IconButton(onClick = { sectionToEdit = section }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Modifier rubrique", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { viewModel.toggleSectionCollapsed(section) }) {
                                        Icon(
                                            if (section.isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                                            contentDescription = if (section.isCollapsed) "Déplier" else "Replier",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            },
                        )
                    }

                    if (!section.isCollapsed) {
                        if (secBlocks.isEmpty()) {
                            item(key = "empty_${section.id}") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (section.isInbox)
                                            "Appuyez sur « Coller » ci-dessous pour déposer un bloc ici."
                                        else "Rubrique vide — ajoutez ou déplacez un bloc ici.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(secBlocks, key = { _, b -> b.id }) { idx, block ->
                                BlockCard(
                                    block = block,
                                    accentColor = Color(section.colorHex),
                                    isSelectionMode = isSelectionMode,
                                    isSelected = block.id in state.selectedBlockIds,
                                    reduceAnimations = state.prefs.batterySaverMode,
                                    onTap = {
                                        if (isSelectionMode) viewModel.toggleSelection(block.id)
                                        else viewModel.toggleBlockCollapsed(block)
                                    },
                                    onLongPress = { viewModel.toggleSelection(block.id) },
                                    onCopy = { copySingleBlock(block) },
                                    onEdit = { onEditBlock(block.id) },
                                    onAi = { showAiPickerFor = listOf(block) },
                                    onDuplicate = {
                                        viewModel.duplicateBlock(block)
                                        showToast("Bloc dupliqué.")
                                    },
                                    onMove = { showMoveTargets = setOf(block.id) },
                                    onShare = {
                                        if (!ClipboardHelper.shareText(context, block.title, block.content)) {
                                            showToast("Aucune application de partage trouvée.")
                                        }
                                    },
                                    onDelete = { showDeleteConfirm = setOf(block.id) },
                                    onCycleSend = {
                                        if (block.sendStatus == SendStatus.SENT) viewModel.markSent(block, false)
                                        else showSendDestFor = block
                                    },
                                    onCycleValidity = { viewModel.cycleValidity(block) },
                                    onCycleProgress = { viewModel.cycleProgress(block) },
                                    onTogglePin = { viewModel.toggleBlockPinned(block) },
                                    onMoveUp = { viewModel.moveBlockRelative(block, -1) },
                                    onMoveDown = { viewModel.moveBlockRelative(block, 1) },
                                    canMoveUp = idx > 0,
                                    canMoveDown = idx < secBlocks.lastIndex,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickActions) {
        val statusColors = MfthThemeTokens.status
        val unsentCount = state.allBlocksUnfiltered.count { it.sendStatus == SendStatus.NOT_SENT }
        val toVerifyCount = state.allBlocksUnfiltered.count { it.validityStatus == ValidityStatus.TO_VERIFY }
        val modifiedCount = state.allBlocksUnfiltered.count { it.isModifiedSinceSent }
        val insights = buildList {
            if (unsentCount > 0) {
                add(
                    SmartInsight(
                        "$unsentCount non envoyé(s)",
                        Icons.AutoMirrored.Outlined.Send,
                        statusColors.neutral.content,
                        statusColors.neutral.container,
                        onClick = { viewModel.updateFilter(BlockFilter(sendStatuses = setOf(SendStatus.NOT_SENT))) },
                    )
                )
            }
            if (toVerifyCount > 0) {
                add(
                    SmartInsight(
                        "$toVerifyCount à vérifier",
                        Icons.AutoMirrored.Outlined.HelpOutline,
                        statusColors.toVerify.content,
                        statusColors.toVerify.container,
                        onClick = { viewModel.updateFilter(BlockFilter(validityStatuses = setOf(ValidityStatus.TO_VERIFY))) },
                    )
                )
            }
            if (modifiedCount > 0) {
                add(
                    SmartInsight(
                        "$modifiedCount modifié(s)",
                        Icons.Outlined.Edit,
                        statusColors.toVerify.content,
                        statusColors.toVerify.container,
                        onClick = { viewModel.updateFilter(BlockFilter(onlyModifiedSinceSent = true)) },
                    )
                )
            }
        }
        SmartPopupSheet(
            title = "Popup intelligent — Projet",
            subtitle = "${state.allBlocksUnfiltered.size} bloc(s) · ${state.sections.size} rubrique(s)",
            insights = insights,
            onPasteClipAsBlock = { clipText ->
                viewModel.checkDuplicate(clipText) { isDup ->
                    if (isDup) {
                        duplicatePendingText = clipText
                    } else {
                        val info = com.example.util.ClipboardClassifier.classify(clipText)
                        viewModel.createBlock(
                            sectionId = null,
                            title = info.title,
                            content = clipText,
                            type = info.category.suggestedBlockType,
                            tags = info.autoTags,
                        ) {
                            showToast("Bloc créé (${info.category.labelFr}) depuis le presse-papiers.")
                        }
                    }
                }
            },
            onOpenClipboard = onOpenClipboard,
            onSplitClipWithAi = { clipText ->
                viewModel.runSplitText(clipText)
                showSplitDialog = true
            },
            onConfigureAi = onOpenProviders,
            onOpenTheme = { showThemeSheet = true },
            isOnline = state.isOnline,
            activeModelCount = state.activeModelCount,
            actions = listOf(
                QuickActionItem(Icons.Outlined.AutoAwesome, "Prompt final", "IA ou Markdown hors ligne") {
                    showFinalPromptSheet = true
                },
                QuickActionItem(Icons.Outlined.ContentCopy, "Prompt brut MD", "Copier tout hors ligne") {
                    val raw = com.example.data.ai.AiPrompts.buildRawMarkdownPrompt(
                        projectName = project?.name ?: "Projet",
                        objective = project?.objective.orEmpty(),
                        sections = state.sections,
                        blocks = state.allBlocksUnfiltered.filter { it.validityStatus != ValidityStatus.INVALID },
                        isUpdateMode = false,
                    )
                    ClipboardHelper.copyText(context, "Prompt brut MD", raw, vibrate = state.prefs.vibrateOnCopy, playSound = state.prefs.soundFeedbackEnabled)
                    showToast("Prompt Markdown brut copié (hors ligne).")
                },
                QuickActionItem(Icons.AutoMirrored.Outlined.CallSplit, "Découper avec l'IA", "Coller un long texte brut") {
                    showSplitDialog = true
                },
                QuickActionItem(Icons.Outlined.ContentPaste, "Presse-papiers auto", "Extraits capturés & classés") {
                    onOpenClipboard()
                },
                QuickActionItem(Icons.AutoMirrored.Outlined.Chat, "Assistant IA", "Planifier & réorganiser") {
                    onOpenAssistant()
                },
                QuickActionItem(Icons.Outlined.BarChart, "Statistiques", "Tokens, mots et statuts") {
                    showStatsDialog = true
                },
                QuickActionItem(Icons.Outlined.UnfoldLess, "Tout réduire", "Vue compacte") {
                    viewModel.setAllCollapsed(true)
                },
                QuickActionItem(Icons.Outlined.UnfoldMore, "Tout agrandir", "Vue détaillée") {
                    viewModel.setAllCollapsed(false)
                },
                QuickActionItem(Icons.Outlined.Palette, "Changer de thème", "${com.example.data.model.ThemePalette.entries.size} palettes clair / sombre") {
                    showThemeSheet = true
                },
            ),
            onDismiss = { showQuickActions = false },
        )
    }

    if (showStatsDialog) {
        ProjectStatsDialog(
            projectName = project?.name ?: "Projet",
            blocks = state.allBlocksUnfiltered,
            onDismiss = { showStatsDialog = false },
        )
    }

    if (showThemeSheet) {
        QuickThemeSheet(
            currentMode = state.prefs.themeMode,
            currentPalette = state.prefs.themePalette,
            onSelectMode = viewModel::setThemeMode,
            onSelectPalette = viewModel::setThemePalette,
            onDismiss = { showThemeSheet = false },
        )
    }

    if (showHelpDialog) {
        QuickHelpDialog(onDismiss = { showHelpDialog = false })
    }

    if (showEditProject && project != null) {
        ProjectFormDialog(
            existing = project,
            templates = emptyList(),
            onDismiss = { showEditProject = false },
            onSave = { name, obj, icon, color, _ ->
                viewModel.updateProject(name, obj, icon, color)
                showEditProject = false
            },
        )
    }

    duplicatePendingText?.let { dupText ->
        AlertDialog(
            onDismissRequest = { duplicatePendingText = null },
            title = { Text("Contenu déjà présent") },
            text = { Text("Un bloc contenant exactement (ou presque) ce texte existe déjà dans ce projet. Voulez-vous tout de même l'ajouter ?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.createBlock(null, "", dupText, BlockType.NOTE, emptyList())
                    duplicatePendingText = null
                    showToast("Doublon ajouté dans Boîte de réception.")
                }) { Text("Ajouter quand même") }
            },
            dismissButton = {
                TextButton(onClick = { duplicatePendingText = null }) { Text("Annuler") }
            },
        )
    }

    if (showNewBlockDialog) {
        NewBlockDialog(
            sections = state.sections,
            onDismiss = { showNewBlockDialog = false },
            onCreate = { sectionId, title, content, type, tags ->
                showNewBlockDialog = false
                viewModel.createBlock(sectionId, title, content, type, tags)
            },
        )
    }

    if (showNewSectionDialog) {
        SectionEditDialog(
            existing = null,
            onDismiss = { showNewSectionDialog = false },
            onSave = { name, color ->
                showNewSectionDialog = false
                viewModel.createSection(name, color)
            },
            onDelete = null,
        )
    }

    sectionToEdit?.let { sec ->
        SectionEditDialog(
            existing = sec,
            onDismiss = { sectionToEdit = null },
            onSave = { name, color ->
                sectionToEdit = null
                viewModel.renameSection(sec, name, color)
            },
            onDelete = {
                sectionToEdit = null
                viewModel.deleteSection(sec.id)
                showToast("Rubrique supprimée (blocs déplacés en Boîte de réception).")
            },
        )
    }

    showMoveTargets?.let { ids ->
        AlertDialog(
            onDismissRequest = { showMoveTargets = null },
            title = { Text("Déplacer ${ids.size} bloc(s) vers…") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.sections.forEach { sec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isSelectionMode) viewModel.moveSelectedToSection(sec.id)
                                    else ids.forEach { viewModel.moveBlock(it, sec.id) }
                                    showMoveTargets = null
                                    showToast("Déplacé vers ${sec.name}.")
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(Color(sec.colorHex), RoundedCornerShape(6.dp)),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(sec.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoveTargets = null }) { Text("Fermer") } },
        )
    }

    showDeleteConfirm?.let { ids ->
        ConfirmDangerDialog(
            title = "Déplacer vers la corbeille ?",
            message = "${ids.size} bloc(s) seront envoyés dans la corbeille (récupérables à tout moment).",
            confirmLabel = "Corbeille",
            onConfirm = {
                val deletedIds = ids.toSet()
                viewModel.deleteBlocks(deletedIds)
                showDeleteConfirm = null
                com.example.util.SoundFeedbackHelper.play(
                    context,
                    state.prefs.soundFeedbackEnabled,
                    com.example.util.SoundFeedbackHelper.SoundKind.UNDO,
                )
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "${deletedIds.size} bloc(s) envoyé(s) à la corbeille.",
                        actionLabel = "Annuler",
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreDeletedBlocks(deletedIds)
                    }
                }
            },
            onDismiss = { showDeleteConfirm = null },
        )
    }

    showSendDestFor?.let { block ->
        AlertDialog(
            onDismissRequest = { showSendDestFor = null },
            title = { Text("Marquer comme envoyé vers") },
            text = {
                Column {
                    SendDestination.entries.forEach { dest ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.markSent(block, true, dest)
                                    showSendDestFor = null
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(dest.labelFr, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSendDestFor = null }) { Text("Annuler") } },
        )
    }

    // Sélecteur d'action IA enrichi + champ instruction rapide personnalisée
    showAiPickerFor?.let { targets ->
        var customInstruction by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showAiPickerFor = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Actions IA (${targets.size} bloc(s))",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.prefs.aiRoutingMode == com.example.data.model.AiRoutingMode.AUTO_CLOUD_FIRST,
                            onClick = { viewModel.setAiRoutingMode(com.example.data.model.AiRoutingMode.AUTO_CLOUD_FIRST) },
                            label = { Text("Auto") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.prefs.aiRoutingMode == com.example.data.model.AiRoutingMode.CLOUD_ONLY,
                            onClick = { viewModel.setAiRoutingMode(com.example.data.model.AiRoutingMode.CLOUD_ONLY) },
                            label = { Text("Mode A (API)") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.prefs.aiRoutingMode == com.example.data.model.AiRoutingMode.LOCAL_ONLY ||
                                state.prefs.aiRoutingMode == com.example.data.model.AiRoutingMode.LOCAL_FIRST,
                            onClick = { viewModel.setAiRoutingMode(com.example.data.model.AiRoutingMode.LOCAL_FIRST) },
                            label = { Text("Mode B (Local)") },
                        )
                    }
                }
                if (!state.isOnline) {
                    OfflineBanner(modifier = Modifier.padding(bottom = 6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customInstruction,
                        onValueChange = { customInstruction = it },
                        placeholder = { Text("Instruction rapide libre…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val instr = customInstruction.trim()
                            showAiPickerFor = null
                            viewModel.runCustomAiInstruction(instr, targets)
                        },
                        enabled = customInstruction.isNotBlank(),
                    ) { Text("Go") }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                state.actions.forEach { action ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAiPickerFor = null
                                viewModel.runAiAction(action, targets)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(action.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    action.instruction,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            current = state.filter,
            availableTags = state.allTags,
            onApply = {
                viewModel.updateFilter(it)
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false },
        )
    }

    if (showBulkStatusSheet) {
        ModalBottomSheet(onDismissRequest = { showBulkStatusSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Changer les statuts (${state.selectedBlockIds.size} blocs)", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(send = SendStatus.SENT); showBulkStatusSheet = false }) { Text("Envoyé") }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(send = SendStatus.NOT_SENT); showBulkStatusSheet = false }) { Text("Pas envoyé") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(validity = ValidityStatus.VALID); showBulkStatusSheet = false }) { Text("Valide") }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(validity = ValidityStatus.TO_VERIFY); showBulkStatusSheet = false }) { Text("À vérifier") }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(validity = ValidityStatus.INVALID); showBulkStatusSheet = false }) { Text("Non valide") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(progress = ProgressStatus.TODO); showBulkStatusSheet = false }) { Text("À faire") }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(progress = ProgressStatus.IN_PROGRESS); showBulkStatusSheet = false }) { Text("En cours") }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(progress = ProgressStatus.DONE); showBulkStatusSheet = false }) { Text("Fait") }
                }
            }
        }
    }

    if (showSaveTemplateDialog) {
        var tplName by remember { mutableStateOf(project?.name.orEmpty()) }
        var tplDesc by remember { mutableStateOf(project?.objective.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("Enregistrer comme modèle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tplName, onValueChange = { tplName = it }, label = { Text("Nom du modèle") }, singleLine = true)
                    OutlinedTextField(value = tplDesc, onValueChange = { tplDesc = it }, label = { Text("Description") }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveAsTemplate(tplName, tplDesc)
                    showSaveTemplateDialog = false
                    showToast("Modèle enregistré !")
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Annuler") } },
        )
    }

    if (showSplitDialog) {
        SplitTextDialog(
            viewModel = viewModel,
            onDismiss = { showSplitDialog = false; viewModel.clearSplitState() },
            onImported = { count ->
                showSplitDialog = false
                showToast("$count bloc(s) importé(s).")
            },
        )
    }

    if (showFinalPromptSheet) {
        FinalPromptSheet(
            state = state,
            viewModel = viewModel,
            onOpenProviders = onOpenProviders,
            onCopiedRaw = { count -> showToast("Prompt Markdown brut copié ($count blocs).") },
            onDismiss = { showFinalPromptSheet = false; viewModel.clearContradictions() },
        )
    }

    AiStreamBottomSheet(
        state = state.aiStream,
        onStop = viewModel::stopAiStream,
        onReplace = { edited ->
            viewModel.applyAiReplace(edited)
            showToast("Bloc mis à jour (ancienne version conservée).")
        },
        onSaveAsNew = { edited ->
            viewModel.applyAiSaveAsNew(edited) { msg -> showToast(msg) }
        },
        onCopy = { edited ->
            ClipboardHelper.copyText(
                context = context,
                label = state.aiStream.title,
                text = edited,
                vibrate = state.prefs.vibrateOnCopy,
                playSound = state.prefs.soundFeedbackEnabled,
            )
            showToast("Réponse copiée.")
        },
        onShare = { edited ->
            if (!ClipboardHelper.shareText(context, state.aiStream.title, edited)) {
                showToast("Aucune application de partage trouvée.")
            }
        },
        onRetryNext = { viewModel.retryAiStream(skipLastModel = true) },
        onRetrySame = { viewModel.retryAiStream(skipLastModel = false) },
        onOpenProviders = onOpenProviders,
        ttsPrefs = state.prefs,
        onDismiss = viewModel::dismissAiStream,
    )
}

@Composable
private fun NewBlockDialog(
    sections: List<SectionEntity>,
    onDismiss: () -> Unit,
    onCreate: (String?, String, String, BlockType, List<String>) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(BlockType.NOTE) }
    var selectedSectionId by remember { mutableStateOf(sections.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau bloc") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = {
                    val clip = ClipboardHelper.readText(context)
                    if (!clip.isNullOrBlank()) {
                        content = clip
                        if (title.isBlank()) title = com.example.util.TokenEstimator.autoTitleFromText(clip)
                    }
                }) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Coller le presse-papiers")
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titre (auto si vide)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Contenu") }, minLines = 4, maxLines = 8, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (séparés par virgule)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Type", style = MaterialTheme.typography.labelLarge)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockType.entries.forEach { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.labelFr) })
                    }
                }
                Text("Rubrique", style = MaterialTheme.typography.labelLarge)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sections.forEach { sec ->
                        FilterChip(selected = selectedSectionId == sec.id, onClick = { selectedSectionId = sec.id }, label = { Text(sec.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(selectedSectionId, title, content, selectedType, tags.split(",").map { it.trim() }.filter { it.isNotEmpty() })
            }) { Text("Ajouter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun SectionEditDialog(
    existing: SectionEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var color by remember { mutableLongStateOf(existing?.colorHex ?: AccentPalette.first()) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouvelle rubrique" else "Modifier la rubrique") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom de la rubrique") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ColorDotPicker(selectedHex = color, onSelect = { color = it })
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Supprimer la rubrique", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name, color) }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )

    if (confirmDelete && onDelete != null) {
        ConfirmDangerDialog(
            title = "Supprimer cette rubrique ?",
            message = "Les blocs de « ${existing?.name.orEmpty()} » seront déplacés vers la Boîte de réception (aucune perte de texte).",
            confirmLabel = "Supprimer",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterBottomSheet(
    current: BlockFilter,
    availableTags: List<String>,
    onApply: (BlockFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var sendSet by remember { mutableStateOf(current.sendStatuses) }
    var validSet by remember { mutableStateOf(current.validityStatuses) }
    var progSet by remember { mutableStateOf(current.progressStatuses) }
    var typeSet by remember { mutableStateOf(current.types) }
    var tagSet by remember { mutableStateOf(current.tags) }
    var onlyMod by remember { mutableStateOf(current.onlyModifiedSinceSent) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Filtres combinables", style = MaterialTheme.typography.titleLarge)

            Text("Envoi", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SendStatus.entries.forEach { s ->
                    FilterChip(
                        selected = s in sendSet,
                        onClick = { sendSet = if (s in sendSet) sendSet - s else sendSet + s },
                        label = { Text(s.labelFr) },
                    )
                }
                FilterChip(
                    selected = onlyMod,
                    onClick = { onlyMod = !onlyMod },
                    label = { Text("Modifié depuis l'envoi") },
                )
            }

            Text("Validité", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ValidityStatus.entries.forEach { s ->
                    FilterChip(
                        selected = s in validSet,
                        onClick = { validSet = if (s in validSet) validSet - s else validSet + s },
                        label = { Text(s.labelFr) },
                    )
                }
            }

            Text("Avancement", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressStatus.entries.forEach { s ->
                    FilterChip(
                        selected = s in progSet,
                        onClick = { progSet = if (s in progSet) progSet - s else progSet + s },
                        label = { Text(s.labelFr) },
                    )
                }
            }

            Text("Type de bloc", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BlockType.entries.forEach { t ->
                    FilterChip(
                        selected = t in typeSet,
                        onClick = { typeSet = if (t in typeSet) typeSet - t else typeSet + t },
                        label = { Text(t.labelFr) },
                    )
                }
            }

            if (availableTags.isNotEmpty()) {
                Text("Tags", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableTags.forEach { tag ->
                        FilterChip(
                            selected = tag in tagSet,
                            onClick = { tagSet = if (tag in tagSet) tagSet - tag else tagSet + tag },
                            label = { Text("#$tag") },
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onApply(BlockFilter()) }, modifier = Modifier.weight(1f)) { Text("Tout effacer") }
                Button(
                    onClick = { onApply(BlockFilter(sendSet, validSet, progSet, typeSet, tagSet, onlyMod)) },
                    modifier = Modifier.weight(1f),
                ) { Text("Appliquer") }
            }
        }
    }
}
