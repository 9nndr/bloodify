package app.bloodify.android.feature.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardCommandKey
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import app.bloodify.android.core.designsystem.GlassCard
import app.bloodify.android.core.designsystem.PlayingBarsIndicator
import app.bloodify.android.core.designsystem.springClickable
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.LibraryEntry
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    controller: BloodifyController,
    bottomPadding: PaddingValues
) {
    val snapshot by controller.snapshot.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val queue by controller.queue.collectAsState()
    val spotifyLoading by controller.spotifyLibraryLoading.collectAsState()
    val spotifyError by controller.spotifyLibraryError.collectAsState()
    val spotifyConnected by controller.spotifyConnected.collectAsState()
    val spotifyErrorDetail by controller.spotifyErrorDetail.collectAsState()
    val appContext = LocalContext.current

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val quickEntries = remember(snapshot.entries) {
        snapshot.entries
            .filter { it.kind != EntryKind.FOLDER }
            .sortedWith(compareByDescending<LibraryEntry> { it.pinnedRank > 0 }.thenByDescending { it.playedMs })
            .take(8)
    }

    val madeForYou = remember(snapshot.entries) {
        val playlists = snapshot.entries.filter { it.kind == EntryKind.PLAYLIST || it.kind == EntryKind.ALBUM }
        val quickUris = playlists.take(8).map { it.uri }.toSet()
        playlists.filter { it.uri !in quickUris }
    }

    val recentTracks = remember(snapshot.tracks) {
        snapshot.tracks.values.sortedByDescending { it.addedMs }.take(8)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BloodifyTokens.CanvasGlow, BloodifyTokens.Canvas, BloodifyTokens.Canvas)
                )
            )
    ) {
        PullToRefreshBox(
            isRefreshing = spotifyLoading,
            onRefresh = { controller.refreshSpotifyLibrary() },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 18.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Editorial top header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BloodifyTokens.Gutter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BLOODIFY",
                            style = MaterialTheme.typography.labelSmall,
                            color = BloodifyTokens.CrimsonSoft
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.displaySmall,
                            color = BloodifyTokens.InkPrimary
                        )
                    }
                    IconButton(onClick = { controller.setShowPalette(true) }) {
                        Icon(
                            Icons.Rounded.KeyboardCommandKey,
                            contentDescription = "Command palette",
                            tint = BloodifyTokens.InkPrimary
                        )
                    }
                    IconButton(onClick = { controller.setShowVisualizer(true) }) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Visualizer",
                            tint = BloodifyTokens.CrimsonSoft
                        )
                    }
                    IconButton(onClick = { controller.navigate(AppRoute.SETTINGS) }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = BloodifyTokens.InkSecondary
                        )
                    }
                }
            }

            if (spotifyLoading || spotifyError.isNotBlank()) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (spotifyError.isNotBlank()) spotifyError else "بيتم تحميل مكتبة Spotify…",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (spotifyError.isNotBlank()) BloodifyTokens.Warning else BloodifyTokens.InkSecondary
                        )
                        if (spotifyError.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                androidx.compose.material3.TextButton(onClick = { controller.refreshSpotifyLibrary() }) {
                                    Text("إعادة المحاولة", color = BloodifyTokens.CrimsonSoft)
                                }
                                if (spotifyErrorDetail.isNotBlank()) {
                                    androidx.compose.material3.TextButton(onClick = {
                                        val clipboard = appContext
                                            .getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                            as? android.content.ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            android.content.ClipData.newPlainText("Spotify", spotifyErrorDetail)
                                        )
                                    }) {
                                        Text("نسخ التفاصيل", color = BloodifyTokens.InkSecondary)
                                    }
                                }
                            }
                            if (spotifyErrorDetail.isNotBlank()) {
                                Text(
                                    text = spotifyErrorDetail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BloodifyTokens.InkMuted,
                                    maxLines = 3,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Quick action pills
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = BloodifyTokens.Gutter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChipPill(
                            label = "Visualizer",
                            selected = false,
                            onClick = { controller.setShowVisualizer(true) }
                        )
                    }
                    item {
                        FilterChipPill(
                            label = "10-Band EQ",
                            selected = snapshot.eqCurve.enabled && snapshot.eqCurve.presetName != "flat",
                            onClick = { controller.setShowEqualizer(true) }
                        )
                    }
                    item {
                        FilterChipPill(
                            label = "Command Palette",
                            selected = false,
                            onClick = { controller.setShowPalette(true) }
                        )
                    }
                    item {
                        FilterChipPill(
                            label = "Shortcuts ?",
                            selected = false,
                            onClick = { controller.setShowShortcuts(true) }
                        )
                    }
                }
            }

            if (quickEntries.isEmpty() && !spotifyLoading && spotifyError.isBlank()) {
                item {
                    Text(
                        text = if (spotifyConnected)
                            "مكتبتك فاضية لسه — اعمل قائمة في Spotify أو ضيف ملفات من جهازك."
                        else
                            "مفيش حاجة هنا لسه. سجّل الدخول بحسابك في Spotify من الإعدادات، أو ضيف ملفات من جهازك.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BloodifyTokens.InkSecondary,
                        modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter)
                    )
                }
            }

            // 2-column Bento quick-picks grid
            item {
                Column(
                    modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    quickEntries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { entry ->
                                val activeHere = queue.sourceUri == entry.uri
                                BentoQuickTile(
                                    entry = entry,
                                    isActive = activeHere,
                                    isPlaying = isPlaying && activeHere,
                                    modifier = Modifier.weight(1f),
                                    onClick = { controller.openEntry(entry.uri) }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Made for you carousel
            if (madeForYou.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Made for you",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BloodifyTokens.InkPrimary,
                        modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BloodifyTokens.Gutter),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(madeForYou, key = { it.uri }) { entry ->
                            EditorialCard(
                                entry = entry,
                                onOpen = { controller.openEntry(entry.uri) },
                                onPlay = { controller.playEntry(entry) }
                            )
                        }
                    }
                }
            }

            // Jump back in (tracks)
            if (recentTracks.isNotEmpty()) item {
                Column(
                    modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick spin",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BloodifyTokens.InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { controller.setShowEqualizer(true) }) {
                            Icon(
                                Icons.Rounded.Equalizer,
                                contentDescription = "Equalizer",
                                tint = BloodifyTokens.InkSecondary
                            )
                        }
                    }
                    recentTracks.forEach { track ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .springClickable {
                                    controller.playSingleTrack(track, recentTracks.map { it.id })
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkTile(
                                    coverUri = track.coverUri,
                                    seed = track.title,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BloodifyTokens.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.artist} • ${track.album}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BloodifyTokens.InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = BloodifyTokens.InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BentoQuickTile(
    entry: LibraryEntry,
    isActive: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val iconKind = when (entry.kind) {
        EntryKind.LIKED -> "liked"
        EntryKind.LOCAL -> "folder"
        EntryKind.ALBUM -> "album"
        EntryKind.ARTIST -> "artist"
        EntryKind.PODCAST -> "podcast"
        else -> "track"
    }
    GlassCard(
        modifier = modifier
            .height(60.dp)
            .springClickable(onClick = onClick),
        cornerRadius = 12.dp,
        backgroundColor = if (isActive) BloodifyTokens.CrimsonWash else BloodifyTokens.Surface1,
        borderColor = if (isActive) BloodifyTokens.BorderActive else BloodifyTokens.BorderSubtle
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkTile(
                coverUri = entry.coverUri,
                seed = entry.name,
                cornerRadius = 10.dp,
                iconKind = iconKind,
                modifier = Modifier.size(60.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isActive) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
            if (isActive) {
                PlayingBarsIndicator(
                    isPlaying = isPlaying,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(width = 14.dp, height = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorialCard(
    entry: LibraryEntry,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .springClickable(onClick = onOpen)
    ) {
        Box(modifier = Modifier.size(156.dp)) {
            ArtworkTile(
                coverUri = entry.coverUri,
                seed = entry.name,
                cornerRadius = 16.dp,
                iconKind = if (entry.kind == EntryKind.ALBUM) "album" else "track",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(BloodifyTokens.Crimson)
                    .springClickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = entry.name,
            style = MaterialTheme.typography.titleMedium,
            color = BloodifyTokens.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = entry.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = BloodifyTokens.InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
