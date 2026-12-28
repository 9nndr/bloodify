package app.bloodify.android.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.abs

/**
 * Tactile spring press scale micro-interaction (`ui-moments`).
 */
fun Modifier.springClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "springScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Procedural artwork tile that renders a real cover URI via Coil when available,
 * or a unique rich gradient + glyph fallback keyed by seed.
 */
@Composable
fun ArtworkTile(
    coverUri: String,
    seed: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = BloodifyTokens.RadiusSmall,
    iconKind: String = "track"
) {
    val shape = RoundedCornerShape(cornerRadius)
    val palette = remember(seed) { artGradientFor(seed) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.first, palette.second, Color(0xFF14080C))
                )
            )
            .border(0.5.dp, Color(0x1FFFFFFF), shape),
        contentAlignment = Alignment.Center
    ) {
        if (coverUri.isNotBlank() && !coverUri.startsWith("seed:")) {
            AsyncImage(
                model = coverUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val icon = when (iconKind) {
                "liked" -> Icons.Rounded.Favorite
                "folder" -> Icons.Rounded.Folder
                "album" -> Icons.Rounded.Album
                "artist" -> Icons.Rounded.Person
                "podcast" -> Icons.Rounded.Podcasts
                "radio" -> Icons.Rounded.GraphicEq
                else -> Icons.Rounded.MusicNote
            }
            // Subtle concentric ring accent evocative of Bloodify's visual art
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.42f
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = r,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = r * 0.62f,
                    center = Offset(center.x - r * 0.08f, center.y - r * 0.08f)
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

fun artGradientFor(seed: String): Pair<Color, Color> {
    val swatches = listOf(
        Color(0xFFE11D48) to Color(0xFF4C0519),
        Color(0xFF0EA5E9) to Color(0xFF1E3A8A),
        Color(0xFFF59E0B) to Color(0xFF78350F),
        Color(0xFFA855F7) to Color(0xFF3B0764),
        Color(0xFF10B981) to Color(0xFF064E3B),
        Color(0xFFEC4899) to Color(0xFF831843),
        Color(0xFFF97316) to Color(0xFF7C2D12),
        Color(0xFF6366F1) to Color(0xFF1E1B4B)
    )
    return swatches[abs(seed.hashCode()) % swatches.size]
}

/**
 * Animated 3-bar playing indicator inside track rows (`ui-moments`).
 */
@Composable
fun PlayingBarsIndicator(
    isPlaying: Boolean,
    color: Color = BloodifyTokens.CrimsonSoft,
    modifier: Modifier = Modifier.size(width = 16.dp, height = 14.dp)
) {
    val transition = rememberInfiniteTransition(label = "bars")
    val b1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )
    Canvas(modifier = modifier) {
        val barW = size.width / 5f
        val heights = if (isPlaying) listOf(b1, b2, b3) else listOf(0.32f, 0.32f, 0.32f)
        heights.forEachIndexed { idx, frac ->
            val h = size.height * frac
            val x = idx * (barW * 1.85f)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = BloodifyTokens.RadiusCard,
    backgroundColor: Color = BloodifyTokens.Surface1,
    borderColor: Color = BloodifyTokens.BorderSubtle,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(0.75.dp, borderColor, shape),
        content = content
    )
}

@Composable
fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) BloodifyTokens.InkPrimary else BloodifyTokens.Surface2
    val fg = if (selected) BloodifyTokens.Canvas else BloodifyTokens.InkPrimary
    val border = if (selected) Color.Transparent else BloodifyTokens.BorderSubtle
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(0.5.dp, border, RoundedCornerShape(999.dp))
            .springClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
