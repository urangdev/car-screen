package dev.caraalink.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import dev.caraalink.diagnostics.DiagnosticLogger
import dev.caraalink.radio.RadioPlayer
import dev.caraalink.radio.RadioStation
import dev.caraalink.settings.AppSettings

/**
 * Manages voice recognition sessions.
 *
 * - Tap-to-listen via [toggleListening]
 * - Integrates with [RadioPlayer] to pause/resume around a session
 * - Calls [onCommand] with the parsed [VoiceCommand]
 * - [onUiUpdate] delivers status text for the car screen overlay
 *
 * WakeWordEngine is intentionally omitted: it requires the sherpa-onnx native
 * library and a bundled ONNX model (kws-karbit/) which are not in this repo.
 * The tap-to-listen path is fully functional without it.
 */
class VoiceCommandManager(
    context: Context,
    private val onUiUpdate: (String) -> Unit,
    private val onPauseWebForVoice: () -> Boolean = { false },
    private val onResumeWebAfterVoice: () -> Unit = {},
    private val radioPlayer: RadioPlayer? = null,
    private val onCommand: (VoiceCommand, resumeMedia: () -> Unit) -> Unit,
) {
    private val appContext = context.applicationContext
    private val logger = DiagnosticLogger(appContext, "voice-cmd")
    private val main = Handler(Looper.getMainLooper())

    private enum class State { IDLE, LISTENING }
    private var state = State.IDLE
    private var destroyed = false

    private var recognizer: SpeechRecognizer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var pausedRadioStation: RadioStation? = null
    private var pausedWebMedia = false
    private var startRunnable: Runnable? = null

    val isListening get() = state == State.LISTENING

    fun toggleListening() = main.post {
        if (state != State.IDLE) cancel() else startListening()
    }

    fun startListening(wakeLabel: String? = null) = main.post {
        if (destroyed || state != State.IDLE) return@post
        if (!AppSettings.isVoiceCommandEnabled(appContext)) return@post
        if (appContext.checkSelfPermission("android.permission.RECORD_AUDIO") != 0) {
            onUiUpdate("Izin mikrofon belum aktif"); return@post
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onUiUpdate("Layanan pengenal suara Google tidak tersedia"); return@post
        }
        prepareAudio()
        state = State.LISTENING
        val label = if (wakeLabel != null) "$wakeLabel · Mendengarkan..." else "Mendengarkan perintah..."
        onUiUpdate(label)
        playStartCue()
        val r = Runnable { if (!destroyed && state == State.LISTENING) beginRecognition() }
        startRunnable = r
        main.postDelayed(r, 220L)
    }

    fun cancel() = main.post {
        startRunnable?.let { main.removeCallbacks(it) }
        startRunnable = null
        if (state == State.IDLE) return@post
        runCatching { recognizer?.cancel() }
        state = State.IDLE
        finishAudio(resumeMedia = false)
        onUiUpdate("")
    }

    fun destroy() {
        destroyed = true
        main.post {
            startRunnable?.let { main.removeCallbacks(it) }
            startRunnable = null
            runCatching { recognizer?.destroy() }
            recognizer = null
            state = State.IDLE
            finishAudio(resumeMedia = false)
        }
    }

    // ── internals ─────────────────────────────────────────────────────────────

    private fun beginRecognition() {
        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also {
            it.setRecognitionListener(listener)
            recognizer = it
        }
        val intent = Intent("android.speech.action.RECOGNIZE_SPEECH").apply {
            putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form")
            putExtra("android.speech.extra.LANGUAGE", "id-ID")
            putExtra("android.speech.extra.LANGUAGE_PREFERENCE", "id-ID")
            putExtra("android.speech.extra.PARTIAL_RESULTS", true)
            putExtra("android.speech.extra.MAX_RESULTS", 5)
            putExtra("android.speech.extras.SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS", 1200L)
            putExtra("android.speech.extras.SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS", 900L)
            putExtra("calling_package", appContext.packageName)
        }
        runCatching { rec.startListening(intent) }.onFailure { e ->
            logger.log("startListening failed: ${e.message}")
            state = State.IDLE
            finishAudio(resumeMedia = true)
            onUiUpdate("Gagal memulai mikrofon")
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partial: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onResults(results: Bundle?) {
            if (destroyed || state != State.LISTENING) return
            val hypotheses = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.filterNotNull() ?: emptyList()
            logger.log("voice results: $hypotheses")
            state = State.IDLE
            val cmd = VoiceCommandParser.parseBest(hypotheses)
            logger.log("voice command: $cmd")
            onUiUpdate("")
            val resume = { finishAudio(resumeMedia = true) }
            finishAudio(resumeMedia = false)
            onCommand(cmd, resume)
        }

        override fun onError(error: Int) {
            if (destroyed) return
            logger.log("voice error: $error")
            state = State.IDLE
            finishAudio(resumeMedia = true)
            if (error != SpeechRecognizer.ERROR_CLIENT) onUiUpdate("")
        }
    }

    private fun prepareAudio() {
        val am = appContext.getSystemService(AudioManager::class.java) ?: return
        if (AppSettings.aaAudioRoute(appContext) == AppSettings.AaAudioRoute.DEVICE_ONLY) {
            runCatching { am.stopBluetoothSco() }
            runCatching { am.isBluetoothScoOn = false }
        }
        pausedWebMedia = onPauseWebForVoice()
        if (radioPlayer?.isPlaying == true) {
            pausedRadioStation = radioPlayer.currentStation
            radioPlayer.stop()
        }
        if (focusRequest == null) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener {}
                .build()
            focusRequest = req
            runCatching { am.requestAudioFocus(req) }
        }
    }

    private fun finishAudio(resumeMedia: Boolean) {
        val am = appContext.getSystemService(AudioManager::class.java)
        focusRequest?.let { req ->
            focusRequest = null
            runCatching { am?.abandonAudioFocusRequest(req) }
        }
        val webWasPaused = pausedWebMedia
        val radioWasPaused = pausedRadioStation
        pausedWebMedia = false
        pausedRadioStation = null
        if (resumeMedia) {
            if (webWasPaused) onResumeWebAfterVoice()
            else if (radioWasPaused != null) radioPlayer?.play(radioWasPaused)
        }
    }

    private fun playStartCue() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
            main.postDelayed({ runCatching { tg.release() } }, 210L)
        }
    }
}
