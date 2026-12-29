package app.bloodify.android.feature.search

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardCommandKey
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.ArtworkTile
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.GlassCard
import app.bloodify.android.core.designsystem.formatDuration
import app.bloodify.android.core.designsystem.springClickable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    controller: BloodifyController,
    bottomPadding: PaddingValues
) {
    val snapshot by controller.snapshot.collectAsState()
    val query by controller.searchQuery.collectAsState()
    val remoteResults by controller.remoteSearchResults.collectAsState()
    val spotifyConnected by controller.spotifyConnected.collectAsState()
    val spotifyLoading by controller.spotifyLibraryLoading.collectAsState()

    val matchingTracks = remember(snapshot.tracks, query) {
        if (query.isBlank()) snapshot.tracks.values.take(6)
        else {
            val q = query.lowercase()
            snapshot.tracks.values.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
    }

    val matchingEntries = remember(snapshot.entries, query) {
        if (query.isBlank()) emptyList()
        else {
            val q = query.lowercase()
            snapshot.entries.filter { it.name.lowercase().contains(q) || it.subtitle.lowercase().contains(q) }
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
                .padding(horizontal = BloodifyTokens.Gutter, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineLarge,
                color = BloodifyTokens.InkPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { controller.setShowPalette(true) }) {
                Icon(Icons.Rounded.KeyboardCommandKey, "Command palette", tint = BloodifyTokens.CrimsonSoft)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { controller.updateSearchQuery(it) },
            placeholder = { Text("Songs, artists, albums, playlists") },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = BloodifyTokens.InkMuted) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { controller.updateSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, "Clear", tint = BloodifyTokens.InkMuted)
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BloodifyTokens.Gutter)
        )

        Spacer(Modifier.height(14.dp))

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (query.isBlank() && matchingTracks.isEmpty() && remoteResults.isEmpty()) {
                item {
                    Text(
                        text = if (spotifyConnected)
                            "مكتبتك لسه بتتحمّل من Spotify — استنى لحظة، أو اكتب اسم أغنية."
                        else
                            "اكتب اسم أغنية، أو سجّل الدخول بحسابك في Spotify من الإعدادات عشان مكتبتك تظهر هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BloodifyTokens.InkSecondary
                    )
                }
            }

            if (matchingEntries.isNotEmpty()) {
                item {
                    Text("In your library", style = MaterialTheme.typography.titleSmall, color = BloodifyTokens.InkMuted)
                }
                items(matchingEntries, key = { "lib_${it.uri}" }) { entry ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable { controller.openEntry(entry.uri) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkTile(entry.coverUri, entry.name, modifier = Modifier.size(46.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary)
                                Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkSecondary)
                            }
                        }
                    }
                }
            }

            if (remoteResults.isNotEmpty()) {
                item {
                    Text("Spotify results", style = MaterialTheme.typography.titleSmall, color = BloodifyTokens.CrimsonSoft)
                }
                items(remoteResults, key = { "sp_${it.id}" }) { track ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable { controller.playSingleTrack(track, remoteResults.map { it.id }) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkTile(track.coverUri, track.title, modifier = Modifier.size(46.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${track.artist} • ${formatDuration(track.durationMs)}", style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkSecondary, maxLines = 1)
                            }
                            Icon(Icons.Rounded.PlayArrow, null, tint = BloodifyTokens.InkSecondary)
                        }
                    }
                }
            }

            item {
                Text(
                    if (query.isBlank()) "Suggested tracks" else "Songs",
                    style = MaterialTheme.typography.titleSmall,
                    color = BloodifyTokens.InkMuted
                )
            }

            items(matchingTracks, key = { it.id }) { track ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable { controller.playSingleTrack(track, matchingTracks.map { it.id }) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkTile(track.coverUri, track.title, modifier = Modifier.size(46.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleMedium, color = BloodifyTokens.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • ${track.album}", style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.PlayArrow, null, tint = BloodifyTokens.InkSecondary)
                    }
                }
            }
        }
        }
    }
}
