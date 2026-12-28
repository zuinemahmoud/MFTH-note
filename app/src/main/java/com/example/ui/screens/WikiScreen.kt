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
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.wiki.WikiArticle
import com.example.data.wiki.WikiCategory
import com.example.data.wiki.WikiTargetRoute
import com.example.ui.components.EmptyStateCard
import com.example.ui.viewmodel.WikiViewModel
import com.example.util.ClipboardHelper
import com.example.util.SoundFeedbackHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WikiScreen(
    viewModel: WikiViewModel,
    onBack: () -> Unit,
    onNavigateTarget: (WikiTargetRoute) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var expandedIds by remember { mutableStateOf(setOf("wiki_start")) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val quickQuestions = remember {
        listOf(
            "Comment connecter Ollama (Mode B) ?",
            "Comment fonctionnent les 3 statuts ?",
            "Comment exporter mes projets sans clé API ?",
            "Comment utiliser le presse-papiers auto ?",
            "Comment personnaliser les thèmes ?",
        )
    }

    val allExpanded = state.articles.isNotEmpty() && state.articles.all { it.id in expandedIds }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wiki_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = {
                    Column {
                        Text("Wiki & aide interactive", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${state.articles.size} fiche(s) · ${state.routingLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (state.articles.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                expandedIds = if (allExpanded) emptySet()
                                else state.articles.map { it.id }.toSet()
                            },
                            modifier = Modifier.testTag("wiki_expand_all_button"),
                        ) {
                            Icon(
                                imageVector = if (allExpanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                                contentDescription = if (allExpanded) "Tout replier" else "Tout déplier",
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchChange,
                placeholder = { Text("Rechercher dans le Wiki hors ligne…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Effacer la recherche")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wiki_search_input"),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WikiCategory.entries) { cat ->
                    FilterChip(
                        selected = state.selectedCategory == cat,
                        onClick = { viewModel.onSelectCategory(cat) },
                        label = { Text(cat.labelFr) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                // Carte Assistant du Wiki (Mode A / Mode B + secours hors ligne)
                item(key = "wiki_ai_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Demander à l'assistant du Wiki", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (state.activeModelCount > 0)
                                            "Utilise ${state.routingLabel} (${state.activeModelCount} modèle(s)) · secours hors ligne auto"
                                        else
                                            "Aucun modèle configuré : recherche intelligente 100 % hors ligne active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(quickQuestions) { promptQ ->
                                    FilterChip(
                                        selected = state.question == promptQ,
                                        onClick = { viewModel.askWikiAssistant(promptQ) },
                                        label = { Text(promptQ, maxLines = 1) },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = state.question,
                                    onValueChange = viewModel::onQuestionChange,
                                    placeholder = { Text("Posez une question sur l'appli…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wiki_ai_input"),
                                )
                                if (state.isAsking) {
                                    OutlinedButton(
                                        onClick = viewModel::stopAsk,
                                        modifier = Modifier.testTag("wiki_ai_stop"),
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = "Arrêter", modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.askWikiAssistant() },
                                        enabled = state.question.isNotBlank(),
                                        modifier = Modifier.testTag("wiki_ai_send"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Envoyer", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            if (state.isAsking) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = state.aiModelLabel.ifBlank { "Recherche de la réponse…" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            if (!state.aiError.isNullOrBlank()) {
                                Text(
                                    text = state.aiError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.isUsedOfflineFallback) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                )
                            }

                            if (state.aiAnswer.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (state.isUsedOfflineFallback) "Réponse hors ligne" else "Réponse IA · ${state.aiModelLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        ClipboardHelper.copyText(
                                                            context,
                                                            "Wiki MFTH",
                                                            state.aiAnswer,
                                                            vibrate = state.vibrateOnCopy,
                                                            playSound = state.soundFeedbackEnabled,
                                                        )
                                                        scope.launch { snackbarHostState.showSnackbar("Réponse copiée.") }
                                                    },
                                                ) {
                                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copier la réponse", modifier = Modifier.size(18.dp))
                                                }
                                                TextButton(onClick = viewModel::clearAnswer) { Text("Effacer") }
                                            }
                                        }
                                        Text(state.aiAnswer, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.articles.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Search,
                            title = "Aucune fiche trouvée",
                            description = "Essayez un autre mot-clé ou sélectionnez la catégorie « Tout ».",
                            actionLabel = "Tout afficher",
                            onAction = {
                                viewModel.onSearchChange("")
                                viewModel.onSelectCategory(WikiCategory.ALL)
                            },
                        )
                    }
                } else {
                    items(state.articles, key = { it.id }) { article ->
                        val expanded = article.id in expandedIds
                        WikiArticleCard(
                            article = article,
                            expanded = expanded,
                            onToggle = {
                                expandedIds = if (expanded) expandedIds - article.id else expandedIds + article.id
                            },
                            onNavigateTarget = onNavigateTarget,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WikiArticleCard(
    article: WikiArticle,
    expanded: Boolean,
    onToggle: () -> Unit,
    onNavigateTarget: (WikiTargetRoute) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = article.category.labelFr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(article.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Replier" else "Déplier",
                )
            }

            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    article.steps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (article.targetRoute != WikiTargetRoute.NONE && !article.targetLabel.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onNavigateTarget(article.targetRoute) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(article.targetLabel)
                    }
                }
            }
        }
    }
}
