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
 * Mirrors Bloodify's browser-based sign-in and documents the Soloist fallback option.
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
                "user-read-private user-library-read playlist-read-private playlist-read-collaborative user-read-recently-played"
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
                    return@withContext false
                }
                val body = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(body).jsonObject
                val access = obj["access_token"]?.jsonPrimitive?.content ?: return@withContext false
                val refresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                prefs.edit()
                    .putString("access_token", access)
                    .putString("refresh_token", refresh)
                    .apply()
                _isConnected.value = true
                _statusMessage.value = "Connected to Spotify."
                fetchProfile(access)
                true
            }
        }.getOrElse {
            _statusMessage.value = "Network error during Spotify sign-in."
            false
        }
    }

    fun signOut() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("display_name")
            .apply()
        _isConnected.value = false
        _displayName.value = ""
        _statusMessage.value = "Signed out."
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

    suspend fun searchTracks(query: String): List<Track> = withContext(Dispatchers.IO) {
        val token = prefs.getString("access_token", null) ?: return@withContext emptyList()
        if (query.isBlank()) return@withContext emptyList()
        val encoded = Uri.encode(query)
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/search?type=track&limit=20&q=$encoded")
            .header("Authorization", "Bearer $token")
            .build()
        runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val items = root["tracks"]?.jsonObject?.get("items")?.jsonArray ?: return@withContext emptyList()
                items.mapNotNull { el ->
                    val o = el.jsonObject
                    val id = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val artists = o["artists"]?.jsonArray?.joinToString(", ") {
                        it.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                    }.orEmpty()
                    val albumObj = o["album"]?.jsonObject
                    val album = albumObj?.get("name")?.jsonPrimitive?.content.orEmpty()
                    val cover = albumObj?.get("images")?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.content.orEmpty()
                    val preview = o["preview_url"]?.jsonPrimitive?.content.orEmpty()
                    val dur = o["duration_ms"]?.jsonPrimitive?.longOrNull ?: 0L
                    Track(
                        id = "sp_$id",
                        uri = "spotify:track:$id",
                        title = title,
                        artist = artists,
                        album = album,
                        durationMs = dur,
                        coverUri = cover,
                        streamUrl = preview,
                        isLocal = false
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchUserPlaylists(): List<LibraryEntry> = withContext(Dispatchers.IO) {
        val token = prefs.getString("access_token", null) ?: return@withContext emptyList()
        val req = Request.Builder()
            .url("https://api.spotify.com/v1/me/playlists?limit=30")
            .header("Authorization", "Bearer $token")
            .build()
        runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val items = root["items"]?.jsonArray ?: return@withContext emptyList()
                items.mapNotNull { el ->
                    val o = el.jsonObject
                    val id = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val name = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val owner = o["owner"]?.jsonObject?.get("display_name")?.jsonPrimitive?.content.orEmpty()
                    val cover = o["images"]?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.content.orEmpty()
                    LibraryEntry(
                        uri = "spotify:playlist:$id",
                        name = name,
                        subtitle = if (owner.isNotBlank()) "Playlist • $owner" else "Playlist",
                        kind = EntryKind.PLAYLIST,
                        coverUri = cover,
                        isMine = true,
                        owner = owner,
                        rows = emptyList<PlaylistRow>()
                    )
                }
            }
        }.getOrDefault(emptyList())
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
