package com.saif.sam.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState

/**
 * Continuous speech recognition built on Android's SpeechRecognizer.
 * - Only human speech produces results (the recognizer's neural VAD + noise suppression ignores
 *   fans, traffic, music beats); low-confidence noise matches are filtered out.
 * - Automatically restarts, recovers from busy/client errors and backs off on network errors.
 * - Optionally mutes the system "beep" that some phones play on every restart.
 */
class VoiceInput(private val context: Context, private val listener: Listener) {

    interface Listener {
        fun onSpeechResults(results: List<String>, confidences: FloatArray?)
        fun onPartial(text: String)
        fun onSilence()          // nothing was said (timeout / no match)
        fun onSpeechBegin() {}   // a human started talking
        fun onFatalError(code: Int)
    }

    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var recognizer: SpeechRecognizer? = null
    @Volatile var active = false
        private set
    private var networkFailures = 0
    private var mutedStreams = mutableListOf<Int>()

    private inline fun safe(block: () -> Unit) {
        try { block() } catch (e: Throwable) { com.saif.sam.SamApp.instance.record(Thread.currentThread(), e) }
    }
    private fun safeErr(code: Int) = safe { listener.onFatalError(code) }

    private fun create() {
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).also { it.setRecognitionListener(rl) }
        runCatching { audio.setParameters("noise_suppression=on") }
    }

    /** Words the recognizer should expect (app names + command words) for higher accuracy. */
    @Volatile var biasing: ArrayList<String> = arrayListOf()

    fun start(lang: AppLanguage, longForm: Boolean) {
        main.post { safe { startNow(lang, longForm) } }
    }

    private fun startNow(lang: AppLanguage, longForm: Boolean) {
        run {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) { safeErr(-100); return }
            if (recognizer == null) create()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.speechTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.speechTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, if (longForm) 1400L else 900L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, if (longForm) 1200L else 800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 600L)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false) // cloud model = most accurate, best noise handling
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
                    if (biasing.isNotEmpty()) putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, biasing)
                }
            }
            if (Prefs.silentBeep.value) muteBeep()
            active = true
            runCatching { recognizer?.startListening(intent) }.onFailure {
                active = false; create(); main.postDelayed({ safe { listener.onSilence() } }, 300)
            }
        }
    }

    fun stop() {
        main.post {
            active = false
            runCatching { recognizer?.cancel() }
            unmuteBeep()
            SamState.setRms(0f)
        }
    }

    fun destroy() {
        main.post {
            active = false
            runCatching { recognizer?.cancel(); recognizer?.destroy() }
            recognizer = null
            unmuteBeep()
        }
    }

    private fun muteBeep() {
        if (mutedStreams.isNotEmpty()) return
        val streams = mutableListOf(AudioManager.STREAM_SYSTEM)
        // Some phones play the start beep on the music stream: mute it only when nothing is playing.
        if (!audio.isMusicActive) streams += AudioManager.STREAM_MUSIC
        for (s in streams) runCatching {
            if (!audio.isStreamMute(s)) { audio.adjustStreamVolume(s, AudioManager.ADJUST_MUTE, 0); mutedStreams += s }
        }
        main.removeCallbacks(unmuteRunnable); main.postDelayed(unmuteRunnable, 650)
    }

    /** Immediately restore any stream muted for the listening beep (call before speaking). */
    fun forceUnmute() { main.removeCallbacks(unmuteRunnable); unmuteBeep() }
    private val unmuteRunnable = Runnable { unmuteBeep() }

    private fun unmuteBeep() {
        val list = mutedStreams.toList(); mutedStreams.clear()
        for (s in list) runCatching { audio.adjustStreamVolume(s, AudioManager.ADJUST_UNMUTE, 0) }
    }

    private val rl = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { if (active) safe { listener.onSpeechBegin() } }
        override fun onRmsChanged(rmsdB: Float) {
            // Map roughly -2..10 dB to 0..1 for the UI wave
            SamState.setRms(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { SamState.setRms(0f) }

        override fun onError(error: Int) {
            if (!active) return
            active = false
            SamState.setRms(0f)
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    networkFailures = 0; safe { listener.onSilence() }
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT,
                SpeechRecognizer.ERROR_SERVER_DISCONNECTED, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> {
                    create(); main.postDelayed({ safe { listener.onSilence() } }, 350)
                }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                    networkFailures++
                    val delay = (1000L * networkFailures).coerceAtMost(8000L)
                    main.postDelayed({ safe { listener.onSilence() } }, delay)
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> safeErr(error)
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> safeErr(error)
                else -> main.postDelayed({ safe { listener.onSilence() } }, 300)
            }
        }

        override fun onResults(results: Bundle?) {
            if (!active) return
            active = false
            networkFailures = 0
            SamState.setRms(0f)
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
            val conf = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
            if (list.isEmpty()) safe { listener.onSilence() } else safe { listener.onSpeechResults(list, conf) }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (p.isNotBlank()) safe { listener.onPartial(p) }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
