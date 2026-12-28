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
                scope.launch { snackbarHostState.showSnackbar("Copié dans le presse-papiers.") }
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
                        message = if (wasArchived) "Extrait désarchivé." else "Extrait archivé.",
                        actionLabel = "Annuler",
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
                    scope.launch { snackbarHostState.showSnackbar("Aucune application de partage trouvée.") }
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
                            Icon(Icons.Outlined.Close, contentDescription = "Annuler la sélection")
                        }
                    },
                    title = { Text("${state.selectedIds.size} sélectionné(s)") },
                    actions = {
                        IconButton(onClick = viewModel::selectAllVisible) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Tout sélectionner")
                        }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                        }
                    },
                    title = {
                        Column {
                            Text("Presse-papiers", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (state.prefs.clipboardAutoCapture) "Capture auto active · ${state.allEntries.size} élément(s)"
                                else "Capture auto en pause · ${state.allEntries.size} élément(s)",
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
                            Icon(Icons.Outlined.ContentPasteGo, contentDescription = "Capturer maintenant", tint = MaterialTheme.colorScheme.primary)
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
                                Icon(Icons.Outlined.AutoFixHigh, contentDescription = "Organiser automatiquement", tint = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        IconButton(
                            onClick = { showOptionsSheet = true },
                            modifier = Modifier.testTag("clipboard_options_button"),
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Options du presse-papiers")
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
                                    label = "Sélection presse-papiers",
                                    text = combined,
                                    vibrate = state.prefs.vibrateOnCopy,
                                    playSound = state.prefs.soundFeedbackEnabled,
                                )
                                viewModel.clearSelection()
                                scope.launch { snackbarHostState.showSnackbar("${selectedEntries.size} éléments copiés ensemble.") }
                            },
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier la sélection")
                        }
                        IconButton(onClick = { sendTargets = selectedEntries }) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = "Envoyer vers un projet", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { categoryTargetIds = state.selectedIds }) {
                            Icon(Icons.Outlined.Category, contentDescription = "Changer de catégorie")
                        }
                        IconButton(
                            onClick = viewModel::mergeSelected,
                            enabled = state.selectedIds.size >= 2,
                        ) {
                            Icon(Icons.Outlined.Merge, contentDescription = "Fusionner")
                        }
                        IconButton(onClick = { showBulkDeleteConfirm = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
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
                    text = { Text("Ajouter / Coller") },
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
                            text = if (state.prefs.clipboardAutoCapture) "Récupération auto active" else "Récupération auto désactivée",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Capte au retour sur l'appli et en direct (règle Android 10+).",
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
                placeholder = { Text("Rechercher dans le presse-papiers…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Effacer")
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
                        label = { Text(if (state.prefs.clipboardGroupByCategory) "Par catégorie" else "Chrono") },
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
                        label = { Text(mode.labelFr) },
                    )
                }
                items(ClipboardCategory.entries) { cat ->
                    val count = state.categoryCounts[cat] ?: 0
                    if (count > 0 || state.selectedCategory == cat) {
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = { viewModel.selectCategory(cat) },
                            label = { Text("${cat.labelFr} ($count)") },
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
                            text = "Classement hors ligne actif · Configurez l'IA pour nommer vos extraits encore plus finement.",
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
                            title = if (state.searchQuery.isBlank()) "Votre presse-papiers est vide" else "Aucun résultat",
                            description = if (state.searchQuery.isBlank()) {
                                "Copiez un texte, un lien, du code ou un prompt n'importe où puis revenez dans MFTH Planner : il sera capturé et classé automatiquement."
                            } else {
                                "Essayez un autre mot-clé ou changez le filtre de catégorie."
                            },
                            actionLabel = if (state.searchQuery.isBlank()) "Capturer maintenant" else "Effacer la recherche",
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
                                    title = cat.labelFr,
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
                                title = "Épinglés",
                                colorHex = 0xFF2B3A67L,
                                count = pinned.size,
                            )
                        }
                        items(pinned, key = { it.id }) { entry ->
                            RenderClipCard(entry)
                        }
                    }

                    val buckets = regular.groupBy { timeBucketLabel(it.lastCopiedAt) }
                    val bucketOrder = listOf("Aujourd'hui", "Hier", "Cette semaine", "Plus ancien")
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
                    scope.launch { snackbarHostState.showSnackbar("Aucun extrait à exporter.") }
                } else {
                    val shared = ClipboardHelper.shareText(context, "Export presse-papiers MFTH Planner", md)
                    if (!shared) {
                        ClipboardHelper.copyText(
                            context = context,
                            label = "Export presse-papiers",
                            text = md,
                            vibrate = state.prefs.vibrateOnCopy,
                            playSound = state.prefs.soundFeedbackEnabled,
                        )
                        scope.launch { snackbarHostState.showSnackbar("Markdown copié dans le presse-papiers.") }
                    }
                }
            },
            onExportJson = {
                if (state.entries.isEmpty()) {
                    scope.launch { snackbarHostState.showSnackbar("Aucun extrait à exporter.") }
                } else {
                    val jsonOut = viewModel.exportEntriesJson(state.entries)
                    ClipboardHelper.copyText(
                        context = context,
                        label = "Export JSON presse-papiers",
                        text = jsonOut,
                        vibrate = state.prefs.vibrateOnCopy,
                        playSound = state.prefs.soundFeedbackEnabled,
                    )
                    scope.launch { snackbarHostState.showSnackbar("${state.entries.size} extrait(s) copiés en JSON.") }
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
            title = if (ids.size == 1) "Changer de catégorie" else "Classer ${ids.size} éléments",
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
            title = "Supprimer cet extrait ?",
            message = "« ${entry.title} » sera retiré de l'historique du presse-papiers (annulation possible).",
            onConfirm = {
                viewModel.deleteEntry(entry.id, emitStatus = false)
                entryToDelete = null
                triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "Extrait supprimé.",
                        actionLabel = "Annuler",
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
            title = "Supprimer ${state.selectedIds.size} élément(s) ?",
            message = "Ces extraits seront retirés de l'historique (annulation possible).",
            onConfirm = {
                showBulkDeleteConfirm = false
                viewModel.deleteSelected(emitStatus = false) { snapshot ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = "${snapshot.size} élément(s) supprimé(s).",
                            actionLabel = if (snapshot.isNotEmpty()) "Annuler" else null,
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
            title = "Vider l'historique non épinglé ?",
            message = "Tous les éléments non épinglés et non favoris seront supprimés. Vos épinglés et favoris seront conservés.",
            confirmLabel = "Vider",
            onConfirm = {
                showClearUnpinnedConfirm = false
                viewModel.clearUnpinned(emitStatus = false) { snapshot ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = "${snapshot.size} extrait(s) non épinglé(s) effacé(s).",
                            actionLabel = if (snapshot.isNotEmpty()) "Annuler" else null,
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

private fun timeBucketLabel(timestamp: Long): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Aujourd'hui"
        sameYear && dayDiff == 1 -> "Hier"
        sameYear && dayDiff in 2..7 -> "Cette semaine"
        else -> "Plus ancien"
    }
}
