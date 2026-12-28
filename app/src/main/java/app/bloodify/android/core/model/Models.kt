package app.bloodify.android.core.model

import kotlinx.serialization.Serializable

const val LIKED_URI = "bloodify:liked"
const val LOCAL_URI = "bloodify:local"

@Serializable
enum class EntryKind {
    PLAYLIST, FOLDER, ALBUM, ARTIST, PODCAST, LIKED, LOCAL, RADIO
}

@Serializable
enum class RepeatMode {
    OFF, ALL, ONE
}

@Serializable
enum class SortColumn {
    CUSTOM, TITLE, ARTIST, ALBUM, ADDED, DURATION
}

@Serializable
enum class LibrarySort {
    RECENTS, RECENTLY_ADDED, ALPHABETICAL, CREATOR
}

@Serializable
data class Track(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val coverUri: String = "",
    val streamUrl: String = "",
    val isLocal: Boolean = false,
    val addedMs: Long = 0L,
    val mimeType: String = "",
    val fileSizeBytes: Long = 0L
)

@Serializable
data class PlaylistRow(
    val mark: String,
    val trackId: String,
    val addedMs: Long = 0L
)

@Serializable
data class LibraryEntry(
    val uri: String,
    val name: String,
    val subtitle: String = "",
    val kind: EntryKind = EntryKind.PLAYLIST,
    val coverUri: String = "",
    val isMine: Boolean = true,
    val depth: Int = 0,
    val parentFolderUri: String = "",
    val owner: String = "",
    val addedMs: Long = 0L,
    val playedMs: Long = 0L,
    val pinnedRank: Int = 0,
    val description: String = "",
    val rows: List<PlaylistRow> = emptyList()
)

@Serializable
data class ShelfSection(
    val id: String,
    val title: String,
    val entries: List<LibraryEntry>
)

@Serializable
data class LyricLine(
    val timeMs: Long,
    val text: String
)

@Serializable
data class EqCurve(
    val enabled: Boolean = true,
    val preampDb: Float = 0f,
    val bandsDb: List<Float> = List(10) { 0f },
    val presetName: String = "flat"
)

@Serializable
enum class VisualLookId(val displayName: String, val wgslName: String, val description: String) {
    MELT("Melt", "melt.wgsl", "Liquid molten contours reactive to bass & treble"),
    BLOCKS("Blocks", "blocks.wgsl", "3D isometric spectrum monoliths pulsing on beat"),
    LIGHT_SHOW("Light Show", "light-show.wgsl", "Sweeping concert laser beams & strobe halos"),
    MINIMAL("Minimal", "minimal.wgsl", "Calm editorial pulse ring & hairline spectrum"),
    TUNNEL("Tunnel", "tunnel.wgsl", "Infinite crimson-gold warp tunnel driven by energy")
}

@Serializable
data class CustomVisual(
    val id: String,
    val name: String,
    val sourcePreview: String,
    val accentHex: String = "#E11D48"
)

@Serializable
data class QueueState(
    val trackIds: List<String> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val sourceUri: String = ""
)

@Serializable
data class AudioMetrics(
    val bass: Float = 0.15f,
    val mid: Float = 0.15f,
    val treble: Float = 0.15f,
    val energy: Float = 0.18f,
    val bands: List<Float> = List(16) { 0.12f }
)

@Serializable
data class LibrarySnapshot(
    val tracks: Map<String, Track> = emptyMap(),
    val entries: List<LibraryEntry> = emptyList(),
    val likedTrackIds: Set<String> = emptySet(),
    val localFolderUris: List<String> = emptyList(),
    val eqCurve: EqCurve = EqCurve(),
    val selectedVisual: VisualLookId = VisualLookId.MELT,
    val customVisuals: List<CustomVisual> = emptyList(),
    val cacheLimitMb: Int = 500
)

/**
 * Optimistic undoable library edits matching Bloodify's Edit model.
 */
sealed interface EditCommand {
    val label: String

    data class AddTracks(
        val listUri: String,
        val rows: List<PlaylistRow>,
        override val label: String = "Added song to playlist"
    ) : EditCommand

    data class RemoveTracks(
        val listUri: String,
        val marks: Set<String>,
        override val label: String = "Removed song from playlist"
    ) : EditCommand

    data class RenameList(
        val listUri: String,
        val newName: String,
        val newDescription: String,
        override val label: String = "Updated playlist details"
    ) : EditCommand

    data class CreateEntry(
        val entry: LibraryEntry,
        override val label: String = "Created ${entry.name}"
    ) : EditCommand

    data class DeleteEntry(
        val uri: String,
        override val label: String = "Deleted item"
    ) : EditCommand

    data class TogglePin(
        val uri: String,
        override val label: String = "Updated pin"
    ) : EditCommand

    data class ToggleLike(
        val trackId: String,
        override val label: String = "Updated Liked Songs"
    ) : EditCommand

    data class MoveEntryToFolder(
        val uri: String,
        val folderUri: String,
        override val label: String = "Moved to folder"
    ) : EditCommand

    data class MoveRow(
        val listUri: String,
        val fromIndex: Int,
        val toIndex: Int,
        override val label: String = "Reordered playlist"
    ) : EditCommand
}

data class CommandHit(
    val id: String,
    val label: String,
    val subtitle: String = "",
    val shortcutHint: String = "",
    val category: String = "Command",
    val action: () -> Unit
)
