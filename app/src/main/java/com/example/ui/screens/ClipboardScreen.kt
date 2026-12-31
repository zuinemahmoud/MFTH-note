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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.AppLanguage
import com.example.data.model.ClipboardCategory
import com.example.data.model.ClipboardEntryEntity
import com.example.ui.components.ClipboardCategoryPickerDialog
import com.example.ui.components.ClipboardEditDialog
import com.example.ui.components.ClipboardEntryCard
import com.example.ui.components.ClipboardOptionsSheet
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionDotHeader
import com.example.ui.components.SendToProjectDialog
import com.example.ui.components.iconForClipboardCategory
import com.example.ui.viewmodel.ClipboardFilterMode
import com.example.ui.viewmodel.ClipboardViewModel
import com.example.util.ClipboardHelper
import com.example.util.SoundFeedbackHelper
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipboardScreen(
    viewModel: ClipboardViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current

    var expandedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addDialogInitialText by remember { mutableStateOf("") }
    var entryToEdit by remember { mutableStateOf<ClipboardEntryEntity?>(null) }
    var entryToDelete by remember { mutableStateOf<ClipboardEntryEntity?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showClearUnpinnedConfirm by remember { mutableStateOf(false) }
    var categoryTargetIds by remember { mutableStateOf<Set<String>?>(null) }
    var sendTargets by remember { mutableStateOf<List<ClipboardEntryEntity>?>(null) }

    val isSelectionMode = state.selectedIds.isNotEmpty()
    val projectNames = remember(state.projects) {
        state.projects.associate { it.project.id to it.project.name }
    }

    fun triggerFeedback(kind: SoundFeedbackHelper.SoundKind = SoundFeedbackHelper.SoundKind.TAP) {
        if (state.prefs.vibrateOnCopy) ClipboardHelper.vibrateLight(context)
        SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, kind)
    }

    @Composable
    fun RenderClipCard(entry: ClipboardEntryEntity) {
        ClipboardEntryCard(
            entry = entry,
            isSelected = entry.id in state.selectedIds,
            isSelectionMode = isSelectionMode,
            isExpanded = entry.id in expandedIds,
            projectNameIfSent = entry.sentToProjectId?.let { projectNames[it] },
            onToggleExpand = {
                expandedIds = if (entry.id in expandedIds) expandedIds - entry.id else expandedIds + entry.id
            },
            onToggleSelect = { viewModel.toggleSelection(entry.id) },
            onCopy = {
                ClipboardHelper.copyText(
                    context = context,
                    label = entry.title,
                    text = entry.content,
                    vibrate = state.prefs.vibrateOnCopy,
                    playSound = state.prefs.soundFeedbackEnabled,
                )
                scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
            },
            onSendToProject = { sendTargets = listOf(entry) },
            onChangeCategory = { categoryTargetIds = setOf(entry.id) },
            onTogglePin = {
                triggerFeedback(SoundFeedbackHelper.SoundKind.TAP)
                viewModel.togglePin(entry)
            },
            onToggleFavorite = {
                triggerFeedback(SoundFeedbackHelper.SoundKind.TAP)
                viewModel.toggleFavorite(entry)
            },
            onToggleArchive = {
                val wasArchived = entry.isArchived
                viewModel.toggleArchive(entry)
                triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = if (wasArchived) {
                            CompanionCopy.t(lang, "Extrait désarchivé.", "Snippet unarchived.", "تمت إزالة الأرشفة.")
                        } else {
                            CompanionCopy.t(lang, "Extrait archivé.", "Snippet archived.", "تمت أرشفة المقتطف.")
                        },
                        actionLabel = s.common.undo,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreEntry(entry)
                    }
                }
            },
            onEdit = { entryToEdit = entry },
            onShare = {
                val shared = ClipboardHelper.shareText(context, entry.title, entry.content)
                if (!shared) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            CompanionCopy.t(lang, "Aucune application de partage trouvée.", "No sharing app found.", "لم يتم العثور على تطبيق للمشاركة.")
                        )
                    }
                }
            },
            onDelete = { entryToDelete = entry },
        )
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.cancel)
                        }
                    },
                    title = {
                        Text(
                            CompanionCopy.t(
                                lang,
                                "${state.selectedIds.size} sélectionné(s)",
                                "${state.selectedIds.size} selected",
                                "${state.selectedIds.size} محدد",
                            )
                        )
                    },
                    actions = {
                        IconButton(onClick = viewModel::selectAllVisible) {
                            Icon(
                                Icons.Outlined.SelectAll,
                                contentDescription = CompanionCopy.t(lang, "Tout sélectionner", "Select all", "تحديد الكل"),
                            )
                        }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                        }
                    },
                    title = {
                        Column {
                            Text(s.clipboard.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (state.prefs.clipboardAutoCapture) {
                                    CompanionCopy.t(
                                        lang,
                                        "Capture auto active · ${state.allEntries.size} élément(s)",
                                        "Auto capture on · ${state.allEntries.size} item(s)",
                                        "الالتقاط التلقائي نشط · ${state.allEntries.size} عنصر",
                                    )
                                } else {
                                    CompanionCopy.t(
                                        lang,
                                        "Capture auto en pause · ${state.allEntries.size} élément(s)",
                                        "Auto capture paused · ${state.allEntries.size} item(s)",
                                        "الالتقاط التلقائي متوقف · ${state.allEntries.size} عنصر",
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = viewModel::captureNow,
                            modifier = Modifier.testTag("clipboard_capture_now_button"),
                        ) {
                            Icon(Icons.Outlined.ContentPasteGo, contentDescription = s.clipboard.pasteNow, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = {
                                if (state.activeModelCount > 0) viewModel.organizeWithAi()
                                else viewModel.reorganizeLocally()
                            },
                            enabled = !state.isOrganizingWithAi,
                            modifier = Modifier.testTag("clipboard_reorganize_button"),
                        ) {
                            if (state.isOrganizingWithAi) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.AutoFixHigh, contentDescription = s.clipboard.smartSortAi, tint = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        IconButton(
                            onClick = { showOptionsSheet = true },
                            modifier = Modifier.testTag("clipboard_options_button"),
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = s.settings.title)
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (isSelectionMode) {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val selectedEntries = state.allEntries.filter { it.id in state.selectedIds }
                        IconButton(
                            onClick = {
                                val combined = viewModel.formatForCopy(selectedEntries)
                                ClipboardHelper.copyText(
                                    context = context,
                                    label = s.clipboard.title,
                                    text = combined,
                                    vibrate = state.prefs.vibrateOnCopy,
                                    playSound = state.prefs.soundFeedbackEnabled,
                                )
                                viewModel.clearSelection()
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        CompanionCopy.t(
                                            lang,
                                            "${selectedEntries.size} éléments copiés ensemble.",
                                            "${selectedEntries.size} items copied together.",
                                            "تم نسخ ${selectedEntries.size} عناصر معاً.",
                                        )
                                    )
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = s.project.copySelected)
                        }
                        IconButton(onClick = { sendTargets = selectedEntries }) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = s.clipboard.sendToProject, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { categoryTargetIds = state.selectedIds }) {
                            Icon(Icons.Outlined.Category, contentDescription = s.clipboard.categoryLabel)
                        }
                        IconButton(
                            onClick = viewModel::mergeSelected,
                            enabled = state.selectedIds.size >= 2,
                        ) {
                            Icon(Icons.Outlined.Merge, contentDescription = s.project.mergeBlocks)
                        }
                        IconButton(onClick = { showBulkDeleteConfirm = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                ExtendedFloatingActionButton(
                    onClick = {
                        addDialogInitialText = ClipboardHelper.readText(context).orEmpty()
                        showAddDialog = true
                    },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text(s.clipboard.createNoteHere) },
                    modifier = Modifier.testTag("clipboard_add_fab"),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Bandeau d'état capture auto + bascule de vue (Chronologique / Catégories)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.prefs.clipboardAutoCapture) {
                                CompanionCopy.t(lang, "Récupération auto active", "Auto-capture active", "الالتقاط التلقائي نشط")
                            } else {
                                CompanionCopy.t(lang, "Récupération auto désactivée", "Auto-capture disabled", "الالتقاط التلقائي معطّل")
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Capte au retour sur l'appli et en direct (règle Android 10+).",
                                "Captures on app return and live (Android 10+ rule).",
                                "يلتقط عند العودة للتطبيق ومباشرة (وفق قاعدة أندرويد 10+).",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.prefs.clipboardAutoCapture,
                        onCheckedChange = viewModel::setAutoCapture,
                        modifier = Modifier.testTag("clipboard_auto_toggle"),
                    )
                }
            }

            // Barre de recherche
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchChange,
                placeholder = { Text(s.clipboard.searchHint) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.clear)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clipboard_search_input"),
            )

            // Filtres rapides + mode d'affichage
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    FilterChip(
                        selected = state.prefs.clipboardGroupByCategory,
                        onClick = viewModel::toggleGroupByCategory,
                        label = {
                            Text(
                                if (state.prefs.clipboardGroupByCategory) s.clipboard.groupByCategory
                                else CompanionCopy.t(lang, "Chrono", "Timeline", "زمني")
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (state.prefs.clipboardGroupByCategory) Icons.Outlined.Category else Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("clipboard_group_toggle"),
                    )
                }
                items(ClipboardFilterMode.entries) { mode ->
                    FilterChip(
                        selected = state.filterMode == mode && state.selectedCategory == null,
                        onClick = {
                            viewModel.setFilterMode(mode)
                            if (state.selectedCategory != null) viewModel.selectCategory(null)
                        },
                        label = { Text(mode.label(lang)) },
                    )
                }
                items(ClipboardCategory.entries) { cat ->
                    val count = state.categoryCounts[cat] ?: 0
                    if (count > 0 || state.selectedCategory == cat) {
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = { viewModel.selectCategory(cat) },
                            label = { Text("${cat.label(lang)} ($count)") },
                            leadingIcon = {
                                Icon(
                                    iconForClipboardCategory(cat),
                                    contentDescription = null,
                                    tint = Color(cat.colorHex),
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        )
                    }
                }
            }

            // Bandeau d'invitation à configurer l'IA si optionnellement souhaité
            if (state.activeModelCount == 0 && state.entries.size >= 4) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenProviders),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Classement hors ligne actif · Configurez l'IA pour nommer vos extraits encore plus finement.",
                                "Offline sorting active · Configure AI to name your snippets even better.",
                                "التصنيف دون إنترنت نشط · أعدّ الذكاء لتسمية مقتطفاتك بدقة أكبر.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Liste organisée
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                if (state.entries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.ContentPasteGo,
                            title = if (state.searchQuery.isBlank()) s.clipboard.emptyTitle else s.wiki.noResults,
                            description = if (state.searchQuery.isBlank()) {
                                s.clipboard.emptyBody
                            } else {
                                CompanionCopy.t(
                                    lang,
                                    "Essayez un autre mot-clé ou changez le filtre de catégorie.",
                                    "Try another keyword or change the category filter.",
                                    "جرّب كلمة مفتاحية أخرى أو غيّر تصفية الفئة.",
                                )
                            },
                            actionLabel = if (state.searchQuery.isBlank()) s.clipboard.pasteNow else s.common.clear,
                            onAction = {
                                if (state.searchQuery.isBlank()) viewModel.captureNow()
                                else viewModel.onSearchChange("")
                            },
                        )
                    }
                } else if (state.prefs.clipboardGroupByCategory) {
                    val grouped = state.entries.groupBy { it.category }
                    ClipboardCategory.entries.forEach { cat ->
                        val itemsInCat = grouped[cat].orEmpty()
                        if (itemsInCat.isNotEmpty()) {
                            item(key = "cat_hdr_${cat.name}") {
                                SectionDotHeader(
                                    title = cat.label(lang),
                                    colorHex = cat.colorHex,
                                    count = itemsInCat.size,
                                )
                            }
                            items(itemsInCat, key = { it.id }) { entry ->
                                RenderClipCard(entry)
                            }
                        }
                    }
                } else {
                    val pinned = state.entries.filter { it.isPinned }
                    val regular = state.entries.filter { !it.isPinned }

                    if (pinned.isNotEmpty()) {
                        item(key = "grp_pinned") {
                            SectionDotHeader(
                                title = s.clipboard.pinnedOnly,
                                colorHex = 0xFF2B3A67L,
                                count = pinned.size,
                            )
                        }
                        items(pinned, key = { it.id }) { entry ->
                            RenderClipCard(entry)
                        }
                    }

                    val buckets = regular.groupBy { timeBucketLabel(it.lastCopiedAt, lang) }
                    val bucketOrder = listOf(
                        CompanionCopy.t(lang, "Aujourd'hui", "Today", "اليوم"),
                        CompanionCopy.t(lang, "Hier", "Yesterday", "أمس"),
                        CompanionCopy.t(lang, "Cette semaine", "This week", "هذا الأسبوع"),
                        CompanionCopy.t(lang, "Plus ancien", "Older", "أقدم"),
                    )
                    bucketOrder.forEach { bucket ->
                        val list = buckets[bucket].orEmpty()
                        if (list.isNotEmpty()) {
                            item(key = "grp_$bucket") {
                                SectionDotHeader(
                                    title = bucket,
                                    colorHex = 0xFF64748BL,
                                    count = list.size,
                                )
                            }
                            items(list, key = { it.id }) { entry ->
                                RenderClipCard(entry)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOptionsSheet) {
        ClipboardOptionsSheet(
            prefs = state.prefs,
            activeModelCount = state.activeModelCount,
            onToggleAutoCapture = viewModel::setAutoCapture,
            onToggleIgnoreSensitive = viewModel::setIgnoreSensitive,
            onToggleDedupe = viewModel::setDedupe,
            onChangeMaxHistory = viewModel::setMaxHistory,
            onSelectAiRoutingMode = viewModel::setAiRoutingMode,
            onReorganizeLocal = viewModel::reorganizeLocally,
            onOrganizeAi = viewModel::organizeWithAi,
            onExportMarkdown = {
                val md = viewModel.formatForMarkdownExport(state.entries)
                if (md.isBlank()) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            CompanionCopy.t(lang, "Aucun extrait à exporter.", "No snippet to export.", "لا توجد مقتطفات للتصدير.")
                        )
                    }
                } else {
                    val shared = ClipboardHelper.shareText(context, s.clipboard.exportMarkdown, md)
                    if (!shared) {
                        ClipboardHelper.copyText(
                            context = context,
                            label = s.clipboard.exportMarkdown,
                            text = md,
                            vibrate = state.prefs.vibrateOnCopy,
                            playSound = state.prefs.soundFeedbackEnabled,
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                CompanionCopy.t(lang, "Markdown copié dans le presse-papiers.", "Markdown copied to clipboard.", "تم نسخ Markdown إلى الحافظة.")
                            )
                        }
                    }
                }
            },
            onExportJson = {
                if (state.entries.isEmpty()) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            CompanionCopy.t(lang, "Aucun extrait à exporter.", "No snippet to export.", "لا توجد مقتطفات للتصدير.")
                        )
                    }
                } else {
                    val jsonOut = viewModel.exportEntriesJson(state.entries)
                    ClipboardHelper.copyText(
                        context = context,
                        label = s.clipboard.exportJson,
                        text = jsonOut,
                        vibrate = state.prefs.vibrateOnCopy,
                        playSound = state.prefs.soundFeedbackEnabled,
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            CompanionCopy.t(
                                lang,
                                "${state.entries.size} extrait(s) copiés en JSON.",
                                "${state.entries.size} snippet(s) copied as JSON.",
                                "تم نسخ ${state.entries.size} مقتطف بصيغة JSON.",
                            )
                        )
                    }
                }
            },
            onRequestClearUnpinned = { showClearUnpinnedConfirm = true },
            onDismiss = { showOptionsSheet = false },
        )
    }

    if (showAddDialog) {
        ClipboardEditDialog(
            existing = null,
            initialPasteText = addDialogInitialText,
            onSave = { title, content, _, _ ->
                viewModel.addManualEntry(rawText = content, title = title)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    entryToEdit?.let { entry ->
        ClipboardEditDialog(
            existing = entry,
            onSave = { title, content, cat, tagsCsv ->
                viewModel.updateEntry(entry, title, content, cat, tagsCsv)
                entryToEdit = null
            },
            onDismiss = { entryToEdit = null },
        )
    }

    categoryTargetIds?.let { ids ->
        val firstCat = state.allEntries.firstOrNull { it.id in ids }?.category
        ClipboardCategoryPickerDialog(
            title = if (ids.size == 1) s.clipboard.categoryLabel else CompanionCopy.t(lang, "Classer ${ids.size} éléments", "Categorize ${ids.size} items", "تصنيف ${ids.size} عناصر"),
            current = if (ids.size == 1) firstCat else null,
            onSelect = { cat ->
                viewModel.setCategory(ids, cat)
                categoryTargetIds = null
            },
            onDismiss = { categoryTargetIds = null },
        )
    }

    sendTargets?.let { entries ->
        SendToProjectDialog(
            entryCount = entries.size,
            projects = state.projects,
            sectionsByProject = state.sectionsByProject,
            onLoadSections = viewModel::loadSectionsForProject,
            onConfirm = { projectId, sectionId ->
                viewModel.sendEntriesToProject(entries, projectId, sectionId)
                sendTargets = null
            },
            onDismiss = { sendTargets = null },
        )
    }

    entryToDelete?.let { entry ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Supprimer cet extrait ?", "Delete this snippet?", "حذف هذا المقتطف؟"),
            message = CompanionCopy.t(
                lang,
                "« ${entry.title} » sera retiré de l'historique du presse-papiers (annulation possible).",
                "\"${entry.title}\" will be removed from clipboard history (undo available).",
                "سيُزال « ${entry.title} » من سجل الحافظة (يمكن التراجع).",
            ),
            onConfirm = {
                viewModel.deleteEntry(entry.id, emitStatus = false)
                entryToDelete = null
                triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = CompanionCopy.t(lang, "Extrait supprimé.", "Snippet deleted.", "تم حذف المقتطف."),
                        actionLabel = s.common.undo,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreEntry(entry)
                    }
                }
            },
            onDismiss = { entryToDelete = null },
        )
    }

    if (showBulkDeleteConfirm) {
        ConfirmDangerDialog(
            title = CompanionCopy.t(
                lang,
                "Supprimer ${state.selectedIds.size} élément(s) ?",
                "Delete ${state.selectedIds.size} item(s)?",
                "حذف ${state.selectedIds.size} عنصر؟",
            ),
            message = CompanionCopy.t(
                lang,
                "Ces extraits seront retirés de l'historique (annulation possible).",
                "These snippets will be removed from history (undo available).",
                "ستُزال هذه المقتطفات من السجل (يمكن التراجع).",
            ),
            onConfirm = {
                showBulkDeleteConfirm = false
                viewModel.deleteSelected(emitStatus = false) { snapshot ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = CompanionCopy.t(
                                lang,
                                "${snapshot.size} élément(s) supprimé(s).",
                                "${snapshot.size} item(s) deleted.",
                                "تم حذف ${snapshot.size} عنصر.",
                            ),
                            actionLabel = if (snapshot.isNotEmpty()) s.common.undo else null,
                            duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            viewModel.restoreEntries(snapshot)
                        }
                    }
                }
            },
            onDismiss = { showBulkDeleteConfirm = false },
        )
    }

    if (showClearUnpinnedConfirm) {
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Vider l'historique non épinglé ?", "Clear unpinned history?", "مسح السجل غير المثبت؟"),
            message = CompanionCopy.t(
                lang,
                "Tous les éléments non épinglés et non favoris seront supprimés. Vos épinglés et favoris seront conservés.",
                "All unpinned and non-favorite items will be deleted. Pinned and favorite items will be kept.",
                "سيُحذف كل ما هو غير مثبت وغير مفضل، مع الاحتفاظ بالمثبتات والمفضلة.",
            ),
            confirmLabel = CompanionCopy.t(lang, "Vider", "Clear", "مسح"),
            onConfirm = {
                showClearUnpinnedConfirm = false
                viewModel.clearUnpinned(emitStatus = false) { snapshot ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = CompanionCopy.t(
                                lang,
                                "${snapshot.size} extrait(s) non épinglé(s) effacé(s).",
                                "${snapshot.size} unpinned snippet(s) cleared.",
                                "تم مسح ${snapshot.size} مقتطف غير مثبت.",
                            ),
                            actionLabel = if (snapshot.isNotEmpty()) s.common.undo else null,
                            duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            viewModel.restoreEntries(snapshot)
                        }
                    }
                }
            },
            onDismiss = { showClearUnpinnedConfirm = false },
        )
    }
}

private fun timeBucketLabel(timestamp: Long, lang: AppLanguage): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> CompanionCopy.t(lang, "Aujourd'hui", "Today", "اليوم")
        sameYear && dayDiff == 1 -> CompanionCopy.t(lang, "Hier", "Yesterday", "أمس")
        sameYear && dayDiff in 2..7 -> CompanionCopy.t(lang, "Cette semaine", "This week", "هذا الأسبوع")
        else -> CompanionCopy.t(lang, "Plus ancien", "Older", "أقدم")
    }
}
