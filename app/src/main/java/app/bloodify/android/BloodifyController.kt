package app.bloodify.android

import android.net.Uri
import app.bloodify.android.core.audio.AudioEngine
import app.bloodify.android.core.data.AudioSourceResolver
import app.bloodify.android.core.data.CacheManager
import app.bloodify.android.core.data.LibraryStore
import app.bloodify.android.core.data.LocalMediaScanner
import app.bloodify.android.core.data.LyricsRepository
import app.bloodify.android.core.data.PlaylistImporter
import app.bloodify.android.core.data.SpotifyAuthManager
import app.bloodify.android.core.model.CommandHit
import app.bloodify.android.core.model.CustomVisual
import app.bloodify.android.core.model.EditCommand
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.EqCurve
import app.bloodify.android.core.model.EqPresets
import app.bloodify.android.core.model.LIKED_URI
import app.bloodify.android.core.model.LOCAL_URI
import app.bloodify.android.core.model.LibraryEntry
import app.bloodify.android.core.model.LyricLine
import app.bloodify.android.core.model.PlaylistRow
import app.bloodify.android.core.model.QueueState
import app.bloodify.android.core.model.RepeatMode
import app.bloodify.android.core.model.Track
import app.bloodify.android.core.model.VisualLookId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppRoute { HOME, SEARCH, LIBRARY, SETTINGS, PLAYLIST, QUEUE }

enum class PlayerOverlayTab { ART, LYRICS, QUEUE }

class BloodifyController(
    val audio: AudioEngine,
    val store: LibraryStore,
    val scanner: LocalMediaScanner,
    val spotify: SpotifyAuthManager,
    val resolver: AudioSourceResolver,
    private val lyricsRepo: LyricsRepository,
    val cacheManager: CacheManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val snapshot = store.snapshot
    val canUndo = store.canUndo
    val canRedo = store.canRedo
    val isPlaying = audio.isPlaying
    val positionMs = audio.positionMs
    val durationMs = audio.durationMs
    val volume = audio.volume
    val muted = audio.muted
    val audioMetrics = audio.metrics
    val spotifyConnected = spotify.isConnected
    val spotifyUser = spotify.displayName
    val spotifyStatus = spotify.statusMessage
    val spotifyClientId = spotify.clientId
    val spotifyLastAuthUrl = spotify.lastAuthUrl

    private val _spotifyLibraryLoading = MutableStateFlow(false)
    val spotifyLibraryLoading: StateFlow<Boolean> = _spotifyLibraryLoading.asStateFlow()

    private val _spotifyLibraryError = MutableStateFlow("")
    val spotifyLibraryError: StateFlow<String> = _spotifyLibraryError.asStateFlow()

    private val _spotifyErrorDetail = MutableStateFlow("")
    val spotifyErrorDetail: StateFlow<String> = _spotifyErrorDetail.asStateFlow()

    private val _importStatus = MutableStateFlow("")
    val importStatus: StateFlow<String> = _importStatus.asStateFlow()

    private val _entryLoadingUri = MutableStateFlow("")
    val entryLoadingUri: StateFlow<String> = _entryLoadingUri.asStateFlow()

    private val _entryError = MutableStateFlow("")
    val entryError: StateFlow<String> = _entryError.asStateFlow()

    /** Track id whose audio is being resolved right now (empty when nothing is in flight). */
    private val _resolvingTrackId = MutableStateFlow("")
    val resolvingTrackId: StateFlow<String> = _resolvingTrackId.asStateFlow()

    /** Tracks this session could not find a playable audio source for. */
    private val _unresolvableTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val unresolvableTrackIds: StateFlow<Set<String>> = _unresolvableTrackIds.asStateFlow()

    private var playRequestToken = 0

    private val _queue = MutableStateFlow(QueueState())
    val queue: StateFlow<QueueState> = _queue.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyrics: StateFlow<List<LyricLine>> = _lyrics.asStateFlow()

    private val _route = MutableStateFlow(AppRoute.HOME)
    val route: StateFlow<AppRoute> = _route.asStateFlow()

    private val _selectedEntryUri = MutableStateFlow<String?>(null)
    val selectedEntryUri: StateFlow<String?> = _selectedEntryUri.asStateFlow()

    private val _showPlayerSheet = MutableStateFlow(false)
    val showPlayerSheet: StateFlow<Boolean> = _showPlayerSheet.asStateFlow()

    private val _playerTab = MutableStateFlow(PlayerOverlayTab.ART)
    val playerTab: StateFlow<PlayerOverlayTab> = _playerTab.asStateFlow()

    private val _showEqualizer = MutableStateFlow(false)
    val showEqualizer: StateFlow<Boolean> = _showEqualizer.asStateFlow()

    private val _showVisualizer = MutableStateFlow(false)
    val showVisualizer: StateFlow<Boolean> = _showVisualizer.asStateFlow()

    private val _showPalette = MutableStateFlow(false)
    val showPalette: StateFlow<Boolean> = _showPalette.asStateFlow()

    private val _showShortcuts = MutableStateFlow(false)
    val showShortcuts: StateFlow<Boolean> = _showShortcuts.asStateFlow()

    private val _addToPlaylistTrack = MutableStateFlow<Track?>(null)
    val addToPlaylistTrack: StateFlow<Track?> = _addToPlaylistTrack.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _remoteSearchResults = MutableStateFlow<List<Track>>(emptyList())
    val remoteSearchResults: StateFlow<List<Track>> = _remoteSearchResults.asStateFlow()

    private val _cacheUsageLabel = MutableStateFlow(cacheManager.formatCacheUsage())
    val cacheUsageLabel: StateFlow<String> = _cacheUsageLabel.asStateFlow()

    private val _isScanningLocal = MutableStateFlow(false)
    val isScanningLocal: StateFlow<Boolean> = _isScanningLocal.asStateFlow()

    init {
        audio.onTrackEnded = { handleTrackEnded() }
        scope.launch {
            store.load()
            audio.applyEqualizer(snapshot.value.eqCurve)
            if (spotify.isConnected.value) refreshSpotifyLibrary()
            // Pre-select first track in paused state so mini-player feels ready immediately
            val first = snapshot.value.tracks.values.firstOrNull()
            if (first != null && _currentTrack.value == null && !spotify.isConnected.value) {
                _currentTrack.value = first
                _queue.value = QueueState(
                    trackIds = snapshot.value.tracks.keys.toList(),
                    currentIndex = 0,
                    sourceUri = LIKED_URI
                )
                _lyrics.value = lyricsRepo.loadFor(first)
            }
        }
        // High-frequency smooth tick loop (50ms) for position bar & visualizer physics
        scope.launch {
            while (isActive) {
                audio.tick(50L)
                delay(50L)
            }
        }
    }

    fun navigate(route: AppRoute) {
        _route.value = route
    }

    fun openEntry(uri: String) {
        _selectedEntryUri.value = uri
        _route.value = AppRoute.PLAYLIST
        scope.launch {
            store.recordPlayed(uri)
            loadEntryTracksIfNeeded(uri)
        }
    }

    /** Pulls a Spotify playlist's real tracks the first time it is opened (or after a failure). */
    private suspend fun loadEntryTracksIfNeeded(uri: String) {
        if (!uri.startsWith("spotify:")) return
        val entry = snapshot.value.entries.firstOrNull { it.uri == uri } ?: return
        if (entry.rows.isNotEmpty()) return
        _entryLoadingUri.value = uri
        _entryError.value = ""
        val tracks = when {
            uri.startsWith("spotify:playlist:") -> spotify.fetchPlaylistTracks(uri)
            uri.startsWith("spotify:album:") -> spotify.fetchAlbumTracks(uri)
            uri.startsWith("spotify:artist:") -> spotify.fetchArtistTopTracks(uri)
            else -> emptyList()
        }
        if (tracks.isEmpty()) {
            _entryError.value = spotify.lastError.value.ifBlank {
                "Spotify مرجّعش أغاني للقائمة دي — يمكن تكون فاضية أو الحساب مش مسموح له."
            }
        } else {
            store.setEntryRows(uri, tracks)
        }
        _entryLoadingUri.value = ""
    }

    fun retrySelectedEntry() {
        val uri = _selectedEntryUri.value ?: return
        scope.launch { loadEntryTracksIfNeeded(uri) }
    }

    /**
     * Builds a playlist from a pasted list (or a public playlist link when the Web API allows it).
     * Nothing here needs the Spotify library scope, which is what his account cannot read.
     */
    /** One entry point for a picked file: a zip of lists, or a single CSV/text list. */
    fun importFile(bytes: ByteArray, fileName: String) {
        if (bytes.size > 25 * 1024 * 1024) {
            _importStatus.value = "الملف كبير أوي."
            return
        }
        if (fileName.lowercase().endsWith(".zip")) {
            importArchive(bytes, fileName)
        } else {
            importPlaylistFromText(bytes.toString(Charsets.UTF_8), fileName)
        }
    }

    fun importArchive(bytes: ByteArray, fileName: String) {
        scope.launch {
            _importStatus.value = "بيتم فتح الملف…"
            val result = runCatching { withContext(Dispatchers.IO) { PlaylistImporter.parseArchive(bytes) } }.getOrNull()
            if (result == null) {
                _importStatus.value = "الملف ده مش zip صالح."
                return@launch
            }
            if (result.playlists.isEmpty()) {
                _importStatus.value = if (result.failed.isEmpty())
                    "مفيش ملفات CSV أو نص جوّه الملف."
                else
                    "ملفات مش مقروءة: ${result.failed.joinToString(", ")}"
                return@launch
            }
            var totalTracks = 0
            result.playlists.forEachIndexed { index, playlist ->
                val entry = LibraryEntry(
                    uri = "bloodify:import:${System.currentTimeMillis()}_$index",
                    name = playlist.name,
                    subtitle = "${playlist.tracks.size} أغنية",
                    kind = EntryKind.PLAYLIST,
                    isMine = true,
                    addedMs = System.currentTimeMillis()
                )
                store.addImportedPlaylist(entry, playlist.tracks)
                totalTracks += playlist.tracks.size
            }
            val failedNote = if (result.failed.isEmpty()) ""
                else " — ملفات مش مقروءة: ${result.failed.joinToString(", ")}"
            _importStatus.value = "تم استيراد ${result.playlists.size} قائمة، $totalTracks أغنية.$failedNote"
            showToast("تم استيراد ${result.playlists.size} قائمة.")
        }
    }

    fun importPlaylistFromText(text: String, sourceName: String) {
        if (text.isBlank()) {
            _importStatus.value = "الملف فاضي أو مش نص."
            return
        }
        importPlaylist("", text, sourceName)
    }

    fun importPlaylist(link: String, text: String, sourceName: String = "") {
        scope.launch {
            _importStatus.value = "بيتم الاستيراد…"
            var tracks: List<Track> = emptyList()
            var origin = ""

            if (text.isNotBlank()) {
                val parsed = PlaylistImporter.parse(text)
                tracks = parsed.tracks
                if (tracks.isEmpty()) {
                    _importStatus.value = "مفيش سطور مفهومة. اكتب كل أغنية في سطر: الفنان - اسم الأغنية."
                    return@launch
                }
            } else {
                val playlistId = spotifyPlaylistId(link)
                if (playlistId == null) {
                    _importStatus.value = "ده مش لينك قائمة Spotify. الصق الأغاني نفسها بدل اللينك."
                    return@launch
                }
                tracks = spotify.fetchPlaylistTracks("spotify:playlist:$playlistId")
                origin = "من لينك Spotify"
                if (tracks.isEmpty()) {
                    _importStatus.value = spotify.lastError.value.ifBlank {
                        "مش قادر أجيب القائمة من اللينك. الصق الأغاني نفسها بدل اللينك."
                    }
                    return@launch
                }
            }

            val entry = LibraryEntry(
                uri = "bloodify:import:${System.currentTimeMillis()}",
                name = "قائمة مستوردة",
                subtitle = "${tracks.size} أغنية" + if (origin.isNotBlank()) " • $origin" else "",
                kind = EntryKind.PLAYLIST,
                isMine = true,
                addedMs = System.currentTimeMillis()
            )
            store.addImportedPlaylist(entry, tracks)
            val total = tracks.size
            _importStatus.value = "تم استيراد $total أغنية — بيتأكد منهم دلوقتي…"
            var matched = 0
            val checked = tracks.take(40)
            checked.forEach { track ->
                if (resolver.preflight(track)) matched++
                delay(250)
            }
            val missing = checked.size - matched
            _importStatus.value = if (missing == 0)
                "تم استيراد $total أغنية، وكلهم اتعرّف عليهم."
            else
                "تم استيراد $total أغنية — $matched اتعرّف عليهم، و$missing لسه محتاجين تأكيد وقت التشغيل."
            showToast("تم استيراد $total أغنية.")
        }
    }

    private fun spotifyPlaylistId(link: String): String? {
        val trimmed = link.trim()
        if (trimmed.isBlank()) return null
        Regex("playlist[/:]([A-Za-z0-9]+)").find(trimmed)?.let { return it.groupValues[1] }
        return null
    }

    /** Signing out clears the last failure so it cannot look stuck on the next sign-in. */
    fun signOutSpotify() {
        spotify.signOut()
        _spotifyLibraryError.value = ""
        _spotifyErrorDetail.value = ""
        _spotifyLibraryLoading.value = false
    }

    /** Reloads the connected account's playlists, liked songs and their real tracks. */
    fun refreshSpotifyLibrary() {
        if (!spotify.isConnected.value) return
        scope.launch {
            _spotifyLibraryLoading.value = true
            _spotifyLibraryError.value = ""
            _spotifyErrorDetail.value = ""
            val playlists = spotify.fetchUserPlaylists()
            val playlistsError = spotify.lastError.value
            val albums = spotify.fetchSavedAlbums()
            val albumsError = spotify.lastError.value
            val artists = spotify.fetchFollowedArtists()
            val artistsError = spotify.lastError.value

            if (playlists.isEmpty() && albums.isEmpty() && artists.isEmpty()) {
                _spotifyLibraryLoading.value = false
                _spotifyLibraryError.value = playlistsError.ifBlank {
                    albumsError.ifBlank { artistsError }
                }.ifBlank { "مش لاقي حاجة في حساب Spotify ده." }
                _spotifyErrorDetail.value = spotify.lastErrorDetail.value
                return@launch
            }
            store.replaceWithSpotifyLibrary(playlists + albums + artists)
            _spotifyLibraryLoading.value = false
            val missing = buildList {
                if (playlistsError.isNotBlank()) add("القوائم")
                if (albumsError.isNotBlank()) add("الألبومات")
                if (artistsError.isNotBlank()) add("الفنانين")
            }
            _spotifyLibraryError.value = if (missing.isEmpty()) "" else
                "مقدرتش أجيب ${missing.joinToString(" و ")} من Spotify. " +
                    playlistsError.ifBlank { albumsError.ifBlank { artistsError } }

            val liked = spotify.fetchLikedTracks()
            if (liked.isNotEmpty()) store.setEntryRows(LIKED_URI, liked)
            // Prefetch the first playlists' tracks so opening them is instant and their covers fill in.
            playlists.take(6).forEach { entry ->
                val alreadyLoaded = snapshot.value.entries
                    .firstOrNull { it.uri == entry.uri }?.rows?.isNotEmpty() == true
                if (alreadyLoaded) return@forEach
                val tracks = spotify.fetchPlaylistTracks(entry.uri)
                if (tracks.isNotEmpty()) store.setEntryRows(entry.uri, tracks)
                delay(250)
            }
        }
    }

    /** The queue lives on its own screen, never inside the player. */
    fun openQueueScreen() {
        _showPlayerSheet.value = false
        _route.value = AppRoute.QUEUE
    }

    fun openPlayer(tab: PlayerOverlayTab = PlayerOverlayTab.ART) {
        _playerTab.value = tab
        _showPlayerSheet.value = true
    }

    fun closePlayer() {
        _showPlayerSheet.value = false
    }

    fun setPlayerTab(tab: PlayerOverlayTab) {
        _playerTab.value = tab
    }

    fun setShowEqualizer(show: Boolean) { _showEqualizer.value = show }
    fun setShowVisualizer(show: Boolean) { _showVisualizer.value = show }
    fun setShowPalette(show: Boolean) { _showPalette.value = show }
    fun setShowShortcuts(show: Boolean) { _showShortcuts.value = show }
    fun promptAddToPlaylist(track: Track?) { _addToPlaylistTrack.value = track }

    fun clearToast() { _toastMessage.value = null }
    private var lastToastMessage = ""
    private var lastToastAt = 0L

    /** One short line, and never the same line twice in a row within 20 seconds. */
    private fun showToast(msg: String) {
        val now = System.currentTimeMillis()
        if (msg == lastToastMessage && now - lastToastAt < 20_000L) return
        lastToastMessage = msg
        lastToastAt = now
        _toastMessage.value = msg
    }

    fun playEntry(entry: LibraryEntry, startTrackId: String? = null, shuffle: Boolean = false) {
        val ids = entry.rows.map { it.trackId }.filter { snapshot.value.tracks.containsKey(it) }
        if (ids.isEmpty()) {
            if (entry.uri.startsWith("spotify:")) {
                showToast("القائمة بتتحمّل، استنى لحظة.")
                scope.launch { loadEntryTracksIfNeeded(entry.uri) }
            } else {
                showToast("This list has no songs yet.")
            }
            return
        }
        val finalIds = if (shuffle) ids.shuffled() else ids
        val idx = if (startTrackId != null) finalIds.indexOf(startTrackId).coerceAtLeast(0) else 0
        _queue.value = QueueState(
            trackIds = finalIds,
            currentIndex = idx,
            shuffle = shuffle,
            repeat = _queue.value.repeat,
            sourceUri = entry.uri
        )
        playAtIndex(idx)
        scope.launch { store.recordPlayed(entry.uri) }
    }

    fun playSingleTrack(track: Track, contextIds: List<String> = emptyList()) {
        val ids = if (contextIds.isNotEmpty()) contextIds else listOf(track.id)
        val idx = ids.indexOf(track.id).coerceAtLeast(0)
        _queue.value = _queue.value.copy(trackIds = ids, currentIndex = idx)
        // Ensure track exists in snapshot for queue lookups
        if (!snapshot.value.tracks.containsKey(track.id)) {
            scope.launch { store.mergeRemoteTracksAndEntries(listOf(track), emptyList()) }
        }
        startTrack(track)
    }

    private fun playAtIndex(index: Int) {
        val q = _queue.value
        val id = q.trackIds.getOrNull(index) ?: return
        val track = snapshot.value.tracks[id] ?: return
        _queue.value = q.copy(currentIndex = index)
        startTrack(track)
    }

    private fun startTrack(track: Track) {
        playRequestToken++
        val token = playRequestToken

        // Local files and anything that already carries a stream play straight away.
        if (track.isLocal || track.streamUrl.isNotBlank()) {
            _currentTrack.value = track
            audio.playTrack(track)
            scope.launch { _lyrics.value = lyricsRepo.loadFor(track) }
            return
        }
        if (track.uri.startsWith("bloodify:")) {
            showToast("مفيش صوت للأغنية دي في التطبيق.")
            return
        }

        // Catalogue track: resolve the audio once, then play. A cached URL plays instantly.
        _currentTrack.value = track
        val cached = resolver.cachedFor(track)
        if (cached != null) {
            audio.playTrack(track.copy(streamUrl = cached))
            scope.launch { _lyrics.value = lyricsRepo.loadFor(track) }
            return
        }
        _resolvingTrackId.value = track.id
        scope.launch {
            val resolved = resolver.resolve(track)
            if (token != playRequestToken) return@launch
            _resolvingTrackId.value = ""
            if (resolved == null) {
                _unresolvableTrackIds.value = _unresolvableTrackIds.value + track.id
                showToast("مش لاقي نسخة صوت للأغنية دي.")
                return@launch
            }
            _unresolvableTrackIds.value = _unresolvableTrackIds.value - track.id
            audio.playTrack(track.copy(streamUrl = resolved.streamUrl))
            _lyrics.value = lyricsRepo.loadFor(track)
        }
    }

    fun togglePlayPause() {
        if (_currentTrack.value == null) {
            snapshot.value.entries.firstOrNull { it.rows.isNotEmpty() }?.let { playEntry(it) }
        } else {
            audio.togglePlayPause()
        }
    }

    fun nextTrack() {
        val q = _queue.value
        if (q.trackIds.isEmpty()) return
        val next = when {
            q.shuffle && q.trackIds.size > 1 -> {
                var candidate = q.trackIds.indices.random()
                if (candidate == q.currentIndex) candidate = (candidate + 1) % q.trackIds.size
                candidate
            }
            q.currentIndex + 1 < q.trackIds.size -> q.currentIndex + 1
            q.repeat == RepeatMode.ALL -> 0
            else -> return
        }
        playAtIndex(next)
    }

    fun previousTrack() {
        if (audio.positionMs.value > 4_000L) {
            audio.seekTo(0L)
            return
        }
        val q = _queue.value
        if (q.trackIds.isEmpty()) return
        val prev = if (q.currentIndex - 1 >= 0) q.currentIndex - 1 else q.trackIds.lastIndex
        playAtIndex(prev)
    }

    private fun handleTrackEnded() {
        val q = _queue.value
        if (q.repeat == RepeatMode.ONE) {
            audio.seekTo(0L)
            audio.setPlaying(true)
        } else {
            nextTrack()
        }
    }

    fun toggleShuffle() {
        _queue.value = _queue.value.copy(shuffle = !_queue.value.shuffle)
        showToast(if (_queue.value.shuffle) "Shuffle on" else "Shuffle off")
    }

    fun cycleRepeat() {
        val next = when (_queue.value.repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _queue.value = _queue.value.copy(repeat = next)
        showToast("Repeat: ${next.name.lowercase().replaceFirstChar { it.uppercase() }}")
    }

    fun startSongRadio(seed: Track) {
        val pool = snapshot.value.tracks.values.toList()
        val related = (listOf(seed) + pool.filter { it.id != seed.id }.sortedByDescending {
            (if (it.artist == seed.artist) 3 else 0) + (if (it.album == seed.album) 2 else 0) + (0..2).random()
        })
        _queue.value = QueueState(
            trackIds = related.map { it.id },
            currentIndex = 0,
            shuffle = false,
            repeat = _queue.value.repeat,
            sourceUri = "bloodify:radio:${seed.id}"
        )
        startTrack(seed)
        showToast("Started Song Radio for ${seed.title}")
    }

    fun addToQueue(track: Track) {
        val q = _queue.value
        _queue.value = q.copy(trackIds = q.trackIds + track.id)
        showToast("Added \"${track.title}\" to queue")
    }

    fun playNextInQueue(track: Track) {
        val q = _queue.value
        val insertAt = (q.currentIndex + 1).coerceIn(0, q.trackIds.size)
        val mutable = q.trackIds.toMutableList()
        mutable.add(insertAt, track.id)
        _queue.value = q.copy(trackIds = mutable)
        showToast("Playing \"${track.title}\" next")
    }

    fun removeFromQueue(index: Int) {
        val q = _queue.value
        if (index !in q.trackIds.indices) return
        val mutable = q.trackIds.toMutableList()
        mutable.removeAt(index)
        val newIdx = when {
            mutable.isEmpty() -> -1
            index < q.currentIndex -> q.currentIndex - 1
            else -> q.currentIndex.coerceAtMost(mutable.lastIndex)
        }
        _queue.value = q.copy(trackIds = mutable, currentIndex = newIdx)
    }

    fun moveQueueItem(from: Int, to: Int) {
        val q = _queue.value
        if (from !in q.trackIds.indices || to !in q.trackIds.indices || from == to) return
        val mutable = q.trackIds.toMutableList()
        val moved = mutable.removeAt(from)
        mutable.add(to, moved)
        val cur = when (q.currentIndex) {
            from -> to
            in (from + 1)..to -> q.currentIndex - 1
            in to until from -> q.currentIndex + 1
            else -> q.currentIndex
        }
        _queue.value = q.copy(trackIds = mutable, currentIndex = cur)
    }

    fun toggleLike(trackId: String) {
        scope.launch {
            store.apply(EditCommand.ToggleLike(trackId))
            val liked = trackId in snapshot.value.likedTrackIds
            showToast(if (liked) "Saved to Liked Songs" else "Removed from Liked Songs")
        }
    }

    fun createPlaylist(name: String, description: String = "", parentFolderUri: String = "") {
        val clean = name.trim().ifBlank { "New Playlist" }
        val entry = LibraryEntry(
            uri = "bloodify:playlist:${System.currentTimeMillis()}",
            name = clean,
            subtitle = "Playlist • You",
            kind = EntryKind.PLAYLIST,
            coverUri = "seed:$clean",
            isMine = true,
            depth = if (parentFolderUri.isBlank()) 0 else 1,
            parentFolderUri = parentFolderUri,
            description = description.trim(),
            addedMs = System.currentTimeMillis()
        )
        scope.launch {
            store.apply(EditCommand.CreateEntry(entry, "Created \"$clean\""))
            showToast("Created \"$clean\"")
        }
    }

    fun createFolder(name: String) {
        val clean = name.trim().ifBlank { "New Folder" }
        val entry = LibraryEntry(
            uri = "bloodify:folder:${System.currentTimeMillis()}",
            name = clean,
            subtitle = "Folder",
            kind = EntryKind.FOLDER,
            coverUri = "seed:folder:$clean",
            isMine = true,
            addedMs = System.currentTimeMillis()
        )
        scope.launch {
            store.apply(EditCommand.CreateEntry(entry, "Created folder \"$clean\""))
            showToast("Created folder \"$clean\"")
        }
    }

    fun renameEntry(uri: String, newName: String, newDesc: String) {
        scope.launch {
            store.apply(EditCommand.RenameList(uri, newName.trim(), newDesc.trim()))
            showToast("Updated \"$newName\"")
        }
    }

    fun deleteEntry(uri: String) {
        scope.launch {
            store.apply(EditCommand.DeleteEntry(uri))
            if (_selectedEntryUri.value == uri) _route.value = AppRoute.LIBRARY
            showToast("Deleted item (Undo available)")
        }
    }

    fun togglePin(uri: String) {
        scope.launch { store.apply(EditCommand.TogglePin(uri)) }
    }

    fun addTrackToPlaylist(playlistUri: String, track: Track) {
        val row = PlaylistRow(
            mark = "row_${track.id}_${System.currentTimeMillis()}",
            trackId = track.id,
            addedMs = System.currentTimeMillis()
        )
        scope.launch {
            store.apply(EditCommand.AddTracks(playlistUri, listOf(row), "Added \"${track.title}\""))
            showToast("Added \"${track.title}\"")
        }
    }

    fun removeRowFromPlaylist(playlistUri: String, mark: String) {
        scope.launch {
            store.apply(EditCommand.RemoveTracks(playlistUri, setOf(mark)))
            showToast("Removed song (Undo available)")
        }
    }

    fun moveEntryToFolder(uri: String, folderUri: String) {
        scope.launch { store.apply(EditCommand.MoveEntryToFolder(uri, folderUri)) }
    }

    fun undo() {
        scope.launch {
            val undone = store.undo()
            showToast(if (undone != null) "Undid: $undone" else "Nothing to undo")
        }
    }

    fun redo() {
        scope.launch {
            val redone = store.redo()
            showToast(if (redone != null) "Redid: $redone" else "Nothing to redo")
        }
    }

    fun updateEqCurve(curve: EqCurve) {
        audio.applyEqualizer(curve)
        scope.launch { store.updateEq(curve) }
    }

    fun selectEqPreset(name: String) {
        EqPresets.byName(name)?.let { preset ->
            updateEqCurve(preset.copy(enabled = true))
        }
    }

    fun selectVisual(visual: VisualLookId) {
        scope.launch { store.selectVisual(visual) }
    }

    fun cycleVisual(step: Int) {
        val values = VisualLookId.entries
        val cur = values.indexOf(snapshot.value.selectedVisual)
        val next = values[(cur + step + values.size) % values.size]
        selectVisual(next)
    }

    fun importCustomVisual(name: String, wgslContent: String) {
        val trimmed = wgslContent.trimStart()
        val looksLikeShader = wgslContent.contains("@fragment") || wgslContent.contains("@compute") ||
            wgslContent.contains("fn ") || (trimmed.startsWith("{") && wgslContent.contains("wgsl"))
        if (!looksLikeShader || wgslContent.length < 20) {
            showToast("الملف ده مش shader. لو عايز تستورد قائمة أغاني استخدم «استيراد قائمة».")
            return
        }
        val custom = CustomVisual(
            id = "custom_${System.currentTimeMillis()}",
            name = name.ifBlank { "Custom Visual" },
            sourcePreview = wgslContent.take(240)
        )
        scope.launch {
            store.addCustomVisual(custom)
            showToast("Imported visual \"${custom.name}\"")
        }
    }

    fun addLocalFolderAndScan(uriStr: String) {
        scope.launch {
            store.addLocalFolder(uriStr)
            rescanLocalMusic()
        }
    }

    fun removeLocalFolder(uriStr: String) {
        scope.launch { store.removeLocalFolder(uriStr) }
    }

    fun rescanLocalMusic() {
        scope.launch {
            _isScanningLocal.value = true
            val found = scanner.scanAll(snapshot.value.localFolderUris)
            store.mergeLocalTracks(found)
            _isScanningLocal.value = false
            showToast("Found ${found.size} local tracks")
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (spotify.isConnected.value && query.trim().length >= 2) {
            scope.launch {
                _remoteSearchResults.value = spotify.searchTracks(query.trim())
            }
        } else {
            _remoteSearchResults.value = emptyList()
        }
    }

    fun handleSpotifyRedirect(uri: Uri) {
        scope.launch {
            val ok = spotify.handleRedirect(uri)
            if (ok) {
                refreshSpotifyLibrary()
                showToast("تم تسجيل الدخول في Spotify.")
            } else if (spotify.lastError.value.isNotBlank()) {
                _spotifyLibraryError.value = spotify.lastError.value
            }
        }
    }

    fun clearCache() {
        cacheManager.clearCache()
        _cacheUsageLabel.value = cacheManager.formatCacheUsage()
        showToast("Cleared cache")
    }

    /**
     * Exact parity with Bloodify's Command Palette (`palette.blood`):
     * fuzzy-scored commands, playlists, and songs in one unified quick overlay.
     */
    fun paletteHits(query: String): List<CommandHit> {
        val q = query.trim().lowercase()
        val words = q.split(" ").filter { it.isNotBlank() }

        fun score(text: String): Int {
            if (words.isEmpty()) return 1
            val low = text.lowercase()
            var sum = 0
            for (w in words) {
                val idx = low.indexOf(w)
                if (idx < 0) return 0
                sum += when {
                    idx == 0 -> 4
                    low[idx - 1] == ' ' -> 3
                    else -> 1
                }
            }
            return sum
        }

        val commands = listOf(
            CommandHit("play", if (isPlaying.value) "Pause" else "Play", shortcutHint = "Space") { togglePlayPause() },
            CommandHit("vis", "Visualizer", "Full-screen music visuals", "V") { setShowVisualizer(true) },
            CommandHit("next", "Next song", shortcutHint = "⌘→") { nextTrack() },
            CommandHit("prev", "Previous song", shortcutHint = "⌘←") { previousTrack() },
            CommandHit("shuffle", if (_queue.value.shuffle) "Shuffle off" else "Shuffle on", shortcutHint = "S") { toggleShuffle() },
            CommandHit("repeat", "Cycle repeat (${_queue.value.repeat.name.lowercase()})", shortcutHint = "R") { cycleRepeat() },
            CommandHit("like", "Like current song") { _currentTrack.value?.let { toggleLike(it.id) } },
            CommandHit("lyrics", "Lyrics", "Synced tap-to-seek lines", "L") { openPlayer(PlayerOverlayTab.LYRICS) },
            CommandHit("queue", "Queue", "Reorder upcoming songs", "Q") { openPlayer(PlayerOverlayTab.QUEUE) },
            CommandHit("eq", "Equalizer", "10-band EQ & 12 presets", "E") { setShowEqualizer(true) },
            CommandHit("newpl", "New playlist", shortcutHint = "⌘N") { createPlaylist("Playlist ${snapshot.value.entries.size + 1}") },
            CommandHit("home", "Home", shortcutHint = "⌘1") { navigate(AppRoute.HOME) },
            CommandHit("search", "Search", shortcutHint = "⌘L") { navigate(AppRoute.SEARCH) },
            CommandHit("liked", "Liked Songs", shortcutHint = "⌘3") { openEntry(LIKED_URI) },
            CommandHit("local", "On This Device", shortcutHint = "⌘4") { openEntry(LOCAL_URI) },
            CommandHit("rescan", "Rescan local folders") { rescanLocalMusic() },
            CommandHit("mute", if (muted.value) "Unmute" else "Mute", shortcutHint = "M") { audio.toggleMute() },
            CommandHit("undo", "Undo last edit", shortcutHint = "⌘Z") { undo() },
            CommandHit("redo", "Redo edit", shortcutHint = "⇧⌘Z") { redo() },
            CommandHit("keys", "Shortcuts & gestures", shortcutHint = "?") { setShowShortcuts(true) },
            CommandHit("settings", "Settings", shortcutHint = "⌘,") { navigate(AppRoute.SETTINGS) }
        )

        val scored = mutableListOf<Pair<Int, CommandHit>>()
        commands.forEach { cmd ->
            val s = score(cmd.label + " " + cmd.subtitle)
            if (s > 0) scored.add((s * 10 + 2) to cmd)
        }
        snapshot.value.entries.filter { it.kind != EntryKind.FOLDER }.forEach { entry ->
            val s = score(entry.name)
            if (s > 0) {
                scored.add(
                    (s * 10 + 1) to CommandHit(
                        id = "entry_${entry.uri}",
                        label = entry.name,
                        subtitle = entry.subtitle,
                        category = "Library"
                    ) { openEntry(entry.uri) }
                )
            }
        }
        if (q.length >= 2) {
            snapshot.value.tracks.values.take(60).forEach { track ->
                val s = score("${track.title} ${track.artist}")
                if (s > 0) {
                    scored.add(
                        (s * 10) to CommandHit(
                            id = "track_${track.id}",
                            label = track.title,
                            subtitle = track.artist,
                            category = "Song"
                        ) { playSingleTrack(track) }
                    )
                }
            }
        }
        return scored.sortedByDescending { it.first }.take(35).map { it.second }
    }
}
