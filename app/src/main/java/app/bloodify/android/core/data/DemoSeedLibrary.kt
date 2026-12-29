package app.bloodify.android.core.data

import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.LIKED_URI
import app.bloodify.android.core.model.LOCAL_URI
import app.bloodify.android.core.model.LibraryEntry
import app.bloodify.android.core.model.LibrarySnapshot
import app.bloodify.android.core.model.LyricLine
import app.bloodify.android.core.model.PlaylistRow
import app.bloodify.android.core.model.Track

/**
 * Rich initial library inspired by Bloodify's showcase so the Android app feels
 * immediately alive, playable, and explorable before connecting a Spotify account.
 */
object DemoSeedLibrary {
    /** URIs of the built-in demo entries, so they can be told apart from anything the user creates. */
    fun seedEntryUris(): Set<String> = buildSnapshot().entries.map { it.uri }.toSet()

    /** Track ids of the built-in demo library, so they can be purged from a saved library. */
    fun seedTrackIds(): Set<String> = buildSnapshot().tracks.keys.toSet()

    fun buildSnapshot(): LibrarySnapshot {
        val now = System.currentTimeMillis()
        val tracks = listOf(
            Track("t1", "spotify:track:night_drive", "Night Drive", "Ishaan Verma", "Hemoglobin", 191_000L, "seed:crimson", addedMs = now - 10_000),
            Track("t2", "spotify:track:red_light", "Late Night, Red Light", "Nova Kline", "Laser Sermon", 214_000L, "seed:red", addedMs = now - 20_000),
            Track("t3", "spotify:track:velvet_echo", "Velvet Echo", "Vela", "Last Light", 178_000L, "seed:blue", addedMs = now - 30_000),
            Track("t4", "spotify:track:amber_pulse", "Amber Alert", "Low Pulse", "Amber Alert", 242_000L, "seed:gold", addedMs = now - 40_000),
            Track("t5", "spotify:track:goa_highway", "Mumbai → Goa", "Ananya Rao", "Coastal Tape", 205_000L, "seed:pink", addedMs = now - 50_000),
            Track("t6", "spotify:track:coding_3am", "Coding at 3am", "Mika", "Quiet Loop", 164_000L, "seed:purple", addedMs = now - 60_000),
            Track("t7", "spotify:track:silver_horizon", "Silver Horizon", "Nova Kline", "Hemoglobin", 229_000L, "seed:teal", addedMs = now - 70_000),
            Track("t8", "spotify:track:afterglow", "Afterglow Static", "Vela", "Last Light", 198_000L, "seed:orange", addedMs = now - 80_000),
            Track("t9", "spotify:track:subzero", "Subzero Drift", "Low Pulse", "Cold Glass", 211_000L, "seed:indigo", addedMs = now - 90_000),
            Track("t10", "spotify:track:glass_rain", "Glass Rain", "Ishaan Verma", "Hemoglobin", 184_000L, "seed:rose", addedMs = now - 100_000),
            Track("t11", "spotify:track:midnight_freq", "Midnight Frequency", "Sora", "Signal", 222_000L, "seed:cyan", addedMs = now - 110_000),
            Track("t12", "spotify:track:neon_ash", "Neon Ash", "Ananya Rao", "Coastal Tape", 173_000L, "seed:magenta", addedMs = now - 120_000)
        )
        val trackMap = tracks.associateBy { it.id }

        fun rows(ids: List<String>) = ids.mapIndexed { i, id ->
            PlaylistRow(mark = "m_${id}_$i", trackId = id, addedMs = now - i * 86_400_000L)
        }

        val entries = listOf(
            LibraryEntry(
                uri = LIKED_URI,
                name = "Liked Songs",
                subtitle = "Your saved favorites",
                kind = EntryKind.LIKED,
                coverUri = "seed:liked",
                isMine = true,
                pinnedRank = 1,
                playedMs = now - 5_000,
                rows = rows(listOf("t1", "t2", "t3", "t5", "t7", "t10"))
            ),
            LibraryEntry(
                uri = LOCAL_URI,
                name = "On This Device",
                subtitle = "MP3, AAC, ALAC, FLAC, WAV, OGG, AIFF",
                kind = EntryKind.LOCAL,
                coverUri = "seed:local",
                isMine = true,
                playedMs = now - 12_000,
                rows = emptyList()
            ),
            LibraryEntry(
                uri = "bloodify:playlist:late_night",
                name = "late night, red light",
                subtitle = "Playlist • You",
                kind = EntryKind.PLAYLIST,
                coverUri = "seed:red",
                isMine = true,
                pinnedRank = 2,
                playedMs = now - 18_000,
                description = "Warm analog synths and nocturnal basslines.",
                rows = rows(listOf("t2", "t1", "t4", "t9", "t11"))
            ),
            LibraryEntry(
                uri = "bloodify:playlist:coding_3am",
                name = "coding at 3am",
                subtitle = "Playlist • Mika",
                kind = EntryKind.PLAYLIST,
                coverUri = "seed:purple",
                isMine = true,
                playedMs = now - 25_000,
                description = "Zero distractions, deep focus electronics.",
                rows = rows(listOf("t6", "t3", "t7", "t8", "t9", "t10"))
            ),
            LibraryEntry(
                uri = "bloodify:folder:moods",
                name = "Moods",
                subtitle = "Folder",
                kind = EntryKind.FOLDER,
                coverUri = "seed:folder",
                isMine = true,
                playedMs = now - 35_000
            ),
            LibraryEntry(
                uri = "bloodify:playlist:mumbai_goa",
                name = "mumbai → goa",
                subtitle = "Playlist • You",
                kind = EntryKind.PLAYLIST,
                coverUri = "seed:pink",
                isMine = true,
                depth = 1,
                parentFolderUri = "bloodify:folder:moods",
                playedMs = now - 40_000,
                description = "Windows down highway cuts.",
                rows = rows(listOf("t5", "t12", "t3", "t1"))
            ),
            LibraryEntry(
                uri = "bloodify:album:hemoglobin",
                name = "Hemoglobin",
                subtitle = "Album • Ishaan Verma",
                kind = EntryKind.ALBUM,
                coverUri = "seed:crimson",
                isMine = false,
                owner = "Ishaan Verma",
                playedMs = now - 48_000,
                rows = rows(listOf("t1", "t7", "t10"))
            ),
            LibraryEntry(
                uri = "bloodify:album:laser_sermon",
                name = "Laser Sermon",
                subtitle = "Album • Nova Kline",
                kind = EntryKind.ALBUM,
                coverUri = "seed:indigo",
                isMine = false,
                owner = "Nova Kline",
                playedMs = now - 60_000,
                rows = rows(listOf("t2", "t4", "t9"))
            ),
            LibraryEntry(
                uri = "bloodify:artist:nova_kline",
                name = "Nova Kline",
                subtitle = "Artist",
                kind = EntryKind.ARTIST,
                coverUri = "seed:teal",
                isMine = false,
                playedMs = now - 72_000,
                rows = rows(listOf("t2", "t7", "t9"))
            ),
            LibraryEntry(
                uri = "bloodify:podcast:signal_notes",
                name = "Signal Notes",
                subtitle = "Podcast • Audio Craft",
                kind = EntryKind.PODCAST,
                coverUri = "seed:gold",
                isMine = false,
                playedMs = now - 85_000,
                rows = rows(listOf("t11", "t6"))
            ),
            LibraryEntry(
                uri = "bloodify:playlist:daily_mix_1",
                name = "Daily Mix 1",
                subtitle = "Nova Kline, Vela, Low Pulse",
                kind = EntryKind.PLAYLIST,
                coverUri = "seed:blue",
                isMine = false,
                owner = "Bloodify",
                rows = rows(listOf("t2", "t3", "t4", "t7", "t9"))
            ),
            LibraryEntry(
                uri = "bloodify:playlist:daily_mix_2",
                name = "Daily Mix 2",
                subtitle = "Ishaan Verma, Ananya Rao",
                kind = EntryKind.PLAYLIST,
                coverUri = "seed:gold",
                isMine = false,
                owner = "Bloodify",
                rows = rows(listOf("t1", "t5", "t10", "t12"))
            ),
            LibraryEntry(
                uri = "bloodify:playlist:discover_weekly",
                name = "Discover Weekly",
                subtitle = "Songs picked for your rotation",
                kind = EntryKind.PLAYLIST,
                coverUri = "seed:magenta",
                isMine = false,
                owner = "Bloodify",
                rows = rows(listOf("t8", "t11", "t6", "t4", "t12"))
            )
        )

        return LibrarySnapshot(
            tracks = trackMap,
            entries = entries,
            likedTrackIds = setOf("t1", "t2", "t3", "t5", "t7", "t10")
        )
    }

    fun demoLyricsFor(track: Track): List<LyricLine> = listOf(
        LyricLine(0L, "Streetlights bleed across the glass"),
        LyricLine(14_000L, "Low red hum inside the dash"),
        LyricLine(28_000L, "We trace the curves of ${track.title}"),
        LyricLine(42_000L, "Every heartbeat tuned to bass"),
        LyricLine(58_000L, "Hold the frequency, don't let it fade"),
        LyricLine(74_000L, "Chrome reflections through the rain"),
        LyricLine(92_000L, "${track.artist} playing through the night"),
        LyricLine(110_000L, "Signals bend into the golden haze"),
        LyricLine(128_000L, "No direction, just the sound"),
        LyricLine(148_000L, "Turning static into neon light"),
        LyricLine(168_000L, "Fade out slow until the morning breaks")
    )
}
