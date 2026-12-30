package com.example.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.companion.AmbientSoundPreset
import com.example.companion.CompanionActivityEntry
import com.example.companion.CompanionNotificationRecord
import com.example.companion.CompanionPersonality
import com.example.companion.MusicPlayerController
import com.example.companion.MusicPlayerState
import com.example.companion.MusicRepeatMode
import com.example.data.prefs.UserPrefs
import com.example.ui.theme.MonoFontFamily
import com.example.util.DateFormatHelper
import com.example.util.LaunchableAppInfo
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompanionMusicTab(
    musicState: MusicPlayerState,
    musicPlayer: MusicPlayerController,
    onAddTracksCount: (Int) -> Unit,
) {
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            musicPlayer.addLocalAudioUris(uris, onAdded = onAddTracksCount)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Icon(
                                Icons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = musicState.currentTrack?.title ?: "Aucune piste sélectionnée",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = musicState.currentTrack?.artist ?: "Choisis une ambiance ou importe tes MP3",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    musicState.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    if (musicState.durationMs > 0L) {
                        Column {
                            Slider(
                                value = musicState.positionMs.toFloat().coerceIn(0f, musicState.durationMs.toFloat()),
                                onValueChange = { musicPlayer.seekTo(it.toLong()) },
                                valueRange = 0f..musicState.durationMs.toFloat().coerceAtLeast(1f),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(formatMs(musicState.positionMs), style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                                Text(formatMs(musicState.durationMs), style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = musicPlayer::toggleShuffle) {
                            Icon(
                                Icons.Outlined.Shuffle,
                                contentDescription = "Aléatoire",
                                tint = if (musicState.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = musicPlayer::previous) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "Précédent")
                        }
                        FilledIconButton(
                            onClick = musicPlayer::togglePlayPause,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("music_play_pause_button"),
                        ) {
                            Icon(
                                if (musicState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (musicState.isPlaying) "Pause" else "Lecture",
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        IconButton(onClick = musicPlayer::next) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Suivant")
                        }
                        IconButton(onClick = musicPlayer::cycleRepeatMode) {
                            Icon(
                                if (musicState.repeatMode == MusicRepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = musicState.repeatMode.labelFr,
                                tint = if (musicState.repeatMode == MusicRepeatMode.OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Text("Volume (${(musicState.volume * 100).toInt()} %)", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = musicState.volume,
                        onValueChange = musicPlayer::setVolume,
                        valueRange = 0f..1f,
                    )

                    Text("Vitesse & minuterie", style = MaterialTheme.typography.labelSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(0.85f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                            FilterChip(
                                selected = kotlin.math.abs(musicState.playbackSpeed - spd) < 0.05f,
                                onClick = { musicPlayer.setPlaybackSpeed(spd) },
                                label = { Text("${spd}x") },
                            )
                        }
                        listOf(0, 10, 20, 30).forEach { mins ->
                            val selected = if (mins == 0) musicState.sleepTimerRemainingSec == 0
                            else musicState.sleepTimerRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60)
                            FilterChip(
                                selected = selected,
                                onClick = { musicPlayer.setSleepTimerMinutes(mins) },
                                leadingIcon = if (mins > 0) {
                                    { Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                } else null,
                                label = {
                                    Text(
                                        if (mins == 0) "Minuterie Off"
                                        else if (musicState.sleepTimerRemainingSec > 0 && selected) "${musicState.sleepTimerRemainingSec / 60 + 1}m"
                                        else "${mins}m"
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Ambiances intégrées (hors ligne)", style = MaterialTheme.typography.titleSmall)
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AmbientSoundPreset.entries.forEach { preset ->
                    val active = musicState.isPlaying && musicState.currentTrack?.ambientPresetName == preset.name
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            if (active) 1.dp else 0.5.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .clickable { musicPlayer.playAmbient(preset) }
                            .testTag("ambient_${preset.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Spa, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column {
                                Text(preset.titleFr, style = MaterialTheme.typography.labelLarge)
                                Text(preset.subtitleFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("File d'attente (${musicState.queue.size})", style = MaterialTheme.typography.titleSmall)
                FilledTonalButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.testTag("music_add_files_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajouter MP3 / Audio")
                }
            }
        }

        items(musicState.queue, key = { it.id }) { track ->
            val isCurrent = musicState.currentTrack?.id == track.id
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { musicPlayer.playTrack(track) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (isCurrent && musicState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            buildString {
                                append(track.artist)
                                if (track.durationMs > 0L) append(" · ${formatMs(track.durationMs)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!track.isAmbient) {
                        IconButton(onClick = { musicPlayer.removeUserTrack(track.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Retirer de la liste")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompanionAppsTab(
    apps: List<LaunchableAppInfo>,
    favoritePackages: Set<String>,
    recentPackages: List<String>,
    onLaunchApp: (LaunchableAppInfo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onNavigateModule: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(apps, search, favoritePackages, recentPackages) {
        val q = search.trim().lowercase()
        apps.filter { q.isBlank() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
            .sortedWith(
                compareByDescending<LaunchableAppInfo> { it.packageName in favoritePackages }
                    .thenBy { idxOrMax(recentPackages, it.packageName) }
                    .thenBy { it.label.lowercase() }
            )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Modules MFTH Planner", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "home" to "Projets",
                    "clipboard" to "Presse-papiers",
                    "providers" to "IA Mode A/B",
                    "templates" to "Modèles",
                    "wiki" to "Wiki",
                    "about" to "Diagnostic",
                    "settings" to "Réglages",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = false,
                        onClick = { onNavigateModule(key) },
                        label = { Text(label) },
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(top = 10.dp))
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Chercher une appli installée (${apps.size})…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Effacer")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        items(filtered, key = { it.packageName }) { app ->
            val isFav = app.packageName in favoritePackages
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLaunchApp(app) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onToggleFavorite(app.packageName) }) {
                        Icon(
                            if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favori",
                            tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Ouvrir", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompanionAutonomyTab(
    prefs: UserPrefs,
    hasNotifPermission: Boolean,
    activityLog: List<CompanionActivityEntry>,
    notifications: List<CompanionNotificationRecord>,
    onNameChange: (String) -> Unit,
    onPersonalityChange: (CompanionPersonality) -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onProactiveChange: (Boolean) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onAutoExecuteChange: (Boolean) -> Unit,
    onSpeakNotifsChange: (Boolean) -> Unit,
    onNotifyClipChange: (Boolean) -> Unit,
    onNotifySystemChange: (Boolean) -> Unit,
    onAutoDuckChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onTriggerNow: () -> Unit,
    onEmitSampleNotif: () -> Unit,
) {
    val context = LocalContext.current
    var nameDraft by remember(prefs.companionName) { mutableStateOf(prefs.companionName) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Identité & personnalité", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                label = { Text("Prénom du compagnon") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { onNameChange(nameDraft) }) { Text("Valider") }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompanionPersonality.entries.forEach { p ->
                FilterChip(
                    selected = prefs.companionPersonality == p,
                    onClick = { onPersonalityChange(p) },
                    label = { Text(p.labelFr) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onTriggerNow, modifier = Modifier.weight(1f).testTag("companion_trigger_now")) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Agir tout seul ⚡")
            }
            OutlinedButton(onClick = onEmitSampleNotif, modifier = Modifier.weight(1f).testTag("companion_notif_now")) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dire notif 🔔")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
            OutlinedButton(
                onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Autoriser les notifications Android")
            }
        }

        HorizontalDivider()
        Text("Comportement autonome", style = MaterialTheme.typography.titleMedium)

        AutonomyToggle("Compagnon actif", "Veille sur tes modules et apparaît à l'accueil", prefs.companionEnabled, onEnabledChange)
        AutonomyToggle("Réactions & initiatives tout seul", "Observe l'activité et propose des choses spontanément", prefs.companionProactiveEnabled, onProactiveChange)
        AutonomyToggle("Parler tout seul (voix TTS)", "Lit ses réactions et notifications à voix haute automatiquement", prefs.companionAutoSpeakEnabled, onAutoSpeakChange)
        AutonomyToggle("Exécuter des micro-actions auto", "Reconnecte PrivateLM et vérifie presse-papiers/projets sans commande", prefs.companionAutoExecuteEnabled, onAutoExecuteChange)
        AutonomyToggle("Dire & poster les notifications", "Annonce et envoie des rappels intelligents MFTH", prefs.companionSpeakNotifications, onSpeakNotifsChange)
        AutonomyToggle("Réagir au presse-papiers", "Commente les liens, codes et extraits capturés", prefs.companionNotifyClipboard, onNotifyClipChange)
        AutonomyToggle("Réagir au réseau & batterie", "Alerte hors ligne, reconnexion et batterie faible", prefs.companionNotifySystem, onNotifySystemChange)
        AutonomyToggle("Baisser la musique quand il parle", "Atténue le volume musical pendant les annonces vocales", prefs.musicAutoDuckOnSpeech, onAutoDuckChange)

        Text("Rythme des initiatives spontanées", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(25, 45, 90, 180).forEach { sec ->
                FilterChip(
                    selected = prefs.companionIntervalSec == sec,
                    onClick = { onIntervalChange(sec) },
                    label = { Text("${sec} s") },
                )
            }
        }

        HorizontalDivider()
        Text("Dernières notifications (${notifications.size})", style = MaterialTheme.typography.titleSmall)
        if (notifications.isEmpty()) {
            Text("Aucune notification émise durant cette session.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            notifications.take(8).forEach { n ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${n.title} · ${DateFormatHelper.formatRelative(n.timestampMs)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(n.body, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        HorizontalDivider()
        Text("Journal autonome (${activityLog.size})", style = MaterialTheme.typography.titleSmall)
        if (activityLog.isEmpty()) {
            Text("Ses actions automatiques apparaîtront ici en direct.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            activityLog.take(15).forEach { act ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("[${act.category}] ${act.title} · ${DateFormatHelper.formatRelative(act.timestampMs)}", style = MaterialTheme.typography.labelMedium)
                        Text(act.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AutonomyToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

private fun idxOrMax(list: List<String>, pkg: String): Int {
    val idx = list.indexOf(pkg)
    return if (idx >= 0) idx else Int.MAX_VALUE
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.FRANCE, "%d:%02d", mins, secs)
}
