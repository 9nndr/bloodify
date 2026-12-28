package app.bloodify.android.feature.palette

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.bloodify.android.BloodifyController
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.springClickable

/**
 * Command Palette overlay matching Bloodify's ⌘K launcher:
 * instant fuzzy search across commands, playlists, and songs.
 */
@Composable
fun CommandPaletteOverlay(controller: BloodifyController) {
    var query by remember { mutableStateOf("") }
    val hits = remember(query) { controller.paletteHits(query) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050405))
            .springClickable { controller.setShowPalette(false) }
            .padding(horizontal = 16.dp, vertical = 48.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(BloodifyTokens.Surface2)
                .border(0.75.dp, BloodifyTokens.BorderActive, RoundedCornerShape(22.dp))
                .springClickable { /* consume click inside sheet */ }
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Type a command, playlist, or song...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = BloodifyTokens.CrimsonSoft) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { controller.setShowPalette(false) }) {
                    Icon(Icons.Rounded.Close, "Close", tint = BloodifyTokens.InkSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(hits, key = { it.id }) { hit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BloodifyTokens.Surface1)
                            .springClickable {
                                controller.setShowPalette(false)
                                hit.action()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(hit.label, style = MaterialTheme.typography.titleSmall, color = BloodifyTokens.InkPrimary)
                            if (hit.subtitle.isNotBlank()) {
                                Text(hit.subtitle, style = MaterialTheme.typography.bodySmall, color = BloodifyTokens.InkMuted)
                            }
                        }
                        if (hit.shortcutHint.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(BloodifyTokens.Surface3)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(hit.shortcutHint, style = MaterialTheme.typography.labelSmall, color = BloodifyTokens.InkSecondary)
                            }
                        } else {
                            Spacer(Modifier.width(4.dp))
                            Text(hit.category, style = MaterialTheme.typography.labelSmall, color = BloodifyTokens.CrimsonSoft)
                        }
                    }
                }
            }
        }
    }
}
