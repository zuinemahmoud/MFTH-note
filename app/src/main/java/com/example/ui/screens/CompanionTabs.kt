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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.example.companion.CompanionCopy
import com.example.companion.CompanionNotificationRecord
import com.example.companion.CompanionPersonality
import com.example.companion.DoveOverlayService
import com.example.companion.MusicPlayerController
import com.example.companion.MusicPlayerState
import com.example.companion.MusicRepeatMode
import com.example.companion.MusicTrack
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.i18n.subtitle
import com.example.data.i18n.title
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
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            musicPlayer.addLocalAudioUris(uris, onAdded = onAddTracksCount)
        }
    }
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            musicPlayer.scanAudioFolderUri(treeUri, onResult = onAddTracksCount)
        }
    }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var trackForPlaylistDialog by remember { mutableStateOf<MusicTrack?>(null) }
    val activePlaylist = remember(musicState.playlists, musicState.activePlaylistId) {
        musicState.playlists.firstOrNull { it.id == musicState.activePlaylistId }
    }
    val displayedQueue = musicState.visibleQueue

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = {
                Text(CompanionCopy.t(lang, "Nouvelle playlist", "New playlist", "قائمة تشغيل جديدة"))
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = {
                        Text(CompanionCopy.t(lang, "Ex : Focus matin", "e.g. Morning focus", "مثال: تركيز الصباح"))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val created = musicPlayer.createPlaylist(newPlaylistName)
                        if (created != null) {
                            musicPlayer.selectPlaylist(created.id)
                        }
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    },
                    enabled = newPlaylistName.isNotBlank(),
                    modifier = Modifier.testTag("playlist_create_confirm_button"),
                ) {
                    Text(CompanionCopy.t(lang, "Créer", "Create", "إنشاء"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text(s.common.cancel)
                }
            },
        )
    }

    trackForPlaylistDialog?.let { targetTrack ->
        AlertDialog(
            onDismissRequest = { trackForPlaylistDialog = null },
            title = {
                Text(
                    CompanionCopy.t(
                        lang,
                        "Playlists pour « ${targetTrack.title} »",
                        "Playlists for \"${targetTrack.title}\"",
                        "قوائم التشغيل لـ «${targetTrack.title}»",
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                if (musicState.playlists.isEmpty()) {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Crée d'abord une playlist pour y ranger tes morceaux.",
                            "Create a playlist first to organize your tracks.",
                            "أنشئ قائمة تشغيل أولاً لتنظيم مقاطعك.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        musicState.playlists.forEach { pl ->
                            val included = targetTrack.id in pl.trackIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { musicPlayer.toggleTrackInPlaylist(pl.id, targetTrack.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = included,
                                    onCheckedChange = { musicPlayer.toggleTrackInPlaylist(pl.id, targetTrack.id) },
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "${pl.name} (${pl.trackIds.size})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { trackForPlaylistDialog = null }) {
                    Text(CompanionCopy.t(lang, "Terminé", "Done", "تم"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        trackForPlaylistDialog = null
                        showCreatePlaylistDialog = true
                    },
                ) {
                    Text(CompanionCopy.t(lang, "+ Playlist", "+ Playlist", "+ قائمة"))
                }
            },
        )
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
                                text = musicState.currentTrack?.title ?: s.companion.noTrackSelected,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = musicState.currentTrack?.artist ?: s.companion.emptyTracksHint,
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
                                contentDescription = s.companion.shuffleLabel,
                                tint = if (musicState.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = musicPlayer::previous) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = s.common.previous)
                        }
                        FilledIconButton(
                            onClick = musicPlayer::togglePlayPause,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("music_play_pause_button"),
                        ) {
                            Icon(
                                if (musicState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (musicState.isPlaying) {
                                    CompanionCopy.t(lang, "Pause", "Pause", "إيقاف مؤقت")
                                } else {
                                    CompanionCopy.t(lang, "Lecture", "Play", "تشغيل")
                                },
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        IconButton(onClick = musicPlayer::next) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = s.common.next)
                        }
                        IconButton(onClick = musicPlayer::cycleRepeatMode) {
                            Icon(
                                if (musicState.repeatMode == MusicRepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = musicState.repeatMode.label(lang),
                                tint = if (musicState.repeatMode == MusicRepeatMode.OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (musicState.durationMs > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { musicPlayer.seekRelative(-10_000L) },
                                modifier = Modifier.testTag("music_seek_back_10"),
                            ) {
                                Icon(Icons.Outlined.Replay10, contentDescription = "-10s", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("-10s")
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedButton(
                                onClick = { musicPlayer.seekRelative(10_000L) },
                                modifier = Modifier.testTag("music_seek_fwd_10"),
                            ) {
                                Icon(Icons.Outlined.Forward10, contentDescription = "+10s", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+10s")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${s.companion.volumeLabel} (${(musicState.volume * 100).toInt()} %)", style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { musicPlayer.adjustVolume(-0.1f) },
                                modifier = Modifier.testTag("music_volume_down_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeDown, contentDescription = CompanionCopy.t(lang, "Baisser", "Down", "خفض"))
                            }
                            IconButton(
                                onClick = { musicPlayer.toggleMute() },
                                modifier = Modifier.testTag("music_mute_button"),
                            ) {
                                Icon(
                                    if (musicState.volume <= 0.02f) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = CompanionCopy.t(lang, "Muet", "Mute", "كتم"),
                                    tint = if (musicState.volume <= 0.02f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { musicPlayer.adjustVolume(0.1f) },
                                modifier = Modifier.testTag("music_volume_up_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = CompanionCopy.t(lang, "Monter", "Up", "رفع"))
                            }
                        }
                    }
                    Slider(
                        value = musicState.volume,
                        onValueChange = musicPlayer::setVolume,
                        valueRange = 0f..1f,
                    )

                    Text("${s.companion.speedLabel} & ${s.companion.sleepTimerLabel}", style = MaterialTheme.typography.labelSmall)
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
                                        if (mins == 0) s.companion.sleepTimerOff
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
            Text(s.companion.ambientTitle, style = MaterialTheme.typography.titleSmall)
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
                                Text(preset.title(lang), style = MaterialTheme.typography.labelLarge)
                                Text(preset.subtitle(lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Playlists (${musicState.playlists.size})",
                            "Playlists (${musicState.playlists.size})",
                            "قوائم التشغيل (${musicState.playlists.size})",
                        ),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (activePlaylist != null) {
                        TextButton(
                            onClick = { musicPlayer.deletePlaylist(activePlaylist.id) },
                            modifier = Modifier.testTag("playlist_delete_active_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.common.delete)
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = activePlaylist == null,
                            onClick = { musicPlayer.selectPlaylist(null) },
                            label = {
                                Text(
                                    CompanionCopy.t(
                                        lang,
                                        "Toutes (${musicState.queue.size})",
                                        "All (${musicState.queue.size})",
                                        "الكل (${musicState.queue.size})",
                                    )
                                )
                            },
                            modifier = Modifier.testTag("playlist_chip_all"),
                        )
                    }
                    items(musicState.playlists, key = { it.id }) { pl ->
                        FilterChip(
                            selected = activePlaylist?.id == pl.id,
                            onClick = { musicPlayer.selectPlaylist(pl.id) },
                            label = { Text("${pl.name} (${pl.trackIds.size})") },
                            modifier = Modifier.testTag("playlist_chip_${pl.id}"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showCreatePlaylistDialog = true },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(CompanionCopy.t(lang, "Playlist", "Playlist", "قائمة")) },
                            modifier = Modifier.testTag("playlist_add_button"),
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${s.companion.localTracksTitle} (${displayedQueue.size})", style = MaterialTheme.typography.titleSmall)
                    FilledTonalButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier.testTag("music_add_files_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.companion.importAudioBtn)
                    }
                }
                OutlinedButton(
                    onClick = { folderPicker.launch(MusicPlayerController.buildDownloadsInitialUri()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_scan_downloads_button"),
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Scanner le dossier Download / Musique",
                            "Scan Download / Music folder",
                            "فحص مجلد التنزيلات / الموسيقى",
                        )
                    )
                }
            }
        }

        if (activePlaylist != null && displayedQueue.isEmpty()) {
            item {
                Text(
                    CompanionCopy.t(
                        lang,
                        "Cette playlist est vide — appuie sur l'icône Playlist d'une piste dans « Toutes » pour l'ajouter.",
                        "This playlist is empty—tap the playlist icon on any track in \"All\" to add it.",
                        "هذه القائمة فارغة — اضغط على أيقونة القائمة في أي مقطع ضمن «الكل» لإضافته.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(displayedQueue, key = { it.id }) { track ->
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
                    IconButton(
                        onClick = { trackForPlaylistDialog = track },
                        modifier = Modifier.testTag("music_track_playlist_button_${track.id}"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.PlaylistAdd,
                            contentDescription = CompanionCopy.t(
                                lang,
                                "Ajouter à une playlist",
                                "Add to playlist",
                                "إضافة إلى قائمة تشغيل",
                            ),
                        )
                    }
                    if (!track.isAmbient) {
                        IconButton(onClick = { musicPlayer.removeUserTrack(track.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete)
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
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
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
            Text(
                CompanionCopy.t(lang, "Modules MFTH Planner", "MFTH Planner Modules", "وحدات MFTH Planner"),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "home" to s.home.projectsTitle,
                    "clipboard" to s.clipboard.title,
                    "providers" to CompanionCopy.t(lang, "IA Mode A/B", "AI Mode A/B", "الذكاء A/B"),
                    "templates" to s.providers.templatesTitle,
                    "ai_actions" to CompanionCopy.t(lang, "Actions IA", "AI Actions", "إجراءات الذكاء"),
                    "trash" to CompanionCopy.t(lang, "Corbeille", "Trash", "المهملات"),
                    "wiki" to CompanionCopy.t(lang, "Wiki", "Wiki", "الدليل"),
                    "about" to CompanionCopy.t(lang, "Diagnostic", "Diagnostics", "التشخيص"),
                    "settings" to s.settings.title,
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
                placeholder = { Text("${s.companion.searchAppsHint} (${apps.size})") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.clear)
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
                            contentDescription = s.common.favorite,
                            tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = s.common.open, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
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
    onSystemOverlayChange: (Boolean) -> Unit = {},
    onDictationAiCleanupChange: (Boolean) -> Unit = {},
    onDictationAutoCopyChange: (Boolean) -> Unit = {},
    onDictationHandsFreeChange: (Boolean) -> Unit = {},
    onAddMemory: (String) -> Unit = {},
    onDeleteMemory: (String) -> Unit = {},
    onClearMemories: () -> Unit = {},
    onTriggerNow: () -> Unit,
    onEmitSampleNotif: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var nameDraft by remember(prefs.companionName) { mutableStateOf(prefs.companionName) }
    var memoryDraft by remember { mutableStateOf("") }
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
        Text(
            CompanionCopy.t(lang, "Identité & personnalité", "Identity & personality", "الهوية والشخصية"),
            style = MaterialTheme.typography.titleMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                label = { Text(s.companion.companionNameLabel) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { onNameChange(nameDraft) }) { Text(s.common.save) }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompanionPersonality.entries.forEach { p ->
                FilterChip(
                    selected = prefs.companionPersonality == p,
                    onClick = { onPersonalityChange(p) },
                    label = { Text(p.label(lang)) },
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
                Text(s.companion.triggerThoughtNow)
            }
            OutlinedButton(onClick = onEmitSampleNotif, modifier = Modifier.weight(1f).testTag("companion_notif_now")) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.companion.notifReadLatest)
            }
        }

        val appContext = LocalContext.current
        FilledTonalButton(
            onClick = {
                val posted = (appContext.applicationContext as com.example.MfthApplication)
                    .container.companionNotificationHelper
                    .postQuickVoiceShortcutNotification(
                        companionName = prefs.companionName.ifBlank { "Dove" },
                        lang = lang,
                    )
                if (!posted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("companion_pin_voice_notif_button"),
        ) {
            Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                CompanionCopy.t(
                    lang,
                    "Épingler le raccourci vocal Dove en notification",
                    "Pin Dove voice shortcut in notification shade",
                    "تثبيت اختصار صوت Dove في الإشعارات",
                )
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
            OutlinedButton(
                onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(s.companion.notifAccessGrant)
            }
        }

        HorizontalDivider()
        Text(s.companion.lifeSettingsTitle, style = MaterialTheme.typography.titleMedium)

        AutonomyToggle(
            s.companion.statusActive,
            CompanionCopy.t(lang, "Veille sur tes modules et apparaît à l'accueil", "Watches your modules and appears on Home", "يراقب وحداتك ويظهر في الرئيسية"),
            prefs.companionEnabled,
            onEnabledChange,
        )
        AutonomyToggle(
            s.companion.proactiveToggle,
            CompanionCopy.t(lang, "Observe l'activité et propose des choses spontanément", "Observes activity and suggests things spontaneously", "يلاحظ نشاطك ويقترح أموراً عفوياً"),
            prefs.companionProactiveEnabled,
            onProactiveChange,
        )
        AutonomyToggle(
            s.companion.autoSpeakToggle,
            CompanionCopy.t(lang, "Lit ses réactions et notifications à voix haute automatiquement", "Speaks reactions and notifications aloud automatically", "ينطق ردوده وإشعاراته تلقائياً بصوت مسموع"),
            prefs.companionAutoSpeakEnabled,
            onAutoSpeakChange,
        )
        AutonomyToggle(
            s.companion.autoExecuteToggle,
            CompanionCopy.t(lang, "Reconnecte PrivateLM et vérifie presse-papiers/projets sans commande", "Reconnects PrivateLM and checks clipboard/projects automatically", "يعيد ربط PrivateLM ويتحقق من الحافظة والمشاريع تلقائياً"),
            prefs.companionAutoExecuteEnabled,
            onAutoExecuteChange,
        )
        AutonomyToggle(
            s.companion.speakNotifsToggle,
            CompanionCopy.t(lang, "Annonce et envoie des rappels intelligents MFTH", "Announces and posts smart MFTH reminders", "يعلن ويرسل تذكيرات ذكية"),
            prefs.companionSpeakNotifications,
            onSpeakNotifsChange,
        )
        AutonomyToggle(
            s.companion.notifyClipboardToggle,
            CompanionCopy.t(lang, "Commente les liens, codes et extraits capturés", "Comments on captured links, code, and snippets", "يعلّق على الروابط والأكواد والمقتطفات الملتقطة"),
            prefs.companionNotifyClipboard,
            onNotifyClipChange,
        )
        AutonomyToggle(
            s.companion.notifySystemToggle,
            CompanionCopy.t(lang, "Alerte hors ligne, reconnexion et batterie faible", "Alerts on offline state, reconnect, and low battery", "ينبّه عند الانقطاع أو إعادة الاتصال وانخفاض البطارية"),
            prefs.companionNotifySystem,
            onNotifySystemChange,
        )
        AutonomyToggle(
            s.companion.duckingLabel,
            CompanionCopy.t(lang, "Atténue le volume musical pendant les annonces vocales", "Lowers music volume during spoken announcements", "يخفض صوت الموسيقى أثناء الكلام"),
            prefs.musicAutoDuckOnSpeech,
            onAutoDuckChange,
        )

        val overlayGranted = DoveOverlayService.canDrawOverlays(appContext)
        AutonomyToggle(
            title = CompanionCopy.t(
                lang,
                "Bulle flottante en arrière-plan",
                "Floating bubble over other apps",
                "فقاعة عائمة فوق التطبيقات الأخرى",
            ),
            subtitle = if (overlayGranted) {
                CompanionCopy.t(
                    lang,
                    "Affiche Dove par-dessus les autres applis (appuie pour parler, appui long pour masquer).",
                    "Shows Dove over other apps (tap to talk, long-press to hide).",
                    "يُظهر Dove فوق التطبيقات (اضغط للتحدث، مطولاً للإخفاء).",
                )
            } else {
                CompanionCopy.t(
                    lang,
                    "Autorisation « Afficher par-dessus » requise — toucher pour ouvrir les réglages Android.",
                    "\"Display over other apps\" permission needed—tap to open Android settings.",
                    "يتطلب إذن «العرض فوق التطبيقات» — اضغط لفتح إعدادات أندرويد.",
                )
            },
            checked = prefs.systemOverlayEnabled && overlayGranted,
            onCheckedChange = { enable ->
                if (enable) {
                    if (DoveOverlayService.canDrawOverlays(appContext)) {
                        onSystemOverlayChange(true)
                        DoveOverlayService.start(appContext)
                    } else {
                        onSystemOverlayChange(true)
                        android.widget.Toast.makeText(
                            appContext,
                            CompanionCopy.t(
                                lang,
                                "Active « Autoriser la superposition » puis reviens dans MFTH Planner.",
                                "Enable \"Allow display over other apps\", then return to MFTH Planner.",
                                "فعّل «السماح بالعرض فوق التطبيقات» ثم ارجع للتطبيق.",
                            ),
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                        runCatching { appContext.startActivity(DoveOverlayService.buildOverlaySettingsIntent(appContext)) }
                    }
                } else {
                    onSystemOverlayChange(false)
                    DoveOverlayService.stop(appContext)
                }
            },
        )

        HorizontalDivider()
        Text(
            CompanionCopy.t(lang, "Dictée vocale intelligente", "Smart voice dictation", "الإملاء الصوتي الذكي"),
            style = MaterialTheme.typography.titleMedium,
        )
        AutonomyToggle(
            CompanionCopy.t(lang, "Dictée mains libres continue", "Hands-free continuous dictation", "إملاء متواصل بدون استخدام اليدين"),
            CompanionCopy.t(
                lang,
                "Garde le micro ouvert jusqu'à « arrête dicter » (permission RECORD_AUDIO optionnelle).",
                "Keeps the mic listening until you say \"stop dictating\" (optional RECORD_AUDIO).",
                "يبقي الميكروفون مفتوحاً حتى تقول «توقف عن الإملاء».",
            ),
            prefs.dictationHandsFreeEnabled,
            onDictationHandsFreeChange,
        )
        AutonomyToggle(
            CompanionCopy.t(lang, "Nettoyage & titre IA en fin de dictée", "AI cleanup & title after dictation", "تنظيف وعنوان بالذكاء بعد الإملاء"),
            CompanionCopy.t(
                lang,
                "Corrige ponctuation/fluidité et propose un titre clair (fallback local hors ligne).",
                "Fixes punctuation/flow and suggests a clear title (local offline fallback).",
                "يصحّح علامات الترقيم ويقترح عنواناً واضحاً.",
            ),
            prefs.dictationAiCleanup,
            onDictationAiCleanupChange,
        )
        AutonomyToggle(
            CompanionCopy.t(lang, "Copie automatique au presse-papiers", "Auto-copy to clipboard", "نسخ تلقائي إلى الحافظة"),
            CompanionCopy.t(
                lang,
                "Copie chaque dictée enregistrée et l'ajoute au projet « Dictées vocales Dove ».",
                "Copies every saved dictation and files it in \"Dove Voice Dictations\".",
                "ينسخ كل إملاء محفوظ ويحفظه في مشروع «إملاءات Dove الصوتية».",
            ),
            prefs.dictationAutoCopy,
            onDictationAutoCopyChange,
        )

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    CompanionCopy.t(
                        lang,
                        "Mémoire locale de Dove (${prefs.companionMemories.size})",
                        "Dove local memory (${prefs.companionMemories.size})",
                        "ذاكرة Dove المحلية (${prefs.companionMemories.size})",
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (prefs.companionMemories.isNotEmpty()) {
                TextButton(
                    onClick = onClearMemories,
                    modifier = Modifier.testTag("memory_clear_all_button"),
                ) {
                    Text(CompanionCopy.t(lang, "Tout effacer", "Clear all", "مسح الكل"))
                }
            }
        }
        Text(
            CompanionCopy.t(
                lang,
                "Dis « souviens-toi que… » ou ajoute tes préférences ici : Dove s'en sert pour te répondre naturellement (100 % local).",
                "Say \"remember that…\" or add preferences here: Dove uses them to reply naturally (100% local).",
                "قل «تذكر أن…» أو أضف تفضيلاتك هنا ليستخدمها Dove في ردوده (محلي 100%).",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = memoryDraft,
                onValueChange = { memoryDraft = it },
                placeholder = {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Ex : je préfère des réponses courtes",
                            "e.g. I prefer concise answers",
                            "مثال: أفضل ردوداً مختصرة",
                        )
                    )
                },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("memory_add_input"),
            )
            Button(
                onClick = {
                    if (memoryDraft.isNotBlank()) {
                        onAddMemory(memoryDraft)
                        memoryDraft = ""
                    }
                },
                enabled = memoryDraft.isNotBlank(),
                modifier = Modifier.testTag("memory_add_button"),
            ) {
                Text(CompanionCopy.t(lang, "Ajouter", "Add", "إضافة"))
            }
        }
        if (prefs.companionMemories.isEmpty()) {
            Text(
                CompanionCopy.t(
                    lang,
                    "Aucun souvenir enregistré pour le moment.",
                    "No memories saved yet.",
                    "لا توجد ذكريات محفوظة بعد.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            prefs.companionMemories.forEach { entry ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onDeleteMemory(entry.id) },
                            modifier = Modifier.testTag("memory_delete_${entry.id}"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete)
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Text("${s.companion.intervalLabel} (${prefs.companionIntervalSec} s)", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(25, 45, 90, 180).forEach { sec ->
                FilterChip(
                    selected = prefs.companionIntervalSec == sec,
                    onClick = { onIntervalChange(sec) },
                    label = { Text("${sec}s") },
                )
            }
        }

        HorizontalDivider()
        Text(
            CompanionCopy.t(lang, "Dernières notifications (${notifications.size})", "Recent notifications (${notifications.size})", "آخر الإشعارات (${notifications.size})"),
            style = MaterialTheme.typography.titleSmall,
        )
        if (notifications.isEmpty()) {
            Text(s.companion.notifEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            notifications.take(8).forEach { n ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${n.title} · ${DateFormatHelper.formatRelative(n.timestampMs, lang)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(n.body, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        HorizontalDivider()
        Text("${s.companion.lifeLogTitle} (${activityLog.size})", style = MaterialTheme.typography.titleSmall)
        if (activityLog.isEmpty()) {
            Text(
                CompanionCopy.t(lang, "Ses actions automatiques apparaîtront ici en direct.", "Autonomous actions will appear here live.", "ستظهر إجراءاته التلقائية هنا مباشرة."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            activityLog.take(15).forEach { act ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("[${act.category}] ${act.title} · ${DateFormatHelper.formatRelative(act.timestampMs, lang)}", style = MaterialTheme.typography.labelMedium)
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
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
