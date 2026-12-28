package app.bloodify.android.feature.equalizer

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.FilterChipPill
import app.bloodify.android.core.model.EqPresets

@Composable
fun EqualizerOverlay(controller: BloodifyController) {
    val snapshot by controller.snapshot.collectAsState()
    val curve = snapshot.eqCurve

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF0080607))
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(BloodifyTokens.Surface1)
                .border(0.75.dp, BloodifyTokens.BorderSubtle, RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Equalizer", style = MaterialTheme.typography.headlineLarge, color = BloodifyTokens.InkPrimary)
                    Text("10-band curve • ${EqPresets.displayName(curve.presetName)}", style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkSecondary)
                }
                Switch(
                    checked = curve.enabled,
                    onCheckedChange = { controller.updateEqCurve(curve.copy(enabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = BloodifyTokens.Crimson)
                )
                IconButton(onClick = { controller.setShowEqualizer(false) }) {
                    Icon(Icons.Rounded.Close, "Close", tint = BloodifyTokens.InkPrimary)
                }
            }

            // Live Frequency Response Curve Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BloodifyTokens.Canvas)
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            ) {
                val midY = size.height / 2f
                drawLine(
                    color = Color.White.copy(alpha = 0.12f),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.5f
                )
                val path = Path()
                val fill = Path()
                curve.bandsDb.forEachIndexed { i, db ->
                    val x = (i / 9f) * size.width
                    val y = midY - (db / 12f) * (size.height * 0.44f)
                    if (i == 0) {
                        path.moveTo(x, y)
                        fill.moveTo(x, size.height)
                        fill.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fill.lineTo(x, y)
                    }
                }
                fill.lineTo(size.width, size.height)
                fill.close()
                drawPath(
                    fill,
                    brush = Brush.verticalGradient(
                        listOf(BloodifyTokens.Crimson.copy(alpha = if (curve.enabled) 0.32f else 0.08f), Color.Transparent)
                    )
                )
                drawPath(
                    path,
                    color = if (curve.enabled) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkMuted,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
                curve.bandsDb.forEachIndexed { i, db ->
                    val x = (i / 9f) * size.width
                    val y = midY - (db / 12f) * (size.height * 0.44f)
                    drawCircle(
                        color = if (curve.enabled) BloodifyTokens.InkPrimary else BloodifyTokens.InkMuted,
                        radius = 5f,
                        center = Offset(x, y)
                    )
                }
            }

            // All 12 exact Bloodify presets
            LazyRow(
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(EqPresets.all) { (key, _) ->
                    FilterChipPill(
                        label = EqPresets.displayName(key),
                        selected = curve.presetName == key,
                        onClick = { controller.selectEqPreset(key) }
                    )
                }
            }

            // Preamp slider
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Preamp", style = MaterialTheme.typography.labelMedium, color = BloodifyTokens.InkSecondary, modifier = Modifier.width(56.dp))
                Slider(
                    value = curve.preampDb,
                    onValueChange = { controller.updateEqCurve(curve.copy(preampDb = it, presetName = "custom")) },
                    valueRange = -12f..6f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = BloodifyTokens.CrimsonSoft,
                        activeTrackColor = BloodifyTokens.Crimson
                    )
                )
                Text("%+.1f dB".format(curve.preampDb), style = MaterialTheme.typography.labelMedium, color = BloodifyTokens.InkPrimary, modifier = Modifier.width(58.dp))
            }

            // 10 frequency bands
            curve.bandsDb.forEachIndexed { idx, value ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${EqPresets.bandLabels[idx]} Hz",
                        style = MaterialTheme.typography.labelMedium,
                        color = BloodifyTokens.InkSecondary,
                        modifier = Modifier.width(56.dp)
                    )
                    Slider(
                        value = value,
                        onValueChange = { newVal ->
                            val updated = curve.bandsDb.toMutableList()
                            updated[idx] = newVal
                            controller.updateEqCurve(curve.copy(bandsDb = updated, presetName = "custom"))
                        },
                        valueRange = -12f..12f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = BloodifyTokens.InkPrimary,
                            activeTrackColor = BloodifyTokens.Crimson,
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                        )
                    )
                    Text(
                        text = "%+.1f".format(value),
                        style = MaterialTheme.typography.labelMedium,
                        color = BloodifyTokens.InkPrimary,
                        modifier = Modifier.width(42.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
