package app.bloodify.android.feature.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bloodify.android.AppRoute
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.ArtworkTile
import app.bloodify.android.core.designsystem.BloodifyTokens

/**
 * The queue as its own screen: the list starts under its own header, so nothing scrolls under
 * the player's chips, and every row carries the track's artwork.
 */
@Composable
fun QueueScreen(
    controller: BloodifyController,
    bottomPadding: PaddingValues
) {
    val snapshot by controller.snapshot.collectAsState()
    val queue by controller.queue.collectAsState()
    val currentTrack by controller.currentTrack.collectAsState()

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
            Column(modifier = Modifier.weight(1f)) {
                Text("Queue", style = MaterialTheme.typography.headlineLarge, color = BloodifyTokens.InkPrimary)
                Text(
                    text = if (queue.trackIds.isEmpty()) "مفيش أغاني في القائمة" else "${queue.trackIds.size} أغنية",
                    style = MaterialTheme.typography.labelSmall,
                    color = BloodifyTokens.InkMuted
                )
            }
        }

        if (queue.trackIds.isEmpty()) {
            Text(
                text = "شغّل قائمة أو أغنية، وهتلاقي ترتيب التشغيل هنا.",
                style = MaterialTheme.typography.bodyMedium,
                color = BloodifyTokens.InkSecondary,
                modifier = Modifier.padding(horizontal = BloodifyTokens.Gutter, vertical = 12.dp)
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = BloodifyTokens.Gutter,
                end = BloodifyTokens.Gutter,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(queue.trackIds) { index, trackId ->
                val track = snapshot.tracks[trackId] ?: return@itemsIndexed
                val isCurrent = track.id == currentTrack?.id || index == queue.currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) BloodifyTokens.CrimsonWash else BloodifyTokens.Surface1)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkTile(
                        coverUri = track.coverUri,
                        seed = track.title,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isCurrent) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = BloodifyTokens.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { controller.moveQueueItem(index, index - 1) }, enabled = index > 0) {
                        Icon(Icons.Rounded.ArrowUpward, "Up", tint = BloodifyTokens.InkSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { controller.moveQueueItem(index, index + 1) },
                        enabled = index < queue.trackIds.lastIndex
                    ) {
                        Icon(Icons.Rounded.ArrowDownward, "Down", tint = BloodifyTokens.InkSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { controller.removeFromQueue(index) }) {
                        Icon(Icons.Rounded.Close, "Remove", tint = BloodifyTokens.InkMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
