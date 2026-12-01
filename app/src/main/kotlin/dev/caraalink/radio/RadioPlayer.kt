package dev.caraalink.radio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dev.caraalink.diagnostics.DiagnosticLogger
import dev.caraalink.settings.AppSettings

/**
 * Singleton-scoped internet radio player backed by ExoPlayer (Media3).
 *
 * Audio routing mirrors [AaAudioPlayer]: always picks an explicit output
 * device — A2DP if BT-preferred and connected, otherwise the built-in
 * speaker — to prevent the USB accessory from silently consuming the stream.
 *
 * The player outlives any single [CarSession]; it keeps playing if the
 * user switches to Android Auto mode and back, and is only released when
 * the foreground service shuts down (via [release]).
 *
 * All public methods are safe to call from any thread; they post to the
 * main thread internally when ExoPlayer requires it.
 */
class RadioPlayer(private val context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private val logger = DiagnosticLogger(context, "radio")
    private var player: ExoPlayer? = null

    // Observable state — read on any thread, written on main thread only.
    @Volatile var currentStation: RadioStation? = null
        private set
    @Volatile var isPlaying: Boolean = false
        private set
    @Volatile var isBuffering: Boolean = false
        private set
    @Volatile var errorMessage: String? = null
        private set

    /** Called on main thread whenever playback state changes. */
    var onStateChanged: (() -> Unit)? = null

    // ── Playback control ─────────────────────────────────────────────────────

    fun play(station: RadioStation) = main.post {
        logger.log("play: ${station.name} ${station.streamUrl}")
        errorMessage = null
        currentStation = station
        val p = getOrCreatePlayer()
        p.stop()
        p.setMediaItem(MediaItem.fromUri(station.streamUrl))
        p.prepare()
        p.play()
    }

    fun pause() = main.post {
        player?.pause()
    }

    fun resume() = main.post {
        player?.play()
    }

    fun stop() = main.post {
        player?.stop()
        isPlaying = false
        isBuffering = false
        currentStation = null
        onStateChanged?.invoke()
    }

    fun release() = main.post {
        player?.release()
        player = null
        isPlaying = false
        isBuffering = false
        currentStation = null
    }

    // ── Internal ─────────────────────────────────────────────────────────────

    private fun getOrCreatePlayer(): ExoPlayer {
        player?.let { return it }
        val p = ExoPlayer.Builder(context)
            .setAudioAttributes(
                Media3AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .build()
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                isBuffering = false
                logger.log("radio isPlaying=$playing station=${currentStation?.name}")
                onStateChanged?.invoke()
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_BUFFERING) logger.log("radio buffering: ${currentStation?.name}")
                onStateChanged?.invoke()
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                errorMessage = error.message ?: "Playback error"
                isPlaying = false
                isBuffering = false
                logger.log("radio error: $errorMessage (${currentStation?.name})")
                onStateChanged?.invoke()
            }
        })
        routeAudio(p)
        player = p
        return p
    }

    /**
     * Picks an explicit audio output device.
     * Same routing strategy as [AaAudioPlayer]: A2DP first if BT-preferred,
     * otherwise built-in speaker. Unconstrained default routing risks sending
     * audio to the USB accessory connection silently.
     */
    private fun routeAudio(p: ExoPlayer) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val useBt = AppSettings.aaAudioRoute(context) == AppSettings.AaAudioRoute.BT_PREFERRED
        val a2dp = if (useBt) devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP } else null
        val target = a2dp ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        if (target != null) {
            runCatching { p.setPreferredAudioDevice(target) }
            logger.log("radio audio → ${if (a2dp != null) "A2DP (${a2dp.productName})" else "built-in speaker"}")
        } else {
            logger.log("radio audio → default routing (no preferred device found)")
        }
    }
}
