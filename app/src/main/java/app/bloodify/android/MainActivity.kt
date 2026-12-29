package app.bloodify.android

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.bloodify.android.core.designsystem.BloodifyTheme
import app.bloodify.android.core.designsystem.BloodifyTokens
import app.bloodify.android.core.designsystem.springClickable
import app.bloodify.android.core.model.EntryKind
import app.bloodify.android.core.model.LOCAL_URI
import app.bloodify.android.feature.equalizer.EqualizerOverlay
import app.bloodify.android.feature.home.HomeScreen
import app.bloodify.android.feature.library.LibraryScreen
import app.bloodify.android.feature.palette.CommandPaletteOverlay
import app.bloodify.android.feature.player.FloatingMiniPlayer
import app.bloodify.android.feature.queue.QueueScreen
import app.bloodify.android.feature.player.FullPlayerOverlay
import app.bloodify.android.feature.playlist.PlaylistDetailScreen
import app.bloodify.android.feature.search.SearchScreen
import app.bloodify.android.feature.settings.SettingsScreen
import app.bloodify.android.feature.visualizer.VisualizerOverlay

class MainActivity : ComponentActivity() {
    private lateinit var controller: BloodifyController

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.rescanLocalMusic()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = (application as BloodifyApp).controller

        requestNeededPermissions()
        handleOAuthIntent(intent)

        setContent {
            BloodifyTheme {
                BloodifyRoot(controller = controller)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "bloodify" && data.host == "callback") {
            controller.handleSpotifyRedirect(data)
        }
    }

    private fun requestNeededPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        perms.add(Manifest.permission.RECORD_AUDIO)
        permissionLauncher.launch(perms.toTypedArray())
    }
}

@Composable
fun BloodifyRoot(controller: BloodifyController) {
    val route by controller.route.collectAsState()
    val showPlayer by controller.showPlayerSheet.collectAsState()
    val showEq by controller.showEqualizer.collectAsState()
    val showVis by controller.showVisualizer.collectAsState()
    val showPalette by controller.showPalette.collectAsState()
    val showShortcuts by controller.showShortcuts.collectAsState()
    val addTrack by controller.addToPlaylistTrack.collectAsState()
    val snapshot by controller.snapshot.collectAsState()
    val toast by controller.toastMessage.collectAsState()

    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(toast) {
        val msg = toast ?: return@LaunchedEffect
        snackbarHost.showSnackbar(msg)
        controller.clearToast()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BloodifyTokens.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Scaffold(
            containerColor = BloodifyTokens.Canvas
        ) { _ ->
            val bottomPadding = PaddingValues(bottom = 148.dp)
            when (route) {
                AppRoute.HOME -> HomeScreen(controller, bottomPadding)
                AppRoute.SEARCH -> SearchScreen(controller, bottomPadding)
                AppRoute.LIBRARY -> LibraryScreen(controller, bottomPadding)
                AppRoute.SETTINGS -> SettingsScreen(controller, bottomPadding)
                AppRoute.PLAYLIST -> PlaylistDetailScreen(controller, bottomPadding)
                AppRoute.QUEUE -> QueueScreen(controller, bottomPadding)
            }
        }

        // Persistent floating Mini-Player + Glass Bottom Navigation
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingMiniPlayer(controller)
            FloatingBottomNav(
                current = route,
                onSelect = { controller.navigate(it) }
            )
        }

        // Messages sit above the mini player and the bottom bar, so they are never hidden behind them.
        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 158.dp)
        ) { data ->
            androidx.compose.material3.Surface(
                color = BloodifyTokens.Surface3,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = data.visuals.message,
                    color = BloodifyTokens.InkPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        // Animated Overlays
        AnimatedVisibility(
            visible = showPlayer,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            FullPlayerOverlay(controller)
        }

        AnimatedVisibility(visible = showEq, enter = fadeIn(), exit = fadeOut()) {
            EqualizerOverlay(controller)
        }

        AnimatedVisibility(visible = showVis, enter = fadeIn(), exit = fadeOut()) {
            VisualizerOverlay(controller)
        }

        AnimatedVisibility(visible = showPalette, enter = fadeIn(), exit = fadeOut()) {
            CommandPaletteOverlay(controller)
        }

        // Add to playlist dialog
        addTrack?.let { track ->
            val targets = snapshot.entries.filter { it.isMine && it.kind == EntryKind.PLAYLIST && it.uri != LOCAL_URI }
            AlertDialog(
                onDismissRequest = { controller.promptAddToPlaylist(null) },
                containerColor = BloodifyTokens.Surface2,
                title = { Text("Add \"${track.title}\" to...", color = BloodifyTokens.InkPrimary) },
                text = {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(targets, key = { it.uri }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springClickable {
                                        controller.addTrackToPlaylist(pl.uri, track)
                                        controller.promptAddToPlaylist(null)
                                    }
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(pl.name, color = BloodifyTokens.InkPrimary, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { controller.promptAddToPlaylist(null) }) { Text("Close") }
                }
            )
        }

        // Shortcuts reference dialog (?)
        if (showShortcuts) {
            val keys = listOf(
                "Space" to "Play / Pause",
                "⌘ ← / ⌘ →" to "Previous / Next song",
                "← / →" to "Seek -5s / +5s",
                "⌘ K" to "Command palette",
                "⌘ L / /" to "Search",
                "V" to "Visualizer mode",
                "L / Q / E / P" to "Lyrics / Queue / Equalizer / Now Playing",
                "S / R / M" to "Shuffle / Repeat / Mute",
                "⌘ N" to "New playlist",
                "⌘ Z / ⇧ ⌘ Z" to "Undo / Redo",
                "?" to "Shortcuts help"
            )
            AlertDialog(
                onDismissRequest = { controller.setShowShortcuts(false) },
                containerColor = BloodifyTokens.Surface2,
                title = { Text("Keyboard Shortcuts", color = BloodifyTokens.InkPrimary) },
                text = {
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(keys) { (k, desc) ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(k, color = BloodifyTokens.CrimsonSoft, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.45f))
                                Text(desc, color = BloodifyTokens.InkPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.55f))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { controller.setShowShortcuts(false) }) { Text("Done", color = BloodifyTokens.CrimsonSoft) }
                }
            )
        }
    }
}

@Composable
private fun FloatingBottomNav(
    current: AppRoute,
    onSelect: (AppRoute) -> Unit
) {
    data class NavItem(val route: AppRoute, val label: String, val icon: ImageVector)
    val items = listOf(
        NavItem(AppRoute.HOME, "Home", Icons.Rounded.Home),
        NavItem(AppRoute.SEARCH, "Search", Icons.Rounded.Search),
        NavItem(AppRoute.LIBRARY, "Library", Icons.Rounded.LibraryMusic),
        NavItem(AppRoute.SETTINGS, "Settings", Icons.Rounded.Settings)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(BloodifyTokens.GlassStrong)
            .border(0.75.dp, BloodifyTokens.BorderSubtle, RoundedCornerShape(24.dp))
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = current == item.route || (current == AppRoute.PLAYLIST && item.route == AppRoute.LIBRARY)
            Column(
                modifier = Modifier
                    .springClickable { onSelect(item.route) }
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    item.icon,
                    contentDescription = item.label,
                    tint = if (selected) BloodifyTokens.CrimsonSoft else BloodifyTokens.InkMuted
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    item.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) BloodifyTokens.InkPrimary else BloodifyTokens.InkMuted
                )
            }
        }
    }
}
