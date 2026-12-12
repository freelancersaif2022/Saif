package com.saif.sam.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.saif.sam.R
import com.saif.sam.SamApp
import com.saif.sam.brain.Assistant
import com.saif.sam.brain.WakeWord
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.AssistantStatus
import com.saif.sam.core.ChatLine
import com.saif.sam.core.Mood
import com.saif.sam.core.Phrases
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.core.VoiceGender
import com.saif.sam.ui.MainActivity
import com.saif.sam.voice.VoiceInput
import com.saif.sam.voice.VoiceOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Always-on foreground service:  SLEEP (waiting for "Hey Sam")  ->  ACTIVE conversation  ->  back to SLEEP after silence.
 */
class SamService : Service(), VoiceInput.Listener {

    private enum class Mode { SLEEP, ACTIVE, BUSY }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())
    private lateinit var input: VoiceInput
    private lateinit var output: VoiceOutput
    private lateinit var assistant: Assistant
    private lateinit var audio: AudioManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null

    @Volatile private var mode = Mode.SLEEP
    private var silenceCount = 0
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        input = VoiceInput(this, this)
        assistant = Assistant(this)
        output = VoiceOutput(this) { main.post { if (started && mode == Mode.SLEEP) listenForWake() } }
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sam:listening").apply { setReferenceCounted(false) }

        // Voice / language changes from the UI take effect immediately.
        scope.launch { Prefs.gender.drop(1).collect { output.clearVoiceCache() } }
        scope.launch { Prefs.language.drop(1).collect { if (mode == Mode.SLEEP) restartListening() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf(); return START_NOT_STICKY
        }
        if (!started) {
            started = true
            val type = if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
            try {
                ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(AssistantStatus.SLEEPING), type)
            } catch (e: Exception) {
                stopSelf(); return START_NOT_STICKY
            }
            wakeLock?.acquire()
            Prefs.serviceEnabled = true
            SamState.setRunning(true)
            scope.launch { SamState.status.collect { updateNotification(it) } }
            if (output.ready) listenForWake()
        }
        when (intent?.action) {
            ACTION_WAKE -> main.postDelayed({ wake("") }, 150)
            ACTION_TEXT -> intent.getStringExtra(EXTRA_TEXT)?.let { t -> main.post { input.stop(); output.stop(); process(t) } }
            ACTION_STOP -> { Prefs.serviceEnabled = false; stopSelf() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        started = false
        input.destroy()
        output.shutdown()
        abandonFocus()
        runCatching { wakeLock?.release() }
        scope.cancel()
        main.removeCallbacksAndMessages(null)
        SamState.setRunning(false)
        super.onDestroy()
    }

    // ---------------- state machine ----------------

    private fun restartListening() {
        input.stop()
        main.postDelayed({ if (mode == Mode.SLEEP) listenForWake() else if (mode == Mode.ACTIVE) listenForCommand() }, 250)
    }

    private fun listenForWake() {
        if (!started) return
        mode = Mode.SLEEP
        SamState.setStatus(AssistantStatus.SLEEPING)
        SamState.setPartial("")
        input.start(Prefs.language.value, longForm = false)
    }

    private fun listenForCommand() {
        if (!started) return
        mode = Mode.ACTIVE
        SamState.setStatus(AssistantStatus.LISTENING)
        input.start(Prefs.language.value, longForm = true)
    }

    private fun wake(remainder: String) {
        if (!started) return
        input.stop(); output.stop()
        silenceCount = 0
        mode = Mode.BUSY
        vibrate()
        if (remainder.isNotBlank()) { process(remainder); return }
        SamState.setStatus(AssistantStatus.WAKING)
        val lang = Prefs.language.value
        val key = if (Prefs.gender.value == VoiceGender.MALE) "wake_m" else "wake"
        val mood = SamState.mood.value.takeIf { it != Mood.ANGRY } ?: Mood.NORMAL
        val text = Phrases.get(key, lang)
        SamState.addLine(ChatLine(false, text, mood))
        speak(text, lang, mood) { listenForCommand() }
    }

    private fun goToSleep(sayBye: Boolean) {
        mode = Mode.BUSY
        silenceCount = 0
        if (sayBye) {
            val lang = Prefs.language.value
            val text = Phrases.get("sleep", lang)
            SamState.addLine(ChatLine(false, text, Mood.NORMAL))
            speak(text, lang, Mood.NORMAL) { listenForWake() }
        } else listenForWake()
    }

    private fun process(text: String) {
        mode = Mode.BUSY
        SamState.setPartial("")
        SamState.addLine(ChatLine(true, text))
        SamState.setStatus(AssistantStatus.THINKING)
        scope.launch {
            val r = runCatching { assistant.handle(text) }.getOrElse {
                Assistant.Response(Phrases.get("failed", Prefs.language.value), Prefs.language.value, Mood.SAD)
            }
            SamState.setMood(r.mood)
            if (r.silent || r.text.isBlank()) {
                if (r.sleepAfter) listenForWake() else listenForCommand()
                return@launch
            }
            SamState.addLine(ChatLine(false, r.text, r.mood))
            speak(r.text, r.lang, r.mood) {
                if (r.sleepAfter) listenForWake() else { silenceCount = 0; listenForCommand() }
            }
        }
    }

    private fun speak(text: String, lang: AppLanguage, mood: Mood, then: () -> Unit) {
        SamState.setStatus(AssistantStatus.SPEAKING)
        requestFocus()
        output.speak(text, lang, mood) {
            main.post {
                abandonFocus()
                // Small gap so the recognizer doesn't catch the tail of SAM's own voice.
                main.postDelayed({ if (started) then() }, 250)
            }
        }
    }

    // ---------------- recognizer callbacks ----------------

    override fun onSpeechResults(results: List<String>, confidences: FloatArray?) {
        when (mode) {
            Mode.SLEEP -> {
                for (alt in results) {
                    val rest = WakeWord.detect(alt)
                    if (rest != null) { wake(rest); return }
                }
                listenForWake()
            }
            Mode.ACTIVE -> {
                silenceCount = 0
                // Reject pure-noise hits: very short, low-confidence fragments.
                val best = results.first()
                val conf = confidences?.firstOrNull() ?: 1f
                if (best.trim().length <= 1 || (conf in 0.0001f..0.15f && best.split(" ").size <= 1)) { listenForCommand(); return }
                // Saying "Hey Sam" again mid-conversation just continues.
                val rest = WakeWord.detect(best)
                val cmd = if (rest != null) rest else best
                if (cmd.isBlank()) { wake(""); return }
                process(cmd)
            }
            Mode.BUSY -> Unit
        }
    }

    override fun onPartial(text: String) {
        if (mode == Mode.ACTIVE) SamState.setPartial(text)
    }

    override fun onSilence() {
        when (mode) {
            Mode.SLEEP -> listenForWake()
            Mode.ACTIVE -> {
                silenceCount++
                if (silenceCount >= 2) goToSleep(sayBye = false) else listenForCommand()
            }
            Mode.BUSY -> Unit
        }
    }

    override fun onFatalError(code: Int) {
        if (code == android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            code == android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
            // Fall back to English listening if the language pack is missing.
            if (Prefs.language.value != AppLanguage.ENGLISH) {
                SamState.addLine(ChatLine(false, "${Prefs.language.value.displayName} speech pack isn't available on this phone. Install it in Google app > Settings > Voice > Offline speech recognition. Listening in English for now.", Mood.SAD))
                Prefs.setLanguage(AppLanguage.ENGLISH)
            }
            main.postDelayed({ if (mode == Mode.ACTIVE) listenForCommand() else listenForWake() }, 500)
            return
        }
        SamState.addLine(ChatLine(false, "Speech recognition isn't available (code $code). Please install/enable the Google app.", Mood.SAD))
        stopSelf()
    }

    // ---------------- helpers ----------------

    private fun requestFocus() {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .build()
        focusRequest = req
        runCatching { audio.requestAudioFocus(req) }
    }

    private fun abandonFocus() {
        focusRequest?.let { runCatching { audio.abandonAudioFocusRequest(it) } }
        focusRequest = null
    }

    private fun vibrate() {
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            else @Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as Vibrator)
            v.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun buildNotification(status: AssistantStatus): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val talk = PendingIntent.getService(this, 1, Intent(this, SamService::class.java).setAction(ACTION_WAKE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 2, Intent(this, SamService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, SamApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SAM · ${status.label}")
            .setContentText("Say \"Hey Sam\" anytime · ${Prefs.language.value.nativeName}")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Talk", talk)
            .addAction(0, "Stop", stop)
            .build()
    }

    private var lastNotifStatus: AssistantStatus? = null
    private fun updateNotification(s: AssistantStatus) {
        if (!started || s == lastNotifStatus || s == AssistantStatus.OFF) return
        lastNotifStatus = s
        runCatching {
            (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager).notify(NOTIF_ID, buildNotification(s))
        }
    }

    companion object {
        const val NOTIF_ID = 7
        const val ACTION_WAKE = "com.saif.sam.WAKE"
        const val ACTION_STOP = "com.saif.sam.STOP"
        const val ACTION_TEXT = "com.saif.sam.TEXT"
        const val EXTRA_TEXT = "text"

        fun start(ctx: Context, action: String? = null, text: String? = null) {
            val i = Intent(ctx, SamService::class.java)
            if (action != null) i.action = action
            if (text != null) i.putExtra(EXTRA_TEXT, text)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            Prefs.serviceEnabled = false
            ctx.stopService(Intent(ctx, SamService::class.java))
        }
    }
}
