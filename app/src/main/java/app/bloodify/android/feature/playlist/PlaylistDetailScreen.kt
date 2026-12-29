package app.bloodify.android.feature.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bloodify.android.AppRoute
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.ArtworkTile
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.FilterChipPill
import app.bloodify.android.core.designsystem.PlayingBarsIndicator
import app.bloodify.android.core.designsystem.artGradientFor
import app.bloodify.android.core.designsystem.formatDuration
import app.bloodify.android.core.designsystem.springClickable
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.LIKED_URI
import app.bloodify.android.core.model.LOCAL_URI
import app.bloodify.android.core.model.SortColumn

@Composable
fun PlaylistDetailScreen(
    controller: BloodifyController,
    bottomPadding: PaddingValues
) {
    val snapshot by controller.snapshot.collectAsState()
    val selectedUri by controller.selectedEntryUri.collectAsState()
    val currentTrack by controller.currentTrack.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val entryLoadingUri by controller.entryLoadingUri.collectAsState()
    val entryError by controller.entryError.collectAsState()
    val entryLoading = entryLoadingUri == selectedUri
    val resolvingTrackId by controller.resolvingTrackId.collectAsState()
    val unresolvableTrackIds by controller.unresolvableTrackIds.collectAsState()

    val entry = snapshot.entries.firstOrNull { it.uri == selectedUri } ?: run {
        Column(
            modifier = Modifier.fillMaxSize().background(BloodifyTokens.Canvas).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Playlist not found", color = BloodifyTokens.InkSecondary)
            TextButton(onClick = { controller.navigate(AppRoute.LIBRARY) }) { Text("Back to Library") }
        }
        return
    }

    var findText by remember { mutableStateOf("") }
    var sortColumn by remember { mutableStateOf(SortColumn.CUSTOM) }
    var ascending by remember { mutableStateOf(true) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editName by remember(entry.uri) { mutableStateOf(entry.name) }
    var editDesc by remember(entry.uri) { mutableStateOf(entry.description) }

    val resolvedRows = remember(entry.rows, snapshot.tracks, findText, sortColumn, ascending) {
        val list = entry.rows.mapNotNull { row ->
            snapshot.tracks[row.trackId]?.let { row to it }
        }.filter { (_, track) ->
            if (findText.isBlank()) true
            else {
                val q = findText.lowercase()
                track.title.lowercase().contains(q) ||
                    track.artist.lowercase().contains(q) ||
                    track.album.lowercase().contains(q)
            }
        }
        val sorted = when (sortColumn) {
            SortColumn.CUSTOM -> list
            SortColumn.TITLE -> list.sortedBy { it.second.title.lowercase() }
            SortColumn.ARTIST -> list.sortedBy { it.second.artist.lowercase() }
            SortColumn.ALBUM -> list.sortedBy { it.second.album.lowercase() }
            SortColumn.ADDED -> list.sortedByDescending { it.first.addedMs }
            SortColumn.DURATION -> list.sortedBy { it.second.durationMs }
        }
        if (ascending || sortColumn == SortColumn.CUSTOM) sorted else sorted.reversed()
    }

    val headerTint = remember(entry.name) { artGradientFor(entry.name).first.copy(alpha = 0.42f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(headerTint, BloodifyTokens.Canvas, BloodifyTokens.Canvas)
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 28.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { controller.navigate(AppRoute.LIBRARY) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = BloodifyTokens.InkPrimary)
                    }
                    Spacer(Modifier.weight(1f))
                    if (entry.isMine && entry.uri != LIKED_URI && entry.uri != LOCAL_URI) {
                        IconButton(onClick = {
                            editName = entry.name
                            editDesc = entry.description
                            showEditDialog = true
                        }) {
                            Icon(Icons.Rounded.Edit, "Edit", tint = BloodifyTokens.InkPrimary)
                        }
                    }
                }
            }

            // Cover & Editorial metadata
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BloodifyTokens.Gutter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArtworkTile(
                        coverUri = entry.coverUri,
                        seed = entry.name,
                        cornerRadius = 20.dp,
                        iconKind = when (entry.kind) {
                            EntryKind.LIKED -> "liked"
                            EntryKind.LOCAL -> "folder"
                            EntryKind.ALBUM -> "album"
                            EntryKind.ARTIST -> "artist"
                            else -> "track"
                        },
                        modifier = Modifier.size(192.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.displaySmall,
                        color = BloodifyTokens.InkPrimary
                    )
                    if (entry.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = entry.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val totalMin = resolvedRows.sumOf { it.second.durationMs } / 60_000L
                    Text(
                        text = "${entry.subtitle} • ${resolvedRows.size} songs • $totalMin min",
                        style = MaterialTheme.typography.labelMedium,
                        color = BloodifyTokens.InkMuted
                    )
                    Spacer(Modifier.height(16.dp))

                    // Action controls row: Shuffle, Play, Song Radio
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { controller.playEntry(entry, shuffle = true) }) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle play", tint = BloodifyTokens.InkPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(BloodifyTokens.Crimson)
                                .springClickable { controller.playEntry(entry) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, "Play all", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        IconButton(onClick = {
                            resolvedRows.firstOrNull()?.second?.let { controller.startSongRadio(it) }
                        }) {
                            Icon(Icons.Rounded.Radio, "Song radio", tint = BloodifyTokens.CrimsonSoft)
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // Find in list input
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        placeholder = { Text("Find in this list", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = BloodifyTokens.InkMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Column sort chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = BloodifyTokens.Gutter, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SortColumn.entries) { col ->
                        val label = col.name.lowercase().replaceFirstChar { it.uppercase() }
                        FilterChipPill(
                            label = if (sortColumn == col && col != SortColumn.CUSTOM) "$label ${if (ascending) "↑" else "↓"}" else label,
                            selected = sortColumn == col,
                            onClick = {
                                if (sortColumn == col) ascending = !ascending
                                else { sortColumn = col; ascending = true }
                            }
                        )
                    }
                }
            }

            if (entry.rows.isEmpty() && entry.uri.startsWith("spotify:playlist:") &&
                (entryLoading || entryError.isNotBlank())
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BloodifyTokens.Gutter, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (entryError.isNotBlank()) entryError
                            else "بيتم جلب أغاني القائمة من Spotify…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (entryError.isNotBlank()) BloodifyTokens.Warning else BloodifyTokens.InkSecondary
                        )
                        if (entryError.isNotBlank()) {
                            TextButton(onClick = { controller.retrySelectedEntry() }) { Text("إعادة المحاولة") }
                        }
                    }
                }
            }

            if (resolvedRows.isEmpty() && entry.uri == LOCAL_URI) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No local audio files found yet.", color = BloodifyTokens.InkSecondary)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { controller.rescanLocalMusic() }) {
                            Text("Rescan device audio", color = BloodifyTokens.CrimsonSoft)
                        }
                    }
                }
            }

            // Track rows
            items(resolvedRows, key = { it.first.mark }) { (row, track) ->
                val isCurrent = currentTrack?.id == track.id
                val isLiked = track.id in snapshot.likedTrackIds
                var menuOpen by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable {
                            controller.playEntry(entry, startTrackId = track.id)
                        }
                        .padding(horizontal = BloodifyTokens.Gutter, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkTile(
                        coverUri = track.coverUri,
                        seed = track.title,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isCurrent) {
                                PlayingBarsIndicator(
                                    isPlaying = isPlaying,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(width = 14.dp, height = 12.dp)
                                )
                            }
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${track.artist} • ${formatDuration(track.durationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (track.id == resolvingTrackId) {
                            Text(
                                text = "بيتم جلب الصوت…",
                                style = MaterialTheme.typography.labelSmall,
                                color = BloodifyTokens.InkSecondary,
                                maxLines = 1
                            )
                        } else if (track.id in unresolvableTrackIds) {
                            Text(
                                text = "مش لاقي نسخة صوت للأغنية دي",
                                style = MaterialTheme.typography.labelSmall,
                                color = BloodifyTokens.Warning,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = { controller.toggleLike(track.id) }) {
                        Icon(
                            if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) BloodifyTokens.Crimson else BloodifyTokens.InkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, "More", tint = BloodifyTokens.InkMuted)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Add to playlist") },
                            leadingIcon = { Icon(Icons.Rounded.Add, null) },
                            onClick = { controller.promptAddToPlaylist(track); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Play next") },
                            leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, null) },
                            onClick = { controller.playNextInQueue(track); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to queue") },
                            leadingIcon = { Icon(Icons.Rounded.QueueMusic, null) },
                            onClick = { controller.addToQueue(track); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Start song radio") },
                            leadingIcon = { Icon(Icons.Rounded.Radio, null) },
                            onClick = { controller.startSongRadio(track); menuOpen = false }
                        )
                        if (entry.isMine && entry.uri != LOCAL_URI) {
                            DropdownMenuItem(
                                text = { Text("Remove from list") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { controller.removeRowFromPlaylist(entry.uri, row.mark); menuOpen = false }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = BloodifyTokens.Surface2,
            title = { Text("Edit Playlist", color = BloodifyTokens.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = editDesc, onValueChange = { editDesc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.renameEntry(entry.uri, editName, editDesc)
                    showEditDialog = false
                }) { Text("Save", color = BloodifyTokens.CrimsonSoft) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}
