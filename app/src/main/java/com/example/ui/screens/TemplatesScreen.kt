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
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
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
import com.example.companion.CompanionCopy
import com.example.data.db.SeedData
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.SeedDataLocalized.localizedContent
import com.example.data.i18n.SeedDataLocalized.localizedDescription
import com.example.data.i18n.SeedDataLocalized.localizedName
import com.example.data.i18n.SeedDataLocalized.localizedTitle
import com.example.data.i18n.label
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
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current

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
            snackbarHostState.showSnackbar(
                if (ok) CompanionCopy.t(lang, "Modèles exportés en JSON.", "Templates exported as JSON.", "تم تصدير القوالب بصيغة JSON.")
                else CompanionCopy.t(lang, "Erreur d'écriture.", "Write error.", "خطأ في الكتابة.")
            )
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
                snackbarHostState.showSnackbar(CompanionCopy.t(lang, "Fichier illisible.", "Unreadable file.", "ملف غير قابل للقراءة."))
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
            snackbarHostState.showSnackbar(
                if (ok) CompanionCopy.t(lang, "Bibliothèque de presets exportée.", "Preset library exported.", "تم تصدير مكتبة الأوامر الجاهزة.")
                else CompanionCopy.t(lang, "Erreur d'écriture.", "Write error.", "خطأ في الكتابة.")
            )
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
                snackbarHostState.showSnackbar(CompanionCopy.t(lang, "Fichier illisible.", "Unreadable file.", "ملف غير قابل للقراءة."))
            }
        }
    }

    val filteredTemplates = remember(state.templates, query, onlyFavorites, state.prefs.favoriteTemplateIds, lang) {
        val q = query.trim().lowercase()
        val favs = state.prefs.favoriteTemplateIds
        state.templates
            .filter { tpl ->
                val locName = tpl.localizedName(lang).lowercase()
                val locDesc = tpl.localizedDescription(lang).lowercase()
                val matchQ = q.isEmpty() ||
                    locName.contains(q) || locDesc.contains(q) ||
                    tpl.name.lowercase().contains(q) || tpl.description.lowercase().contains(q)
                val matchFav = !onlyFavorites || tpl.id in favs
                matchQ && matchFav
            }
            .sortedByDescending { it.id in favs }
    }

    val allPresets = remember(state.prefs.userPromptPresets) {
        SeedData.defaultPromptPresets + state.prefs.userPromptPresets
    }
    val filteredPresets = remember(allPresets, query, onlyFavorites, selectedCategory, state.prefs.favoritePromptPresetIds, lang) {
        val q = query.trim().lowercase()
        val favs = state.prefs.favoritePromptPresetIds
        allPresets
            .filter { pre ->
                val locTitle = pre.localizedTitle(lang).lowercase()
                val locDesc = pre.localizedDescription(lang).lowercase()
                val locContent = pre.localizedContent(lang).lowercase()
                val matchQ = q.isEmpty() ||
                    locTitle.contains(q) || locDesc.contains(q) || locContent.contains(q) ||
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
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = {
                    Text(
                        if (activeTab == 0) "${s.providers.templatesTitle} (${filteredTemplates.size})"
                        else "${s.providers.presetsTitle} (${filteredPresets.size})"
                    )
                },
                actions = {
                    if (activeTab == 0) {
                        IconButton(
                            onClick = { exportTemplatesLauncher.launch("mfth-modeles.json") },
                            modifier = Modifier.testTag("templates_export_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = s.common.exportLabel)
                        }
                        IconButton(
                            onClick = {
                                importTemplatesInput = ClipboardHelper.readText(context).orEmpty()
                                showImportTemplatesDialog = true
                            },
                            modifier = Modifier.testTag("templates_import_button"),
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = s.common.importLabel)
                        }
                    } else {
                        IconButton(
                            onClick = { exportPresetsLauncher.launch("mfth-presets.json") },
                            modifier = Modifier.testTag("presets_export_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = s.common.exportLabel)
                        }
                        IconButton(
                            onClick = {
                                importPresetsInput = ClipboardHelper.readText(context).orEmpty()
                                showImportPresetsDialog = true
                            },
                            modifier = Modifier.testTag("presets_import_button"),
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = s.common.importLabel)
                        }
                    }
                    IconButton(
                        onClick = {
                            if (activeTab == 0) { editingTpl = null; showCreateTpl = true }
                            else { editingPreset = null; showCreatePreset = true }
                        },
                        modifier = Modifier.testTag("templates_add_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = s.common.add)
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
                    text = { Text("${s.providers.templatesTitle} (${state.templates.size})") },
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("${s.providers.presetsTitle} (${allPresets.size})") },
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
                    placeholder = {
                        Text(
                            if (activeTab == 0) CompanionCopy.t(lang, "Rechercher un modèle…", "Search a template…", "ابحث عن قالب…")
                            else CompanionCopy.t(lang, "Rechercher un preset ou prompt…", "Search a preset or prompt…", "ابحث عن قالب أمر…")
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = s.common.clear)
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
                            label = { Text(s.common.favorites) },
                        )
                    }
                    if (activeTab == 1) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text(s.common.all) },
                            )
                        }
                        items(PromptPresetCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.label(lang)) },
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
                                        Text(tpl.localizedName(lang), style = MaterialTheme.typography.titleSmall)
                                        val locDesc = tpl.localizedDescription(lang)
                                        if (locDesc.isNotBlank()) {
                                            Text(locDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                            contentDescription = s.common.favorite,
                                            tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = {
                                        triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                        viewModel.duplicateTemplate(tpl)
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = s.common.duplicate)
                                    }
                                    IconButton(onClick = { editingTpl = tpl }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = s.common.edit)
                                    }
                                    if (!tpl.isBuiltIn) {
                                        IconButton(onClick = { pendingDeleteTpl = tpl }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredPresets, key = { it.id }) { preset ->
                            val isFav = preset.id in state.prefs.favoritePromptPresetIds
                            val displayTitle = preset.localizedTitle(lang)
                            val displayDesc = preset.localizedDescription(lang)
                            val displayContent = preset.localizedContent(lang)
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
                                            label = displayTitle,
                                            text = displayContent,
                                            vibrate = state.prefs.vibrateOnCopy,
                                            playSound = state.prefs.soundFeedbackEnabled,
                                        )
                                        scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(displayTitle, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "${preset.category.label(lang)} · ${if (preset.isBuiltIn) CompanionCopy.t(lang, "Intégré", "Built-in", "مدمج") else s.common.custom}",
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
                                                contentDescription = s.common.favorite,
                                                tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = {
                                            viewModel.sendPresetToActiveProject(displayTitle, displayContent) { ok, msg ->
                                                if (ok) triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        }) {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.NoteAdd,
                                                contentDescription = CompanionCopy.t(lang, "Envoyer au projet actif", "Send to active project", "إرسال إلى المشروع النشط"),
                                                tint = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                        IconButton(onClick = {
                                            ClipboardHelper.copyText(
                                                context = context,
                                                label = displayTitle,
                                                text = displayContent,
                                                vibrate = state.prefs.vibrateOnCopy,
                                                playSound = state.prefs.soundFeedbackEnabled,
                                            )
                                            scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
                                        }) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = s.common.copy)
                                        }
                                        IconButton(onClick = {
                                            if (preset.isBuiltIn) {
                                                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                                viewModel.duplicatePromptPreset(preset.copy(title = displayTitle, description = displayDesc, content = displayContent))
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        CompanionCopy.t(lang, "Preset dupliqué en copie modifiable.", "Preset duplicated as editable copy.", "تم نسخ القالب إلى نسخة قابلة للتعديل.")
                                                    )
                                                }
                                            } else {
                                                editingPreset = preset
                                            }
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = s.common.edit)
                                        }
                                        if (!preset.isBuiltIn) {
                                            IconButton(onClick = { pendingDeletePreset = preset }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                    if (displayDesc.isNotBlank()) {
                                        Text(
                                            displayDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        displayContent,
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
        val defaultSections = CompanionCopy.t(
            lang,
            "Boîte de réception\nIdées\nÀ faire\nPrompts finaux",
            "Inbox\nIdeas\nTo do\nFinal prompts",
            "صندوق الوارد\nالأفكار\nالمهام\nالأوامر النهائية",
        )
        val initialSections = remember(current?.id, current?.sectionsJson, lang) {
            if (current == null) defaultSections
            else runCatching { json.decodeFromString<List<TemplateSectionDef>>(current.sectionsJson) }
                .getOrDefault(emptyList())
                .joinToString("\n") { it.name }
        }
        var name by remember(current?.id) { mutableStateOf(current?.name.orEmpty()) }
        var desc by remember(current?.id) { mutableStateOf(current?.description.orEmpty()) }
        var sectionsText by remember(current?.id) { mutableStateOf(initialSections) }

        AlertDialog(
            onDismissRequest = { editingTpl = null; showCreateTpl = false },
            title = { Text(if (current == null) s.providers.newTemplateBtn else s.common.edit) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(CompanionCopy.t(lang, "Nom", "Name", "الاسم")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(CompanionCopy.t(lang, "Description", "Description", "الوصف")) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = sectionsText,
                        onValueChange = { sectionsText = it },
                        label = { Text(CompanionCopy.t(lang, "Rubriques (une par ligne)", "Sections (one per line)", "الأقسام (قسم في كل سطر)")) },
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
                ) { Text(s.common.save) }
            },
            dismissButton = { TextButton(onClick = { editingTpl = null; showCreateTpl = false }) { Text(s.common.cancel) } },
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
            title = { Text(if (current == null) s.providers.newPresetBtn else s.common.edit) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(CompanionCopy.t(lang, "Nom du preset", "Preset name", "اسم القالب")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(CompanionCopy.t(lang, "Courte description", "Short description", "وصف قصير")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(s.clipboard.categoryLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PromptPresetCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label(lang)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(CompanionCopy.t(lang, "Contenu du prompt / modèle", "Prompt / template content", "محتوى الأمر / القالب")) },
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
                ) { Text(s.common.save) }
            },
            dismissButton = { TextButton(onClick = { editingPreset = null; showCreatePreset = false }) { Text(s.common.cancel) } },
        )
    }

    if (showImportPresetsDialog) {
        AlertDialog(
            onDismissRequest = { showImportPresetsDialog = false },
            title = { Text("${s.common.importLabel} (${s.providers.presetsTitle} JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        showImportPresetsDialog = false
                        importPresetsLauncher.launch(arrayOf("application/json", "text/*"))
                    }) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(CompanionCopy.t(lang, "Choisir un fichier .json", "Choose a .json file", "اختر ملف .json"))
                    }
                    OutlinedTextField(
                        value = importPresetsInput,
                        onValueChange = { importPresetsInput = it },
                        label = { Text(CompanionCopy.t(lang, "Ou coller le JSON ici", "Or paste JSON here", "أو الصق JSON هنا")) },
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
                ) { Text(s.settings.importMergeLabel) }
            },
            dismissButton = { TextButton(onClick = { showImportPresetsDialog = false }) { Text(s.common.cancel) } },
        )
    }

    if (showImportTemplatesDialog) {
        AlertDialog(
            onDismissRequest = { showImportTemplatesDialog = false },
            title = { Text("${s.common.importLabel} (${s.providers.templatesTitle} JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        showImportTemplatesDialog = false
                        importTemplatesLauncher.launch(arrayOf("application/json", "text/*"))
                    }) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(CompanionCopy.t(lang, "Choisir un fichier .json", "Choose a .json file", "اختر ملف .json"))
                    }
                    OutlinedTextField(
                        value = importTemplatesInput,
                        onValueChange = { importTemplatesInput = it },
                        label = { Text(CompanionCopy.t(lang, "Ou coller le JSON ici", "Or paste JSON here", "أو الصق JSON هنا")) },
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
                ) { Text(s.settings.importMergeLabel) }
            },
            dismissButton = { TextButton(onClick = { showImportTemplatesDialog = false }) { Text(s.common.cancel) } },
        )
    }

    pendingDeleteTpl?.let { tpl ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Supprimer ce modèle ?", "Delete this template?", "حذف هذا القالب؟"),
            message = CompanionCopy.t(
                lang,
                "Le modèle « ${tpl.name} » sera supprimé. Les projets déjà créés avec ne seront pas affectés.",
                "Template \"${tpl.name}\" will be deleted. Existing projects using it will not be affected.",
                "سيُحذف القالب « ${tpl.name} ». المشاريع الحالية لن تتأثر.",
            ),
            confirmLabel = s.common.delete,
            onConfirm = {
                viewModel.deleteTemplate(tpl.id)
                pendingDeleteTpl = null
            },
            onDismiss = { pendingDeleteTpl = null },
        )
    }

    pendingDeletePreset?.let { pre ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Supprimer ce preset ?", "Delete this preset?", "حذف قالب الأمر هذا؟"),
            message = CompanionCopy.t(
                lang,
                "Le preset « ${pre.title} » sera supprimé.",
                "Preset \"${pre.title}\" will be deleted.",
                "سيُحذف القالب « ${pre.title} ».",
            ),
            confirmLabel = s.common.delete,
            onConfirm = {
                viewModel.deletePromptPreset(pre.id)
                pendingDeletePreset = null
            },
            onDismiss = { pendingDeletePreset = null },
        )
    }
}
