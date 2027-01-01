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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.companion.CompanionCopy
import com.example.data.ai.AiClient
import com.example.data.ai.UrlUtils
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.i18n.subtitle
import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.AiRoutingMode
import com.example.data.model.ProviderPresets
import com.example.data.model.ProviderType
import com.example.data.model.SmallModelPresets
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrivateLmAutoConnectCard
import com.example.ui.theme.MfthThemeTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProvidersScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current

    var showProviderDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<AiProviderEntity?>(null) }
    var initialPresetName by remember { mutableStateOf<String?>(null) }
    var initialPresetUrl by remember { mutableStateOf<String?>(null) }
    var initialPresetType by remember { mutableStateOf(ProviderType.OPENAI_COMPATIBLE) }
    var providerToDelete by remember { mutableStateOf<AiProviderEntity?>(null) }
    var modelToDelete by remember { mutableStateOf<AiModelEntity?>(null) }
    var manualModelFor by remember { mutableStateOf<AiProviderEntity?>(null) }
    var modelSearch by remember { mutableStateOf("") }
    var localHostInput by remember { mutableStateOf("127.0.0.1") }
    var localPortInput by remember { mutableStateOf("") }
    var showSystemPromptsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.connectPrivateLm(force = false)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("providers_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = { Text(s.providers.title) },
                actions = {
                    IconButton(
                        onClick = {
                            editingProvider = null
                            initialPresetName = null
                            initialPresetUrl = null
                            initialPresetType = ProviderType.OPENAI_COMPATIBLE
                            showProviderDialog = true
                        },
                        modifier = Modifier.testTag("add_provider_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = s.providers.addProviderBtn)
                    }
                },
            )
        },
    ) { padding ->
        val providerMap = state.providers.associateBy { it.id }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                if (!state.isOnline) {
                    com.example.ui.components.OfflineBanner(modifier = Modifier.padding(bottom = 8.dp))
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Vos clés API sont chiffrées via Android Keystore (AES-GCM), masquées à l'écran et exclues de tout export ou sauvegarde.",
                                "Your API keys are encrypted via Android Keystore (AES-GCM), masked on screen, and excluded from all exports and backups.",
                                "مفاتيح API الخاصة بك مشفرة عبر Android Keystore (AES-GCM)، ومخفية على الشاشة ومستثناة من أي تصدير أو نسخ احتياطي.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // Ajout rapide : API Gemini & API personnalisée avec découverte auto des modèles
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Connexion API rapide (découverte auto des modèles)",
                                "Quick API setup (auto model discovery)",
                                "إعداد سريع لـ API (اكتشاف تلقائي للنماذج)",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    editingProvider = null
                                    initialPresetName = "Gemini (OpenAI)"
                                    initialPresetUrl = "https://generativelanguage.googleapis.com/v1beta/openai"
                                    initialPresetType = ProviderType.OPENAI_COMPATIBLE
                                    showProviderDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_gemini_button"),
                            ) {
                                Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    CompanionCopy.t(lang, "API Gemini", "Gemini API", "Gemini API"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    editingProvider = null
                                    initialPresetName = ""
                                    initialPresetUrl = ""
                                    initialPresetType = ProviderType.OPENAI_COMPATIBLE
                                    showProviderDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_custom_api_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    CompanionCopy.t(lang, "API perso", "Custom API", "API مخصص"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Saisis simplement ton URL (ex: Gemini, OpenRouter, Ollama, LM Studio…) et ta clé : la liste des modèles est récupérée automatiquement.",
                                "Just enter your URL (Gemini, OpenRouter, Ollama, LM Studio…) and key: available models are discovered automatically.",
                                "أدخل الرابط (Gemini أو OpenRouter أو Ollama أو خادمك) والمفتاح فقط وسيتم جلب قائمة النماذج تلقائياً.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Sélecteur Mode A (API perso) / Mode B (Modèles locaux) + Bascule automatique
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.providers.routingTitle, style = MaterialTheme.typography.titleSmall)
                            TextButton(
                                onClick = { showSystemPromptsDialog = true },
                                modifier = Modifier.testTag("system_prompts_button"),
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.providers.customPromptsTitle.substringBefore(" "))
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AiRoutingMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.prefs.aiRoutingMode == mode,
                                    onClick = { viewModel.setAiRoutingMode(mode) },
                                    label = { Text(mode.label(lang)) },
                                    modifier = Modifier.testTag("routing_mode_${mode.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            text = state.prefs.aiRoutingMode.subtitle(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.providers.size > 1) {
                            HorizontalDivider()
                            Text(
                                CompanionCopy.t(lang, "Profil actif en un geste", "One-tap active profile", "الملف النشط بلمسة واحدة"),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            val allEnabled = state.providers.all { it.isEnabled }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = allEnabled,
                                    onClick = { viewModel.activateSingleProvider(null) },
                                    label = { Text(CompanionCopy.t(lang, "Tous (secours auto)", "All (auto fallback)", "الكل (تبديل تلقائي)")) },
                                )
                                state.providers.forEach { p ->
                                    val isSolo = p.isEnabled && !allEnabled && state.providers.count { it.isEnabled } == 1
                                    val tag = if (UrlUtils.isLocalEndpoint(p.baseUrl)) "B" else "A"
                                    FilterChip(
                                        selected = isSolo,
                                        onClick = { viewModel.activateSingleProvider(p.id) },
                                        label = { Text("${p.name} ($tag)") },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Connexion automatique à PrivateLM (API locale OpenAI-compatible)
            item {
                PrivateLmAutoConnectCard(
                    autoConnectEnabled = state.prefs.privateLmAutoConnect,
                    savedHost = state.prefs.privateLmHost,
                    savedPort = state.prefs.privateLmPort,
                    status = state.privateLmStatus,
                    onAutoConnectChange = viewModel::setPrivateLmAutoConnect,
                    onConnectNow = { host, portText, apiKey ->
                        viewModel.connectPrivateLm(
                            force = true,
                            hostOverride = host,
                            portTextOverride = portText,
                            apiKeyOverride = apiKey,
                        )
                    },
                )
            }

            // Mode B : Détection automatique des serveurs locaux sur le téléphone / LAN
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    CompanionCopy.t(lang, "Mode B — Détection de serveurs locaux", "Mode B — Local server scanner", "الوضع B — فحص الخوادم المحلية"),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    CompanionCopy.t(
                                        lang,
                                        "Détecte Ollama (11434), LM Studio (1234), llama.cpp (8080), vLLM (8000) ou un port dédié.",
                                        "Detects Ollama (11434), LM Studio (1234), llama.cpp (8080), vLLM (8000), or a custom port.",
                                        "يكتشف Ollama (11434) وLM Studio (1234) وllama.cpp (8080) وvLLM (8000) أو منفذاً مخصصاً.",
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = localHostInput,
                                onValueChange = { localHostInput = it },
                                label = { Text(s.providers.privateLmHostHint) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("local_host_input"),
                            )
                            OutlinedTextField(
                                value = localPortInput,
                                onValueChange = { localPortInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                label = { Text(s.providers.privateLmPortHint) },
                                placeholder = { Text("auto") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("local_port_input"),
                            )
                        }
                        Button(
                            onClick = { viewModel.scanLocalServers(localHostInput, localPortInput) },
                            enabled = !state.isScanningLocal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scan_local_servers_button"),
                        ) {
                            if (state.isScanningLocal) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(CompanionCopy.t(lang, "Analyse des ports locaux…", "Scanning local ports…", "جارٍ فحص المنافذ المحلية…"))
                            } else {
                                Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.providers.scanLocalBtn)
                            }
                        }
                        if (state.localServers.isNotEmpty()) {
                            HorizontalDivider()
                            val running = state.localServers.filter { it.isRunning }
                            val stopped = state.localServers.filter { !it.isRunning }
                            Text(
                                text = CompanionCopy.t(
                                    lang,
                                    "${running.size} en marche · ${stopped.size} arrêté(s)",
                                    "${running.size} running · ${stopped.size} stopped",
                                    "${running.size} يعمل · ${stopped.size} متوقف",
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            state.localServers.forEach { srv ->
                                val isTestingThis = state.testingLocalPort == srv.port
                                val testRes = state.localServerTestResults[srv.port]
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (srv.isRunning) MfthThemeTokens.status.valid.container.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text("${srv.label} (:${srv.port})", style = MaterialTheme.typography.titleSmall)
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (srv.isRunning) MfthThemeTokens.status.valid.content.copy(alpha = 0.16f)
                                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                    ) {
                                                        Text(
                                                            text = if (srv.isRunning) CompanionCopy.t(lang, "En marche", "Running", "يعمل")
                                                            else CompanionCopy.t(lang, "Arrêté", "Stopped", "متوقف"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (srv.isRunning) MfthThemeTokens.status.valid.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = srv.statusDetail,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (srv.isRunning) MfthThemeTokens.status.valid.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.testDetectedLocalServer(srv) },
                                                enabled = !isTestingThis,
                                            ) {
                                                if (isTestingThis) {
                                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Text(s.providers.testModelBtn)
                                                }
                                            }
                                            if (srv.isRunning) {
                                                FilledTonalButton(onClick = { viewModel.addDetectedLocalServer(srv) }) {
                                                    Text(s.common.add)
                                                }
                                            }
                                        }
                                        testRes?.let { (ok, msg) ->
                                            Text(
                                                text = msg,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (ok) MfthThemeTokens.status.valid.content else MfthThemeTokens.status.invalid.content,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.providers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Key,
                        title = CompanionCopy.t(lang, "Aucun fournisseur IA configuré", "No AI provider configured", "لا يوجد مزود ذكاء مضاف"),
                        description = CompanionCopy.t(
                            lang,
                            "Ajoutez OpenAI, OpenRouter, Groq, Mistral, Gemini, Anthropic, Ollama ou LM Studio. Vos données restent utilisables hors ligne sans clé.",
                            "Add OpenAI, OpenRouter, Groq, Mistral, Gemini, Anthropic, Ollama or LM Studio. All data works offline without a key.",
                            "أضف OpenAI أو OpenRouter أو Groq أو Mistral أو Gemini أو Anthropic أو Ollama أو LM Studio. بياناتك تعمل دون إنترنت.",
                        ),
                        actionLabel = s.providers.addProviderBtn,
                        onAction = { editingProvider = null; showProviderDialog = true },
                    )
                }
            } else {
                items(state.providers, key = { it.id }) { provider ->
                    val isCleartext = UrlUtils.isCleartextHttp(provider.baseUrl)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(provider.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${provider.type.label(lang)} · ${provider.baseUrl}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val masked = remember(provider.id, provider.encryptedApiKey) {
                                        viewModel.maskedKey(provider)
                                    }
                                    Text(
                                        text = "${CompanionCopy.t(lang, "Clé", "Key", "المفتاح")} : $masked",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Switch(
                                    checked = provider.isEnabled,
                                    onCheckedChange = { viewModel.toggleProviderEnabled(provider) },
                                )
                            }

                            if (isCleartext) {
                                val warn = MfthThemeTokens.status.toVerify
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = warn.container,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = warn.content, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = CompanionCopy.t(
                                                lang,
                                                "HTTP non chiffré : la clé API circule en clair (adapté aux réseaux locaux/LAN/VPN privés).",
                                                "Unencrypted HTTP: API key travels in cleartext (suited for local/LAN/private VPN networks).",
                                                "اتصال HTTP غير مشفر: يمر المفتاح دون تشفير (مناسب للشبكات المحلية وLAN وVPN الخاصة).",
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = warn.content,
                                        )
                                    }
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilledTonalButton(
                                    onClick = { viewModel.discoverModels(provider) },
                                    modifier = Modifier.testTag("discover_models_button"),
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.providers.discoverModelsBtn)
                                }
                                OutlinedButton(onClick = { manualModelFor = provider }) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(s.providers.addManualModelBtn)
                                }
                                IconButton(onClick = { editingProvider = provider; showProviderDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = s.common.edit)
                                }
                                IconButton(onClick = { providerToDelete = provider }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Chaîne de secours (fallback) ordonnée par priorité
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(s.providers.modelsChainTitle, style = MaterialTheme.typography.titleMedium)
                    if (state.models.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = viewModel::testAllActiveModels,
                            enabled = !state.isTestingChain,
                            modifier = Modifier.testTag("test_chain_button"),
                        ) {
                            if (state.isTestingChain) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.providers.testAllBtn)
                        }
                    }
                }
                Text(
                    text = CompanionCopy.t(
                        lang,
                        "En cas d'erreur ou de quota, l'application essaie le modèle suivant automatiquement. Sur erreur 429, un seul nouvel essai après courte attente.",
                        "On error or quota limits, the app automatically tries the next model. On 429 rate limits, one automatic retry runs after a brief delay.",
                        "عند حدوث خطأ أو تجاوز الحصة، يجرب التطبيق النموذج التالي تلقائياً. وعند الخطأ 429 يعيد المحاولة مرة واحدة بعد مهلة قصيرة.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.models.isEmpty()) {
                item {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Aucun modèle ajouté. Utilisez « Découvrir » ou « Modèle manuel » sur un fournisseur.",
                            "No models added yet. Use \"Discover\" or \"Manual model\" on a provider.",
                            "لم يُضف أي نموذج بعد. استخدم « اكتشاف » أو « نموذج يدوي » على أحد المزودين.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                if (state.models.size > 4) {
                    item {
                        OutlinedTextField(
                            value = modelSearch,
                            onValueChange = { modelSearch = it },
                            placeholder = { Text(CompanionCopy.t(lang, "Filtrer vos modèles…", "Filter your models…", "تصفية نماذجك…")) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                val visibleModels = if (modelSearch.isBlank()) state.models
                else state.models.filter {
                    it.displayName.contains(modelSearch, ignoreCase = true) ||
                        it.modelId.contains(modelSearch, ignoreCase = true)
                }
                val firstEnabledId = state.models.firstOrNull { it.isEnabled }?.id
                itemsIndexed(visibleModels, key = { _, m -> m.id }) { _, model ->
                    val idx = state.models.indexOfFirst { it.id == model.id }.coerceAtLeast(0)
                    val provider = providerMap[model.providerId]
                    val isTesting = state.testingModelId == model.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (model.id == firstEnabledId) 1.5.dp else 0.5.dp,
                            if (model.id == firstEnabledId) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(model.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        if (model.id == firstEnabledId) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    CompanionCopy.t(lang, "Principal", "Primary", "الأساسي"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${provider?.name ?: "?"} · ${model.modelId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Switch(checked = model.isEnabled, onCheckedChange = { viewModel.toggleModelEnabled(model) })
                            }

                            model.lastTestMessage?.let { msg ->
                                val ok = model.lastTestSuccess == true
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (ok) MfthThemeTokens.status.valid.content else MfthThemeTokens.status.invalid.content,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ok) MfthThemeTokens.status.valid.content else MfthThemeTokens.status.invalid.content,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { if (provider != null) viewModel.testModel(provider, model) },
                                    enabled = provider != null && !isTesting,
                                    modifier = Modifier.testTag("test_model_button"),
                                ) {
                                    if (isTesting) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(s.providers.testModelBtn)
                                }
                                Row {
                                    IconButton(onClick = { viewModel.moveModelPriority(model.id, -1) }, enabled = idx > 0) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = CompanionCopy.t(lang, "Monter priorité", "Move up", "رفع الأولوية"))
                                    }
                                    IconButton(onClick = { viewModel.moveModelPriority(model.id, 1) }, enabled = idx < state.models.lastIndex) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = CompanionCopy.t(lang, "Descendre priorité", "Move down", "خفض الأولوية"))
                                    }
                                    IconButton(onClick = { modelToDelete = model }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Modèle préféré par type d'action
            if (state.models.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        CompanionCopy.t(lang, "Modèle préféré par action", "Preferred model per action", "النموذج المفضل لكل إجراء"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        CompanionCopy.t(
                            lang,
                            "La chaîne de secours reste active si le modèle préféré échoue.",
                            "Fallback chain remains active if the preferred model fails.",
                            "تبقى سلسلة التبديل التلقائي نشطة إذا تعذر النموذج المفضل.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(AiActionSlot.entries, key = { it.key }) { slot ->
                    val currentId = state.prefs.preferredModelsBySlot[slot.key]
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(slot.label(lang), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = currentId == null,
                                onClick = { viewModel.setPreferredModel(slot, null) },
                                label = { Text(CompanionCopy.t(lang, "Auto (priorité)", "Auto (priority)", "تلقائي (حسب الأولوية)")) },
                            )
                            state.models.forEach { m ->
                                FilterChip(
                                    selected = currentId == m.id,
                                    onClick = { viewModel.setPreferredModel(slot, m.id) },
                                    label = { Text(m.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProviderDialog) {
        ProviderEditDialog(
            existing = editingProvider,
            initialName = initialPresetName,
            initialBaseUrl = initialPresetUrl,
            initialType = initialPresetType,
            validateHeaders = viewModel::validateHeadersJson,
            onDismiss = { showProviderDialog = false },
            onSave = { name, type, url, key, headers, autoDiscover ->
                showProviderDialog = false
                viewModel.saveProvider(editingProvider?.id, name, type, url, key, headers, autoDiscover = autoDiscover)
            },
        )
    }

    providerToDelete?.let { p ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Supprimer « ${p.name} » ?", "Delete \"${p.name}\"?", "حذف « ${p.name} »؟"),
            message = CompanionCopy.t(
                lang,
                "Ses modèles associés et sa clé chiffrée seront supprimés.",
                "Associated models and its encrypted key will be deleted.",
                "ستُحذف نماذجه المرتبطة ومفتاحه المشفر.",
            ),
            onConfirm = { viewModel.deleteProvider(p.id); providerToDelete = null },
            onDismiss = { providerToDelete = null },
        )
    }

    modelToDelete?.let { m ->
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Retirer « ${m.displayName} » ?", "Remove \"${m.displayName}\"?", "إزالة « ${m.displayName} »؟"),
            message = CompanionCopy.t(
                lang,
                "Ce modèle sera retiré de la chaîne de secours.",
                "This model will be removed from the fallback chain.",
                "سيُزال هذا النموذج من سلسلة التبديل.",
            ),
            confirmLabel = s.common.delete,
            onConfirm = { viewModel.deleteModel(m.id); modelToDelete = null },
            onDismiss = { modelToDelete = null },
        )
    }

    manualModelFor?.let { p ->
        val ctx = LocalContext.current
        val existingIds = remember(state.models, p.id) {
            state.models.filter { it.providerId == p.id }.map { it.modelId.lowercase() }.toSet()
        }
        var tab by remember(p.id) { mutableStateOf(0) } // 0 = Manuel, 1 = Petits modèles, 2 = Import lot/JSON
        var modelId by remember(p.id) { mutableStateOf("") }
        var displayName by remember(p.id) { mutableStateOf("") }
        var selectedPresets by remember(p.id) { mutableStateOf(setOf<String>()) }
        var bulkInput by remember(p.id) { mutableStateOf("") }
        val parsedBulk = remember(bulkInput) { AiClient.parseModelListInput(bulkInput) }

        val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()?.let { content ->
                    bulkInput = content
                    tab = 2
                }
            }
        }

        AlertDialog(
            onDismissRequest = { manualModelFor = null },
            title = {
                Text(
                    CompanionCopy.t(
                        lang,
                        "Ajouter / importer des modèles (${p.name})",
                        "Add / import models (${p.name})",
                        "إضافة / استيراد نماذج (${p.name})",
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            label = { Text(CompanionCopy.t(lang, "Manuel", "Manual", "يدوي")) },
                            modifier = Modifier.testTag("model_import_tab_manual"),
                        )
                        FilterChip(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            label = { Text(CompanionCopy.t(lang, "Petits modèles", "Small models", "نماذج صغيرة")) },
                            modifier = Modifier.testTag("model_import_tab_small"),
                        )
                        FilterChip(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            label = { Text(CompanionCopy.t(lang, "Lot / JSON", "Bulk / JSON", "دفعة / JSON")) },
                            modifier = Modifier.testTag("model_import_tab_bulk"),
                        )
                    }

                    when (tab) {
                        0 -> {
                            OutlinedTextField(
                                value = modelId,
                                onValueChange = { modelId = it },
                                label = {
                                    Text(
                                        CompanionCopy.t(
                                            lang,
                                            "Identifiant exact (ex: qwen2.5:1.5b)",
                                            "Exact model ID (e.g. qwen2.5:1.5b)",
                                            "المعرّف الدقيق (مثل qwen2.5:1.5b)",
                                        )
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("manual_model_id_input"),
                            )
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text(CompanionCopy.t(lang, "Nom affiché (facultatif)", "Display name (optional)", "الاسم الظاهر (اختياري)")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        1 -> {
                            Text(
                                CompanionCopy.t(
                                    lang,
                                    "Sélectionnez un ou plusieurs petits modèles populaires compatibles Ollama, PrivateLM, llama.cpp ou LM Studio.",
                                    "Select one or more popular small models compatible with Ollama, PrivateLM, llama.cpp or LM Studio.",
                                    "اختر نموذجاً أو أكثر من النماذج الصغيرة الشائعة المتوافقة مع Ollama وPrivateLM وllama.cpp وLM Studio.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SmallModelPresets.ALL.forEach { preset ->
                                    val already = preset.modelId.lowercase() in existingIds
                                    val checked = preset.modelId in selectedPresets
                                    FilterChip(
                                        selected = checked,
                                        enabled = !already,
                                        onClick = {
                                            selectedPresets = if (checked) selectedPresets - preset.modelId
                                            else selectedPresets + preset.modelId
                                        },
                                        label = {
                                            Text(
                                                if (already) "${preset.displayName} ✓"
                                                else "${preset.displayName} (${preset.sizeTag})",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                    )
                                }
                            }
                            if (selectedPresets.isNotEmpty()) {
                                Text(
                                    CompanionCopy.t(
                                        lang,
                                        "${selectedPresets.size} modèle(s) sélectionné(s)",
                                        "${selectedPresets.size} model(s) selected",
                                        "تم تحديد ${selectedPresets.size} نموذج",
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        2 -> {
                            Text(
                                CompanionCopy.t(
                                    lang,
                                    "Collez une liste (un ID par ligne, séparés par virgule, format « id | Nom ») ou un JSON brut (/v1/models, /api/tags).",
                                    "Paste a list (one ID per line, comma-separated, \"id | Name\") or raw JSON (/v1/models, /api/tags).",
                                    "ألصق قائمة (معرّف في كل سطر أو مفصولة بفواصل أو « id | Name ») أو JSON خام (/v1/models, /api/tags).",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                modifier = Modifier.fillMaxWidth().testTag("import_models_file_button"),
                            ) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(CompanionCopy.t(lang, "Importer un fichier (.json / .txt)", "Import a file (.json / .txt)", "استيراد ملف (.json / .txt)"))
                            }
                            OutlinedTextField(
                                value = bulkInput,
                                onValueChange = { bulkInput = it },
                                label = {
                                    Text(
                                        CompanionCopy.t(
                                            lang,
                                            "Modèles ou JSON",
                                            "Models or JSON",
                                            "نماذج أو JSON",
                                        )
                                    )
                                },
                                placeholder = { Text("qwen2.5:1.5b\nllama3.2:1b | Llama 1B\nphi4-mini") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth().testTag("bulk_model_import_input"),
                            )
                            if (bulkInput.isNotBlank()) {
                                Text(
                                    CompanionCopy.t(
                                        lang,
                                        "${parsedBulk.size} modèle(s) détecté(s)",
                                        "${parsedBulk.size} model(s) detected",
                                        "تم اكتشاف ${parsedBulk.size} نموذج",
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (parsedBulk.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                val canConfirm = when (tab) {
                    0 -> modelId.isNotBlank()
                    1 -> selectedPresets.isNotEmpty()
                    else -> parsedBulk.isNotEmpty()
                }
                Button(
                    onClick = {
                        when (tab) {
                            0 -> viewModel.addManualModel(p.id, modelId, displayName)
                            1 -> {
                                val items = SmallModelPresets.ALL
                                    .filter { it.modelId in selectedPresets }
                                    .map { it.modelId to it.displayName }
                                viewModel.addModelsBatch(p.id, items)
                            }
                            else -> viewModel.addModelsBulk(p.id, bulkInput)
                        }
                        manualModelFor = null
                    },
                    enabled = canConfirm,
                    modifier = Modifier.testTag("confirm_model_import_button"),
                ) {
                    Text(
                        when (tab) {
                            1 -> if (selectedPresets.isEmpty()) s.common.add else "${s.common.add} (${selectedPresets.size})"
                            2 -> if (parsedBulk.isEmpty()) s.common.add else "${s.common.add} (${parsedBulk.size})"
                            else -> s.common.add
                        }
                    )
                }
            },
            dismissButton = { TextButton(onClick = { manualModelFor = null }) { Text(s.common.cancel) } },
        )
    }

    // Dialogue Découverte des modèles avec recherche + cases à cocher + proposition /v1
    if (state.discoveringProviderId != null) {
        val provider = state.providers.firstOrNull { it.id == state.discoveringProviderId }
        var query by remember(state.discoveringProviderId) { mutableStateOf("") }
        val filtered = state.discoveredModels.filter {
            query.isBlank() || it.modelId.contains(query, ignoreCase = true) || it.displayName.contains(query, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = viewModel::closeDiscovery,
            title = { Text("${s.providers.discoverModelsBtn} (${provider?.name.orEmpty()})") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val meta = state.discoveryResultMeta
                    if (meta == null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(CompanionCopy.t(lang, "Interrogation de /models…", "Querying /models…", "جارٍ الاستعلام عن /models…"))
                        }
                    } else {
                        if (meta.usedFallbackV1 && meta.suggestedBaseUrl != null && provider != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        CompanionCopy.t(
                                            lang,
                                            "404 sur /models, réussi sur /v1/models ! Mettre à jour l'URL vers ${meta.suggestedBaseUrl} ?",
                                            "404 on /models, succeeded on /v1/models! Update URL to ${meta.suggestedBaseUrl}?",
                                            "خطأ 404 على /models ونجح على /v1/models! تحديث الرابط إلى ${meta.suggestedBaseUrl}؟",
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    TextButton(onClick = { viewModel.applySuggestedUrl(provider, meta.suggestedBaseUrl) }) {
                                        Text(CompanionCopy.t(lang, "Corriger l'URL", "Fix URL", "تصحيح الرابط"))
                                    }
                                }
                            }
                        }
                        meta.errorFr?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (state.discoveredModels.isNotEmpty()) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text(CompanionCopy.t(lang, "Filtrer les modèles…", "Filter models…", "تصفية النماذج…")) },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val selCount = filtered.count { it.selected }
                                Text(
                                    CompanionCopy.t(
                                        lang,
                                        "$selCount/${filtered.size} sélectionné(s)",
                                        "$selCount/${filtered.size} selected",
                                        "$selCount/${filtered.size} محدد",
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                TextButton(onClick = {
                                    if (selCount == filtered.size && filtered.isNotEmpty()) {
                                        filtered.forEach { if (it.selected) viewModel.toggleDiscoveredModel(it.modelId) }
                                    } else {
                                        viewModel.selectAllDiscovered(filtered.map { it.modelId }.toSet())
                                    }
                                }) {
                                    Text(
                                        if (selCount == filtered.size && filtered.isNotEmpty()) {
                                            CompanionCopy.t(lang, "Tout décocher", "Uncheck all", "إلغاء تحديد الكل")
                                        } else {
                                            CompanionCopy.t(lang, "Tout cocher", "Select all", "تحديد الكل")
                                        }
                                    )
                                }
                            }
                            val existingIds = remember(state.models, state.discoveringProviderId) {
                                state.models.filter { it.providerId == state.discoveringProviderId }.map { it.modelId.lowercase() }.toSet()
                            }
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                filtered.forEach { m ->
                                    val already = m.modelId.lowercase() in existingIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleDiscoveredModel(m.modelId) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = m.selected, onCheckedChange = { viewModel.toggleDiscoveredModel(m.modelId) })
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(m.modelId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                        if (already) {
                                            Text(
                                                CompanionCopy.t(lang, "Ajouté", "Added", "مضاف"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::addSelectedDiscoveredModels,
                    enabled = state.discoveredModels.any { it.selected },
                ) { Text(s.common.add) }
            },
            dismissButton = { TextButton(onClick = viewModel::closeDiscovery) { Text(s.common.close) } },
        )
    }

    state.chainTestSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = viewModel::clearChainSummary,
            title = { Text(CompanionCopy.t(lang, "Résultat du test complet", "Full test results", "نتيجة الاختبار الشامل")) },
            text = {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MonoFontFamily,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::clearChainSummary) { Text(s.common.close) }
            },
        )
    }

    if (showSystemPromptsDialog) {
        var assistPrompt by remember(state.prefs.customSystemAssistant) { mutableStateOf(state.prefs.customSystemAssistant) }
        var finalPrompt by remember(state.prefs.customSystemFinalPrompt) { mutableStateOf(state.prefs.customSystemFinalPrompt) }
        var splitPrompt by remember(state.prefs.customSystemSplit) { mutableStateOf(state.prefs.customSystemSplit) }

        AlertDialog(
            onDismissRequest = { showSystemPromptsDialog = false },
            title = { Text(s.providers.customPromptsTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Laissez un champ vide pour utiliser le prompt intégré optimisé.",
                            "Leave any field empty to use the built-in optimized prompt.",
                            "اترك أي حقل فارغاً لاستخدام التوجيه المدمج المحسّن.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = CompanionCopy.t(
                                    lang,
                                    "Sois direct, concis, oriente chaque réponse vers des actions concrètes et liste les risques.",
                                    "Be direct and concise, orient every answer toward concrete actions and list risks.",
                                    "كن مباشراً وموجزاً، وجّه كل إجابة نحو خطوات عملية واذكر المخاطر.",
                                )
                                finalPrompt = CompanionCopy.t(
                                    lang,
                                    "Rédige un cahier des charges exécutable et ultra-structuré en français sans perdre aucun détail.",
                                    "Write an actionable, ultra-structured specification without losing any detail.",
                                    "اكتب وثيقة تنفيذية منظمة بدقة عالية دون إغفال أي تفصيل.",
                                )
                                splitPrompt = ""
                            },
                            label = { Text(CompanionCopy.t(lang, "Préréglage : Architecte strict", "Preset: Strict architect", "قالب: معماري صارم")) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = CompanionCopy.t(
                                    lang,
                                    "Réponds de manière pédagogique en expliquant chaque étape et en proposant des alternatives simples.",
                                    "Reply didactically, explaining each step and suggesting simple alternatives.",
                                    "أجب بأسلوب تعليمي واضح مع شرح كل خطوة واقتراح بدائل بسيطة.",
                                )
                                finalPrompt = ""
                                splitPrompt = ""
                            },
                            label = { Text(CompanionCopy.t(lang, "Préréglage : Pédagogique", "Preset: Didactic", "قالب: تعليمي")) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = CompanionCopy.t(
                                    lang,
                                    "Va droit au but en puces courtes (max 5 lignes), sans blabla introductif.",
                                    "Get straight to the point in short bullets (max 5 lines), no filler.",
                                    "ادخل في صلب الموضوع بنقاط قصيرة (بحد أقصى 5 أسطر) دون مقدمات.",
                                )
                                finalPrompt = CompanionCopy.t(
                                    lang,
                                    "Condense en cahier d'action minimaliste et vérifiable.",
                                    "Condense into a minimal, verifiable action plan.",
                                    "لخّص في خطة عمل موجزة وقابلة للتحقق.",
                                )
                                splitPrompt = CompanionCopy.t(
                                    lang,
                                    "Découpe en blocs courts et autonomes.",
                                    "Split into short, self-contained blocks.",
                                    "قسّم إلى بطاقات قصيرة ومستقلة.",
                                )
                            },
                            label = { Text(CompanionCopy.t(lang, "Préréglage : Ultra-concis", "Preset: Ultra-concise", "قالب: موجز جداً")) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = CompanionCopy.t(
                                    lang,
                                    "Analyse chaque proposition sous l'angle fiabilité, cas limites, sécurité et régressions possibles.",
                                    "Analyze each proposal for reliability, edge cases, security, and potential regressions.",
                                    "حلل كل مقترح من حيث الموثوقية والحالات الحدية والأمان والآثار الجانبية.",
                                )
                                finalPrompt = CompanionCopy.t(
                                    lang,
                                    "Structure le prompt final avec une section explicite des contraintes, risques critiques et critères de vérification.",
                                    "Structure the final prompt with explicit sections for constraints, critical risks, and verification criteria.",
                                    "نظّم الأمر النهائي بأقسام واضحة للقيود والمخاطر الحرجة ومعايير التحقق.",
                                )
                                splitPrompt = CompanionCopy.t(
                                    lang,
                                    "Sépare clairement faits, risques, hypothèses et actions correctives.",
                                    "Clearly separate facts, risks, assumptions, and corrective actions.",
                                    "افصل بوضوح بين الحقائق والمخاطر والافتراضات والإجراءات التصحيحية.",
                                )
                            },
                            label = { Text(CompanionCopy.t(lang, "Préréglage : Audit & risques", "Preset: Audit & risks", "قالب: تدقيق ومخاطر")) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = CompanionCopy.t(
                                    lang,
                                    "Synthétise les options avec avantages/limites, recommande un choix clair et indique la prochaine action immédiate.",
                                    "Summarize options with pros/cons, recommend a clear choice, and state the immediate next step.",
                                    "لخّص الخيارات بالمزايا والحدود، وأوصِ باختيار واضح وحدد الخطوة الفورية التالية.",
                                )
                                finalPrompt = CompanionCopy.t(
                                    lang,
                                    "Présente d'abord la synthèse décisionnelle en 5 lignes, puis le détail complet et actionnable sans omission.",
                                    "Present a 5-line decision summary first, followed by complete, actionable details.",
                                    "قدّم ملخص القرار في 5 أسطر أولاً ثم التفاصيل الكاملة القابلة للتنفيذ.",
                                )
                                splitPrompt = CompanionCopy.t(
                                    lang,
                                    "Regroupe par décision, argument clé et action à lancer.",
                                    "Group by decision, key argument, and next action.",
                                    "جمّع حسب القرار والحجة الأساسية والإجراء المطلوب.",
                                )
                            },
                            label = { Text(CompanionCopy.t(lang, "Préréglage : Synthèse & décision", "Preset: Decision brief", "قالب: خلاصة وقرار")) },
                        )
                    }
                    OutlinedTextField(
                        value = assistPrompt,
                        onValueChange = { assistPrompt = it },
                        label = { Text(CompanionCopy.t(lang, "Consigne Assistant Projet", "Project Assistant instruction", "تعليمة مساعد المشروع")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = finalPrompt,
                        onValueChange = { finalPrompt = it },
                        label = { Text(CompanionCopy.t(lang, "Consigne Prompt Final", "Final Prompt instruction", "تعليمة الأمر النهائي")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = splitPrompt,
                        onValueChange = { splitPrompt = it },
                        label = { Text(CompanionCopy.t(lang, "Consigne Découpage IA", "AI Split instruction", "تعليمة تقسيم الذكاء")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            assistPrompt = ""
                            finalPrompt = ""
                            splitPrompt = ""
                        },
                        modifier = Modifier.testTag("system_prompts_reset_button"),
                    ) { Text(s.common.reset) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomSystemPrompts(assistPrompt, finalPrompt, splitPrompt)
                        showSystemPromptsDialog = false
                    },
                    modifier = Modifier.testTag("system_prompts_save_button"),
                ) { Text(s.common.save) }
            },
            dismissButton = {
                TextButton(onClick = { showSystemPromptsDialog = false }) { Text(s.common.cancel) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderEditDialog(
    existing: AiProviderEntity?,
    initialName: String? = null,
    initialBaseUrl: String? = null,
    initialType: ProviderType = ProviderType.OPENAI_COMPATIBLE,
    validateHeaders: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (String, ProviderType, String, String?, String, Boolean) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var name by remember(existing?.id, initialName) { mutableStateOf(existing?.name ?: initialName.orEmpty()) }
    var type by remember(existing?.id, initialType) { mutableStateOf(existing?.type ?: initialType) }
    var baseUrl by remember(existing?.id, initialBaseUrl) {
        mutableStateOf(
            existing?.baseUrl
                ?: initialBaseUrl?.takeIf { it.isNotBlank() }
                ?: if (initialBaseUrl == "") "" else "https://api.openai.com/v1"
        )
    }
    var apiKey by remember(existing?.id) { mutableStateOf("") } // vide = conserver la clé existante si modification
    var showApiKey by remember(existing?.id) { mutableStateOf(false) }
    var headersJson by remember(existing?.id) { mutableStateOf(existing?.customHeadersJson ?: "{}") }
    var autoDiscover by remember(existing?.id) { mutableStateOf(existing == null) }
    val normalizedUrl = remember(baseUrl) { UrlUtils.normalizeWithScheme(baseUrl) }
    val isCleartext = UrlUtils.isCleartextHttp(normalizedUrl)
    val headersValid = remember(headersJson) { validateHeaders(headersJson) }
    val urlValid = remember(normalizedUrl) { UrlUtils.isValidHttpUrl(normalizedUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) s.providers.addProviderBtn
                else "${s.common.edit} (${existing.name})"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing == null) {
                    Text(CompanionCopy.t(lang, "Préréglages rapides", "Quick presets", "إعدادات سريعة"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProviderPresets.ALL.forEach { preset ->
                            FilterChip(
                                selected = baseUrl == preset.baseUrl && name == preset.name,
                                onClick = {
                                    name = preset.name
                                    type = preset.type
                                    baseUrl = preset.baseUrl
                                },
                                label = { Text(preset.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.providers.providerNameHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProviderType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label(lang)) })
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text(s.providers.baseUrlHint) },
                    isError = baseUrl.isNotBlank() && !urlValid,
                    supportingText = if (baseUrl.isNotBlank() && !urlValid) {
                        {
                            Text(
                                CompanionCopy.t(
                                    lang,
                                    "Exemples valides : 192.168.1.10:11434/v1, http://localhost:8080/v1, http://[::1]:8080/v1 ou https://api.openai.com/v1",
                                    "Valid examples: 192.168.1.10:11434/v1, http://localhost:8080/v1, http://[::1]:8080/v1 or https://api.openai.com/v1",
                                    "أمثلة صالحة: 192.168.1.10:11434/v1 أو http://localhost:8080/v1 أو https://api.openai.com/v1",
                                )
                            )
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isCleartext) {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "URL en HTTP non chiffré : la clé circule en clair (adapté aux serveurs locaux, LAN, Tailscale ou VPN privés).",
                            "Unencrypted HTTP URL: API key travels in cleartext (suited for local, LAN, Tailscale or private VPN servers).",
                            "رابط HTTP غير مشفر: يمر المفتاح دون تشفير (مناسب للخوادم المحلية وLAN وTailscale وVPN الخاصة).",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MfthThemeTokens.status.toVerify.content,
                    )
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = {
                        Text(
                            if (existing != null) {
                                CompanionCopy.t(lang, "Nouvelle clé API (laisser vide = garder)", "New API key (leave empty to keep)", "مفتاح جديد (اتركه فارغاً للإبقاء)")
                            } else {
                                s.providers.apiKeyHint
                            }
                        )
                    },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = CompanionCopy.t(lang, "Afficher/masquer", "Toggle visibility", "إظهار/إخفاء"),
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = headersJson,
                    onValueChange = { headersJson = it },
                    label = { Text(s.providers.headersHint) },
                    isError = !headersValid,
                    supportingText = if (!headersValid) {
                        { Text(CompanionCopy.t(lang, "JSON invalide — format attendu : {\"Clé\":\"Valeur\"}", "Invalid JSON — expected format: {\"Key\":\"Value\"}", "تنسيق JSON غير صالح — المتوقع: {\"Key\":\"Value\"}")) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { autoDiscover = !autoDiscover },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = autoDiscover,
                        onCheckedChange = { autoDiscover = it },
                    )
                    Text(
                        text = CompanionCopy.t(
                            lang,
                            "Découvrir automatiquement les modèles après enregistrement",
                            "Auto-discover models after saving",
                            "اكتشاف النماذج تلقائياً بعد الحفظ",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val keyToPass = if (existing != null && apiKey.isBlank()) null else apiKey
                    onSave(name, type, normalizedUrl, keyToPass, headersJson, autoDiscover)
                },
                enabled = name.isNotBlank() && urlValid && headersValid,
                modifier = Modifier.testTag("provider_save_discover_button"),
            ) {
                Text(
                    if (autoDiscover) {
                        CompanionCopy.t(lang, "Enregistrer & découvrir", "Save & discover", "حفظ واكتشاف")
                    } else {
                        s.common.save
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.common.cancel) } },
    )
}
