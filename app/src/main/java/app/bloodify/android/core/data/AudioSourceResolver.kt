package app.bloodify.android.core.data

import app.bloodify.android.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Resolves a playable audio stream for a catalogue track.
 *
 * Spotify's API gives metadata only (and 30-second previews, which this app does not use), so the
 * audio itself comes from YouTube: search for the track, pick the closest match on normalised
 * title/artist and duration, then ask the player endpoint for an audio-only rendition.
 *
 * Nothing here decrypts or re-encodes anything: it uses the stream URL the player endpoint returns
 * and hands it to the app's own ExoPlayer.
 */
class AudioSourceResolver {

    data class ResolvedAudio(val streamUrl: String, val videoId: String)

    private data class Cached(val audio: ResolvedAudio, val expiresAt: Long)

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, Cached>()
    private val videoCache = ConcurrentHashMap<String, String>()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val vrClient = buildJsonObject {
        put("clientName", "ANDROID_VR")
        put("clientVersion", "1.60.19")
        put("deviceMake", "Oculus")
        put("deviceModel", "Quest 3")
        put("androidSdkVersion", 32)
        put("osName", "Android")
        put("osVersion", "12L")
        put("hl", "en")
        put("gl", "US")
    }

    private val webClient = buildJsonObject {
        put("clientName", "WEB")
        put("clientVersion", "2.20240726.00.00")
        put("hl", "en")
        put("gl", "US")
    }

    /** A second press on the same track is instant: the resolved URL is kept until it expires. */
    fun cachedFor(track: Track): String? {
        val hit = cache[track.id] ?: return null
        if (System.currentTimeMillis() > hit.expiresAt) {
            cache.remove(track.id)
            return null
        }
        return hit.audio.streamUrl
    }

    suspend fun resolve(track: Track): ResolvedAudio? = withContext(Dispatchers.IO) {
        cachedFor(track)?.let { return@withContext ResolvedAudio(it, cache[track.id]?.audio?.videoId.orEmpty()) }

        val knownVideoId = videoCache[track.id]
        val videoId = if (knownVideoId != null) {
            knownVideoId
        } else {
            val candidates = search("${track.title} ${track.artist}".trim())
            if (candidates.isEmpty()) return@withContext null
            pickBest(track, candidates)?.videoId ?: return@withContext null
        }
        val audio = playerAudioUrl(videoId) ?: return@withContext null
        val best = VideoCandidate(videoId, "", "", 0L)
        val ttl = expiryFromUrl(audio) - System.currentTimeMillis() - 60_000L
        cache[track.id] = Cached(ResolvedAudio(audio, best.videoId), System.currentTimeMillis() + ttl.coerceIn(60_000L, 6 * 60 * 60 * 1000L))
        ResolvedAudio(audio, best.videoId)
    }

    /**
     * Checks whether a match exists without fetching the audio, and remembers the chosen video
     * so the first play skips the search. Used to report, right after an import, how many of the
     * pasted songs were recognised.
     */
    suspend fun preflight(track: Track): Boolean = withContext(Dispatchers.IO) {
        if (videoCache.containsKey(track.id) || cachedFor(track) != null) return@withContext true
        val candidates = search("${track.title} ${track.artist}".trim())
        val best = pickBest(track, candidates) ?: return@withContext false
        videoCache[track.id] = best.videoId
        true
    }

    // ------------------------------------------------------------------ search

    private data class VideoCandidate(
        val videoId: String,
        val title: String,
        val channel: String,
        val durationSec: Long
    )

    private fun search(query: String): List<VideoCandidate> {
        if (query.isBlank()) return emptyList()
        val body = buildJsonObject {
            putJsonObject("context") { put("client", webClient) }
            put("query", query)
        }.toString()

        val root = post("https://www.youtube.com/youtubei/v1/search?key=" + INNERTUBE_KEY, body) ?: return emptyList()
        val out = ArrayList<VideoCandidate>()
        collectVideos(root, out)
        return out.take(20)
    }

    private fun collectVideos(element: JsonElement, out: MutableList<VideoCandidate>) {
        when (element) {
            is JsonObject -> {
                element["videoRenderer"]?.let { vr ->
                    parseVideo(vr.jsonObject)?.let { out.add(it) }
                }
                element.values.forEach { collectVideos(it, out) }
            }
            is JsonArray -> element.forEach { collectVideos(it, out) }
            else -> Unit
        }
    }

    private fun parseVideo(vr: JsonObject): VideoCandidate? {
        val id = vr["videoId"]?.jsonPrimitive?.content ?: return null
        val title = vr["title"]?.jsonObject?.get("runs")?.jsonArray
            ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content ?: return null
        val channel = vr["ownerText"]?.jsonObject?.get("runs")?.jsonArray
            ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content.orEmpty()
        val length = vr["lengthText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.content.orEmpty()
        return VideoCandidate(id, title, channel, parseDuration(length))
    }

    private fun parseDuration(text: String): Long {
        if (text.isBlank()) return 0L
        var seconds = 0L
        text.split(":").forEach { part ->
            val value = part.trim().toLongOrNull() ?: return 0L
            seconds = seconds * 60 + value
        }
        return seconds
    }

    /**
     * Scores candidates on the normalised title, the artist and how close the duration is.
     * Returns null when nothing is close enough, so the app can say so instead of playing
     * a random song.
     */
    private fun pickBest(track: Track, candidates: List<VideoCandidate>): VideoCandidate? {
        val wantTitle = normalise(track.title)
        val wantArtist = normalise(track.artist.substringBefore(","))
        val wantSec = track.durationMs / 1000L

        var best: VideoCandidate? = null
        var bestScore = 0

        candidates.forEach { candidate ->
            val haystack = normalise("${candidate.title} ${candidate.channel}")
            val title = normalise(candidate.title)
            val channel = normalise(candidate.channel)
            var score = 0

            score += when {
                title == wantTitle -> 100
                title.startsWith(wantTitle) || title.endsWith(wantTitle) -> 75
                title.contains(wantTitle) -> 60
                else -> {
                    val wantTokens = wantTitle.split(' ').filter { it.isNotBlank() }.toSet()
                    val haveTokens = title.split(' ').filter { it.isNotBlank() }.toSet()
                    if (wantTokens.isEmpty()) 0
                    else (wantTokens.intersect(haveTokens).size * 40) / wantTokens.size
                }
            }
            if (wantArtist.isNotBlank() && haystack.contains(wantArtist)) score += 25
            if (wantArtist.isNotBlank()) {
                score += when {
                    channel == wantArtist -> 35
                    channel.contains(wantArtist) -> 20
                    else -> 0
                }
            }

            val raw = (candidate.title + " " + candidate.channel).lowercase()
            if (raw.contains("topic")) score += 40
            if (raw.contains("vevo")) score += 12
            if (NOISE_WORDS.any { raw.contains(it) }) score -= 60

            if (wantSec > 0 && candidate.durationSec > 0) {
                val delta = kotlin.math.abs(candidate.durationSec - wantSec)
                score += when {
                    delta <= 3 -> 35
                    delta <= 8 -> 20
                    delta <= 20 -> 5
                    else -> -25
                }
                if (candidate.durationSec > wantSec + 60 && channel != wantArtist) score -= 30
            }

            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return if (bestScore >= MATCH_THRESHOLD) best else null
    }

    /** Lowercase, strip brackets, drop the usual video-title noise and punctuation. */
    private fun normalise(raw: String): String {
        var text = raw.lowercase()
        text = text.replace(Regex("\\([^)]*\\)"), " ")
        text = text.replace(Regex("\\[[^]]*]"), " ")
        val noise = listOf(
            "official video", "official music video", "official audio", "official lyric video",
            "lyrics video", "lyric video", "with lyrics", "lyrics", "remastered", "remaster",
            "hq", "hd", "4k", "audio", "video", "music video", "full song", "feat.", "feat ",
            "ft.", "ft ", "explicit", "visualizer", "visualiser", "m/v", "mv"
        )
        noise.forEach { text = text.replace(it, " ") }
        text = text.replace(Regex("[^\\p{L}\\p{N} ]+"), " ")
        return text.split(' ').filter { it.isNotBlank() }.joinToString(" ")
    }

    // ------------------------------------------------------------------ player

    private fun playerAudioUrl(videoId: String): String? {
        val body = buildJsonObject {
            putJsonObject("context") { put("client", vrClient) }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString()

        val root = post("https://www.youtube.com/youtubei/v1/player?key=" + INNERTUBE_KEY, body) ?: return null
        val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.content
        if (status != null && status != "OK") return null

        val formats = root["streamingData"]?.jsonObject?.get("adaptiveFormats")?.jsonArray ?: return null
        val audio = formats.mapNotNull { it as? JsonObject }.filter { format ->
            format["mimeType"]?.jsonPrimitive?.content?.startsWith("audio/") == true
        }
        if (audio.isEmpty()) return null

        fun urlOf(format: JsonObject): String? = format["url"]?.jsonPrimitive?.content
        fun itagOf(format: JsonObject): Int = format["itag"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0

        // m4a first (widest device support), then opus, then anything playable.
        val order = listOf(140, 251, 139, 249, 250, 141)
        val chosen = order.firstNotNullOfOrNull { wanted -> audio.firstOrNull { itagOf(it) == wanted && urlOf(it) != null } }
            ?: audio.firstOrNull { urlOf(it) != null }
            ?: return null
        return urlOf(chosen)
    }

    private fun post(url: String, body: String): JsonObject? {
        val request = Request.Builder()
            .url(url)
            .post(body.toRequestBody(jsonMediaType))
            .header("User-Agent", VR_USER_AGENT)
            .header("Content-Type", "application/json")
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val text = response.body?.string().orEmpty()
                json.parseToJsonElement(text).jsonObject
            }
        }.getOrNull()
    }

    private fun expiryFromUrl(url: String): Long {
        val match = Regex("[?&]expire=(\\d+)").find(url)
        val epoch = match?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        return if (epoch > 0L) epoch * 1000L else System.currentTimeMillis() + 4 * 60 * 60 * 1000L
    }

    private companion object {
        const val MATCH_THRESHOLD = 90
        val NOISE_WORDS = listOf(
            "cover", "karaoke", "instrumental", "nightcore", "slowed", "sped up", "reverb",
            "8d audio", "tribute", "parody", "mashup", "remix", "piano version", "acoustic version",
            "live", "performance", "concert", "vma", "awards", "session", "reaction", "teaser",
            "trailer", "interview"
        )
        const val VR_USER_AGENT =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        const val INNERTUBE_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    }
}
