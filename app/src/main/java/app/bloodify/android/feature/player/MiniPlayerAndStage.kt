package app.bloodify.android.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bloodify.android.BloodifyController
import app.bloodify.android.PlayerOverlayTab
import app.bloodify.android.core.designsystem.ArtworkTile
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.FilterChipPill
import app.bloodify.android.core.designsystem.artGradientFor
import app.bloodify.android.core.designsystem.formatDuration
import app.bloodify.android.core.designsystem.springClickable
import app.bloodify.android.core.model.RepeatMode

@Composable
fun FloatingMiniPlayer(
    controller: BloodifyController,
    modifier: Modifier = Modifier
) {
    val track by controller.currentTrack.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val pos by controller.positionMs.collectAsState()
    val dur by controller.durationMs.collectAsState()
    val snapshot by controller.snapshot.collectAsState()

    val current = track ?: return
    val progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    val liked = current.id in snapshot.likedTrackIds

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(BloodifyTokens.GlassStrong)
            .border(0.75.dp, BloodifyTokens.BorderSubtle, RoundedCornerShape(18.dp))
            .springClickable { controller.openPlayer(PlayerOverlayTab.ART) }
    ) {
        Column {
            // Top glowing hairline progress rail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(BloodifyTokens.Crimson, BloodifyTokens.CrimsonSoft)
                            )
                        )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkTile(current.coverUri, current.title, cornerRadius = 10.dp, modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = BloodifyTokens.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = current.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = BloodifyTokens.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { controller.toggleLike(current.id) }) {
                    Icon(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Like",
                        tint = if (liked) BloodifyTokens.Crimson else BloodifyTokens.InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { controller.togglePlayPause() }) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play/Pause",
                        tint = BloodifyTokens.InkPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(onClick = { controller.nextTrack() }) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        "Next",
                        tint = BloodifyTokens.InkSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FullPlayerOverlay(controller: BloodifyController) {
    val track by controller.currentTrack.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val pos by controller.positionMs.collectAsState()
    val dur by controller.durationMs.collectAsState()
    val volume by controller.volume.collectAsState()
    val muted by controller.muted.collectAsState()
    val queue by controller.queue.collectAsState()
    val lyrics by controller.lyrics.collectAsState()
    val tab by controller.playerTab.collectAsState()
    val snapshot by controller.snapshot.collectAsState()

    val current = track ?: return
    val liked = current.id in snapshot.likedTrackIds
    val tint = artGradientFor(current.title).first.copy(alpha = 0.45f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(tint, BloodifyTokens.Canvas, BloodifyTokens.CanvasDeep)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { controller.closePlayer() }) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", tint = BloodifyTokens.InkPrimary, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "NOW PLAYING",
                    style = MaterialTheme.typography.labelSmall,
                    color = BloodifyTokens.InkSecondary
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { controller.setShowVisualizer(true) }) {
                    Icon(Icons.Rounded.AutoAwesome, "Visualizer", tint = BloodifyTokens.CrimsonSoft)
                }
            }

            // Tab selector pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                FilterChipPill("Player", tab == PlayerOverlayTab.ART, { controller.setPlayerTab(PlayerOverlayTab.ART) })
                Spacer(Modifier.width(8.dp))
                FilterChipPill("Lyrics", tab == PlayerOverlayTab.LYRICS, { controller.setPlayerTab(PlayerOverlayTab.LYRICS) })
                Spacer(Modifier.width(8.dp))
                FilterChipPill("Queue (${queue.trackIds.size})", tab == PlayerOverlayTab.QUEUE, { controller.setPlayerTab(PlayerOverlayTab.QUEUE) })
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    PlayerOverlayTab.ART -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ArtworkTile(
                                coverUri = current.coverUri,
                                seed = current.title,
                                cornerRadius = BloodifyTokens.RadiusStage,
                                modifier = Modifier.size(290.dp)
                            )
                            Spacer(Modifier.height(26.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = current.title,
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = BloodifyTokens.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${current.artist}${if (current.album.isNotBlank()) " • ${current.album}" else ""}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BloodifyTokens.InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { controller.toggleLike(current.id) }) {
                                    Icon(
                                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        "Like",
                                        tint = if (liked) BloodifyTokens.Crimson else BloodifyTokens.InkPrimary
                                    )
                                }
                                IconButton(onClick = { controller.promptAddToPlaylist(current) }) {
                                    Icon(Icons.Rounded.Add, "Add to playlist", tint = BloodifyTokens.InkPrimary)
                                }
                            }
                        }
                    }

                    PlayerOverlayTab.LYRICS -> {
                        val listState = rememberLazyListState()
                        val activeIdx = lyrics.indexOfLast { it.timeMs <= pos }.coerceAtLeast(0)
                        LaunchedEffect(activeIdx) {
                            if (lyrics.isNotEmpty()) {
                                listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            itemsIndexed(lyrics) { idx, line ->
                                val isCurrent = idx == activeIdx
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = if (isCurrent) 24.sp else 19.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isCurrent) BloodifyTokens.InkPrimary else BloodifyTokens.InkMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .springClickable { controller.audio.seekTo(line.timeMs) }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }

                    PlayerOverlayTab.QUEUE -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(queue.trackIds) { idx, tid ->
                                val t = snapshot.tracks[tid] ?: return@itemsIndexed
                                val isCurrent = idx == queue.currentIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isCurrent) BloodifyTokens.CrimsonWash else BloodifyTokens.Surface1)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkTile(t.coverUri, t.title, modifier = Modifier.size(42.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            t.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isCurrent) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(t.artist, style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkSecondary, maxLines = 1)
                                    }
                                    IconButton(onClick = { controller.moveQueueItem(idx, idx - 1) }, enabled = idx > 0) {
                                        Icon(Icons.Rounded.ArrowUpward, "Up", tint = BloodifyTokens.InkSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { controller.moveQueueItem(idx, idx + 1) }, enabled = idx < queue.trackIds.lastIndex) {
                                        Icon(Icons.Rounded.ArrowDownward, "Down", tint = BloodifyTokens.InkSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { controller.removeFromQueue(idx) }) {
                                        Icon(Icons.Rounded.Close, "Remove", tint = BloodifyTokens.InkMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Seekbar
            val maxDur = dur.coerceAtLeast(1L).toFloat()
            Slider(
                value = pos.toFloat().coerceIn(0f, maxDur),
                onValueChange = { controller.audio.seekTo(it.toLong()) },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(
                    thumbColor = BloodifyTokens.InkPrimary,
                    activeTrackColor = BloodifyTokens.Crimson,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatDuration(pos), style = MaterialTheme.typography.labelMedium, color = BloodifyTokens.InkMuted)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(dur), style = MaterialTheme.typography.labelMedium, color = BloodifyTokens.InkMuted)
            }

            Spacer(Modifier.height(8.dp))

            // Primary Transport Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { controller.toggleShuffle() }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        "Shuffle",
                        tint = if (queue.shuffle) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkSecondary
                    )
                }
                IconButton(onClick = { controller.previousTrack() }) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = BloodifyTokens.InkPrimary, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(BloodifyTokens.InkPrimary)
                        .springClickable { controller.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play/Pause",
                        tint = BloodifyTokens.Canvas,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = { controller.nextTrack() }) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = BloodifyTokens.InkPrimary, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { controller.cycleRepeat() }) {
                    Icon(
                        if (queue.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Repeat",
                        tint = if (queue.repeat != RepeatMode.OFF) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkSecondary
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Volume & Utility Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { controller.audio.toggleMute() }) {
                    Icon(
                        if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        "Mute",
                        tint = BloodifyTokens.InkSecondary
                    )
                }
                Slider(
                    value = if (muted) 0f else volume,
                    onValueChange = { controller.audio.setVolume(it) },
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = BloodifyTokens.InkPrimary,
                        activeTrackColor = BloodifyTokens.InkPrimary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
                IconButton(onClick = { controller.startSongRadio(current) }) {
                    Icon(Icons.Rounded.Radio, "Song radio", tint = BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.setPlayerTab(PlayerOverlayTab.LYRICS) }) {
                    Icon(Icons.Rounded.Lyrics, "Lyrics", tint = if (tab == PlayerOverlayTab.LYRICS) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.setShowEqualizer(true) }) {
                    Icon(Icons.Rounded.Equalizer, "Equalizer", tint = BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.setPlayerTab(PlayerOverlayTab.QUEUE) }) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = if (tab == PlayerOverlayTab.QUEUE) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkSecondary)
                }
            }
        }
    }
}
