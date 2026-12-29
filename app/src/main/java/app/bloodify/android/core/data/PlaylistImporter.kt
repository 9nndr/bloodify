package app.bloodify.android.core.data

import app.bloodify.android.core.model.Track
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Builds a playlist from text the user pastes, without any Spotify API call.
 *
 * Accepts either a CSV with a header (Exportify and similar: "Track Name" + "Artist Name(s)"
 * columns) or plain lines, one song per line, written as "artist - title".
 * Imported tracks carry no audio; the resolver finds each one when it is played.
 */
object PlaylistImporter {

    data class Parsed(val tracks: List<Track>, val skipped: Int)

    data class ArchivePlaylist(val name: String, val tracks: List<Track>, val skipped: Int)

    data class ArchiveResult(val playlists: List<ArchivePlaylist>, val failed: List<String>)

    fun parse(raw: String): Parsed {
        val lines = raw.split('\n')
            .map { it.trim().trim('\uFEFF') }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        if (lines.isEmpty()) return Parsed(emptyList(), 0)

        val header = lines.first().lowercase()
        val looksLikeCsv = header.contains("track name") && header.contains("artist")
        val tracks = LinkedHashMap<String, Track>()
        var skipped = 0

        if (looksLikeCsv) {
            val columns = splitCsv(lines.first()).map { it.trim().lowercase() }
            val titleIndex = columns.indexOfFirst { it == "track name" || it == "title" || it == "song" || it == "song name" }
            val artistIndex = columns.indexOfFirst { it.startsWith("artist") }
            if (titleIndex < 0) return Parsed(emptyList(), lines.size)
            lines.drop(1).forEach { line ->
                val cells = splitCsv(line)
                val title = cells.getOrNull(titleIndex)?.trim().orEmpty()
                val artist = if (artistIndex >= 0) cells.getOrNull(artistIndex)?.trim().orEmpty() else ""
                val track = buildTrack(title, artist)
                if (track == null) skipped++ else tracks[track.id] = track
            }
        } else {
            lines.forEach { line ->
                val (artist, title) = splitArtistTitle(line)
                val track = buildTrack(title, artist)
                if (track == null) skipped++ else tracks[track.id] = track
            }
        }
        return Parsed(tracks.values.toList(), skipped)
    }

    /**
     * Reads a zip and imports every CSV or text list inside it, each as its own playlist named
     * after the file. One odd file does not fail the import; it is reported instead.
     */
    fun parseArchive(bytes: ByteArray): ArchiveResult {
        val playlists = ArrayList<ArchivePlaylist>()
        val failed = ArrayList<String>()
        var processed = 0
        var uncompressed = 0L

        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null && processed < MAX_FILES) {
                val name = entry.name
                val lower = name.lowercase()
                if (!entry.isDirectory && (lower.endsWith(".csv") || lower.endsWith(".txt"))) {
                    processed++
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8 * 1024)
                    var read = zip.read(chunk)
                    while (read > 0 && buffer.size() < MAX_FILE_BYTES) {
                        buffer.write(chunk, 0, read)
                        uncompressed += read
                        if (uncompressed > MAX_TOTAL_BYTES) break
                        read = zip.read(chunk)
                    }
                    val label = name.substringAfterLast('/').substringBeforeLast('.').ifBlank { "قائمة" }
                    val parsed = runCatching { parse(buffer.toString("UTF-8")) }.getOrNull()
                    if (parsed == null || parsed.tracks.isEmpty()) {
                        failed.add(label)
                    } else {
                        playlists.add(ArchivePlaylist(label, parsed.tracks.take(MAX_TRACKS_PER_FILE), parsed.skipped))
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return ArchiveResult(playlists, failed)
    }

    private const val MAX_FILES = 40
    private const val MAX_FILE_BYTES = 4 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 16L * 1024 * 1024
    private const val MAX_TRACKS_PER_FILE = 500

    /** "artist - title", tolerating the usual dash variants and a tab from a spreadsheet paste. */
    private fun splitArtistTitle(line: String): Pair<String, String> {
        listOf(" - ", " – ", " — ", "\t", " | ").forEach { separator ->
            val index = line.indexOf(separator)
            if (index > 0) {
                val left = line.substring(0, index).trim()
                val right = line.substring(index + separator.length).trim()
                if (left.isNotEmpty() && right.isNotEmpty()) return left to right
            }
        }
        return "" to line.trim()
    }

    private fun splitCsv(line: String): List<String> {
        val cells = ArrayList<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < line.length) {
            val c = line[index]
            when {
                c == '"' && inQuotes && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    cells.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            index++
        }
        cells.add(current.toString())
        return cells
    }

    private fun buildTrack(title: String, artist: String): Track? {
        val cleanTitle = title.trim().trim('"').trim()
        if (cleanTitle.isEmpty()) return null
        val cleanArtist = artist.trim().trim('"').trim()
        val hash = hashOf("$cleanTitle|$cleanArtist")
        return Track(
            id = "imp_$hash",
            uri = "import:track:$hash",
            title = cleanTitle,
            artist = cleanArtist,
            album = "",
            durationMs = 0L,
            coverUri = "",
            streamUrl = "",
            isLocal = false
        )
    }

    private fun hashOf(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
