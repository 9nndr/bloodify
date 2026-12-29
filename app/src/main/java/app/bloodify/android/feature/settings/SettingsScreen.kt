package app.bloodify.android.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.bloodify.android.AppRoute
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.GlassCard

@Composable
fun SettingsScreen(
    controller: BloodifyController,
    bottomPadding: PaddingValues
) {
    val context = LocalContext.current
    val snapshot by controller.snapshot.collectAsState()
    val connected by controller.spotifyConnected.collectAsState()
    val displayName by controller.spotifyUser.collectAsState()
    val statusMsg by controller.spotifyStatus.collectAsState()
    val storedClientId by controller.spotifyClientId.collectAsState()
    val lastAuthUrl by controller.spotifyLastAuthUrl.collectAsState()
    val cacheLabel by controller.cacheUsageLabel.collectAsState()
    val scanning by controller.isScanningLocal.collectAsState()

    var clientIdInput by remember(storedClientId) { mutableStateOf(storedClientId) }
    val importStatus by controller.importStatus.collectAsState()
    var importLink by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            controller.addLocalFolderAndScan(uri.toString())
        }
    }

    val playlistFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: ""
                controller.importFile(bytes, fileName)
            }.onFailure {
                controller.importPlaylistFromText("", "")
            }
        }
    }

    val wgslPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Custom Visual"
                controller.importCustomVisual(name, text)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BloodifyTokens.Canvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.navigate(AppRoute.HOME) }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = BloodifyTokens.InkPrimary)
            }
            Text("Settings", style = MaterialTheme.typography.headlineLarge, color = BloodifyTokens.InkPrimary)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BloodifyTokens.Gutter,
                end = BloodifyTokens.Gutter,
                bottom = bottomPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Spotify OAuth PKCE Section
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Spotify Account", style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                        Text(
                            if (connected) "Signed in as ${displayName.ifBlank { "Spotify User" }}"
                            else "Sign in via browser (OAuth 2.0 PKCE). Local music works without an account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (connected) BloodifyTokens.Positive else BloodifyTokens.InkSecondary
                        )
                        OutlinedTextField(
                            value = clientIdInput,
                            onValueChange = {
                                clientIdInput = it
                                controller.spotify.setClientId(it)
                            },
                            label = { Text("Spotify Client ID") },
                            placeholder = { Text("Redirect URI: bloodify://callback") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (statusMsg.isNotBlank()) {
                            Text(statusMsg, style = MaterialTheme.typography.labelSmall, color = BloodifyTokens.Warning)
                        }
                        if (statusMsg.isNotBlank() && lastAuthUrl.isNotBlank() && !connected) {
                            Text(
                                text = lastAuthUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = BloodifyTokens.InkMuted,
                                maxLines = 4,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                    as? android.content.ClipboardManager
                                clipboard?.setPrimaryClip(
                                    android.content.ClipData.newPlainText("Spotify sign-in", lastAuthUrl)
                                )
                            }) {
                                Text("نسخ رابط الدخول", color = BloodifyTokens.InkPrimary)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!connected) {
                                Button(
                                    onClick = { controller.spotify.startSignIn() },
                                    colors = ButtonDefaults.buttonColors(containerColor = BloodifyTokens.Crimson)
                                ) {
                                    Text("Sign in with Spotify")
                                }
                            } else {
                                OutlinedButton(onClick = { controller.signOutSpotify() }) {
                                    Text("Sign out", color = BloodifyTokens.InkPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Import a playlist without the Spotify library scope
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("استيراد قائمة", style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                        Text(
                            "الصق لينك قائمة عامة من Spotify، أو الصق الأغاني نفسها: كل سطر «الفنان - اسم الأغنية». وتقدر تختار ملف CSV من Exportify، أو zip فيه كل القوائم مرة واحدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary
                        )
                        OutlinedTextField(
                            value = importLink,
                            onValueChange = { importLink = it },
                            label = { Text("لينك القائمة") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = importText,
                            onValueChange = { importText = it },
                            label = { Text("أو الصق الأغاني هنا") },
                            minLines = 3,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (importStatus.isNotBlank()) {
                            Text(importStatus, style = MaterialTheme.typography.labelSmall, color = BloodifyTokens.Warning)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { controller.importPlaylist(importLink, importText) },
                                colors = ButtonDefaults.buttonColors(containerColor = BloodifyTokens.Crimson)
                            ) {
                                Text("استورد")
                            }
                            OutlinedButton(onClick = { playlistFilePicker.launch(arrayOf("*/*")) }) {
                                Text("اختار ملف: CSV أو نص أو zip فيه قوائم", color = BloodifyTokens.InkPrimary)
                            }
                        }
                    }
                }
            }

            // Spotify Soloist fallback note (Bloodify README parity)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, null, tint = BloodifyTokens.Warning)
                            Spacer(Modifier.width(8.dp))
                            Text("Spotify's Player (Soloist)", style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                        }
                        Text(
                            "On accounts where direct librespot streams are restricted by Spotify, use Spotify Soloist with a developer key from developer.spotify.com/dashboard/soloist alongside Bloodify.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary
                        )
                    }
                }
            }

            // Local Music Folders
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("On This Device (Local Music)", style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                        Text(
                            "Supports MP3, AAC, ALAC/M4A, FLAC, WAV, OGG/Vorbis, and AIFF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { folderPicker.launch(null) },
                                colors = ButtonDefaults.buttonColors(containerColor = BloodifyTokens.Surface3)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add folder")
                            }
                            OutlinedButton(onClick = { controller.rescanLocalMusic() }) {
                                Icon(Icons.Rounded.Refresh, null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (scanning) "Scanning..." else "Rescan")
                            }
                        }
                        snapshot.localFolderUris.forEach { folder ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    folder.substringAfterLast("%2F").ifBlank { folder },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BloodifyTokens.InkPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { controller.removeLocalFolder(folder) }) {
                                    Icon(Icons.Rounded.Delete, "Remove folder", tint = BloodifyTokens.InkMuted)
                                }
                            }
                        }
                    }
                }
            }

            // Custom Visuals (.wgsl)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = BloodifyTokens.CrimsonSoft)
                            Spacer(Modifier.width(8.dp))
                            Text("Visuals & Photosensitivity", style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                        }
                        Text(
                            "5 built-in looks: Melt, Blocks, Light Show, Minimal, Tunnel. Visuals contain fast, flashing light. Import custom .wgsl files below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary
                        )
                        OutlinedButton(onClick = { wgslPicker.launch(arrayOf("*/*")) }) {
                            Text("Import custom .wgsl visual")
                        }
                        if (snapshot.customVisuals.isNotEmpty()) {
                            Text(
                                "Imported: ${snapshot.customVisuals.joinToString { it.name }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BloodifyTokens.Positive
                            )
                        }
                    }
                }
            }

            // Cache & Shortcuts
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Storage & Cache", style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                        Text("Usage: $cacheLabel", style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { controller.clearCache() }) {
                                Icon(Icons.Rounded.CleaningServices, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Clear cache")
                            }
                            OutlinedButton(onClick = { controller.setShowShortcuts(true) }) {
                                Icon(Icons.Rounded.Keyboard, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Shortcuts ?")
                            }
                        }
                    }
                }
            }

            // About
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Bloodify for Android v1.0.0", style = MaterialTheme.typography.labelMedium, color = BloodifyTokens.InkMuted)
                    Spacer(Modifier.height(2.dp))
                    Text("Rebuilt from scratch in Kotlin + Jetpack Compose + Media3", style = MaterialTheme.typography.labelSmall, color = BloodifyTokens.InkMuted)
                }
            }
        }
    }
}
