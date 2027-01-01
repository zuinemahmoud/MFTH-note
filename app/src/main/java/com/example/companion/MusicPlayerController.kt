package com.example.companion

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.i18n.title
import com.example.data.model.AppLanguage
import com.example.data.prefs.AppPreferences
import com.example.util.AppErrorLog
import com.example.util.ErrorSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class MusicPlayerState(
    val queue: List<MusicTrack> = emptyList(),
    val currentTrack: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val shuffle: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.ALL,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val isDucked: Boolean = false,
    val errorMessage: String? = null,
    val playlists: List<MusicPlaylist> = emptyList(),
    val activePlaylistId: String? = null,
) {
    val visibleQueue: List<MusicTrack>
        get() {
            val pid = activePlaylistId ?: return queue
            val playlist = playlists.firstOrNull { it.id == pid } ?: return queue
            val idSet = playlist.trackIds.toSet()
            return queue.filter { it.id in idSet }
        }
}

sealed interface MusicPlayerEvent {
    data class TrackStarted(val track: MusicTrack) : MusicPlayerEvent
    data object SleepTimerFinished : MusicPlayerEvent
    data class Error(val message: String) : MusicPlayerEvent
}

/**
 * Lecteur audio intégré autonome :
 * - Lit les fichiers audio locaux (MP3/M4A/FLAC/OGG/WAV) via SAF sans permission stockage.
 * - Génère 4 ambiances sonores natives (Pluie douce, Focus Lo-Fi, Halo Zen, Nuit étoilée) via AudioTrack.
 * - Gère playlist, aléatoire, répétition, vitesse, minuterie de sommeil et atténuation vocale (ducking).
 */
class MusicPlayerController(
    context: Context,
    private val prefs: AppPreferences,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext

    companion object {
        private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "ogg", "wav", "opus", "webm")
        private const val MAX_SCAN_DEPTH = 3
        private const val MAX_SCAN_TRACKS = 200

        fun isSupportedAudioFile(displayName: String, mimeType: String?): Boolean {
            if (!mimeType.isNullOrBlank() && mimeType.startsWith("audio/", ignoreCase = true)) {
                return true
            }
            val ext = displayName.substringAfterLast('.', "").lowercase()
            return ext in AUDIO_EXTENSIONS
        }

        fun buildDownloadsInitialUri(): Uri? {
            return runCatching {
                DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:Download",
                )
            }.getOrNull()
        }
    }

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MusicPlayerEvent>(extraBufferCapacity = 12)
    val events: SharedFlow<MusicPlayerEvent> = _events.asSharedFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var ambientJob: Job? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    @Volatile
    private var activeAmbientTrack: AudioTrack? = null

    @Volatile
    private var volumeBeforeMute: Float = 0.85f

    @Volatile
    private var currentLang: AppLanguage = AppLanguage.FR

    init {
        scope.launch {
            prefs.prefsFlow.collect { p ->
                val resolved = p.appLanguage.resolve()
                currentLang = resolved
                val combined = buildQueue(p.musicTracks, resolved)
                _state.update { cur ->
                    val currentId = cur.currentTrack?.id
                    val resolvedCurrent = combined.firstOrNull { it.id == currentId }
                        ?: cur.currentTrack?.takeIf { it.id in combined.map { t -> t.id } }
                    cur.copy(
                        queue = combined,
                        currentTrack = resolvedCurrent ?: combined.firstOrNull(),
                        volume = p.musicVolume,
                        shuffle = p.musicShuffle,
                        repeatMode = p.musicRepeatMode,
                        playbackSpeed = p.musicPlaybackSpeed,
                        playlists = p.musicPlaylists,
                        activePlaylistId = p.activePlaylistId?.takeIf { pid -> p.musicPlaylists.any { it.id == pid } },
                    )
                }
                applyEffectiveVolume()
            }
        }
    }

    fun createPlaylist(name: String): MusicPlaylist? {
        val clean = name.trim().take(48)
        if (clean.isBlank()) return null
        val playlist = MusicPlaylist(id = "pl_${UUID.randomUUID()}", name = clean)
        scope.launch {
            val cur = prefs.prefsFlow.first().musicPlaylists
            prefs.setMusicPlaylists(cur + playlist)
        }
        return playlist
    }

    fun deletePlaylist(playlistId: String) {
        scope.launch {
            val p = prefs.prefsFlow.first()
            prefs.setMusicPlaylists(p.musicPlaylists.filterNot { it.id == playlistId })
            if (p.activePlaylistId == playlistId) {
                prefs.setActivePlaylistId(null)
            }
        }
    }

    fun selectPlaylist(playlistId: String?) {
        scope.launch {
            prefs.setActivePlaylistId(playlistId)
        }
    }

    fun toggleTrackInPlaylist(playlistId: String, trackId: String) {
        scope.launch {
            val cur = prefs.prefsFlow.first().musicPlaylists
            val updated = cur.map { pl ->
                if (pl.id != playlistId) pl
                else if (trackId in pl.trackIds) pl.copy(trackIds = pl.trackIds - trackId)
                else pl.copy(trackIds = pl.trackIds + trackId)
            }
            prefs.setMusicPlaylists(updated)
        }
    }

    private fun buildQueue(userTracks: List<MusicTrack>, lang: AppLanguage): List<MusicTrack> {
        val artistLabel = when (lang.resolve()) {
            AppLanguage.EN -> "Built-in ambiance"
            AppLanguage.AR -> "أجواء مدمجة"
            else -> "Ambiance intégrée"
        }
        val builtInAmbients = AmbientSoundPreset.entries.map { preset ->
            MusicTrack(
                id = preset.id,
                title = preset.title(lang),
                artist = artistLabel,
                durationMs = 0L,
                ambientPresetName = preset.name,
            )
        }
        return userTracks + builtInAmbients
    }

    fun addLocalAudioUris(uris: List<Uri>, onAdded: (Int) -> Unit = {}) {
        if (uris.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val newTracks = mutableListOf<MusicTrack>()
            for (uri in uris) {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                val track = extractTrackMetadata(uri)
                if (track != null) newTracks += track
            }
            if (newTracks.isNotEmpty()) {
                val existing = prefs.prefsFlow.first().musicTracks
                val existingUris = existing.map { it.uriString }.toSet()
                val unique = newTracks.filter { it.uriString !in existingUris }
                if (unique.isNotEmpty()) {
                    prefs.setMusicTracks(existing + unique)
                }
                withContext(Dispatchers.Main) {
                    onAdded(unique.size)
                }
            } else {
                withContext(Dispatchers.Main) { onAdded(0) }
            }
        }
    }

    /**
     * Scanne récursivement un dossier choisi via Storage Access Framework (ex: Download)
     * sans aucune permission de stockage, et ajoute les fichiers audio trouvés à la file.
     */
    fun scanAudioFolderUri(treeUri: Uri, onResult: (Int) -> Unit = {}) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            if (rootDocId.isNullOrBlank()) {
                withContext(Dispatchers.Main) { onResult(0) }
                return@launch
            }

            val foundUris = mutableListOf<Uri>()
            collectAudioDocuments(
                treeUri = treeUri,
                parentDocId = rootDocId,
                depth = 0,
                out = foundUris,
            )

            if (foundUris.isEmpty()) {
                withContext(Dispatchers.Main) { onResult(0) }
                return@launch
            }

            val existing = prefs.prefsFlow.first().musicTracks
            val existingUris = existing.map { it.uriString }.toSet()
            val newTracks = mutableListOf<MusicTrack>()
            for (uri in foundUris) {
                if (uri.toString() in existingUris) continue
                extractTrackMetadata(uri)?.let { newTracks += it }
            }
            if (newTracks.isNotEmpty()) {
                prefs.setMusicTracks(existing + newTracks)
            }
            withContext(Dispatchers.Main) { onResult(newTracks.size) }
        }
    }

    private fun collectAudioDocuments(
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        out: MutableList<Uri>,
    ) {
        if (depth > MAX_SCAN_DEPTH || out.size >= MAX_SCAN_TRACKS) return
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        }.getOrNull() ?: return
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        runCatching {
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext() && out.size < MAX_SCAN_TRACKS) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    if (docId.isBlank()) continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        collectAudioDocuments(treeUri, docId, depth + 1, out)
                    } else if (isSupportedAudioFile(name, mime)) {
                        runCatching {
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        }.getOrNull()?.let { out += it }
                    }
                }
            }
        }
    }

    fun removeUserTrack(trackId: String) {
        scope.launch {
            val cur = prefs.prefsFlow.first().musicTracks
            val updated = cur.filterNot { it.id == trackId }
            prefs.setMusicTracks(updated)
            if (_state.value.currentTrack?.id == trackId) {
                stop()
            }
        }
    }

    fun playDefaultOrResume() {
        val cur = _state.value
        if (cur.isPlaying) return
        if (cur.currentTrack != null && mediaPlayer != null && !cur.currentTrack.isAmbient) {
            runCatching {
                mediaPlayer?.start()
                _state.update { it.copy(isPlaying = true, errorMessage = null) }
                startProgressLoop()
            }.onFailure {
                playTrack(cur.currentTrack)
            }
            return
        }
        val target = cur.currentTrack
            ?: cur.queue.firstOrNull { !it.isAmbient }
            ?: cur.queue.firstOrNull()
            ?: return
        playTrack(target)
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (cur.isPlaying) {
            pause()
        } else {
            playDefaultOrResume()
        }
    }

    fun pause() {
        stopAmbientEngine()
        progressJob?.cancel()
        progressJob = null
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        _state.update { it.copy(isPlaying = false, isPreparing = false) }
    }

    fun stop() {
        stopAmbientEngine()
        releaseMediaPlayer()
        progressJob?.cancel()
        progressJob = null
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update {
            it.copy(
                isPlaying = false,
                isPreparing = false,
                positionMs = 0L,
                sleepTimerRemainingSec = 0,
            )
        }
    }

    fun playAmbient(preset: AmbientSoundPreset) {
        val lang = currentLang
        val artistLabel = when (lang.resolve()) {
            AppLanguage.EN -> "Built-in ambiance"
            AppLanguage.AR -> "أجواء مدمجة"
            else -> "Ambiance intégrée"
        }
        val track = _state.value.queue.firstOrNull { it.ambientPresetName == preset.name }
            ?: MusicTrack(
                id = preset.id,
                title = preset.title(lang),
                artist = artistLabel,
                ambientPresetName = preset.name,
            )
        playTrack(track)
    }

    fun playTrackById(trackId: String) {
        val found = _state.value.queue.firstOrNull { it.id == trackId } ?: return
        playTrack(found)
    }

    fun playTrack(track: MusicTrack) {
        stopAmbientEngine()
        releaseMediaPlayer()
        progressJob?.cancel()
        progressJob = null

        _state.update {
            it.copy(
                currentTrack = track,
                isPlaying = false,
                isPreparing = true,
                positionMs = 0L,
                durationMs = track.durationMs,
                errorMessage = null,
            )
        }

        val preset = track.ambientPresetName?.let { name ->
            AmbientSoundPreset.entries.firstOrNull { it.name == name }
        }
        if (preset != null) {
            startAmbientEngine(preset, track)
            return
        }

        val uri = runCatching { Uri.parse(track.uriString) }.getOrNull()
        if (uri == null) {
            val msg = when (currentLang) {
                AppLanguage.EN -> "Audio source not found."
                AppLanguage.AR -> "مصدر الصوت غير موجود."
                else -> "Source audio introuvable."
            }
            _state.update { it.copy(isPreparing = false, errorMessage = msg) }
            return
        }

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(appContext, uri)
                setOnPreparedListener { player ->
                    applyEffectiveVolumeTo(player)
                    runCatching {
                        val speed = _state.value.playbackSpeed.coerceIn(0.5f, 1.75f)
                        if (speed != 1.0f) {
                            player.playbackParams = player.playbackParams.setSpeed(speed)
                        }
                    }
                    player.start()
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isPlaying = true,
                            durationMs = player.duration.toLong().coerceAtLeast(track.durationMs),
                            errorMessage = null,
                        )
                    }
                    startProgressLoop()
                    _events.tryEmit(MusicPlayerEvent.TrackStarted(track))
                }
                setOnCompletionListener {
                    handleTrackCompleted()
                }
                setOnErrorListener { _, what, extra ->
                    AppErrorLog.record(
                        "MusicPlayer",
                        "Playback error for ${track.title} ($what/$extra)",
                        severity = ErrorSeverity.WARNING,
                    )
                    val msg = when (currentLang) {
                        AppLanguage.EN -> "Unable to play \"${track.title}\"."
                        AppLanguage.AR -> "تعذر تشغيل «${track.title}»."
                        else -> "Impossible de lire « ${track.title} »."
                    }
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isPlaying = false,
                            errorMessage = msg,
                        )
                    }
                    _events.tryEmit(MusicPlayerEvent.Error(msg))
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure { err ->
            AppErrorLog.record("MusicPlayer", "Cannot open audio file", err, ErrorSeverity.WARNING)
            val msg = when (currentLang) {
                AppLanguage.EN -> "File unreachable (re-import if moved)."
                AppLanguage.AR -> "تعذر الوصول إلى الملف (أعد استيراده إذا نُقل)."
                else -> "Fichier inaccessible (réimportez-le si déplacé)."
            }
            _state.update {
                it.copy(
                    isPreparing = false,
                    isPlaying = false,
                    errorMessage = msg,
                )
            }
        }
    }

    fun next() {
        val cur = _state.value
        val list = cur.visibleQueue.ifEmpty { cur.queue }
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == cur.currentTrack?.id }
        val nextTrack = if (cur.shuffle && list.size > 1) {
            val pool = list.filter { it.id != cur.currentTrack?.id }
            pool.random()
        } else {
            val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % list.size
            list[nextIdx]
        }
        playTrack(nextTrack)
    }

    fun previous() {
        val cur = _state.value
        if (cur.positionMs > 4000L && mediaPlayer != null) {
            seekTo(0L)
            return
        }
        val list = cur.visibleQueue.ifEmpty { cur.queue }
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == cur.currentTrack?.id }
        val prevIdx = if (currentIdx <= 0) list.lastIndex else currentIdx - 1
        playTrack(list[prevIdx])
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        runCatching {
            mp.seekTo(clamped.toInt())
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    fun seekRelative(deltaMs: Long) {
        val cur = _state.value
        if (cur.durationMs <= 0L || mediaPlayer == null) return
        seekTo(cur.positionMs + deltaMs)
    }

    fun restartCurrent() {
        val cur = _state.value.currentTrack ?: return
        if (mediaPlayer != null && !cur.isAmbient) {
            seekTo(0L)
            if (!_state.value.isPlaying) {
                runCatching { mediaPlayer?.start() }
                _state.update { it.copy(isPlaying = true) }
            }
        } else {
            playTrack(cur)
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped > 0.02f) volumeBeforeMute = clamped
        _state.update { it.copy(volume = clamped) }
        applyEffectiveVolume()
        scope.launch { prefs.setMusicVolume(clamped) }
    }

    fun adjustVolume(delta: Float): Int {
        val next = (_state.value.volume + delta).coerceIn(0f, 1f)
        setVolume(next)
        return (next * 100f).toInt()
    }

    fun toggleMute(): Boolean {
        val curVol = _state.value.volume
        return if (curVol > 0.02f) {
            volumeBeforeMute = curVol
            setVolume(0f)
            true
        } else {
            setVolume(volumeBeforeMute.coerceAtLeast(0.35f))
            false
        }
    }

    fun playPlaylistByQuery(rawQuery: String): MusicPlaylist? {
        val q = CompanionCommandParser.normalize(rawQuery)
        if (q.isBlank()) return null
        val cur = _state.value
        val pl = cur.playlists.firstOrNull {
            CompanionCommandParser.normalize(it.name) == q ||
                CompanionCommandParser.normalize(it.name).contains(q)
        } ?: return null
        selectPlaylist(pl.id)
        val idSet = pl.trackIds.toSet()
        val firstTrack = cur.queue.firstOrNull { it.id in idSet }
        if (firstTrack != null) {
            playTrack(firstTrack)
        }
        return pl
    }

    fun toggleShuffle() {
        val nextVal = !_state.value.shuffle
        _state.update { it.copy(shuffle = nextVal) }
        scope.launch { prefs.setMusicShuffle(nextVal) }
    }

    fun cycleRepeatMode() {
        val modes = MusicRepeatMode.entries
        val curIdx = modes.indexOf(_state.value.repeatMode)
        val nextMode = modes[(curIdx + 1) % modes.size]
        _state.update { it.copy(repeatMode = nextMode) }
        scope.launch { prefs.setMusicRepeatMode(nextMode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 1.75f)
        _state.update { it.copy(playbackSpeed = clamped) }
        runCatching {
            val mp = mediaPlayer
            if (mp != null && _state.value.isPlaying) {
                mp.playbackParams = mp.playbackParams.setSpeed(clamped)
            }
        }
        scope.launch { prefs.setMusicPlaybackSpeed(clamped) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        val totalSec = minutes.coerceIn(1, 180) * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0 && isActive) {
                pause()
                _events.tryEmit(MusicPlayerEvent.SleepTimerFinished)
            }
        }
    }

    fun setSpeechDucking(duck: Boolean) {
        if (_state.value.isDucked == duck) return
        _state.update { it.copy(isDucked = duck) }
        applyEffectiveVolume()
    }

    private fun handleTrackCompleted() {
        val cur = _state.value
        when (cur.repeatMode) {
            MusicRepeatMode.ONE -> cur.currentTrack?.let { playTrack(it) }
            MusicRepeatMode.ALL -> next()
            MusicRepeatMode.OFF -> {
                val list = cur.queue
                val idx = list.indexOfFirst { it.id == cur.currentTrack?.id }
                if (idx in 0 until list.lastIndex) {
                    next()
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && _state.value.isPlaying) {
                    val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                    _state.update { it.copy(positionMs = pos) }
                }
                delay(500L)
            }
        }
    }

    private fun effectiveVolume(): Float {
        val st = _state.value
        return (if (st.isDucked) st.volume * 0.20f else st.volume).coerceIn(0f, 1f)
    }

    private fun applyEffectiveVolume() {
        val v = effectiveVolume()
        mediaPlayer?.let { mp ->
            runCatching { mp.setVolume(v, v) }
        }
        activeAmbientTrack?.let { at ->
            runCatching { at.setVolume(v) }
        }
    }

    private fun applyEffectiveVolumeTo(mp: MediaPlayer) {
        val v = effectiveVolume()
        runCatching { mp.setVolume(v, v) }
    }

    private fun startAmbientEngine(preset: AmbientSoundPreset, track: MusicTrack) {
        stopAmbientEngine()
        _state.update {
            it.copy(
                currentTrack = track,
                isPreparing = false,
                isPlaying = true,
                durationMs = 0L,
                positionMs = 0L,
                errorMessage = null,
            )
        }
        _events.tryEmit(MusicPlayerEvent.TrackStarted(track))

        ambientJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val audioTrack = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (audioTrack == null) {
                val msg = when (currentLang) {
                    AppLanguage.EN -> "Audio output unavailable."
                    AppLanguage.AR -> "مخرج الصوت غير متاح."
                    else -> "Sortie audio indisponible."
                }
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(isPlaying = false, errorMessage = msg) }
                }
                return@launch
            }

            activeAmbientTrack = audioTrack
            runCatching {
                audioTrack.setVolume(effectiveVolume())
                audioTrack.play()
            }

            val frameCount = minBuf / 2
            val pcm = ShortArray(frameCount)
            val rng = Random(System.currentTimeMillis())
            var lp1 = 0.0
            var lp2 = 0.0
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            var lfoPhase = 0.0
            var chimeEnv = 0.0
            var chimeFreq = 528.0
            var sampleCounter = 0L
            val chimeNotes = doubleArrayOf(392.0, 440.0, 523.25, 587.33, 659.25, 783.99)

            try {
                while (isActive) {
                    for (i in 0 until frameCount) {
                        val lfo = 0.5 + 0.5 * sin(lfoPhase)
                        lfoPhase += 2.0 * PI * 0.12 / sampleRate

                        val sampleVal: Double = when (preset) {
                            AmbientSoundPreset.RAIN_SOFT -> {
                                val white = rng.nextDouble(-1.0, 1.0)
                                lp1 = lp1 * 0.965 + white * 0.035
                                lp2 = lp2 * 0.88 + white * 0.12
                                val droplet = if (rng.nextInt(1800) == 0) 0.18 else 0.0
                                (lp1 * 2.8 + lp2 * 0.55 + droplet) * (0.65 + 0.25 * lfo)
                            }
                            AmbientSoundPreset.LOFI_FOCUS -> {
                                val f1 = 130.81 // C3
                                val f2 = 196.00 // G3
                                val f3 = 233.08 // Bb3
                                phase1 += 2.0 * PI * f1 / sampleRate
                                phase2 += 2.0 * PI * f2 / sampleRate
                                phase3 += 2.0 * PI * f3 / sampleRate
                                val pad = 0.42 * sin(phase1) + 0.28 * sin(phase2) + 0.18 * sin(phase3)
                                val warmth = rng.nextDouble(-0.04, 0.04)
                                lp1 = lp1 * 0.92 + warmth * 0.08
                                (pad * (0.45 + 0.25 * lfo) + lp1) * 0.55
                            }
                            AmbientSoundPreset.WARM_DRONE -> {
                                val f1 = 174.0
                                val f2 = 261.0
                                val f3 = 348.0
                                phase1 += 2.0 * PI * f1 / sampleRate
                                phase2 += 2.0 * PI * f2 / sampleRate
                                phase3 += 2.0 * PI * f3 / sampleRate
                                val drone = 0.50 * sin(phase1) + 0.30 * sin(phase2) + 0.15 * sin(phase3)
                                drone * (0.35 + 0.25 * lfo)
                            }
                            AmbientSoundPreset.NIGHT_CHIMES -> {
                                if (sampleCounter % (sampleRate * 3L) == 0L) {
                                    chimeFreq = chimeNotes[rng.nextInt(chimeNotes.size)]
                                    chimeEnv = 0.55
                                }
                                phase1 += 2.0 * PI * chimeFreq / sampleRate
                                phase2 += 2.0 * PI * 146.83 / sampleRate
                                chimeEnv *= 0.99975
                                val air = rng.nextDouble(-0.03, 0.03)
                                lp1 = lp1 * 0.95 + air * 0.05
                                val bell = sin(phase1) * chimeEnv
                                val bed = sin(phase2) * 0.12 * (0.6 + 0.4 * lfo)
                                bell + bed + lp1
                            }
                        }

                        sampleCounter++
                        val scaled = (sampleVal * 11000.0).toInt().coerceIn(-32000, 32000)
                        pcm[i] = scaled.toShort()
                    }
                    if (!isActive) break
                    val written = runCatching { audioTrack.write(pcm, 0, frameCount) }.getOrDefault(-1)
                    if (written < 0) break
                }
            } finally {
                runCatching {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.release()
                }
                if (activeAmbientTrack === audioTrack) {
                    activeAmbientTrack = null
                }
            }
        }
    }

    private fun stopAmbientEngine() {
        ambientJob?.cancel()
        ambientJob = null
        val at = activeAmbientTrack
        activeAmbientTrack = null
        if (at != null) {
            runCatching {
                at.pause()
                at.flush()
                at.release()
            }
        }
    }

    private fun releaseMediaPlayer() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    private fun extractTrackMetadata(uri: Uri): MusicTrack? {
        val fallbackName = queryDisplayName(uri) ?: when (currentLang) {
            AppLanguage.EN -> "Audio track"
            AppLanguage.AR -> "مقطع صوتي"
            else -> "Piste audio"
        }
        val cleanFallbackTitle = fallbackName.substringBeforeLast('.').ifBlank { fallbackName }
        var title = cleanFallbackTitle
        var artist = when (currentLang) {
            AppLanguage.EN -> "Local music"
            AppLanguage.AR -> "موسيقى محلية"
            else -> "Musique locale"
        }
        var duration = 0L

        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(appContext, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { duration = it.coerceAtLeast(0L) }
        }
        runCatching { retriever.release() }

        return MusicTrack(
            id = "trk_${UUID.randomUUID()}",
            title = title,
            artist = artist,
            uriString = uri.toString(),
            durationMs = duration,
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    fun release() {
        stop()
    }
}
