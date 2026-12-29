package app.bloodify.android.core.data

import android.content.Context
import app.bloodify.android.core.model.CustomVisual
import app.bloodify.android.core.model.EditCommand
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.EqCurve
import app.bloodify.android.core.model.LIKED_URI
import app.bloodify.android.core.model.LOCAL_URI
import app.bloodify.android.core.model.LibraryEntry
import app.bloodify.android.core.model.LibrarySnapshot
import app.bloodify.android.core.model.PlaylistRow
import app.bloodify.android.core.model.Track
import app.bloodify.android.core.model.VisualLookId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Persistent library store with optimistic edits and full Undo/Redo history stack
 * matching Bloodify's `model/library.blood` behavior.
 */
private fun LibraryEntry.isLocalEntry(): Boolean =
    uri.startsWith("bloodify:local") || uri.startsWith("bloodify:liked")

class LibraryStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val snapshotFile = File(context.filesDir, "bloodify_library.json")

    private val _snapshot = MutableStateFlow(LibrarySnapshot())
    val snapshot: StateFlow<LibrarySnapshot> = _snapshot.asStateFlow()

    private val undoStack = ArrayDeque<Pair<String, LibrarySnapshot>>()
    private val redoStack = ArrayDeque<Pair<String, LibrarySnapshot>>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _lastActionLabel = MutableStateFlow<String?>(null)
    val lastActionLabel: StateFlow<String?> = _lastActionLabel.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        if (snapshotFile.exists()) {
            runCatching {
                val parsed = json.decodeFromString<LibrarySnapshot>(snapshotFile.readText())
                // Older builds shipped a demo library; it must never come back.
                _snapshot.value = stripDemoContent(parsed)
            }
        }
        persist()
    }

    private fun stripDemoContent(snapshot: LibrarySnapshot): LibrarySnapshot {
        val seedUris = DemoSeedLibrary.seedEntryUris()
        val seedTracks = DemoSeedLibrary.seedTrackIds()
        val tracks = snapshot.tracks.filterKeys { it !in seedTracks }
        val entries = snapshot.entries
            .filter { it.uri !in seedUris }
            .map { entry -> entry.copy(rows = entry.rows.filter { row -> row.trackId in tracks }) }
        return snapshot.copy(
            entries = entries,
            tracks = tracks,
            likedTrackIds = snapshot.likedTrackIds.intersect(tracks.keys)
        )
    }

    private suspend fun persist() = withContext(Dispatchers.IO) {
        runCatching {
            snapshotFile.writeText(json.encodeToString(_snapshot.value))
        }
    }

    fun clearActionNotice() {
        _lastActionLabel.value = null
    }

    suspend fun apply(command: EditCommand) {
        val before = _snapshot.value
        val after = reduce(before, command)
        if (after != before) {
            undoStack.addLast(command.label to before)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
            _snapshot.value = after
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
            _lastActionLabel.value = command.label
            persist()
        }
    }

    suspend fun undo(): String? {
        if (undoStack.isEmpty()) return null
        val (label, previous) = undoStack.removeLast()
        redoStack.addLast(label to _snapshot.value)
        _snapshot.value = previous
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        persist()
        return label
    }

    suspend fun redo(): String? {
        if (redoStack.isEmpty()) return null
        val (label, next) = redoStack.removeLast()
        undoStack.addLast(label to _snapshot.value)
        _snapshot.value = next
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        persist()
        return label
    }

    suspend fun updateEq(curve: EqCurve) {
        _snapshot.value = _snapshot.value.copy(eqCurve = curve)
        persist()
    }

    suspend fun selectVisual(visual: VisualLookId) {
        _snapshot.value = _snapshot.value.copy(selectedVisual = visual)
        persist()
    }

    suspend fun addCustomVisual(custom: CustomVisual) {
        val current = _snapshot.value
        _snapshot.value = current.copy(customVisuals = current.customVisuals + custom)
        persist()
    }

    suspend fun addLocalFolder(uri: String) {
        val current = _snapshot.value
        if (uri !in current.localFolderUris) {
            _snapshot.value = current.copy(localFolderUris = current.localFolderUris + uri)
            persist()
        }
    }

    suspend fun removeLocalFolder(uri: String) {
        val current = _snapshot.value
        _snapshot.value = current.copy(localFolderUris = current.localFolderUris.filterNot { it == uri })
        persist()
    }

    suspend fun mergeLocalTracks(localTracks: List<Track>) {
        val current = _snapshot.value
        val updatedTracks = current.tracks.toMutableMap()
        localTracks.forEach { updatedTracks[it.id] = it }
        val rows = localTracks.mapIndexed { i, t ->
            PlaylistRow(mark = "local_${t.id}", trackId = t.id, addedMs = t.addedMs.takeIf { it > 0 } ?: (System.currentTimeMillis() - i))
        }
        val updatedEntries = current.entries.map { e ->
            if (e.uri == LOCAL_URI) e.copy(rows = rows) else e
        }
        _snapshot.value = current.copy(tracks = updatedTracks, entries = updatedEntries)
        persist()
    }

    suspend fun mergeRemoteTracksAndEntries(newTracks: List<Track>, newEntries: List<LibraryEntry>) {
        val current = _snapshot.value
        val trackMap = current.tracks.toMutableMap()
        newTracks.forEach { trackMap[it.id] = it }
        val existingUris = current.entries.map { it.uri }.toSet()
        val merged = current.entries + newEntries.filter { it.uri !in existingUris }
        _snapshot.value = current.copy(tracks = trackMap, entries = merged)
        persist()
    }

    /**
     * Replaces the whole library with the real Spotify catalogue (playlists), keeping the
     * on-device entries and the tracks that were scanned from the phone.
     */
    suspend fun replaceWithSpotifyLibrary(entries: List<LibraryEntry>) {
        val current = _snapshot.value
        val seedUris = DemoSeedLibrary.seedEntryUris()
        // Keep what the user made (and the on-device lists); drop the demo entries and any
        // Spotify playlists that are about to be replaced with fresh ones.
        val keptEntries = current.entries.filter {
            it.kind == EntryKind.LIKED || it.kind == EntryKind.LOCAL || it.isLocalEntry() ||
                (it.uri !in seedUris && !it.uri.startsWith("spotify:playlist:"))
        }
        val keptTracks = current.tracks.filterValues { it.isLocal }
        val mergedEntries = keptEntries.map { entry ->
            if (entry.kind == EntryKind.LIKED) entry.copy(rows = emptyList()) else entry
        } + entries
        _snapshot.value = current.copy(
            tracks = keptTracks,
            entries = mergedEntries,
            likedTrackIds = current.likedTrackIds.intersect(keptTracks.keys)
        )
        persist()
    }

    /** Adds a playlist the user imported from a link or a pasted list, with its tracks as rows. */
    suspend fun addImportedPlaylist(entry: LibraryEntry, tracks: List<Track>) {
        val current = _snapshot.value
        val trackMap = current.tracks.toMutableMap()
        tracks.forEach { trackMap[it.id] = it }
        val now = System.currentTimeMillis()
        val rows = tracks.mapIndexed { index, track ->
            PlaylistRow(mark = "imp_${track.id}_$index", trackId = track.id, addedMs = now - index)
        }
        _snapshot.value = current.copy(
            tracks = trackMap,
            entries = current.entries + entry.copy(rows = rows)
        )
        persist()
    }

    /** Stores a playlist's real tracks and links them as its rows. */
    suspend fun setEntryRows(entryUri: String, tracks: List<Track>) {
        val current = _snapshot.value
        val trackMap = current.tracks.toMutableMap()
        tracks.forEach { trackMap[it.id] = it }
        val now = System.currentTimeMillis()
        val rows = tracks.mapIndexed { index, track ->
            PlaylistRow(mark = "sp_${track.id}_$index", trackId = track.id, addedMs = now - index)
        }
        val updated = current.entries.map { entry ->
            if (entry.uri == entryUri) entry.copy(rows = rows) else entry
        }
        _snapshot.value = current.copy(tracks = trackMap, entries = updated)
        persist()
    }

    suspend fun recordPlayed(entryUri: String) {
        val now = System.currentTimeMillis()
        val current = _snapshot.value
        val updated = current.entries.map { e ->
            if (e.uri == entryUri) e.copy(playedMs = now) else e
        }
        _snapshot.value = current.copy(entries = updated)
        persist()
    }

    private fun reduce(state: LibrarySnapshot, cmd: EditCommand): LibrarySnapshot = when (cmd) {
        is EditCommand.AddTracks -> state.copy(
            entries = state.entries.map { e ->
                if (e.uri == cmd.listUri) e.copy(rows = e.rows + cmd.rows) else e
            }
        )

        is EditCommand.RemoveTracks -> state.copy(
            entries = state.entries.map { e ->
                if (e.uri == cmd.listUri) e.copy(rows = e.rows.filterNot { it.mark in cmd.marks }) else e
            }
        )

        is EditCommand.RenameList -> state.copy(
            entries = state.entries.map { e ->
                if (e.uri == cmd.listUri) e.copy(name = cmd.newName, description = cmd.newDescription) else e
            }
        )

        is EditCommand.CreateEntry -> {
            if (state.entries.any { it.uri == cmd.entry.uri }) state
            else state.copy(entries = state.entries + cmd.entry)
        }

        is EditCommand.DeleteEntry -> {
            if (cmd.uri == LIKED_URI || cmd.uri == LOCAL_URI) state
            else state.copy(entries = state.entries.filterNot { it.uri == cmd.uri })
        }

        is EditCommand.TogglePin -> {
            val maxPin = state.entries.maxOfOrNull { it.pinnedRank } ?: 0
            state.copy(
                entries = state.entries.map { e ->
                    if (e.uri == cmd.uri) {
                        e.copy(pinnedRank = if (e.pinnedRank > 0) 0 else maxPin + 1)
                    } else e
                }
            )
        }

        is EditCommand.ToggleLike -> {
            val liked = state.likedTrackIds.toMutableSet()
            val added = if (cmd.trackId in liked) {
                liked.remove(cmd.trackId); false
            } else {
                liked.add(cmd.trackId); true
            }
            val updatedEntries = state.entries.map { e ->
                if (e.uri == LIKED_URI) {
                    val rows = if (added) {
                        listOf(PlaylistRow("like_${cmd.trackId}_${System.currentTimeMillis()}", cmd.trackId, System.currentTimeMillis())) + e.rows
                    } else {
                        e.rows.filterNot { it.trackId == cmd.trackId }
                    }
                    e.copy(rows = rows)
                } else e
            }
            state.copy(likedTrackIds = liked, entries = updatedEntries)
        }

        is EditCommand.MoveEntryToFolder -> {
            val folderDepth = if (cmd.folderUri.isBlank()) 0 else 1
            state.copy(
                entries = state.entries.map { e ->
                    if (e.uri == cmd.uri) e.copy(parentFolderUri = cmd.folderUri, depth = folderDepth) else e
                }
            )
        }

        is EditCommand.MoveRow -> state.copy(
            entries = state.entries.map { e ->
                if (e.uri == cmd.listUri && cmd.fromIndex in e.rows.indices && cmd.toIndex in e.rows.indices) {
                    val mutable = e.rows.toMutableList()
                    val item = mutable.removeAt(cmd.fromIndex)
                    mutable.add(cmd.toIndex, item)
                    e.copy(rows = mutable)
                } else e
            }
        )
    }
}
