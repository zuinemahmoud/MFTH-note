package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.model.ThemePalette
import com.example.ui.theme.MonoFontFamily
import com.example.util.AppErrorLog
import com.example.util.ClipboardHelper
import com.example.util.DateFormatHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenWiki: () -> Unit,
    onReplayTutorial: () -> Unit,
) {
    val entries by AppErrorLog.entries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("À propos & diagnostic") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Identité MFTH Studio
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("MFTH Planner", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Label MFTH Studio · Développé par Mahmoud (MFTH)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Version ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) · Hors ligne d'abord · Zéro pisteurs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenWiki, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Wiki interactif")
                }
                OutlinedButton(
                    onClick = {
                        onReplayTutorial()
                        scope.launch { snackbarHostState.showSnackbar("Tutoriel prêt à l'accueil.") }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Revoir le tutoriel")
                }
            }

            HorizontalDivider()
            Text("Nouveautés de cette version", style = MaterialTheme.typography.titleMedium)

            val changelog = remember {
                listOf(
                    "Bulle flottante & productivité avancée : bouton déplaçable toujours visible avec 3 onglets — Copier (retouche rapide, bouton « ⚡ Injecter » dans la case active via accessibilité, lecture et envoi vers MFTH), Sites (mémorisation automatique des liens visités, favoris & compteur) et Fenêtres (boutons système 🗂️ Récents, ◀ Retour, 🏠 Accueil, détection de la fenêtre active et basculement au premier plan).",
                    "Couche IA consolidée (Mode A / Mode B) : normalisation IPv6 [::1]:port pour le scan local, réinitialisation propre avant nouvel essai 429/5xx, annulation immédiate sur assemblage découpé et 5e préréglage système (« Synthèse & décision »).",
                    "Thèmes, confort & Wiki : ${ThemePalette.entries.size} palettes clair/sombre (+ Fjord & Pin, Graphite & Agrume), 21 fiches Wiki hors ligne (+ bulle flottante, profils/secours IA et diagnostic anonymisé), retours sonores/haptiques unifiés sur Projet et Assistant.",
                    "Nouveau lot Bibliothèque (sans doublon) : 16 modèles de projet (+ Formation & atelier, Produit & roadmap), 22 actions IA (+ Vulgariser, Critères d'acceptation) et 19 presets (+ Rétrospective d'itération, Audit sécurité & permissions, Micro-textes d'interface).",
                    "Sécurité & confidentialité renforcées : initialisation Keystore synchronisée (sans course critique), masquage élargi dans le journal d'erreurs et la détection du presse-papiers (GitHub PAT, GitLab, AWS, Slack, HuggingFace, npm, JWT et clés privées PEM).",
                    "Fiabilité & CI : nettoyage presse-papiers centralisé dans le Popup intelligent, déduplication intra-fichier renforcée lors des imports JSON et tests unitaires exécutés avant la compilation de l'APK dans GitHub Actions.",
                )
            }
            changelog.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(item, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Text("Journal d'erreurs interne (${entries.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { AppErrorLog.clear() }) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Effacer")
                    }
                }
            }

            Text(
                text = "Les clés API et jetons sont masqués automatiquement avant toute écriture dans ce journal.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val report = AppErrorLog.exportTextReport(BuildConfig.VERSION_NAME)
                        ClipboardHelper.copyText(context, "Journal MFTH Planner", report, vibrate = true)
                        scope.launch { snackbarHostState.showSnackbar("Rapport copié dans le presse-papiers.") }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copier rapport")
                }
                OutlinedButton(
                    onClick = {
                        val report = AppErrorLog.exportTextReport(BuildConfig.VERSION_NAME)
                        val shared = ClipboardHelper.shareText(context, "Journal MFTH Planner", report)
                        if (!shared) {
                            scope.launch { snackbarHostState.showSnackbar("Aucune application de partage trouvée.") }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Partager")
                }
            }

            if (entries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Aucune erreur enregistrée durant cette session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                entries.take(30).forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "[${entry.severity.labelFr}] ${entry.tag}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = DateFormatHelper.formatRelative(entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(entry.message, style = MaterialTheme.typography.bodySmall)
                            if (entry.details.isNotBlank()) {
                                Text(
                                    text = entry.details,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.padding(bottom = 18.dp))
        }
    }
}
