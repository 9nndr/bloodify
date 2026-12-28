package app.bloodify.android.core.data

import android.net.Uri
import app.bloodify.android.core.model.LyricLine
import app.bloodify.android.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Loads synced LRC lyrics from LRCLIB when online, falling back gracefully
 * to built-in demo synced lines so tap-to-seek lyrics always work.
 */
class LyricsRepository {
    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, List<LyricLine>>()

    suspend fun loadFor(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        cache[track.id]?.let { return@withContext it }

        val url = "https://lrclib.net/api/get?track_name=${Uri.encode(track.title)}&artist_name=${Uri.encode(track.artist)}"
        val fetched = runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "BloodifyAndroid/1.0").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val synced = obj["syncedLyrics"]?.jsonPrimitive?.content.orEmpty()
                if (synced.isNotBlank()) parseLrc(synced) else emptyList()
            }
        }.getOrDefault(emptyList())

        val result = fetched.ifEmpty { DemoSeedLibrary.demoLyricsFor(track) }
        cache[track.id] = result
        result
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val regex = Regex("""\[(\d{2}):(\d{2})(?:\.(\d{2,3}))?]\s*(.*)""")
        return lrc.lines().mapNotNull { line ->
            val m = regex.matchEntire(line.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: 0L
            val sec = m.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = m.groupValues[3]
            val fracMs = when (fracRaw.length) {
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                3 -> fracRaw.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = m.groupValues[4].trim()
            if (text.isBlank()) null else LyricLine(min * 60_000L + sec * 1000L + fracMs, text)
        }.sortedBy { it.timeMs }
    }
}
