package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.SeedData
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.PromptPreset
import com.example.data.model.PromptPresetCategory
import com.example.data.model.TemplateSectionDef
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.ClipboardHelper
import com.example.util.SoundFeedbackHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TemplatesScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val json = remember { Json { ignoreUnknownKeys = true } }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Modèles de projet, 1 = Bibliothèque de presets
    var query by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<PromptPresetCategory?>(null) }

    var editingTpl by remember { mutableStateOf<ProjectTemplateEntity?>(null) }
    var showCreateTpl by remember { mutableStateOf(false) }
    var pendingDeleteTpl by remember { mutableStateOf<ProjectTemplateEntity?>(null) }

    var editingPreset by remember { mutableStateOf<PromptPreset?>(null) }
    var showCreatePreset by remember { mutableStateOf(false) }
    var pendingDeletePreset by remember { mutableStateOf<PromptPreset?>(null) }
    var showImportPresetsDialog by remember { mutableStateOf(false) }
    var importPresetsInput by remember { mutableStateOf("") }
    var showImportTemplatesDialog by remember { mutableStateOf(false) }
    var importTemplatesInput by remember { mutableStateOf("") }

    fun triggerFeedback(kind: SoundFeedbackHelper.SoundKind = SoundFeedbackHelper.SoundKind.TAP) {
        if (state.prefs.vibrateOnCopy) ClipboardHelper.vibrateLight(context)
        SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, kind)
    }

    val exportTemplatesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = viewModel.exportTemplatesJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(raw.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            if (ok) triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
            snackbarHostState.showSnackbar(if (ok) "Modèles exportés en JSON." else "Erreur d'écriture.")
        }
    }

    val importTemplatesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!raw.isNullOrBlank()) {
                viewModel.importTemplatesJson(raw) { msg ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            } else {
                snackbarHostState.showSnackbar("Fichier illisible.")
            }
        }
    }

    val exportPresetsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = viewModel.exportPromptPresetsJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(raw.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            if (ok) triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
            snackbarHostState.showSnackbar(if (ok) "Bibliothèque de presets exportée." else "Erreur d'écriture.")
        }
    }

    val importPresetsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!raw.isNullOrBlank()) {
                viewModel.importPromptPresetsJson(raw) { msg ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            } else {
                snackbarHostState.showSnackbar("Fichier illisible.")
            }
        }
    }

    val filteredTemplates = remember(state.templates, query, onlyFavorites, state.prefs.favoriteTemplateIds) {
        val q = query.trim().lowercase()
        val favs = state.prefs.favoriteTemplateIds
        state.templates
            .filter { tpl ->
                val matchQ = q.isEmpty() || tpl.name.lowercase().contains(q) || tpl.description.lowercase().contains(q)
                val matchFav = !onlyFavorites || tpl.id in favs
                matchQ && matchFav
            }
            .sortedByDescending { it.id in favs }
    }

    val allPresets = remember(state.prefs.userPromptPresets) {
        SeedData.defaultPromptPresets + state.prefs.userPromptPresets
    }
    val filteredPresets = remember(allPresets, query, onlyFavorites, selectedCategory, state.prefs.favoritePromptPresetIds) {
        val q = query.trim().lowercase()
        val favs = state.prefs.favoritePromptPresetIds
        allPresets
            .filter { pre ->
                val matchQ = q.isEmpty() ||
                    pre.title.lowercase().contains(q) ||
                    pre.description.lowercase().contains(q) ||
                    pre.content.lowercase().contains(q)
                val matchCat = selectedCategory == null || pre.category == selectedCategory
                val matchFav = !onlyFavorites || pre.id in favs
                matchQ && matchCat && matchFav
            }
            .sortedByDescending { it.id in favs }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("templates_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = {
                    Text(
                        if (activeTab == 0) "Modèles (${filteredTemplates.size})"
                        else "Bibliothèque (${filteredPresets.size})"
                    )
                },
                actions = {
                    if (activeTab == 0) {
                        IconButton(
                            onClick = { exportTemplatesLauncher.launch("mfth-modeles.json") },
                            modifier = Modifier.testTag("templates_export_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = "Exporter modèles JSON")
                        }
                        IconButton(
                            onClick = {
                                importTemplatesInput = ClipboardHelper.readText(context).orEmpty()
                                showImportTemplatesDialog = true
                            },
                            modifier = Modifier.testTag("templates_import_button"),
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = "Importer modèles JSON")
                        }
                    } else {
                        IconButton(
                            onClick = { exportPresetsLauncher.launch("mfth-presets.json") },
                            modifier = Modifier.testTag("presets_export_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = "Exporter presets")
                        }
                        IconButton(
                            onClick = {
                                importPresetsInput = ClipboardHelper.readText(context).orEmpty()
                                showImportPresetsDialog = true
                            },
                            modifier = Modifier.testTag("presets_import_button"),
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = "Importer presets")
                        }
                    }
                    IconButton(
                        onClick = {
                            if (activeTab == 0) { editingTpl = null; showCreateTpl = true }
                            else { editingPreset = null; showCreatePreset = true }
                        },
                        modifier = Modifier.testTag("templates_add_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Ajouter")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Modèles (${state.templates.size})") },
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Presets (${allPresets.size})") },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (activeTab == 0) "Rechercher un modèle…" else "Rechercher un preset ou prompt…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("templates_search_input"),
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = onlyFavorites,
                            onClick = { onlyFavorites = !onlyFavorites },
                            leadingIcon = {
                                Icon(
                                    if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Favoris") },
                        )
                    }
                    if (activeTab == 1) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("Toutes") },
                            )
                        }
                        items(PromptPresetCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.labelFr) },
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    if (activeTab == 0) {
                        items(filteredTemplates, key = { it.id }) { tpl ->
                            val isFav = tpl.id in state.prefs.favoriteTemplateIds
                            val sections = remember(tpl.sectionsJson) {
                                runCatching { json.decodeFromString<List<TemplateSectionDef>>(tpl.sectionsJson) }.getOrDefault(emptyList())
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (isFav) 1.dp else 0.5.dp,
                                    if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                                ),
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
                                    IconButton(onClick = {
                                        triggerFeedback(SoundFeedbackHelper.SoundKind.TAP)
                                        viewModel.toggleFavoriteTemplate(tpl.id)
                                    }) {
                                        Icon(
                                            if (isFav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                            contentDescription = if (isFav) "Retirer des favoris" else "Ajouter aux favoris",
                                            tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = {
                                        triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                        viewModel.duplicateTemplate(tpl)
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Dupliquer en modèle perso")
                                    }
                                    IconButton(onClick = { editingTpl = tpl }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Modifier")
                                    }
                                    if (!tpl.isBuiltIn) {
                                        IconButton(onClick = { pendingDeleteTpl = tpl }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredPresets, key = { it.id }) { preset ->
                            val isFav = preset.id in state.prefs.favoritePromptPresetIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (isFav) 1.dp else 0.5.dp,
                                    if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ClipboardHelper.copyText(
                                            context = context,
                                            label = preset.title,
                                            text = preset.content,
                                            vibrate = state.prefs.vibrateOnCopy,
                                            playSound = state.prefs.soundFeedbackEnabled,
                                        )
                                        scope.launch { snackbarHostState.showSnackbar("Preset « ${preset.title} » copié.") }
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(preset.title, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "${preset.category.labelFr} · ${if (preset.isBuiltIn) "Intégré" else "Perso"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(onClick = {
                                            triggerFeedback(SoundFeedbackHelper.SoundKind.TAP)
                                            viewModel.toggleFavoritePromptPreset(preset.id)
                                        }) {
                                            Icon(
                                                if (isFav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                                contentDescription = if (isFav) "Retirer des favoris" else "Favori",
                                                tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = {
                                            ClipboardHelper.copyText(
                                                context = context,
                                                label = preset.title,
                                                text = preset.content,
                                                vibrate = state.prefs.vibrateOnCopy,
                                                playSound = state.prefs.soundFeedbackEnabled,
                                            )
                                            scope.launch { snackbarHostState.showSnackbar("Preset copié.") }
                                        }) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier le preset")
                                        }
                                        IconButton(onClick = {
                                            if (preset.isBuiltIn) {
                                                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                                viewModel.duplicatePromptPreset(preset)
                                                scope.launch { snackbarHostState.showSnackbar("Preset dupliqué en copie modifiable.") }
                                            } else {
                                                editingPreset = preset
                                            }
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Modifier ou dupliquer")
                                        }
                                        if (!preset.isBuiltIn) {
                                            IconButton(onClick = { pendingDeletePreset = preset }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                    if (preset.description.isNotBlank()) {
                                        Text(
                                            preset.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        preset.content,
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
        }
    }

    if (showCreateTpl || editingTpl != null) {
        val current = editingTpl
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
            onDismissRequest = { editingTpl = null; showCreateTpl = false },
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
                        editingTpl = null
                        showCreateTpl = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editingTpl = null; showCreateTpl = false }) { Text("Annuler") } },
        )
    }

    if (showCreatePreset || editingPreset != null) {
        val current = editingPreset
        var title by remember(current?.id) { mutableStateOf(current?.title.orEmpty()) }
        var desc by remember(current?.id) { mutableStateOf(current?.description.orEmpty()) }
        var content by remember(current?.id) { mutableStateOf(current?.content.orEmpty()) }
        var category by remember(current?.id) { mutableStateOf(current?.category ?: PromptPresetCategory.WRITING) }

        AlertDialog(
            onDismissRequest = { editingPreset = null; showCreatePreset = false },
            title = { Text(if (current == null) "Nouveau preset" else "Modifier le preset") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nom du preset") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Courte description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Catégorie", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PromptPresetCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.labelFr) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Contenu du prompt / modèle") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.savePromptPreset(current?.id, title, desc, content, category)
                        editingPreset = null
                        showCreatePreset = false
                    },
                    enabled = title.isNotBlank() && content.isNotBlank(),
                ) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editingPreset = null; showCreatePreset = false }) { Text("Annuler") } },
        )
    }

    if (showImportPresetsDialog) {
        AlertDialog(
            onDismissRequest = { showImportPresetsDialog = false },
            title = { Text("Importer des presets (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        showImportPresetsDialog = false
                        importPresetsLauncher.launch(arrayOf("application/json", "text/*"))
                    }) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Choisir un fichier .json")
                    }
                    OutlinedTextField(
                        value = importPresetsInput,
                        onValueChange = { importPresetsInput = it },
                        label = { Text("Ou coller le JSON ici") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importPromptPresetsJson(importPresetsInput) { msg ->
                            showImportPresetsDialog = false
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    enabled = importPresetsInput.isNotBlank(),
                ) { Text("Fusionner") }
            },
            dismissButton = { TextButton(onClick = { showImportPresetsDialog = false }) { Text("Annuler") } },
        )
    }

    if (showImportTemplatesDialog) {
        AlertDialog(
            onDismissRequest = { showImportTemplatesDialog = false },
            title = { Text("Importer des modèles (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        showImportTemplatesDialog = false
                        importTemplatesLauncher.launch(arrayOf("application/json", "text/*"))
                    }) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Choisir un fichier .json")
                    }
                    OutlinedTextField(
                        value = importTemplatesInput,
                        onValueChange = { importTemplatesInput = it },
                        label = { Text("Ou coller le JSON ici") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importTemplatesJson(importTemplatesInput) { msg ->
                            showImportTemplatesDialog = false
                            triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    enabled = importTemplatesInput.isNotBlank(),
                ) { Text("Fusionner") }
            },
            dismissButton = { TextButton(onClick = { showImportTemplatesDialog = false }) { Text("Annuler") } },
        )
    }

    pendingDeleteTpl?.let { tpl ->
        ConfirmDangerDialog(
            title = "Supprimer ce modèle ?",
            message = "Le modèle « ${tpl.name} » sera supprimé. Les projets déjà créés avec ne seront pas affectés.",
            confirmLabel = "Supprimer",
            onConfirm = {
                viewModel.deleteTemplate(tpl.id)
                pendingDeleteTpl = null
            },
            onDismiss = { pendingDeleteTpl = null },
        )
    }

    pendingDeletePreset?.let { pre ->
        ConfirmDangerDialog(
            title = "Supprimer ce preset ?",
            message = "Le preset « ${pre.title} » sera supprimé.",
            confirmLabel = "Supprimer",
            onConfirm = {
                viewModel.deletePromptPreset(pre.id)
                pendingDeletePreset = null
            },
            onDismiss = { pendingDeletePreset = null },
        )
    }
}
