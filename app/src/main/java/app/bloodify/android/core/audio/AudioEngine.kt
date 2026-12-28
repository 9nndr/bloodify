package app.bloodify.android.core.audio

import android.content.Context
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Visualizer
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.bloodify.android.core.model.AudioMetrics
import app.bloodify.android.core.model.EqCurve
import app.bloodify.android.core.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Core audio engine bridging Media3 ExoPlayer, hardware 10-band EQ mapping,
 * LoudnessEnhancer preamp, and FFT audio tap for Bloodify's real-time visualizers.
 */
class AudioEngine(private val context: Context) {
    private val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private var hardwareEq: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var audioVisualizer: Visualizer? = null
    private var lastCurve: EqCurve = EqCurve()
    private var hasRealMedia: Boolean = false
    private var simPhase: Float = 0f

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private val _metrics = MutableStateFlow(AudioMetrics())
    val metrics: StateFlow<AudioMetrics> = _metrics.asStateFlow()

    var onTrackEnded: (() -> Unit)? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (hasRealMedia) {
                    _isPlaying.value = isPlaying
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && hasRealMedia) {
                    onTrackEnded?.invoke()
                }
                if (playbackState == Player.STATE_READY && hasRealMedia) {
                    _durationMs.value = max(0L, player.duration)
                    attachEffects(player.audioSessionId)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachEffects(audioSessionId)
            }
        })
    }

    fun playTrack(track: Track) {
        val playableUri = when {
            track.streamUrl.startsWith("http") -> track.streamUrl
            track.isLocal && track.uri.startsWith("content://") -> track.uri
            track.isLocal && track.uri.startsWith("file://") -> track.uri
            else -> ""
        }

        if (playableUri.isNotBlank()) {
            hasRealMedia = true
            val item = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.parse(playableUri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .build()
                )
                .build()
            player.setMediaItem(item)
            player.prepare()
            player.play()
            _positionMs.value = 0L
            _durationMs.value = track.durationMs
            _isPlaying.value = true
        } else {
            // Seed/preview track without remote audio URL: smooth timer-driven playback
            // so users can explore lyrics, EQ, queue, and visualizers immediately.
            hasRealMedia = false
            player.stop()
            _positionMs.value = 0L
            _durationMs.value = if (track.durationMs > 0L) track.durationMs else 192_000L
            _isPlaying.value = true
        }
    }

    fun togglePlayPause() {
        val next = !_isPlaying.value
        _isPlaying.value = next
        if (hasRealMedia) {
            if (next) player.play() else player.pause()
        }
    }

    fun setPlaying(play: Boolean) {
        _isPlaying.value = play
        if (hasRealMedia) {
            if (play) player.play() else player.pause()
        }
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceIn(0L, max(1L, _durationMs.value))
        _positionMs.value = clamped
        if (hasRealMedia) {
            player.seekTo(clamped)
        }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_positionMs.value + deltaMs)
    }

    fun setVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        _volume.value = v
        if (v > 0f && _muted.value) _muted.value = false
        player.volume = if (_muted.value) 0f else v
    }

    fun toggleMute() {
        _muted.value = !_muted.value
        player.volume = if (_muted.value) 0f else _volume.value
    }

    fun applyEqualizer(curve: EqCurve) {
        lastCurve = curve
        val eq = hardwareEq ?: return
        try {
            eq.enabled = curve.enabled
            val numBands = eq.numberOfBands.toInt()
            val minLevel = eq.bandLevelRange[0].toInt()
            val maxLevel = eq.bandLevelRange[1].toInt()
            for (b in 0 until numBands) {
                // Map 10 Bloodify bands smoothly onto device hardware EQ bands
                val mappedIdx = if (numBands <= 1) 0 else (b * 9) / (numBands - 1)
                val db = curve.bandsDb.getOrElse(mappedIdx) { 0f }
                val mb = (db * 100f).toInt().coerceIn(minLevel, maxLevel)
                eq.setBandLevel(b.toShort(), mb.toShort())
            }
            loudnessEnhancer?.let { enh ->
                enh.enabled = curve.enabled && curve.preampDb != 0f
                enh.setTargetGain((curve.preampDb * 100f).toInt())
            }
        } catch (_: Throwable) {
            // Device refused audiofx adjustment; keep curve saved in UI state.
        }
    }

    /**
     * Called periodically (~30-60ms) from the main controller loop to advance timers
     * and compute live FFT / energy metrics for the visualizers.
     */
    fun tick(deltaMs: Long) {
        if (hasRealMedia) {
            if (_isPlaying.value) {
                _positionMs.value = max(0L, player.currentPosition)
                if (player.duration > 0L) _durationMs.value = player.duration
            }
        } else if (_isPlaying.value) {
            val nextPos = _positionMs.value + deltaMs
            if (nextPos >= _durationMs.value && _durationMs.value > 0L) {
                onTrackEnded?.invoke()
            } else {
                _positionMs.value = nextPos
            }
        }

        // Update harmonic metrics when visualizer isn't fed by hardware FFT
        if (audioVisualizer == null || !_isPlaying.value || !hasRealMedia) {
            simPhase += (deltaMs / 1000f) * if (_isPlaying.value) 3.4f else 0.7f
            val gain = if (_isPlaying.value) 1f else 0.22f
            val bass = (0.48f + 0.38f * abs(sin(simPhase * 1.15f))).coerceIn(0.05f, 1f) * gain
            val mid = (0.40f + 0.32f * abs(sin(simPhase * 1.92f + 0.7f))).coerceIn(0.05f, 1f) * gain
            val treble = (0.34f + 0.28f * abs(sin(simPhase * 3.1f + 1.4f))).coerceIn(0.05f, 1f) * gain
            val bands = List(16) { i ->
                val f = 0.9f + i * 0.27f
                val eqBoost = 1f + (lastCurve.bandsDb.getOrElse((i * 9) / 15) { 0f } / 16f)
                ((0.28f + 0.56f * abs(sin(simPhase * f + i * 0.45f))) * gain * eqBoost)
                    .coerceIn(0.04f, 1f)
            }
            _metrics.value = AudioMetrics(
                bass = bass,
                mid = mid,
                treble = treble,
                energy = (bass * 0.5f + mid * 0.3f + treble * 0.2f).coerceIn(0.04f, 1f),
                bands = bands
            )
        }
    }

    private fun attachEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        try {
            hardwareEq?.release()
            hardwareEq = Equalizer(0, sessionId)
            loudnessEnhancer?.release()
            loudnessEnhancer = LoudnessEnhancer(sessionId)
            applyEqualizer(lastCurve)
        } catch (_: Throwable) {
            hardwareEq = null
            loudnessEnhancer = null
        }

        try {
            audioVisualizer?.release()
            audioVisualizer = Visualizer(sessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0].coerceAtLeast(128)
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, rate: Int) = Unit
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, rate: Int) {
                        if (fft == null || fft.size < 32 || !_isPlaying.value) return
                        val out = MutableList(16) { 0f }
                        val binsPerBand = max(1, (fft.size / 2 - 2) / 16)
                        for (i in 0 until 16) {
                            var sum = 0f
                            for (j in 0 until binsPerBand) {
                                val idx = (i * binsPerBand + j + 1) * 2
                                if (idx + 1 < fft.size) {
                                    sum += hypot(fft[idx].toDouble(), fft[idx + 1].toDouble()).toFloat()
                                }
                            }
                            out[i] = (sum / (binsPerBand * 52f)).coerceIn(0.04f, 1f)
                        }
                        val bass = (out[0] + out[1] + out[2]) / 3f
                        val mid = (out[4] + out[5] + out[6] + out[7]) / 4f
                        val treble = (out[10] + out[11] + out[12] + out[13]) / 4f
                        _metrics.value = AudioMetrics(
                            bass = bass,
                            mid = mid,
                            treble = treble,
                            energy = (bass * 0.5f + mid * 0.3f + treble * 0.2f).coerceIn(0.04f, 1f),
                            bands = out
                        )
                    }
                }, Visualizer.getMaxCaptureRate() / 2, false, true)
                enabled = true
            }
        } catch (_: Throwable) {
            audioVisualizer = null
        }
    }

    fun release() {
        try {
            audioVisualizer?.release()
            hardwareEq?.release()
            loudnessEnhancer?.release()
        } catch (_: Throwable) {
        }
        player.release()
    }
}
