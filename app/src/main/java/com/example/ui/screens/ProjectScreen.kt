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
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.AiRoutingMode
import com.example.data.model.BlockEntity
import com.example.data.model.BlockFilter
import com.example.data.model.BlockType
import com.example.data.model.ProgressStatus
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.ThemePalette
import com.example.data.model.ValidityStatus
import com.example.ui.components.AiStreamBottomSheet
import com.example.ui.components.BlockCard
import com.example.ui.components.ColorDotPicker
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ProjectStatsDialog
import com.example.ui.components.QuickActionItem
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
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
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
            showToast(CompanionCopy.t(lang, "Copié et marqué comme envoyé.", "Copied and marked as sent.", "تم النسخ وتحديدها كمُرسلة."))
        } else {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = CompanionCopy.t(lang, "Copié. Marquer comme envoyé ?", "Copied. Mark as sent?", "تم النسخ. تحديد كمُرسل؟"),
                    actionLabel = SendStatus.SENT.label(lang),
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
                    title = {
                        Text(
                            CompanionCopy.t(
                                lang,
                                "${state.selectedBlockIds.size} sélectionné(s)",
                                "${state.selectedBlockIds.size} selected",
                                "${state.selectedBlockIds.size} محددة",
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.cancel)
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::selectAllVisible) {
                            Icon(
                                Icons.Outlined.SelectAll,
                                contentDescription = CompanionCopy.t(lang, "Tout sélectionner", "Select all", "تحديد الكل"),
                            )
                        }
                        IconButton(onClick = {
                            val chosen = state.blocks.filter { it.id in state.selectedBlockIds }
                            ClipboardHelper.copyText(
                                context,
                                CompanionCopy.t(lang, "Sélection", "Selection", "تحديد"),
                                viewModel.formatBlocksForCopy(chosen),
                                vibrate = state.prefs.vibrateOnCopy,
                                playSound = state.prefs.soundFeedbackEnabled,
                            )
                            showToast(
                                CompanionCopy.t(
                                    lang,
                                    "${chosen.size} bloc(s) copiés ensemble.",
                                    "${chosen.size} block(s) copied together.",
                                    "تم نسخ ${chosen.size} بطاقة معاً.",
                                )
                            )
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = s.project.copySelected)
                        }
                        IconButton(onClick = {
                            val chosen = state.blocks.filter { it.id in state.selectedBlockIds }
                            showAiPickerFor = chosen
                        }) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = s.editor.aiToolsTitle, tint = MaterialTheme.colorScheme.secondary)
                        }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("project_back_button")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                        }
                    },
                    title = {
                        Column(modifier = Modifier.clickable { showEditProject = true }) {
                            Text(
                                text = project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع"),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = CompanionCopy.t(
                                    lang,
                                    "${state.allBlocksUnfiltered.size} bloc(s) · ${state.sections.size} rubrique(s)",
                                    "${state.allBlocksUnfiltered.size} block(s) · ${state.sections.size} section(s)",
                                    "${state.allBlocksUnfiltered.size} بطاقة · ${state.sections.size} قسم",
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showQuickActions = true }, modifier = Modifier.testTag("project_quick_actions_button")) {
                            Icon(Icons.Outlined.Bolt, contentDescription = s.home.quickActionsTitle, tint = MaterialTheme.colorScheme.tertiary)
                        }
                        IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("project_search_toggle")) {
                            Icon(Icons.Outlined.Search, contentDescription = s.common.search)
                        }
                        IconButton(onClick = { showFilterSheet = true }, modifier = Modifier.testTag("project_filter_button")) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = s.project.filterBtn,
                                tint = if (state.filter.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = s.common.moreOptions)
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Modifier le projet", "Edit project", "تعديل المشروع")) },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showEditProject = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Statistiques", "Statistics", "الإحصائيات")) },
                                    leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showStatsDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Tout réduire", "Collapse all", "طي الكل")) },
                                    leadingIcon = { Icon(Icons.Outlined.UnfoldLess, contentDescription = null) },
                                    onClick = { showMoreMenu = false; viewModel.setAllCollapsed(true) },
                                )
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Tout agrandir", "Expand all", "توسيع الكل")) },
                                    leadingIcon = { Icon(Icons.Outlined.UnfoldMore, contentDescription = null) },
                                    onClick = { showMoreMenu = false; viewModel.setAllCollapsed(false) },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.project.addSection) },
                                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showNewSectionDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.project.splitTextBtn) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.CallSplit, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showSplitDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Tout copier (projet)", "Copy all (project)", "نسخ الكل (المشروع)")) },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        ClipboardHelper.copyText(
                                            context,
                                            project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع"),
                                            viewModel.formatProjectForCopy(),
                                            vibrate = state.prefs.vibrateOnCopy,
                                            playSound = state.prefs.soundFeedbackEnabled,
                                        )
                                        showToast(CompanionCopy.t(lang, "Projet copié.", "Project copied.", "تم نسخ المشروع."))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Exporter JSON (sans clés)", "Export JSON (no keys)", "تصدير JSON (دون مفاتيح)")) },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        scope.launch {
                                            ClipboardHelper.shareText(context, "${project?.name}.json", viewModel.exportProjectJson())
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.clipboard.exportMarkdown) },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        scope.launch {
                                            ClipboardHelper.shareText(context, "${project?.name}.md", viewModel.exportProjectMarkdown())
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(CompanionCopy.t(lang, "Enregistrer comme modèle", "Save as template", "حفظ كقالب")) },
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
                            onClick = {
                                viewModel.mergeSelected()
                                showToast(CompanionCopy.t(lang, "Blocs fusionnés.", "Blocks merged.", "تم دمج البطاقات."))
                            },
                            enabled = state.selectedBlockIds.size >= 2,
                        ) {
                            Icon(Icons.Outlined.Merge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.project.mergeBlocks)
                        }
                        TextButton(onClick = { showBulkStatusSheet = true }) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(CompanionCopy.t(lang, "Statuts", "Statuses", "الحالات"))
                        }
                        TextButton(onClick = { showMoveTargets = state.selectedBlockIds }) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.project.moveBlocks)
                        }
                        IconButton(onClick = { showDeleteConfirm = state.selectedBlockIds }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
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
                                    showToast(s.common.noTextInClipboard)
                                } else {
                                    viewModel.checkDuplicate(text) { isDup ->
                                        if (isDup) duplicatePendingText = text
                                        else {
                                            viewModel.createBlock(null, "", text, BlockType.NOTE, emptyList())
                                            showToast(
                                                CompanionCopy.t(
                                                    lang,
                                                    "Collé dans Boîte de réception !",
                                                    "Pasted into Inbox!",
                                                    "تم اللصق في صندوق الوارد!",
                                                )
                                            )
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
                            Text(s.project.pasteBottom)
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
                            Text(s.project.finalPromptBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(
                            onClick = onOpenAssistant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_assistant_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = s.project.assistantBtn, tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(
                            onClick = { showNewBlockDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("new_block_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = s.project.newBlock)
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
                    placeholder = { Text(s.project.searchBlocksHint) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { viewModel.onSearchChange(""); showSearch = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.close)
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
                        label = { Text("${s.common.all} (${state.allBlocksUnfiltered.size})") },
                    )
                }
                item {
                    val active = state.filter.sendStatuses == setOf(SendStatus.NOT_SENT)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(sendStatuses = setOf(SendStatus.NOT_SENT)))
                        },
                        label = { Text(SendStatus.NOT_SENT.label(lang)) },
                    )
                }
                item {
                    val active = state.filter.validityStatuses == setOf(ValidityStatus.TO_VERIFY)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(validityStatuses = setOf(ValidityStatus.TO_VERIFY)))
                        },
                        label = { Text(ValidityStatus.TO_VERIFY.label(lang)) },
                    )
                }
                item {
                    val active = state.filter.onlyModifiedSinceSent
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(onlyModifiedSinceSent = true))
                        },
                        label = { Text(CompanionCopy.t(lang, "Modifiés", "Modified", "معدّلة")) },
                    )
                }
                item {
                    val active = state.filter.validityStatuses == setOf(ValidityStatus.VALID)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(validityStatuses = setOf(ValidityStatus.VALID)))
                        },
                        label = { Text(ValidityStatus.VALID.label(lang)) },
                    )
                }
                item {
                    val active = state.filter.progressStatuses == setOf(ProgressStatus.TODO)
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.updateFilter(if (active) BlockFilter() else BlockFilter(progressStatuses = setOf(ProgressStatus.TODO)))
                        },
                        label = { Text(ProgressStatus.TODO.label(lang)) },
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
                            title = CompanionCopy.t(lang, "Aucun bloc ne correspond", "No matching blocks", "لا توجد بطاقات مطابقة"),
                            description = CompanionCopy.t(
                                lang,
                                "Ajustez ou réinitialisez les filtres actifs.",
                                "Adjust or reset active filters.",
                                "عدّل الفلاتر النشطة أو أعد ضبطها.",
                            ),
                            actionLabel = CompanionCopy.t(lang, "Effacer les filtres", "Clear filters", "مسح الفلاتر"),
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
                                            ClipboardHelper.copyText(
                                                context,
                                                section.name,
                                                viewModel.formatSectionForCopy(section.id),
                                                vibrate = state.prefs.vibrateOnCopy,
                                                playSound = state.prefs.soundFeedbackEnabled,
                                            )
                                            showToast(
                                                CompanionCopy.t(
                                                    lang,
                                                    "Rubrique « ${section.name} » copiée.",
                                                    "Section \"${section.name}\" copied.",
                                                    "تم نسخ القسم «${section.name}».",
                                                )
                                            )
                                        }) {
                                            Icon(
                                                Icons.Outlined.ContentCopy,
                                                contentDescription = CompanionCopy.t(lang, "Copier la rubrique", "Copy section", "نسخ القسم"),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (!section.isInbox) {
                                        IconButton(onClick = { sectionToEdit = section }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = s.project.renameSection, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { viewModel.toggleSectionCollapsed(section) }) {
                                        Icon(
                                            if (section.isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                                            contentDescription = if (section.isCollapsed) {
                                                CompanionCopy.t(lang, "Déplier", "Expand", "توسيع")
                                            } else {
                                                CompanionCopy.t(lang, "Replier", "Collapse", "طي")
                                            },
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
                                        text = if (section.isInbox) {
                                            CompanionCopy.t(
                                                lang,
                                                "Appuyez sur « Coller » ci-dessous pour déposer un bloc ici.",
                                                "Tap \"Paste\" below to drop a block here.",
                                                "اضغط على «لصق» أدناه لإضافة بطاقة هنا.",
                                            )
                                        } else {
                                            s.project.emptySection
                                        },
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
                                        showToast(CompanionCopy.t(lang, "Bloc dupliqué.", "Block duplicated.", "تم تكرار البطاقة."))
                                    },
                                    onMove = { showMoveTargets = setOf(block.id) },
                                    onShare = {
                                        if (!ClipboardHelper.shareText(context, block.title, block.content)) {
                                            showToast(
                                                CompanionCopy.t(lang, "Aucune application de partage trouvée.", "No sharing app found.", "لم يتم العثور على تطبيق للمشاركة.")
                                            )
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
                        CompanionCopy.t(lang, "$unsentCount non envoyé(s)", "$unsentCount unsent", "$unsentCount غير مرسل"),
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
                        CompanionCopy.t(lang, "$toVerifyCount à vérifier", "$toVerifyCount to verify", "$toVerifyCount للمراجعة"),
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
                        CompanionCopy.t(lang, "$modifiedCount modifié(s)", "$modifiedCount modified", "$modifiedCount معدّل"),
                        Icons.Outlined.Edit,
                        statusColors.toVerify.content,
                        statusColors.toVerify.container,
                        onClick = { viewModel.updateFilter(BlockFilter(onlyModifiedSinceSent = true)) },
                    )
                )
            }
        }
        SmartPopupSheet(
            title = "${s.home.smartPopupTitle} — ${project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع")}",
            subtitle = CompanionCopy.t(
                lang,
                "${state.allBlocksUnfiltered.size} bloc(s) · ${state.sections.size} rubrique(s)",
                "${state.allBlocksUnfiltered.size} block(s) · ${state.sections.size} section(s)",
                "${state.allBlocksUnfiltered.size} بطاقة · ${state.sections.size} قسم",
            ),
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
                            showToast(
                                CompanionCopy.t(
                                    lang,
                                    "Bloc créé (${info.category.label(lang)}) depuis le presse-papiers.",
                                    "Block created (${info.category.label(lang)}) from clipboard.",
                                    "تم إنشاء بطاقة (${info.category.label(lang)}) من الحافظة.",
                                )
                            )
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
            aiRoutingMode = state.prefs.aiRoutingMode,
            vibrateOnCopy = state.prefs.vibrateOnCopy,
            playSoundOnAction = state.prefs.soundFeedbackEnabled,
            actions = listOf(
                QuickActionItem(
                    Icons.Outlined.AutoAwesome,
                    s.project.finalPromptBtn,
                    CompanionCopy.t(lang, "IA ou Markdown hors ligne", "AI or offline Markdown", "ذكاء أو Markdown دون اتصال"),
                ) {
                    showFinalPromptSheet = true
                },
                QuickActionItem(
                    Icons.Outlined.ContentCopy,
                    CompanionCopy.t(lang, "Prompt brut MD", "Raw MD prompt", "أمر MD خام"),
                    CompanionCopy.t(lang, "Copier tout hors ligne", "Copy everything offline", "نسخ الكل دون اتصال"),
                ) {
                    val raw = com.example.data.ai.AiPrompts.buildRawMarkdownPrompt(
                        projectName = project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع"),
                        objective = project?.objective.orEmpty(),
                        sections = state.sections,
                        blocks = state.allBlocksUnfiltered.filter { it.validityStatus != ValidityStatus.INVALID },
                        isUpdateMode = false,
                        lang = lang,
                    )
                    ClipboardHelper.copyText(
                        context,
                        CompanionCopy.t(lang, "Prompt brut MD", "Raw MD prompt", "أمر MD خام"),
                        raw,
                        vibrate = state.prefs.vibrateOnCopy,
                        playSound = state.prefs.soundFeedbackEnabled,
                    )
                    showToast(CompanionCopy.t(lang, "Prompt Markdown brut copié (hors ligne).", "Raw Markdown prompt copied (offline).", "تم نسخ أمر Markdown الخام (دون إنترنت)."))
                },
                QuickActionItem(
                    Icons.AutoMirrored.Outlined.CallSplit,
                    s.project.splitTextBtn,
                    CompanionCopy.t(lang, "Coller un long texte brut", "Paste long raw text", "لصق نص طويل خام"),
                ) {
                    showSplitDialog = true
                },
                QuickActionItem(
                    Icons.Outlined.ContentPaste,
                    s.clipboard.title,
                    s.clipboard.subtitle,
                ) {
                    onOpenClipboard()
                },
                QuickActionItem(
                    Icons.AutoMirrored.Outlined.Chat,
                    s.project.assistantTitle,
                    CompanionCopy.t(lang, "Planifier & réorganiser", "Plan & reorganize", "تخطيط وإعادة تنظيم"),
                ) {
                    onOpenAssistant()
                },
                QuickActionItem(
                    Icons.Outlined.BarChart,
                    CompanionCopy.t(lang, "Statistiques", "Statistics", "الإحصائيات"),
                    CompanionCopy.t(lang, "Tokens, mots et statuts", "Tokens, words & statuses", "الرموز والكلمات والحالات"),
                ) {
                    showStatsDialog = true
                },
                QuickActionItem(
                    Icons.Outlined.UnfoldLess,
                    CompanionCopy.t(lang, "Tout réduire", "Collapse all", "طي الكل"),
                    CompanionCopy.t(lang, "Vue compacte", "Compact view", "عرض مضغوط"),
                ) {
                    viewModel.setAllCollapsed(true)
                },
                QuickActionItem(
                    Icons.Outlined.UnfoldMore,
                    CompanionCopy.t(lang, "Tout agrandir", "Expand all", "توسيع الكل"),
                    CompanionCopy.t(lang, "Vue détaillée", "Detailed view", "عرض تفصيلي"),
                ) {
                    viewModel.setAllCollapsed(false)
                },
                QuickActionItem(
                    Icons.Outlined.Palette,
                    s.home.quickThemeTitle,
                    CompanionCopy.t(
                        lang,
                        "${ThemePalette.entries.size} palettes clair / sombre",
                        "${ThemePalette.entries.size} light / dark palettes",
                        "${ThemePalette.entries.size} لوحة ألوان فاتح / داكن",
                    ),
                ) {
                    showThemeSheet = true
                },
            ),
            onDismiss = { showQuickActions = false },
        )
    }

    if (showStatsDialog) {
        ProjectStatsDialog(
            projectName = project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع"),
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
            currentLanguage = state.prefs.appLanguage,
            onSelectLanguage = viewModel::setAppLanguage,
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
            title = { Text(CompanionCopy.t(lang, "Contenu déjà présent", "Duplicate content", "محتوى مكرر")) },
            text = {
                Text(
                    CompanionCopy.t(
                        lang,
                        "Un bloc contenant exactement (ou presque) ce texte existe déjà dans ce projet. Voulez-vous tout de même l'ajouter ?",
                        "A block with identical (or nearly identical) text already exists in this project. Add it anyway?",
                        "توجد بالفعل بطاقة تحتوي على نص مطابق أو مشابه جداً في هذا المشروع. هل تريد إضافتها على أي حال؟",
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createBlock(null, "", dupText, BlockType.NOTE, emptyList())
                    duplicatePendingText = null
                    showToast(
                        CompanionCopy.t(
                            lang,
                            "Doublon ajouté dans Boîte de réception.",
                            "Duplicate added to Inbox.",
                            "تمت إضافة التكرار في صندوق الوارد.",
                        )
                    )
                }) { Text(CompanionCopy.t(lang, "Ajouter quand même", "Add anyway", "إضافة على أي حال")) }
            },
            dismissButton = {
                TextButton(onClick = { duplicatePendingText = null }) { Text(s.common.cancel) }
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
                showToast(
                    CompanionCopy.t(
                        lang,
                        "Rubrique supprimée (blocs déplacés en Boîte de réception).",
                        "Section deleted (blocks moved to Inbox).",
                        "تم حذف القسم (نُقلت البطاقات إلى صندوق الوارد).",
                    )
                )
            },
        )
    }

    showMoveTargets?.let { ids ->
        AlertDialog(
            onDismissRequest = { showMoveTargets = null },
            title = {
                Text(
                    CompanionCopy.t(
                        lang,
                        "Déplacer ${ids.size} bloc(s) vers…",
                        "Move ${ids.size} block(s) to…",
                        "نقل ${ids.size} بطاقة إلى…",
                    )
                )
            },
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
                                    showToast(
                                        CompanionCopy.t(
                                            lang,
                                            "Déplacé vers ${sec.name}.",
                                            "Moved to ${sec.name}.",
                                            "تم النقل إلى ${sec.name}.",
                                        )
                                    )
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
            confirmButton = { TextButton(onClick = { showMoveTargets = null }) { Text(s.common.close) } },
        )
    }

    showDeleteConfirm?.let { ids ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Déplacer vers la corbeille ?", "Move to trash?", "نقل إلى سلة المهملات؟"),
            message = CompanionCopy.t(
                lang,
                "${ids.size} bloc(s) seront envoyés dans la corbeille (récupérables à tout moment).",
                "${ids.size} block(s) will be sent to Trash (recoverable anytime).",
                "سيتم إرسال ${ids.size} بطاقة إلى المهملات (يمكن استعادتها في أي وقت).",
            ),
            confirmLabel = s.providers.trashTitle,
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
                        message = CompanionCopy.t(
                            lang,
                            "${deletedIds.size} bloc(s) envoyé(s) à la corbeille.",
                            "${deletedIds.size} block(s) moved to Trash.",
                            "تم نقل ${deletedIds.size} بطاقة إلى المهملات.",
                        ),
                        actionLabel = s.common.undo,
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
            title = {
                Text(CompanionCopy.t(lang, "Marquer comme envoyé vers", "Mark as sent to", "تحديد كمُرسل إلى"))
            },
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
                            Text(dest.label(lang), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSendDestFor = null }) { Text(s.common.cancel) } },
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
                    text = CompanionCopy.t(
                        lang,
                        "Actions IA (${targets.size} bloc(s))",
                        "AI Actions (${targets.size} block(s))",
                        "إجراءات الذكاء (${targets.size} بطاقة)",
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.prefs.aiRoutingMode == AiRoutingMode.AUTO_CLOUD_FIRST,
                            onClick = { viewModel.setAiRoutingMode(AiRoutingMode.AUTO_CLOUD_FIRST) },
                            label = { Text(AiRoutingMode.AUTO_CLOUD_FIRST.label(lang)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.prefs.aiRoutingMode == AiRoutingMode.CLOUD_ONLY,
                            onClick = { viewModel.setAiRoutingMode(AiRoutingMode.CLOUD_ONLY) },
                            label = { Text(AiRoutingMode.CLOUD_ONLY.label(lang)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.prefs.aiRoutingMode == AiRoutingMode.LOCAL_ONLY ||
                                state.prefs.aiRoutingMode == AiRoutingMode.LOCAL_FIRST,
                            onClick = { viewModel.setAiRoutingMode(AiRoutingMode.LOCAL_FIRST) },
                            label = { Text(AiRoutingMode.LOCAL_FIRST.label(lang)) },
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
                        placeholder = { Text(s.editor.customInstructionHint) },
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
                    ) { Text(s.editor.runActionBtn) }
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
                Text(
                    CompanionCopy.t(
                        lang,
                        "Changer les statuts (${state.selectedBlockIds.size} blocs)",
                        "Update statuses (${state.selectedBlockIds.size} blocks)",
                        "تغيير الحالات (${state.selectedBlockIds.size} بطاقة)",
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(send = SendStatus.SENT); showBulkStatusSheet = false }) {
                        Text(SendStatus.SENT.label(lang))
                    }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(send = SendStatus.NOT_SENT); showBulkStatusSheet = false }) {
                        Text(SendStatus.NOT_SENT.label(lang))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(validity = ValidityStatus.VALID); showBulkStatusSheet = false }) {
                        Text(ValidityStatus.VALID.label(lang))
                    }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(validity = ValidityStatus.TO_VERIFY); showBulkStatusSheet = false }) {
                        Text(ValidityStatus.TO_VERIFY.label(lang))
                    }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(validity = ValidityStatus.INVALID); showBulkStatusSheet = false }) {
                        Text(ValidityStatus.INVALID.label(lang))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(progress = ProgressStatus.TODO); showBulkStatusSheet = false }) {
                        Text(ProgressStatus.TODO.label(lang))
                    }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(progress = ProgressStatus.IN_PROGRESS); showBulkStatusSheet = false }) {
                        Text(ProgressStatus.IN_PROGRESS.label(lang))
                    }
                    OutlinedButton(onClick = { viewModel.bulkUpdateStatus(progress = ProgressStatus.DONE); showBulkStatusSheet = false }) {
                        Text(ProgressStatus.DONE.label(lang))
                    }
                }
            }
        }
    }

    if (showSaveTemplateDialog) {
        var tplName by remember { mutableStateOf(project?.name.orEmpty()) }
        var tplDesc by remember { mutableStateOf(project?.objective.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text(CompanionCopy.t(lang, "Enregistrer comme modèle", "Save as template", "حفظ كقالب")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text(CompanionCopy.t(lang, "Nom du modèle", "Template name", "اسم القالب")) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = tplDesc,
                        onValueChange = { tplDesc = it },
                        label = { Text(CompanionCopy.t(lang, "Description", "Description", "الوصف")) },
                        maxLines = 2,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveAsTemplate(tplName, tplDesc)
                    showSaveTemplateDialog = false
                    showToast(CompanionCopy.t(lang, "Modèle enregistré !", "Template saved!", "تم حفظ القالب!"))
                }) { Text(s.common.save) }
            },
            dismissButton = { TextButton(onClick = { showSaveTemplateDialog = false }) { Text(s.common.cancel) } },
        )
    }

    if (showSplitDialog) {
        SplitTextDialog(
            viewModel = viewModel,
            onDismiss = { showSplitDialog = false; viewModel.clearSplitState() },
            onImported = { count ->
                showSplitDialog = false
                showToast(
                    CompanionCopy.t(lang, "$count bloc(s) importé(s).", "$count block(s) imported.", "تم استيراد $count بطاقة.")
                )
            },
        )
    }

    if (showFinalPromptSheet) {
        FinalPromptSheet(
            state = state,
            viewModel = viewModel,
            onOpenProviders = onOpenProviders,
            onCopiedRaw = { count ->
                showToast(
                    CompanionCopy.t(
                        lang,
                        "Prompt Markdown brut copié ($count blocs).",
                        "Raw Markdown prompt copied ($count blocks).",
                        "تم نسخ أمر Markdown الخام ($count بطاقات).",
                    )
                )
            },
            onDismiss = { showFinalPromptSheet = false; viewModel.clearContradictions() },
        )
    }

    AiStreamBottomSheet(
        state = state.aiStream,
        onStop = viewModel::stopAiStream,
        onReplace = { edited ->
            viewModel.applyAiReplace(edited)
            showToast(
                CompanionCopy.t(
                    lang,
                    "Bloc mis à jour (ancienne version conservée).",
                    "Block updated (previous version kept).",
                    "تم تحديث البطاقة (مع الاحتفاظ بالنسخة السابقة).",
                )
            )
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
            showToast(s.common.copiedToast)
        },
        onShare = { edited ->
            if (!ClipboardHelper.shareText(context, state.aiStream.title, edited)) {
                showToast(
                    CompanionCopy.t(lang, "Aucune application de partage trouvée.", "No sharing app found.", "لم يتم العثور على تطبيق للمشاركة.")
                )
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
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(BlockType.NOTE) }
    var selectedSectionId by remember { mutableStateOf(sections.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.project.newBlock) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = {
                    val clip = ClipboardHelper.readText(context)
                    if (!clip.isNullOrBlank()) {
                        content = clip
                        if (title.isBlank()) title = com.example.util.TokenEstimator.autoTitleFromText(clip, lang = lang)
                    }
                }) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CompanionCopy.t(lang, "Coller le presse-papiers", "Paste clipboard", "لصق من الحافظة"))
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(CompanionCopy.t(lang, "Titre (auto si vide)", "Title (auto if empty)", "العنوان (تلقائي إذا فارغ)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(CompanionCopy.t(lang, "Contenu", "Content", "المحتوى")) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text(s.editor.addTagHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(s.editor.blockTypeLabel, style = MaterialTheme.typography.labelLarge)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockType.entries.forEach { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.label(lang)) })
                    }
                }
                Text(s.editor.sectionLabel, style = MaterialTheme.typography.labelLarge)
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
            }) { Text(s.common.add) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.common.cancel) } },
    )
}

@Composable
private fun SectionEditDialog(
    existing: SectionEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var color by remember { mutableLongStateOf(existing?.colorHex ?: AccentPalette.first()) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.project.addSection else s.project.renameSection) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.project.sectionNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ColorDotPicker(selectedHex = color, onSelect = { color = it })
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.project.deleteSection, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name, color) }) { Text(s.common.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.common.cancel) } },
    )

    if (confirmDelete && onDelete != null) {
        ConfirmDangerDialog(
            title = s.project.deleteSection,
            message = CompanionCopy.t(
                lang,
                "Les blocs de « ${existing?.name.orEmpty()} » seront déplacés vers la Boîte de réception (aucune perte de texte).",
                "Blocks from \"${existing?.name.orEmpty()}\" will be moved to Inbox (no text lost).",
                "سيتم نقل بطاقات «${existing?.name.orEmpty()}» إلى صندوق الوارد (دون فقدان أي نص).",
            ),
            confirmLabel = s.common.delete,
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
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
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
            Text(
                CompanionCopy.t(lang, "Filtres combinables", "Combinable filters", "فلاتر قابلة للدمج"),
                style = MaterialTheme.typography.titleLarge,
            )

            Text(
                CompanionCopy.t(lang, "Envoi", "Send status", "حالة الإرسال"),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SendStatus.entries.forEach { st ->
                    FilterChip(
                        selected = st in sendSet,
                        onClick = { sendSet = if (st in sendSet) sendSet - st else sendSet + st },
                        label = { Text(st.label(lang)) },
                    )
                }
                FilterChip(
                    selected = onlyMod,
                    onClick = { onlyMod = !onlyMod },
                    label = { Text(s.project.modifiedSinceSent) },
                )
            }

            Text(
                CompanionCopy.t(lang, "Validité", "Validity", "الصلاحية"),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ValidityStatus.entries.forEach { st ->
                    FilterChip(
                        selected = st in validSet,
                        onClick = { validSet = if (st in validSet) validSet - st else validSet + st },
                        label = { Text(st.label(lang)) },
                    )
                }
            }

            Text(
                CompanionCopy.t(lang, "Avancement", "Progress", "التقدّم"),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressStatus.entries.forEach { st ->
                    FilterChip(
                        selected = st in progSet,
                        onClick = { progSet = if (st in progSet) progSet - st else progSet + st },
                        label = { Text(st.label(lang)) },
                    )
                }
            }

            Text(s.editor.blockTypeLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BlockType.entries.forEach { t ->
                    FilterChip(
                        selected = t in typeSet,
                        onClick = { typeSet = if (t in typeSet) typeSet - t else typeSet + t },
                        label = { Text(t.label(lang)) },
                    )
                }
            }

            if (availableTags.isNotEmpty()) {
                Text(s.editor.tagsLabel, style = MaterialTheme.typography.labelLarge)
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
                OutlinedButton(onClick = { onApply(BlockFilter()) }, modifier = Modifier.weight(1f)) {
                    Text(CompanionCopy.t(lang, "Tout effacer", "Clear all", "مسح الكل"))
                }
                Button(
                    onClick = { onApply(BlockFilter(sendSet, validSet, progSet, typeSet, tagSet, onlyMod)) },
                    modifier = Modifier.weight(1f),
                ) { Text(s.common.apply) }
            }
        }
    }
}
