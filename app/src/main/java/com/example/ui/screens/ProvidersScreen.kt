package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.UrlUtils
import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.AiRoutingMode
import com.example.data.model.ProviderPresets
import com.example.data.model.ProviderType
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

    var showProviderDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<AiProviderEntity?>(null) }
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
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Fournisseurs & modèles IA") },
                actions = {
                    IconButton(
                        onClick = { editingProvider = null; showProviderDialog = true },
                        modifier = Modifier.testTag("add_provider_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Ajouter un fournisseur")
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
                            text = "Vos clés API sont chiffrées via Android Keystore (AES-GCM), masquées à l'écran et exclues de tout export ou sauvegarde.",
                            style = MaterialTheme.typography.bodySmall,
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
                            Text("Mode IA (API perso vs Modèles locaux)", style = MaterialTheme.typography.titleSmall)
                            TextButton(
                                onClick = { showSystemPromptsDialog = true },
                                modifier = Modifier.testTag("system_prompts_button"),
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Prompts")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AiRoutingMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.prefs.aiRoutingMode == mode,
                                    onClick = { viewModel.setAiRoutingMode(mode) },
                                    label = { Text(mode.labelFr) },
                                    modifier = Modifier.testTag("routing_mode_${mode.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            text = state.prefs.aiRoutingMode.subtitleFr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.providers.size > 1) {
                            HorizontalDivider()
                            Text("Profil actif en un geste", style = MaterialTheme.typography.labelLarge)
                            val allEnabled = state.providers.all { it.isEnabled }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = allEnabled,
                                    onClick = { viewModel.activateSingleProvider(null) },
                                    label = { Text("Tous (secours auto)") },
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
                                Text("Mode B — Détection de serveurs locaux", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Détecte Ollama (11434), LM Studio (1234), llama.cpp (8080), vLLM (8000) ou un port dédié.",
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
                                label = { Text("Hôte / IP") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("local_host_input"),
                            )
                            OutlinedTextField(
                                value = localPortInput,
                                onValueChange = { localPortInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                label = { Text("Port") },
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
                                Text("Analyse des ports locaux…")
                            } else {
                                Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scanner les serveurs locaux")
                            }
                        }
                        if (state.localServers.isNotEmpty()) {
                            HorizontalDivider()
                            val running = state.localServers.filter { it.isRunning }
                            val stopped = state.localServers.filter { !it.isRunning }
                            Text(
                                text = "${running.size} en marche · ${stopped.size} arrêté(s)",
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
                                                            text = if (srv.isRunning) "En marche" else "Arrêté",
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
                                                    Text("Tester")
                                                }
                                            }
                                            if (srv.isRunning) {
                                                FilledTonalButton(onClick = { viewModel.addDetectedLocalServer(srv) }) {
                                                    Text("Ajouter")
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
                        title = "Aucun fournisseur IA configuré",
                        description = "Ajoutez OpenAI, OpenRouter, Groq, Mistral, Gemini, Anthropic, Ollama ou LM Studio. Vos données restent utilisables hors ligne sans clé.",
                        actionLabel = "Ajouter un fournisseur",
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
                                        text = "${provider.type.labelFr} · ${provider.baseUrl}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val masked = remember(provider.id, provider.encryptedApiKey) {
                                        viewModel.maskedKey(provider)
                                    }
                                    Text(
                                        text = "Clé : $masked",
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
                                            text = "HTTP non chiffré : la clé API circule en clair (réservé aux serveurs locaux Ollama/LM Studio).",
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
                                    Text("Découvrir")
                                }
                                OutlinedButton(onClick = { manualModelFor = provider }) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Modèle manuel")
                                }
                                IconButton(onClick = { editingProvider = provider; showProviderDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Modifier")
                                }
                                IconButton(onClick = { providerToDelete = provider }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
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
                    Text("Chaîne de secours (priorité)", style = MaterialTheme.typography.titleMedium)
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
                            Text("Tester tout")
                        }
                    }
                }
                Text(
                    text = "En cas d'erreur ou de quota, l'application essaie le modèle suivant automatiquement. Sur erreur 429, un seul nouvel essai après courte attente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.models.isEmpty()) {
                item {
                    Text(
                        "Aucun modèle ajouté. Utilisez « Découvrir » ou « Modèle manuel » sur un fournisseur.",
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
                            placeholder = { Text("Filtrer vos modèles…") },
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
                                                    "Principal",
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
                                    Text("Tester")
                                }
                                Row {
                                    IconButton(onClick = { viewModel.moveModelPriority(model.id, -1) }, enabled = idx > 0) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "Monter priorité")
                                    }
                                    IconButton(onClick = { viewModel.moveModelPriority(model.id, 1) }, enabled = idx < state.models.lastIndex) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "Descendre priorité")
                                    }
                                    IconButton(onClick = { modelToDelete = model }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Retirer", tint = MaterialTheme.colorScheme.error)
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
                    Text("Modèle préféré par action", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "La chaîne de secours reste active si le modèle préféré échoue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(AiActionSlot.entries, key = { it.key }) { slot ->
                    val currentId = state.prefs.preferredModelsBySlot[slot.key]
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(slot.labelFr, style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = currentId == null,
                                onClick = { viewModel.setPreferredModel(slot, null) },
                                label = { Text("Auto (priorité)") },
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
            validateHeaders = viewModel::validateHeadersJson,
            onDismiss = { showProviderDialog = false },
            onSave = { name, type, url, key, headers ->
                showProviderDialog = false
                viewModel.saveProvider(editingProvider?.id, name, type, url, key, headers)
            },
        )
    }

    providerToDelete?.let { p ->
        ConfirmDangerDialog(
            title = "Supprimer « ${p.name} » ?",
            message = "Ses modèles associés et sa clé chiffrée seront supprimés.",
            onConfirm = { viewModel.deleteProvider(p.id); providerToDelete = null },
            onDismiss = { providerToDelete = null },
        )
    }

    modelToDelete?.let { m ->
        ConfirmDangerDialog(
            title = "Retirer « ${m.displayName} » ?",
            message = "Ce modèle sera retiré de la chaîne de secours.",
            confirmLabel = "Retirer",
            onConfirm = { viewModel.deleteModel(m.id); modelToDelete = null },
            onDismiss = { modelToDelete = null },
        )
    }

    manualModelFor?.let { p ->
        var modelId by remember(p.id) { mutableStateOf("") }
        var displayName by remember(p.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { manualModelFor = null },
            title = { Text("Ajouter un modèle (${p.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = modelId, onValueChange = { modelId = it }, label = { Text("Identifiant exact (ex: gpt-4o-mini)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Nom affiché (facultatif)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addManualModel(p.id, modelId, displayName)
                    manualModelFor = null
                }, enabled = modelId.isNotBlank()) { Text("Ajouter") }
            },
            dismissButton = { TextButton(onClick = { manualModelFor = null }) { Text("Annuler") } },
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
            title = { Text("Modèles disponibles (${provider?.name.orEmpty()})") },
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
                            Text("Interrogation de /models…")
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
                                        "404 sur /models, réussi sur /v1/models ! Mettre à jour l'URL vers ${meta.suggestedBaseUrl} ?",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    TextButton(onClick = { viewModel.applySuggestedUrl(provider, meta.suggestedBaseUrl) }) {
                                        Text("Corriger l'URL")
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
                                placeholder = { Text("Filtrer les modèles…") },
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
                                Text("$selCount/${filtered.size} sélectionné(s)", style = MaterialTheme.typography.labelSmall)
                                TextButton(onClick = {
                                    if (selCount == filtered.size && filtered.isNotEmpty()) {
                                        filtered.forEach { if (it.selected) viewModel.toggleDiscoveredModel(it.modelId) }
                                    } else {
                                        viewModel.selectAllDiscovered(filtered.map { it.modelId }.toSet())
                                    }
                                }) {
                                    Text(if (selCount == filtered.size && filtered.isNotEmpty()) "Tout décocher" else "Tout cocher")
                                }
                            }
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                filtered.forEach { m ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleDiscoveredModel(m.modelId) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = m.selected, onCheckedChange = { viewModel.toggleDiscoveredModel(m.modelId) })
                                        Column {
                                            Text(m.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(m.modelId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
                ) { Text("Ajouter") }
            },
            dismissButton = { TextButton(onClick = viewModel::closeDiscovery) { Text("Fermer") } },
        )
    }

    state.chainTestSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = viewModel::clearChainSummary,
            title = { Text("Résultat du test complet") },
            text = {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MonoFontFamily,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::clearChainSummary) { Text("Fermer") }
            },
        )
    }

    if (showSystemPromptsDialog) {
        var assistPrompt by remember(state.prefs.customSystemAssistant) { mutableStateOf(state.prefs.customSystemAssistant) }
        var finalPrompt by remember(state.prefs.customSystemFinalPrompt) { mutableStateOf(state.prefs.customSystemFinalPrompt) }
        var splitPrompt by remember(state.prefs.customSystemSplit) { mutableStateOf(state.prefs.customSystemSplit) }

        AlertDialog(
            onDismissRequest = { showSystemPromptsDialog = false },
            title = { Text("Prompts système personnalisés") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Laissez un champ vide pour utiliser le prompt intégré optimisé.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = "Sois direct, concis, oriente chaque réponse vers des actions concrètes et liste les risques."
                                finalPrompt = "Rédige un cahier des charges exécutable et ultra-structuré en français sans perdre aucun détail."
                                splitPrompt = ""
                            },
                            label = { Text("Préréglage : Architecte strict") },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = "Réponds de manière pédagogique en expliquant chaque étape et en proposant des alternatives simples."
                                finalPrompt = ""
                                splitPrompt = ""
                            },
                            label = { Text("Préréglage : Pédagogique") },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = "Va droit au but en puces courtes (max 5 lignes), sans blabla introductif."
                                finalPrompt = "Condense en cahier d'action minimaliste et vérifiable."
                                splitPrompt = "Découpe en blocs courts et autonomes."
                            },
                            label = { Text("Préréglage : Ultra-concis") },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = "Analyse chaque proposition sous l'angle fiabilité, cas limites, sécurité et régressions possibles."
                                finalPrompt = "Structure le prompt final avec une section explicite des contraintes, risques critiques et critères de vérification."
                                splitPrompt = "Sépare clairement faits, risques, hypothèses et actions correctives."
                            },
                            label = { Text("Préréglage : Audit & risques") },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                assistPrompt = "Synthétise les options avec avantages/limites, recommande un choix clair et indique la prochaine action immédiate."
                                finalPrompt = "Présente d'abord la synthèse décisionnelle en 5 lignes, puis le détail complet et actionnable sans omission."
                                splitPrompt = "Regroupe par décision, argument clé et action à lancer."
                            },
                            label = { Text("Préréglage : Synthèse & décision") },
                        )
                    }
                    OutlinedTextField(
                        value = assistPrompt,
                        onValueChange = { assistPrompt = it },
                        label = { Text("Consigne Assistant Projet") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = finalPrompt,
                        onValueChange = { finalPrompt = it },
                        label = { Text("Consigne Prompt Final") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = splitPrompt,
                        onValueChange = { splitPrompt = it },
                        label = { Text("Consigne Découpage IA") },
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
                    ) { Text("Réinitialiser aux modèles par défaut") }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomSystemPrompts(assistPrompt, finalPrompt, splitPrompt)
                        showSystemPromptsDialog = false
                    },
                    modifier = Modifier.testTag("system_prompts_save_button"),
                ) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { showSystemPromptsDialog = false }) { Text("Annuler") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderEditDialog(
    existing: AiProviderEntity?,
    validateHeaders: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (String, ProviderType, String, String?, String) -> Unit,
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: ProviderType.OPENAI_COMPATIBLE) }
    var baseUrl by remember(existing?.id) { mutableStateOf(existing?.baseUrl ?: "https://api.openai.com/v1") }
    var apiKey by remember(existing?.id) { mutableStateOf("") } // vide = conserver la clé existante si modification
    var showApiKey by remember(existing?.id) { mutableStateOf(false) }
    var headersJson by remember(existing?.id) { mutableStateOf(existing?.customHeadersJson ?: "{}") }
    val isCleartext = UrlUtils.isCleartextHttp(baseUrl)
    val headersValid = remember(headersJson) { validateHeaders(headersJson) }
    val urlValid = remember(baseUrl) { UrlUtils.isValidHttpUrl(UrlUtils.cleanBaseUrl(baseUrl)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau fournisseur IA" else "Modifier le fournisseur") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing == null) {
                    Text("Préréglages rapides", style = MaterialTheme.typography.labelLarge)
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
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProviderType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelFr) })
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("URL de base (nettoyée auto)") },
                    isError = baseUrl.isNotBlank() && !urlValid,
                    supportingText = if (baseUrl.isNotBlank() && !urlValid) {
                        { Text("Doit commencer par http:// ou https://") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isCleartext) {
                    Text(
                        "Attention : URL en HTTP non chiffré. La clé circule en clair sur le réseau (utile uniquement pour un serveur local Ollama/LM Studio).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MfthThemeTokens.status.toVerify.content,
                    )
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (existing != null) "Nouvelle clé API (laisser vide = garder)" else "Clé API (chiffrée Keystore)") },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showApiKey) "Masquer la clé" else "Afficher la clé",
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = headersJson,
                    onValueChange = { headersJson = it },
                    label = { Text("En-têtes personnalisés JSON (facultatif)") },
                    isError = !headersValid,
                    supportingText = if (!headersValid) {
                        { Text("JSON invalide — format attendu : {\"Clé\":\"Valeur\"}") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val keyToPass = if (existing != null && apiKey.isBlank()) null else apiKey
                    onSave(name, type, UrlUtils.cleanBaseUrl(baseUrl), keyToPass, headersJson)
                },
                enabled = name.isNotBlank() && urlValid && headersValid,
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
