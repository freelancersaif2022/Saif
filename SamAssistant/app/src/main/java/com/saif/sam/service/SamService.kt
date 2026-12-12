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
import com.saif.sam.control.AppFinder
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.AssistantStatus
import com.saif.sam.core.ChatLine
import com.saif.sam.core.Mood
import com.saif.sam.core.Phrases
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.core.VoiceGender
import com.saif.sam.ui.MainActivity
import com.saif.sam.voice.VoiceGate
import com.saif.sam.voice.VoiceInput
import com.saif.sam.voice.VoiceOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Always-on foreground service.
 *   SLEEP  - quietly waiting for "Hey Sam" / "হেই স্যাম" / "हे सैम"
 *   ACTIVE - listening for your command; if you say nothing for 7 seconds SAM goes back to sleep
 *   BUSY   - thinking / speaking / doing
 */
class SamService : Service(), VoiceInput.Listener {

    private enum class Mode { SLEEP, ACTIVE, BUSY }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        // Never crash: log it, then get back to listening.
        SamApp.instance.record(Thread.currentThread(), e)
        main.post { if (started) runCatching { if (mode != Mode.SLEEP) listenForCommand() } }
    })
    private val main = Handler(Looper.getMainLooper())
    private lateinit var input: VoiceInput
    private lateinit var output: VoiceOutput
    private lateinit var assistant: Assistant
    private lateinit var audio: AudioManager
    private lateinit var overlay: OverlayManager
    private lateinit var gate: VoiceGate
    /** True while the recognizer runs in SLEEP mode because the voice gate heard someone. */
    private var wakeCheckActive = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null

    @Volatile private var mode = Mode.SLEEP
    private var started = false
    private var activeDeadline = 0L
    private var speechStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        input = VoiceInput(this, this)
        gate = VoiceGate { onGateVoice() }
        assistant = Assistant(this)
        overlay = OverlayManager(this, onBubbleTap = { main.post { wake("") } }, onPanelClose = { main.post { goToSleep() } })
        output = VoiceOutput(this) {
            main.post { if (started && mode == Mode.SLEEP) listenForWake() }
            analyzeVoicesInBackground()
        }
        ContextCompat.registerReceiver(this, screenReceiver, android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sam:listening").apply { setReferenceCounted(false) }

        scope.launch { Prefs.language.drop(1).collect { if (mode == Mode.SLEEP) restartListening() } }
        // Bubble shows over other apps (hidden while SAM's own app is open).
        scope.launch {
            combine(Prefs.bubble, SamState.appForeground) { on, fg -> on && !fg }.collect { show ->
                if (started && show) overlay.showBubble() else overlay.hideBubble()
            }
        }
        scope.launch { SamState.appForeground.collect { fg -> if (fg) overlay.hidePanel() } }
        scope.launch { SamState.actionTick.drop(1).collect { overlay.hidePanel() } }
        refreshBiasing()
    }

    /** Screen turned on/off: switch between always-listening and battery-saver listening. */
    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { main.post { if (started && mode == Mode.SLEEP) { input.stop(); listenForWake() } } }
    }

    private fun analyzeVoicesInBackground() {
        Thread({ runCatching { output.analyzeVoices() } }, "sam-voice-analysis").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** Teach the recognizer the words you're likely to say: app names + SAM's command vocabulary. */
    private fun refreshBiasing() {
        scope.launch {
            val words = withContext(Dispatchers.Default) {
                runCatching { AppFinder.biasWords(this@SamService) }.getOrDefault(emptyList()) + listOf(
                    "Hey Sam", "Sam", "open", "play", "YouTube", "Play Store", "WhatsApp", "flashlight", "torch", "volume",
                    "brightness", "silent", "vibrate", "general", "lock", "unlock", "screenshot", "next", "pause", "call",
                    "message", "alarm", "timer", "battery", "Wi-Fi", "Bluetooth", "install", "uninstall", "search", "go home", "go back"
                )
            }
            input.biasing = ArrayList(words.distinct().take(500))
        }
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
                started = false; stopSelf(); return START_NOT_STICKY
            }
            wakeLock?.acquire()
            Prefs.serviceEnabled = true
            SamState.setRunning(true)
            scope.launch { SamState.status.collect { updateNotification(it) } }
            if (Prefs.bubble.value && !SamState.appForeground.value) overlay.showBubble()
            if (output.ready) listenForWake()
        }
        when (intent?.action) {
            ACTION_WAKE -> main.postDelayed({ wake("") }, 120)
            ACTION_SLEEP -> main.post { goToSleep() }
            ACTION_TEXT -> intent.getStringExtra(EXTRA_TEXT)?.let { t -> main.post { input.stop(); output.stop(); process(t) } }
            ACTION_STOP -> { Prefs.serviceEnabled = false; stopSelf() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        started = false
        runCatching { unregisterReceiver(screenReceiver) }
        main.removeCallbacksAndMessages(null)
        gate.stop()
        input.destroy()
        output.shutdown()
        overlay.destroy()
        abandonFocus()
        runCatching { wakeLock?.release() }
        scope.cancel()
        SamState.setRunning(false)
        super.onDestroy()
    }

    // ---------------- state machine ----------------

    private val activeTimeout = Runnable {
        // 7 seconds passed and you didn't start speaking -> sleep.
        if (mode == Mode.ACTIVE && !speechStarted) goToSleep()
    }

    private fun restartListening() {
        gate.stop()
        input.stop()
        main.postDelayed({ if (mode == Mode.SLEEP) listenForWake() else if (mode == Mode.ACTIVE) listenForCommand(resetTimer = false) }, 200)
    }

    private fun listenForWake() {
        if (!started) return
        mode = Mode.SLEEP
        main.removeCallbacks(activeTimeout)
        main.removeCallbacks(partialWake)
        SamState.setStatus(AssistantStatus.SLEEPING)
        SamState.setPartial("")
        SamState.setRms(0f)
        overlay.hidePanel()
        wakeCheckActive = false
        val screenOn = (getSystemService(POWER_SERVICE) as PowerManager).isInteractive
        if (screenOn || !Prefs.batterySaver.value) {
            // Screen on: always listening for "Hey Sam" (most reliable, catches it every time).
            wakeCheckActive = true
            input.start(Prefs.language.value, longForm = false)
        } else {
            // Screen off: battery saver — wait for a human voice first, then recognise.
            if (!gate.start()) { wakeCheckActive = true; input.start(Prefs.language.value, longForm = false) }
        }
    }

    private fun onGateVoice() {
        if (!started || mode != Mode.SLEEP) return
        gate.stop()
        wakeCheckActive = true
        input.start(Prefs.language.value, longForm = false)
    }

    private fun listenForCommand(resetTimer: Boolean = true) {
        if (!started) return
        gate.stop()
        mode = Mode.ACTIVE
        speechStarted = false
        if (resetTimer) activeDeadline = System.currentTimeMillis() + LISTEN_WINDOW_MS
        main.removeCallbacks(activeTimeout)
        main.postDelayed(activeTimeout, (activeDeadline - System.currentTimeMillis()).coerceAtLeast(500))
        SamState.setStatus(AssistantStatus.LISTENING)
        input.start(Prefs.language.value, longForm = true)
    }

    private fun wake(remainder: String) {
        if (!started) return
        main.removeCallbacks(partialWake)
        gate.stop()
        input.stop(); output.stop()
        mode = Mode.BUSY
        vibrate()
        if (!SamState.appForeground.value) overlay.showPanel()
        if (Prefs.provider.value == com.saif.sam.core.AiProvider.OPENROUTER) com.saif.sam.brain.OpenRouterBrain.prewarm()
        if (remainder.isNotBlank()) { process(remainder); return }
        SamState.setStatus(AssistantStatus.WAKING)
        SamState.setPartial("")
        val lang = Prefs.language.value
        val key = if (Prefs.gender.value == VoiceGender.MALE) "wake_m" else "wake"
        val mood = SamState.mood.value.takeIf { it != Mood.ANGRY } ?: Mood.NORMAL
        val text = Phrases.get(key, lang)
        SamState.setLastReply(text)
        speak(text, lang, mood) { listenForCommand() }
    }

    private fun goToSleep() {
        if (!started) return
        input.stop(); output.stop()
        listenForWake()
    }

    private fun process(text: String) {
        gate.stop()
        mode = Mode.BUSY
        main.removeCallbacks(activeTimeout)
        SamState.setPartial("")
        SamState.addLine(ChatLine(true, text))
        SamState.setStatus(AssistantStatus.THINKING)
        scope.launch {
            val r = runCatching { assistant.handle(text) }.getOrElse {
                Assistant.Response(Phrases.get("failed", Prefs.language.value), Prefs.language.value, Mood.SAD)
            }
            SamState.setMood(r.mood)
            if (r.silent || r.text.isBlank()) {
                if (r.sleepAfter) goToSleep() else listenForCommand()
                return@launch
            }
            SamState.addLine(ChatLine(false, r.text, r.mood))
            speak(r.text, r.lang, r.mood) {
                if (r.acted) overlay.hidePanel() // step aside so you can see what SAM opened
                if (r.sleepAfter) goToSleep() else listenForCommand()
            }
        }
    }

    private fun speak(text: String, lang: AppLanguage, mood: Mood, then: () -> Unit) {
        SamState.setStatus(AssistantStatus.SPEAKING)
        input.forceUnmute()
        requestFocus()
        output.speak(text, lang, mood) {
            main.post {
                abandonFocus()
                // Short gap so the recognizer doesn't catch the tail of SAM's own voice.
                main.postDelayed({ if (started) then() }, 120)
            }
        }
    }

    // ---------------- recognizer callbacks ----------------

    private var pendingWakeRest: String? = null
    private val partialWake = Runnable {
        val rest = pendingWakeRest ?: return@Runnable
        // You said "Hey Sam" and paused: wake immediately without waiting for the recognizer to finish.
        if (mode == Mode.SLEEP && rest.isBlank()) wake("")
    }

    override fun onSpeechResults(results: List<String>, confidences: FloatArray?) {
        when (mode) {
            Mode.SLEEP -> {
                main.removeCallbacks(partialWake)
                for (alt in results) {
                    val rest = WakeWord.detect(alt)
                    if (rest != null) { wake(rest); return }
                }
                listenForWake()
            }
            Mode.ACTIVE -> {
                main.removeCallbacks(activeTimeout)
                val best = assistant.pickBest(results)
                val conf = confidences?.firstOrNull() ?: 1f
                // Reject noise blips: one-word, very-low-confidence fragments.
                if (best.trim().length <= 1 || (conf in 0.0001f..0.12f && best.trim().split(" ").size <= 1)) {
                    if (System.currentTimeMillis() < activeDeadline) listenForCommand(resetTimer = false) else goToSleep()
                    return
                }
                val rest = WakeWord.detect(best)
                val cmd = rest ?: best
                if (cmd.isBlank()) { wake(""); return }
                process(cmd)
            }
            Mode.BUSY -> Unit
        }
    }

    override fun onPartial(text: String) {
        when (mode) {
            Mode.ACTIVE -> SamState.setPartial(text)
            Mode.SLEEP -> {
                val rest = WakeWord.detect(text)
                main.removeCallbacks(partialWake)
                if (rest != null) { pendingWakeRest = rest; main.postDelayed(partialWake, 450) }
            }
            Mode.BUSY -> Unit
        }
    }

    override fun onSpeechBegin() {
        if (mode == Mode.ACTIVE) { speechStarted = true; main.removeCallbacks(activeTimeout) }
    }

    override fun onSilence() {
        when (mode) {
            Mode.SLEEP -> listenForWake()
            Mode.ACTIVE -> if (System.currentTimeMillis() < activeDeadline) listenForCommand(resetTimer = false) else goToSleep()
            Mode.BUSY -> Unit
        }
    }

    override fun onFatalError(code: Int) {
        if (code == android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            code == android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
            if (Prefs.language.value != AppLanguage.ENGLISH) {
                SamState.addLine(ChatLine(false, "${Prefs.language.value.displayName} speech pack isn't available. Install it in Google app › Settings › Voice › Offline speech recognition. Listening in English for now.", Mood.SAD))
                Prefs.setLanguage(AppLanguage.ENGLISH)
            }
            main.postDelayed({ if (mode == Mode.ACTIVE) listenForCommand(false) else listenForWake() }, 500)
            return
        }
        SamState.addLine(ChatLine(false, "Speech recognition isn't available (code $code). Please install / enable the Google app.", Mood.SAD))
        stopSelf()
    }

    // ---------------- helpers ----------------

    private fun requestFocus() {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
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
            v.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun buildNotification(status: AssistantStatus): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val talk = PendingIntent.getService(this, 1, Intent(this, SamService::class.java).setAction(ACTION_WAKE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 2, Intent(this, SamService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, SamApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sam)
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
        const val LISTEN_WINDOW_MS = 7_000L
        const val ACTION_WAKE = "com.saif.sam.WAKE"
        const val ACTION_SLEEP = "com.saif.sam.SLEEP"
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
