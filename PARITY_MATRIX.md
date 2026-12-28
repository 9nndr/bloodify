# Bloodify Android — Feature Parity Matrix

| Original Bloodify Feature | Android Rebuild (`app.bloodify.android`) | Implementation |
|---|---|---|
| Home (`Good evening`, quick grid, Made for you) | Yes (Editorial Bento redesign) | `feature/home/HomeScreen.kt` |
| Playlists, Folders, Liked Songs, Albums, Artists, Podcasts | Yes + Pin/Unpin + Nested folders | `feature/library/LibraryScreen.kt` |
| Playlist CRUD + Undo / Redo (`⌘Z` / `⇧⌘Z`) | Yes (Optimistic 40-step history stack) | `core/data/LibraryStore.kt` |
| Find in list + Column sorting | Yes (Title, Artist, Album, Added, Duration) | `feature/playlist/PlaylistDetailScreen.kt` |
| Queue (reorder, shuffle, repeat, song radio) | Yes (Move up/down, remove, radio) | `feature/player/MiniPlayerAndStage.kt` |
| Synced lyrics (click line to seek) | Yes (LRCLIB API + built-in fallback) | `core/data/LyricsRepository.kt` |
| 10-band Equalizer + 12 exact presets | Yes + live curve Canvas + hardware audiofx | `core/model/EqPresets.kt`, `feature/equalizer/EqualizerSheet.kt` |
| Local files (MP3, AAC, ALAC, FLAC, WAV, OGG, AIFF) | Yes (MediaStore + SAF folder picker) | `core/data/LocalMediaScanner.kt` |
| 5 Music-Reactive Visualizers (`Melt`, `Blocks`, `Light Show`, `Minimal`, `Tunnel`) | Yes (60fps Canvas + FFT audio tap + `.wgsl` import) | `feature/visualizer/VisualizerScreen.kt` |
| Command Palette (`⌘K`) | Yes (fuzzy scoring commands/lists/songs) | `feature/palette/CommandPaletteOverlay.kt` |
| Spotify OAuth PKCE sign-in & search | Yes (Chrome Custom Tabs `bloodify://callback`) | `core/data/SpotifyAuthManager.kt` |
| Spotify Soloist fallback guidance | Yes (Settings card) | `feature/settings/SettingsScreen.kt` |
| Cache management (500 MB cap) | Yes | `core/data/CacheManager.kt` |
| Keyboard shortcuts reference (`?`) | Yes | `MainActivity.kt` |
| Media keys & Now Playing notification | Yes (Media3 `MediaSessionService`) | `core/audio/BloodifyMediaService.kt` |
