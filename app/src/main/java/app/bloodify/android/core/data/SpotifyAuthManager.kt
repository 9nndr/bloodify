package app.bloodify.android.core.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import app.bloodify.android.BuildConfig
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.LibraryEntry
import app.bloodify.android.core.model.PlaylistRow
import app.bloodify.android.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Spotify OAuth 2.0 PKCE authentication + Web API client.
 *
 * Access tokens are short lived (about an hour). They are refreshed from the stored refresh
 * token before they expire and once more on a 401, so a session does not go quiet mid-use.
 *
 * Playback note: Spotify's API only exposes 30-second previews for a track, and previews are
 * not used here. Tracks carry their catalogue metadata and artwork with an empty streamUrl;
 * the player says so in Arabic instead of pretending to play.
 */
class SpotifyAuthManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("bloodify_spotify_auth", Context.MODE_PRIVATE)
    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    private val _isConnected = MutableStateFlow(prefs.getString("access_token", null) != null)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _displayName = MutableStateFlow(prefs.getString("display_name", "") ?: "")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _clientId = MutableStateFlow(
        prefs.getString("client_id", null)?.takeIf { it.isNotBlank() } ?: BuildConfig.SPOTIFY_CLIENT_ID
    )
    val clientId: StateFlow<String> = _clientId.asStateFlow()

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    /** The authorize URL of the last sign-in attempt, so it can be shown/copied when no browser opens. */
    private val _lastAuthUrl = MutableStateFlow("")
    val lastAuthUrl: StateFlow<String> = _lastAuthUrl.asStateFlow()

    /** Arabic, user-facing reason for the last failed Spotify call (empty when the last call worked). */
    private val _lastError = MutableStateFlow("")
    val lastError: StateFlow<String> = _lastError.asStateFlow()

    /** The technical text Spotify returned for the last failure, for copying into a report. */
    private val _lastErrorDetail = MutableStateFlow("")
    val lastErrorDetail: StateFlow<String> = _lastErrorDetail.asStateFlow()

    fun setClientId(id: String) {
        val clean = id.trim()
        prefs.edit().putString("client_id", clean).apply()
        _clientId.value = clean
    }

    fun startSignIn(): Boolean {
        val cid = _clientId.value
        if (cid.isBlank()) {
            _statusMessage.value = "اكتب Spotify Client ID الأول (من developer.spotify.com/dashboard)."
            return false
        }
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        prefs.edit().putString("pkce_verifier", verifier).apply()

        val authUri = Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", cid)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", BuildConfig.SPOTIFY_REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter(
                "scope",
                "user-read-private user-library-read user-follow-read playlist-read-private playlist-read-collaborative user-read-recently-played"
            )
            .build()

        val url = authUri.toString()
        _lastAuthUrl.value = url
        val failure = openInBrowser(url)
        if (failure != null) {
            _statusMessage.value = failure
            return false
        }
        _statusMessage.value = "المتصفح اتفتح — كمّل الدخول في Spotify وارجع للتطبيق."
        return true
    }

    /**
     * Opens the authorize URL: Custom Tab first, then any browser, then the system chooser.
     *
     * Every path carries FLAG_ACTIVITY_NEW_TASK on purpose: this manager is built with the
     * Application context (BloodifyApp), and a plain startActivity() from a non-Activity context
     * throws AndroidRuntimeException when targetSdk >= 28 — which is exactly what surfaced as
     * "Could not open browser for Spotify sign-in" on the device.
     *
     * Returns null when something was launched, or a specific reason when nothing could be.
     */
    private fun openInBrowser(url: String): String? {
        val uri = Uri.parse(url)

        val customTabsProvider = runCatching { CustomTabsClient.getPackageName(context, emptyList<String>()) }.getOrNull()
        if (customTabsProvider != null) {
            val opened = runCatching {
                val customTab = CustomTabsIntent.Builder().build()
                customTab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                customTab.launchUrl(context, uri)
            }.isSuccess
            if (opened) return null
        }

        val browserIntent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(browserIntent) }.isSuccess) return null

        val chooser = Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "افتح صفحة تسجيل الدخول")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(chooser) }.isSuccess) return null

        return "مفيش متصفح على الجهاز فتح صفحة Spotify. انسخ رابط الدخول اللي تحت وافتحه في أي متصفح، وبعد الموافقة ارجع للتطبيق."
    }

    suspend fun handleRedirect(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        if (uri.scheme != "bloodify" || uri.host != "callback") return@withContext false
        val code = uri.getQueryParameter("code") ?: run {
            _statusMessage.value = "Spotify sign-in cancelled."
            return@withContext false
        }
        val verifier = prefs.getString("pkce_verifier", null) ?: return@withContext false
        val cid = _clientId.value

        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", BuildConfig.SPOTIFY_REDIRECT_URI)
            .add("client_id", cid)
            .add("code_verifier", verifier)
            .build()

        val req = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .post(form)
            .build()

        runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    _statusMessage.value = "Token exchange failed (${resp.code})."
                    _lastError.value = "فشل تبادل الكود مع Spotify (${resp.code})."
                    return@withContext false
                }
                val body = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(body).jsonObject
                val access = obj["access_token"]?.jsonPrimitive?.content ?: return@withContext false
                val refresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                storeTokens(access, refresh, expiresIn)
                _isConnected.value = true
                _lastError.value = ""
                _statusMessage.value = "Connected to Spotify."
                fetchProfile(access)
                true
            }
        }.getOrElse {
            _statusMessage.value = "Network error during Spotify sign-in."
            _lastError.value = "مشكلة شبكة أثناء تسجيل الدخول."
            false
        }
    }

    fun signOut() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("expires_at")
            .remove("display_name")
            .apply()
        _isConnected.value = false
        _displayName.value = ""
        _statusMessage.value = "Signed out."
        _lastError.value = ""
        _lastErrorDetail.value = ""
    }

    private fun fetchProfile(token: String) {
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/me")
            .header("Authorization", "Bearer $token")
            .build()
        runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val name = obj["display_name"]?.jsonPrimitive?.content ?: "Spotify Listener"
                prefs.edit().putString("display_name", name).apply()
                _displayName.value = name
            }
        }
    }

    // ---------------------------------------------------------------- tokens

    private fun storeTokens(access: String, refresh: String, expiresInSec: Long) {
        val keepRefresh = refresh.ifBlank { prefs.getString("refresh_token", "").orEmpty() }
        prefs.edit()
            .putString("access_token", access)
            .putString("refresh_token", keepRefresh)
            .putLong("expires_at", System.currentTimeMillis() + expiresInSec.coerceAtLeast(60L) * 1000L)
            .apply()
    }

    private fun refreshAccessToken(): String? {
        val refresh = prefs.getString("refresh_token", null)?.takeIf { it.isNotBlank() } ?: return null
        val cid = _clientId.value
        if (cid.isBlank()) return null
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refresh)
            .add("client_id", cid)
            .build()
        val req = Request.Builder().url("https://accounts.spotify.com/api/token").post(form).build()
        return runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val access = obj["access_token"]?.jsonPrimitive?.content ?: return@use null
                val newRefresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                storeTokens(access, newRefresh, expiresIn)
                access
            }
        }.getOrNull()
    }

    private fun validAccessToken(forceRefresh: Boolean = false): String? {
        val token = prefs.getString("access_token", null)
        val expiresAt = prefs.getLong("expires_at", 0L)
        val stillFresh = expiresAt > 0L && System.currentTimeMillis() < expiresAt - 120_000L
        if (!forceRefresh && token != null && stillFresh) return token
        val refreshed = refreshAccessToken()
        if (refreshed != null) return refreshed
        return if (!forceRefresh) token else null
    }

    /** Authenticated GET: refreshes when needed, retries once on 401, and records an Arabic reason on failure. */
    private fun authorizedGet(url: String): JsonObject? {
        var token = validAccessToken()
        if (token == null) {
            _isConnected.value = false
            _lastError.value = "جلسة Spotify انتهت. سجّل الدخول تاني من الإعدادات."
            return null
        }
        var attempt = 0
        while (attempt < 2) {
            val req = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
            val result = runCatching {
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    Triple(resp.isSuccessful, body, resp.code)
                }
            }.getOrNull()
            if (result == null) {
                _lastError.value = "مفيش اتصال بالإنترنت. اتأكد من الشبكة وجرّب تاني."
                return null
            }
            val (ok, body, code) = result
            if (ok) {
                _lastError.value = ""
                _lastErrorDetail.value = ""
                return runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            }
            if (code == 401 && attempt == 0) {
                token = validAccessToken(forceRefresh = true)
                if (token == null) {
                    _isConnected.value = false
                    _lastError.value = "جلسة Spotify انتهت. سجّل الدخول تاني من الإعدادات."
                    return null
                }
                attempt++
                continue
            }
            _lastErrorDetail.value = describeFailure(code, body)
            _lastError.value = when (code) {
                401 -> "جلسة Spotify انتهت. سجّل الدخول تاني من الإعدادات."
                403 -> classifyForbidden(body)
                429 -> "Spotify مستني شوية قبل ما يسمح بطلبات جديدة. استنى دقيقة وجرّب تاني."
                else -> "Spotify مش راضي يرجّع البيانات دلوقتي. جرّب تاني بعد شوية."
            }
            return null
        }
        return null
    }

    /**
     * A 403 from the Web API has two very different causes for a development-mode app:
     * the account is not on the app's allowlist, or Spotify's rule that the app owner's
     * account needs Premium. The response message says which one, so read it instead of
     * showing one catch-all line.
     */
    private fun classifyForbidden(body: String): String {
        val message = errorMessageOf(body).lowercase()
        return when {
            message.contains("premium") ->
                "حسابك محتاج Premium. Spotify بيطلب كده للتطبيقات اللي لسه تحت التطوير."
            message.contains("not authorized") || message.contains("not allowed") ||
                message.contains("allowlist") || message.contains("whitelist") ||
                message.contains("user not") ->
                "حسابك مش مضاف في المسموح لهم في صفحة التطبيق في لوحة Spotify."
            else -> "Spotify رافض يقرأ مكتبتك بحسابك ده. جرّب تاني، ولو كرر نفسه سجّل الخروج والدخول."
        }
    }

    private fun errorMessageOf(body: String): String {
        val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        val fromJson = parsed?.get("error")?.let { err ->
            runCatching { err.jsonObject["message"]?.jsonPrimitive?.content }.getOrNull()
        }
        return fromJson ?: body
    }

    private fun describeFailure(code: Int, body: String): String {
        val message = errorMessageOf(body).trim()
        return if (message.isBlank()) "HTTP $code" else "HTTP $code — $message".take(400)
    }

    // ---------------------------------------------------------------- library

    suspend fun fetchUserPlaylists(): List<LibraryEntry> = withContext(Dispatchers.IO) {
        val root = authorizedGet("https://api.spotify.com/v1/me/playlists?limit=50")
            ?: return@withContext emptyList()
        val items = root["items"]?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val owner = o["owner"]?.jsonObject?.get("display_name")?.jsonPrimitive?.content.orEmpty()
            val cover = o["images"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("url")?.jsonPrimitive?.content.orEmpty()
            val total = o["tracks"]?.jsonObject?.get("total")?.jsonPrimitive?.longOrNull ?: 0L
            val subtitle = buildString {
                append(if (total > 0L) "$total song" + (if (total == 1L) "" else "s") else "Empty playlist")
                if (owner.isNotBlank()) append(" • ").append(owner)
            }
            LibraryEntry(
                uri = "spotify:playlist:$id",
                name = name,
                subtitle = subtitle,
                kind = EntryKind.PLAYLIST,
                coverUri = cover,
                isMine = true,
                owner = owner,
                rows = emptyList()
            )
        }
    }

    suspend fun fetchPlaylistTracks(entryUri: String): List<Track> = withContext(Dispatchers.IO) {
        val id = entryUri.removePrefix("spotify:playlist:").trim()
        if (id.isBlank() || id == entryUri) return@withContext emptyList()
        val root = authorizedGet(
            "https://api.spotify.com/v1/playlists/$id/tracks" +
                "?limit=100&fields=items(track(id,name,duration_ms,artists(name),album(name,images(url))))"
        ) ?: return@withContext emptyList()
        val items = root["items"]?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el -> mapTrack(el.jsonObject["track"]?.jsonObject) }
    }

    suspend fun fetchSavedAlbums(): List<LibraryEntry> = withContext(Dispatchers.IO) {
        val root = authorizedGet("https://api.spotify.com/v1/me/albums?limit=50")
            ?: return@withContext emptyList()
        val items = root["items"]?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el ->
            val album = el.jsonObject["album"]?.jsonObject ?: return@mapNotNull null
            val id = album["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = album["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val artist = album["artists"]?.jsonArray
                ?.joinToString(", ") { it.jsonObject["name"]?.jsonPrimitive?.content.orEmpty() }
                .orEmpty()
            val cover = album["images"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("url")?.jsonPrimitive?.content.orEmpty()
            val total = album["total_tracks"]?.jsonPrimitive?.longOrNull ?: 0L
            LibraryEntry(
                uri = "spotify:album:$id",
                name = name,
                subtitle = buildString {
                    append(if (total > 0L) "$total song" + (if (total == 1L) "" else "s") else "Album")
                    if (artist.isNotBlank()) append(" • ").append(artist)
                },
                kind = EntryKind.ALBUM,
                coverUri = cover,
                isMine = true,
                owner = artist
            )
        }
    }

    suspend fun fetchAlbumTracks(entryUri: String): List<Track> = withContext(Dispatchers.IO) {
        val id = entryUri.removePrefix("spotify:album:").trim()
        if (id.isBlank() || id == entryUri) return@withContext emptyList()
        val root = authorizedGet("https://api.spotify.com/v1/albums/$id") ?: return@withContext emptyList()
        val albumName = root["name"]?.jsonPrimitive?.content.orEmpty()
        val cover = root["images"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content.orEmpty()
        val items = root["tracks"]?.jsonObject?.get("items")?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el -> mapTrack(el.jsonObject, albumName, cover) }
    }

    suspend fun fetchFollowedArtists(): List<LibraryEntry> = withContext(Dispatchers.IO) {
        val root = authorizedGet("https://api.spotify.com/v1/me/following?type=artist&limit=50")
            ?: return@withContext emptyList()
        val items = root["artists"]?.jsonObject?.get("items")?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val cover = o["images"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("url")?.jsonPrimitive?.content.orEmpty()
            LibraryEntry(
                uri = "spotify:artist:$id",
                name = name,
                subtitle = "Artist",
                kind = EntryKind.ARTIST,
                coverUri = cover,
                isMine = true,
                owner = name
            )
        }
    }

    suspend fun fetchArtistTopTracks(entryUri: String): List<Track> = withContext(Dispatchers.IO) {
        val id = entryUri.removePrefix("spotify:artist:").trim()
        if (id.isBlank() || id == entryUri) return@withContext emptyList()
        val root = authorizedGet("https://api.spotify.com/v1/artists/$id/top-tracks?market=EG")
            ?: return@withContext emptyList()
        val items = root["tracks"]?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el -> mapTrack(el.jsonObject) }
    }

    suspend fun fetchLikedTracks(): List<Track> = withContext(Dispatchers.IO) {
        val root = authorizedGet("https://api.spotify.com/v1/me/tracks?limit=50")
            ?: return@withContext emptyList()
        val items = root["items"]?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el -> mapTrack(el.jsonObject["track"]?.jsonObject) }
    }

    suspend fun searchTracks(query: String): List<Track> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = Uri.encode(query)
        val root = authorizedGet("https://api.spotify.com/v1/search?type=track&limit=20&q=$encoded")
            ?: return@withContext emptyList()
        val items = root["tracks"]?.jsonObject?.get("items")?.jsonArray ?: return@withContext emptyList()
        items.mapNotNull { el -> mapTrack(el.jsonObject) }
    }

    private fun mapTrack(o: JsonObject?, albumName: String = "", albumCover: String = ""): Track? {
        if (o == null) return null
        val id = o["id"]?.jsonPrimitive?.content ?: return null
        val title = o["name"]?.jsonPrimitive?.content ?: return null
        val artists = o["artists"]?.jsonArray
            ?.joinToString(", ") { it.jsonObject["name"]?.jsonPrimitive?.content.orEmpty() }
            .orEmpty()
        val albumObj = o["album"]?.jsonObject
        val album = albumObj?.get("name")?.jsonPrimitive?.content.orEmpty().ifBlank { albumName }
        val cover = albumObj?.get("images")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content.orEmpty().ifBlank { albumCover }
        val duration = o["duration_ms"]?.jsonPrimitive?.longOrNull ?: 0L
        return Track(
            id = "sp_$id",
            uri = "spotify:track:$id",
            title = title,
            artist = artists,
            album = album,
            durationMs = duration,
            coverUri = cover,
            streamUrl = "",
            isLocal = false
        )
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
