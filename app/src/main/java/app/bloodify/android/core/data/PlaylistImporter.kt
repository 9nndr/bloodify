package app.bloodify.android.core.data

import app.bloodify.android.core.model.Track
import java.security.MessageDigest

/**
 * Builds a playlist from text the user pastes, without any Spotify API call.
 *
 * Accepts either a CSV with a header (Exportify and similar: "Track Name" + "Artist Name(s)"
 * columns) or plain lines, one song per line, written as "artist - title".
 * Imported tracks carry no audio; the resolver finds each one when it is played.
 */
object PlaylistImporter {

    data class Parsed(val tracks: List<Track>, val skipped: Int)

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
