package app.bloodify.android.feature.library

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.ArtworkTile
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.FilterChipPill
import app.bloodify.android.core.designsystem.GlassCard
import app.bloodify.android.core.designsystem.springClickable
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.LIKED_URI
import app.bloodify.android.core.model.LOCAL_URI
import app.bloodify.android.core.model.LibraryEntry
import app.bloodify.android.core.model.LibrarySort

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    controller: BloodifyController,
    bottomPadding: PaddingValues
) {
    val snapshot by controller.snapshot.collectAsState()
    val canUndo by controller.canUndo.collectAsState()
    val canRedo by controller.canRedo.collectAsState()
    val spotifyLoading by controller.spotifyLibraryLoading.collectAsState()
    val importStatus by controller.importStatus.collectAsState()
    val spotifyError by controller.spotifyLibraryError.collectAsState()
    val context = LocalContext.current

    var activeFilter by remember { mutableStateOf("All") }
    var sortMode by remember { mutableStateOf(LibrarySort.RECENTS) }
    var openFolderUri by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    val playlistFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: ""
                controller.importFile(bytes, fileName)
            }
        }
    }

    val filters = listOf("All", "Playlists", "Folders", "Albums", "Artists", "Podcasts")

    val visibleEntries = remember(snapshot.entries, activeFilter, sortMode, openFolderUri) {
        val base = snapshot.entries.filter { entry ->
            if (openFolderUri.isNotBlank()) {
                entry.parentFolderUri == openFolderUri
            } else {
                val matchesDepth = entry.depth == 0
                val matchesFilter = when (activeFilter) {
                    "Playlists" -> entry.kind == EntryKind.PLAYLIST || entry.kind == EntryKind.LIKED || entry.kind == EntryKind.LOCAL
                    "Folders" -> entry.kind == EntryKind.FOLDER
                    "Albums" -> entry.kind == EntryKind.ALBUM
                    "Artists" -> entry.kind == EntryKind.ARTIST
                    "Podcasts" -> entry.kind == EntryKind.PODCAST
                    else -> true
                }
                matchesDepth && matchesFilter
            }
        }
        val sorted = when (sortMode) {
            LibrarySort.RECENTS -> base.sortedByDescending { it.playedMs }
            LibrarySort.RECENTLY_ADDED -> base.sortedByDescending { it.addedMs }
            LibrarySort.ALPHABETICAL -> base.sortedBy { it.name.lowercase() }
            LibrarySort.CREATOR -> base.sortedBy { it.owner.ifBlank { it.subtitle }.lowercase() }
        }
        sorted.sortedByDescending { it.pinnedRank > 0 }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BloodifyTokens.Canvas)
    ) {
        // Header with Undo/Redo, New Folder, New Playlist
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = BloodifyTokens.Gutter, end = 6.dp, top = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (openFolderUri.isNotBlank()) {
                IconButton(onClick = { openFolderUri = "" }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = BloodifyTokens.InkPrimary)
                }
            }
            Text(
                text = if (openFolderUri.isBlank()) "Your Library"
                else snapshot.entries.firstOrNull { it.uri == openFolderUri }?.name ?: "Folder",
                style = MaterialTheme.typography.headlineLarge,
                color = BloodifyTokens.InkPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { controller.undo() }, enabled = canUndo) {
                Icon(
                    Icons.Rounded.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) BloodifyTokens.InkPrimary else BloodifyTokens.InkMuted
                )
            }
            IconButton(onClick = { controller.redo() }, enabled = canRedo) {
                Icon(
                    Icons.Rounded.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) BloodifyTokens.InkPrimary else BloodifyTokens.InkMuted
                )
            }
            IconButton(onClick = { newName = ""; showCreateFolder = true }) {
                Icon(Icons.Rounded.CreateNewFolder, "New folder", tint = BloodifyTokens.InkPrimary)
            }
            IconButton(onClick = { playlistFilePicker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Rounded.FileDownload, "استيراد قائمة", tint = BloodifyTokens.CrimsonSoft)
            }
            IconButton(onClick = { newName = ""; showCreatePlaylist = true }) {
                Icon(Icons.Rounded.Add, "New playlist", tint = BloodifyTokens.CrimsonSoft)
            }
        }

        if (spotifyError.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BloodifyTokens.Gutter, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = spotifyError,
                    style = MaterialTheme.typography.labelSmall,
                    color = BloodifyTokens.Warning,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.TextButton(onClick = { controller.refreshSpotifyLibrary() }) {
                    Text("إعادة المحاولة", color = BloodifyTokens.CrimsonSoft)
                }
            }
        }

        if (importStatus.isNotBlank()) {
            Text(
                text = importStatus,
                style = MaterialTheme.typography.labelSmall,
                color = BloodifyTokens.Warning,
                modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter, vertical = 4.dp)
            )
        }

        // Filter pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = BloodifyTokens.Gutter, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filters) { f ->
                FilterChipPill(
                    label = f,
                    selected = activeFilter == f,
                    onClick = { activeFilter = f; openFolderUri = "" }
                )
            }
        }

        // Sort bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BloodifyTokens.Gutter, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${visibleEntries.size} items",
                style = MaterialTheme.typography.labelMedium,
                color = BloodifyTokens.InkMuted,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { showSortMenu = true }) {
                Icon(Icons.Rounded.Sort, null, tint = BloodifyTokens.InkSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = sortMode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                    color = BloodifyTokens.InkSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                LibrarySort.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(mode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        onClick = { sortMode = mode; showSortMenu = false }
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = spotifyLoading,
            onRefresh = { controller.refreshSpotifyLibrary() },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BloodifyTokens.Gutter,
                end = BloodifyTokens.Gutter,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (visibleEntries.isEmpty()) {
                item {
                    Text(
                        text = "مكتبتك فاضية. القوائم بتيجي من حسابك في Spotify، وملفاتك من الجهاز — ضيف حاجة وارجع هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BloodifyTokens.InkSecondary
                    )
                }
            }

            items(visibleEntries, key = { it.uri }) { entry ->
                var menuOpen by remember { mutableStateOf(false) }
                val iconKind = when (entry.kind) {
                    EntryKind.LIKED -> "liked"
                    EntryKind.LOCAL -> "folder"
                    EntryKind.FOLDER -> "folder"
                    EntryKind.ALBUM -> "album"
                    EntryKind.ARTIST -> "artist"
                    EntryKind.PODCAST -> "podcast"
                    else -> "track"
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable {
                            if (entry.kind == EntryKind.FOLDER) {
                                openFolderUri = entry.uri
                            } else {
                                controller.openEntry(entry.uri)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkTile(
                            coverUri = entry.coverUri,
                            seed = entry.name,
                            iconKind = iconKind,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (entry.pinnedRank > 0) {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = "Pinned",
                                        tint = BloodifyTokens.CrimsonSoft,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BloodifyTokens.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            val countText = if (entry.kind == EntryKind.FOLDER) {
                                val inside = snapshot.entries.count { it.parentFolderUri == entry.uri }
                                "Folder • $inside playlists"
                            } else {
                                "${entry.subtitle} • ${entry.rows.size} songs"
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.bodySmall,
                                color = BloodifyTokens.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, "Options", tint = BloodifyTokens.InkMuted)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (entry.pinnedRank > 0) "Unpin" else "Pin to top") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                onClick = { controller.togglePin(entry.uri); menuOpen = false }
                            )
                            if (entry.uri != LIKED_URI && entry.uri != LOCAL_URI) {
                                DropdownMenuItem(
                                    text = { Text("Delete") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = { controller.deleteEntry(entry.uri); menuOpen = false }
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            containerColor = BloodifyTokens.Surface2,
            title = { Text("New Playlist", color = BloodifyTokens.InkPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.createPlaylist(newName, parentFolderUri = openFolderUri)
                    showCreatePlaylist = false
                }) { Text("Create", color = BloodifyTokens.CrimsonSoft) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            containerColor = BloodifyTokens.Surface2,
            title = { Text("New Folder", color = BloodifyTokens.InkPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.createFolder(newName)
                    showCreateFolder = false
                }) { Text("Create", color = BloodifyTokens.CrimsonSoft) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolder = false }) { Text("Cancel") }
            }
        )
    }
}
