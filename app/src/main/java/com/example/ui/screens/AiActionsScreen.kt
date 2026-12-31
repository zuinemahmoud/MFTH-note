package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.SeedDataLocalized.localizedInstruction
import com.example.data.i18n.SeedDataLocalized.localizedName
import com.example.data.i18n.label
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.ClipboardHelper
import com.example.util.SoundFeedbackHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiActionsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current

    var editing by remember { mutableStateOf<AiActionEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AiActionEntity?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var selectedSlotFilter by remember { mutableStateOf<AiActionSlot?>(null) }
    var onlyFavorites by remember { mutableStateOf(false) }

    fun triggerFeedback(kind: SoundFeedbackHelper.SoundKind = SoundFeedbackHelper.SoundKind.TAP) {
        if (state.prefs.vibrateOnCopy) ClipboardHelper.vibrateLight(context)
        SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, kind)
    }

    val exportActionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = viewModel.exportActionsJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(raw.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            if (ok) triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
            snackbarHostState.showSnackbar(
                if (ok) CompanionCopy.t(lang, "Actions IA exportées.", "AI actions exported.", "تم تصدير إجراءات الذكاء.")
                else CompanionCopy.t(lang, "Erreur d'écriture.", "Write error.", "خطأ في الكتابة.")
            )
        }
    }

    val importActionsLauncher = rememberLauncherForActivityResult(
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
                viewModel.importActionsJson(raw) { msg ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            } else {
                snackbarHostState.showSnackbar(
                    CompanionCopy.t(lang, "Fichier illisible.", "Unreadable file.", "ملف غير قابل للقراءة.")
                )
            }
        }
    }

    val filtered = remember(state.actions, query, selectedSlotFilter, onlyFavorites, state.prefs.favoriteActionIds, lang) {
        val q = query.trim().lowercase()
        val favs = state.prefs.favoriteActionIds
        state.actions
            .filter { act ->
                val locName = act.localizedName(lang).lowercase()
                val locInst = act.localizedInstruction(lang).lowercase()
                val matchQuery = q.isEmpty() ||
                    locName.contains(q) || locInst.contains(q) ||
                    act.name.lowercase().contains(q) ||
                    act.instruction.lowercase().contains(q)
                val matchSlot = selectedSlotFilter == null || act.preferredSlot == selectedSlotFilter?.key
                val matchFav = !onlyFavorites || act.id in favs
                matchQuery && matchSlot && matchFav
            }
            .sortedByDescending { it.id in favs }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ai_actions_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = { Text("${s.providers.aiActionsTitle} (${filtered.size}/${state.actions.size})") },
                actions = {
                    IconButton(
                        onClick = { exportActionsLauncher.launch("mfth-actions-ia.json") },
                        modifier = Modifier.testTag("ai_actions_export_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = s.common.exportLabel)
                    }
                    IconButton(
                        onClick = {
                            importInput = ClipboardHelper.readText(context).orEmpty()
                            showImportDialog = true
                        },
                        modifier = Modifier.testTag("ai_actions_import_button"),
                    ) {
                        Icon(Icons.Outlined.Upload, contentDescription = s.common.importLabel)
                    }
                    IconButton(
                        onClick = { editing = null; showDialog = true },
                        modifier = Modifier.testTag("ai_actions_add_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = s.providers.newActionBtn)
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
                placeholder = { Text(CompanionCopy.t(lang, "Rechercher une action IA…", "Search an AI action…", "ابحث عن إجراء ذكاء…")) },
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
                modifier = Modifier.fillMaxWidth().testTag("ai_actions_search_input"),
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
                item {
                    FilterChip(
                        selected = selectedSlotFilter == null,
                        onClick = { selectedSlotFilter = null },
                        label = { Text(s.common.all) },
                    )
                }
                items(AiActionSlot.entries) { slot ->
                    FilterChip(
                        selected = selectedSlotFilter == slot,
                        onClick = { selectedSlotFilter = if (selectedSlotFilter == slot) null else slot },
                        label = { Text(slot.label(lang).substringBefore(" (")) },
                    )
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(filtered, key = { it.id }) { act ->
                    val slotLabel = AiActionSlot.entries.firstOrNull { it.key == act.preferredSlot }?.label(lang)
                        ?: AiActionSlot.DEFAULT.label(lang)
                    val isFav = act.id in state.prefs.favoriteActionIds
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isFav) 1.dp else 0.5.dp,
                            if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editing = act; showDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(act.localizedName(lang), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = act.localizedInstruction(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = (if (act.isBuiltIn) CompanionCopy.t(lang, "Intégrée", "Built-in", "مدمج") else s.common.custom) + " · $slotLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = {
                                triggerFeedback(SoundFeedbackHelper.SoundKind.TAP)
                                viewModel.toggleFavoriteAction(act.id)
                            }) {
                                Icon(
                                    if (isFav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = s.common.favorite,
                                    tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = {
                                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                viewModel.duplicateAction(act)
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = s.common.duplicate)
                            }
                            IconButton(onClick = { editing = act; showDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = s.common.edit)
                            }
                            if (!act.isBuiltIn) {
                                IconButton(onClick = { pendingDelete = act }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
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
            title = { Text(if (editing == null) s.providers.newActionBtn else s.common.edit) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (editing == null) {
                        Text(CompanionCopy.t(lang, "Modèles rapides", "Quick presets", "قوالب سريعة"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                Triple(
                                    CompanionCopy.t(lang, "Clarifier", "Clarify", "توضيح"),
                                    CompanionCopy.t(
                                        lang,
                                        "Réécris ce texte pour le rendre limpide, structuré avec des titres courts et sans perte d'information.",
                                        "Rewrite this text to make it crystal clear, structured with short headings and without losing any details.",
                                        "أعد صياغة هذا النص ليكون واضحاً ومهيكلاً بعناوين قصيرة دون فقدان أي معلومة.",
                                    ),
                                    AiActionSlot.DEFAULT,
                                ),
                                Triple(
                                    CompanionCopy.t(lang, "Checklist", "Checklist", "قائمة مهام"),
                                    CompanionCopy.t(
                                        lang,
                                        "Transforme ce contenu en liste de tâches concrètes et ordonnées, prêtes à exécuter.",
                                        "Turn this content into an ordered list of concrete, actionable tasks.",
                                        "حوّل هذا المحتوى إلى قائمة مهام عملية ومرتبة جاهزة للتنفيذ.",
                                    ),
                                    AiActionSlot.FAST,
                                ),
                                Triple(
                                    CompanionCopy.t(lang, "Risques", "Risks", "المخاطر"),
                                    CompanionCopy.t(
                                        lang,
                                        "Identifie les risques, angles morts et questions ouvertes à trancher dans ce texte.",
                                        "Identify risks, blind spots, and open questions to resolve in this text.",
                                        "حدد المخاطر والثغرات والأسئلة المفتوحة التي يجب حسمها في هذا النص.",
                                    ),
                                    AiActionSlot.ASSISTANT,
                                ),
                                Triple(
                                    CompanionCopy.t(lang, "En anglais", "Translate EN", "ترجمة للإنجليزية"),
                                    CompanionCopy.t(
                                        lang,
                                        "Traduis fidèlement ce texte en anglais naturel et précis sans perdre les termes techniques.",
                                        "Translate this text faithfully into natural, accurate English preserving technical terms.",
                                        "ترجم هذا النص بدقة إلى إنجليزية طبيعية مع الحفاظ على المصطلحات التقنية.",
                                    ),
                                    AiActionSlot.FAST,
                                ),
                                Triple(
                                    CompanionCopy.t(lang, "Brief 5 lignes", "5-line brief", "ملخص 5 أسطر"),
                                    CompanionCopy.t(
                                        lang,
                                        "Condense ce texte en un brief décisionnel de 5 lignes maximum avec la prochaine action.",
                                        "Condense this text into a 5-line executive brief ending with the next action.",
                                        "لخّص هذا النص في موجز تنفيذي من 5 أسطر كحد أقصى مع الخطوة التالية.",
                                    ),
                                    AiActionSlot.FAST,
                                ),
                                Triple(
                                    CompanionCopy.t(lang, "Plan d'étapes", "Action plan", "خطة خطوات"),
                                    CompanionCopy.t(
                                        lang,
                                        "Construis un plan d'exécution numéroté en 5 à 7 étapes concrètes avec critères de réussite.",
                                        "Build a numbered 5 to 7 step execution plan with clear success criteria.",
                                        "أنشئ خطة تنفيذ مرقمة من 5 إلى 7 خطوات عملية مع معايير النجاح.",
                                    ),
                                    AiActionSlot.DEFAULT,
                                ),
                            ).forEach { (pName, pInst, pSlot) ->
                                FilterChip(
                                    selected = name == pName,
                                    onClick = {
                                        name = pName
                                        instruction = pInst
                                        slot = pSlot
                                    },
                                    label = { Text(pName) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(CompanionCopy.t(lang, "Nom", "Name", "الاسم")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = instruction,
                        onValueChange = { instruction = it },
                        label = { Text(CompanionCopy.t(lang, "Instruction envoyée à l'IA", "Instruction sent to AI", "التعليمة المرسلة للذكاء")) },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(CompanionCopy.t(lang, "Type de modèle préféré", "Preferred model slot", "نوع النموذج المفضل"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiActionSlot.entries.forEach { slotItem ->
                            FilterChip(selected = slot == slotItem, onClick = { slot = slotItem }, label = { Text(slotItem.label(lang)) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAction(editing?.id, name, instruction, slot)
                        triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                        showDialog = false
                    },
                    enabled = name.isNotBlank() && instruction.isNotBlank(),
                ) { Text(s.common.save) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(s.common.cancel) } },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("${s.common.importLabel} (${s.providers.aiActionsTitle} JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        showImportDialog = false
                        importActionsLauncher.launch(arrayOf("application/json", "text/*"))
                    }) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(CompanionCopy.t(lang, "Choisir un fichier .json", "Choose a .json file", "اختر ملف .json"))
                    }
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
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
                        viewModel.importActionsJson(importInput) { msg ->
                            showImportDialog = false
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    enabled = importInput.isNotBlank(),
                ) { Text(s.settings.importMergeLabel) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text(s.common.cancel) } },
        )
    }

    pendingDelete?.let { act ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Supprimer cette action IA ?", "Delete this AI action?", "حذف إجراء الذكاء هذا؟"),
            message = CompanionCopy.t(
                lang,
                "L'action « ${act.name} » sera supprimée définitivement.",
                "Action \"${act.name}\" will be permanently deleted.",
                "سيُحذف الإجراء « ${act.name} » نهائياً.",
            ),
            confirmLabel = s.common.delete,
            onConfirm = {
                viewModel.deleteAction(act.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
