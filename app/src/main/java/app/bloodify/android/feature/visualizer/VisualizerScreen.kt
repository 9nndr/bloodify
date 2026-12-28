package app.bloodify.android.feature.visualizer

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.bloodify.android.BloodifyController
import app.bloodify.android.PlayerOverlayTab
import app.bloodify.android.core.designsystem.ArtworkTile
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.FilterChipPill
import app.bloodify.android.core.designsystem.formatDuration
import app.bloodify.android.core.designsystem.springClickable
import app.bloodify.android.core.model.AudioMetrics
import app.bloodify.android.core.model.RepeatMode
import app.bloodify.android.core.model.VisualLookId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen 60fps audio-reactive Visualizer implementing all 5 Bloodify visual looks:
 * Melt, Blocks, Light Show, Minimal, and Tunnel.
 */
@Composable
fun VisualizerOverlay(controller: BloodifyController) {
    val snapshot by controller.snapshot.collectAsState()
    val metrics by controller.audioMetrics.collectAsState()
    val track by controller.currentTrack.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val pos by controller.positionMs.collectAsState()
    val dur by controller.durationMs.collectAsState()
    val queue by controller.queue.collectAsState()

    val look = snapshot.selectedVisual
    var time by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = (nanos - lastNanos) / 1_000_000_000f
                    time += dt * if (isPlaying) 1f else 0.25f
                }
                lastNanos = nanos
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BloodifyTokens.CanvasDeep)
    ) {
        // Real-time GPU-accelerated Canvas renderer
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (look) {
                VisualLookId.MELT -> drawMelt(time, metrics)
                VisualLookId.BLOCKS -> drawBlocks(time, metrics)
                VisualLookId.LIGHT_SHOW -> drawLightShow(time, metrics)
                VisualLookId.MINIMAL -> drawMinimal(time, metrics)
                VisualLookId.TUNNEL -> drawTunnel(time, metrics)
            }
        }

        // Top visual selector pills
        LazyRow(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 20.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VisualLookId.entries) { v ->
                FilterChipPill(
                    label = v.displayName,
                    selected = look == v,
                    onClick = { controller.selectVisual(v) }
                )
            }
        }

        // Bottom overlay matching Bloodify docs/visualizer.jpg
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC060405), Color(0xF0060405))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            track?.let { t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArtworkTile(t.coverUri, t.title, cornerRadius = 12.dp, modifier = Modifier.size(62.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(t.title, style = MaterialTheme.typography.displaySmall, color = BloodifyTokens.InkPrimary)
                        Text(t.artist, style = MaterialTheme.typography.bodyMedium, color = BloodifyTokens.InkSecondary)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // Hairline glowing progress bar
            val progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(BloodifyTokens.Crimson)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${formatDuration(pos)} / ${formatDuration(dur)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BloodifyTokens.InkSecondary
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { controller.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (queue.shuffle) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkPrimary)
                }
                IconButton(onClick = { controller.previousTrack() }) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = BloodifyTokens.InkPrimary)
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(BloodifyTokens.InkPrimary)
                        .springClickable { controller.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play/Pause",
                        tint = BloodifyTokens.Canvas
                    )
                }
                IconButton(onClick = { controller.nextTrack() }) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = BloodifyTokens.InkPrimary)
                }
                IconButton(onClick = { controller.cycleRepeat() }) {
                    Icon(
                        Icons.Rounded.Repeat,
                        "Repeat",
                        tint = if (queue.repeat != RepeatMode.OFF) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkPrimary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = { controller.cycleVisual(-1) }) {
                    Icon(Icons.Rounded.ChevronLeft, "Previous visual", tint = BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.cycleVisual(1) }) {
                    Icon(Icons.Rounded.ChevronRight, "Next visual", tint = BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.setShowVisualizer(false); controller.openPlayer(PlayerOverlayTab.LYRICS) }) {
                    Icon(Icons.Rounded.Lyrics, "Lyrics", tint = BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.setShowEqualizer(true) }) {
                    Icon(Icons.Rounded.Equalizer, "EQ", tint = BloodifyTokens.InkSecondary)
                }
                IconButton(onClick = { controller.setShowVisualizer(false) }) {
                    Icon(Icons.Rounded.Close, "Close visualizer", tint = BloodifyTokens.InkPrimary)
                }
            }
        }
    }
}

private fun DrawScope.drawMelt(t: Float, m: AudioMetrics) {
    // Rich crimson-gold molten organic contours echoing Bloodify's Melt visual
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color(0xFF4A0D18), Color(0xFF1F1205), Color(0xFF060405)),
            center = center,
            radius = size.maxDimension * 0.72f
        )
    )
    val palette = listOf(
        Color(0xFFEAB308), Color(0xFFE11D48), Color(0xFF06B6D4),
        Color(0xFFF97316), Color(0xFFFB7185), Color(0xFFFDE047)
    )
    for (ring in 0..9) {
        val baseR = (ring + 1) * (size.minDimension * 0.058f) * (1f + m.bass * 0.25f)
        val path = Path()
        val steps = 72
        for (s in 0..steps) {
            val angle = (s / steps.toFloat()) * 2f * PI.toFloat()
            val wobble = sin(angle * (3 + (ring % 4)) + t * (1.2f + ring * 0.1f)) * (18f + m.energy * 38f) +
                cos(angle * 5f - t * 0.9f) * (12f + m.treble * 24f)
            val r = baseR + wobble
            val x = center.x + cos(angle) * r
            val y = center.y + sin(angle) * r
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path,
            color = palette[ring % palette.size].copy(alpha = 0.55f - ring * 0.03f),
            style = Stroke(width = 8f + m.bass * 10f)
        )
    }
    // Glowing core
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFF4D6D).copy(alpha = 0.85f), Color.Transparent),
            center = center,
            radius = size.minDimension * (0.18f + m.bass * 0.12f)
        ),
        radius = size.minDimension * (0.18f + m.bass * 0.12f),
        center = center
    )
}

private fun DrawScope.drawBlocks(t: Float, m: AudioMetrics) {
    drawRect(Color(0xFF07050A))
    val cols = 16
    val gap = 8f
    val barW = (size.width - gap * (cols + 1)) / cols
    for (i in 0 until cols) {
        val level = m.bands.getOrElse(i) { 0.2f }
        val h = size.height * (0.12f + level * 0.62f)
        val x = gap + i * (barW + gap)
        val y = center.y - h / 2f + sin(t * 2f + i * 0.4f) * 18f
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFF4C0519))
            ),
            topLeft = Offset(x, y),
            size = Size(barW, h),
            cornerRadius = CornerRadius(12f, 12f)
        )
    }
}

private fun DrawScope.drawLightShow(t: Float, m: AudioMetrics) {
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF0B1026), Color(0xFF1A0712), Color(0xFF060405)))
    )
    for (beam in 0..7) {
        val angle = sin(t * (0.8f + beam * 0.15f) + beam) * 0.75f
        val originX = if (beam % 2 == 0) size.width * 0.15f else size.width * 0.85f
        val targetX = center.x + sin(angle) * size.width * 0.9f
        val targetY = size.height * 0.95f
        val color = when (beam % 3) {
            0 -> Color(0xFFE11D48)
            1 -> Color(0xFF38BDF8)
            else -> Color(0xFFFDE047)
        }
        drawLine(
            color = color.copy(alpha = 0.24f + m.treble * 0.45f),
            start = Offset(originX, 0f),
            end = Offset(targetX, targetY),
            strokeWidth = 28f + m.bass * 36f
        )
    }
}

private fun DrawScope.drawMinimal(t: Float, m: AudioMetrics) {
    drawRect(Color(0xFF0A0809))
    val r = size.minDimension * (0.24f + m.bass * 0.08f)
    drawCircle(
        color = BloodifyTokens.Crimson.copy(alpha = 0.35f),
        radius = r * 1.18f,
        center = center,
        style = Stroke(width = 2f)
    )
    drawCircle(
        color = BloodifyTokens.InkPrimary.copy(alpha = 0.85f),
        radius = r,
        center = center,
        style = Stroke(width = 4f)
    )
    val bars = 48
    for (i in 0 until bars) {
        val angle = (i / bars.toFloat()) * 2f * PI.toFloat() + t * 0.18f
        val amp = m.bands[i % m.bands.size] * (size.minDimension * 0.14f)
        val p1 = Offset(center.x + cos(angle) * r, center.y + sin(angle) * r)
        val p2 = Offset(center.x + cos(angle) * (r + amp), center.y + sin(angle) * (r + amp))
        drawLine(BloodifyTokens.CrimsonSoft, p1, p2, strokeWidth = 3f)
    }
}

private fun DrawScope.drawTunnel(t: Float, m: AudioMetrics) {
    drawRect(Color(0xFF060405))
    val rings = 18
    for (i in 0 until rings) {
        val progress = ((i / rings.toFloat()) + (t * (0.35f + m.energy * 0.5f))) % 1f
        val r = progress * size.maxDimension * 0.72f
        val hueColor = if (i % 2 == 0) BloodifyTokens.Crimson else Color(0xFFF59E0B)
        drawCircle(
            color = hueColor.copy(alpha = (1f - progress) * 0.7f),
            radius = r,
            center = center,
            style = Stroke(width = 2f + progress * (8f + m.bass * 10f))
        )
    }
}
