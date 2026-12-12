package com.saif.sam.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.Mood
import com.saif.sam.core.Prefs
import com.saif.sam.core.VoiceGender
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Human-like speech:
 *  - picks a natural girl / boy voice per language (or the exact voice you chose in Settings)
 *  - shapes pitch / speed / pauses to express SAM's mood
 *  - plays loud and clear: media stream + loudness boost + temporary volume lift (restored afterwards)
 */
class VoiceOutput(context: Context, private val onReady: () -> Unit = {}) {
    private val appCtx = context.applicationContext
    /** Measured pitch (Hz) of each installed voice: the reliable way to tell a girl voice from a boy voice. */
    private val pitchStore = appCtx.getSharedPreferences("sam_voice_pitch", Context.MODE_PRIVATE)
    private val synthWaits = ConcurrentHashMap<String, CountDownLatch>()
    private val analyzing = AtomicBoolean(false)
    private val engineLock = Any() // voice switch + request must not interleave between speech and analysis
    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    @Volatile var ready = false
        private set
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()
    @Volatile var isSpeaking = false
        private set

    private var sessionId = AudioManager.ERROR
    private var enhancer: LoudnessEnhancer? = null
    private var restoreVolume = -1

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) runCatching {
                ready = true
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA) // media volume = loud & predictable on every brand
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                runCatching {
                    sessionId = audio.generateAudioSessionId()
                    enhancer = LoudnessEnhancer(sessionId).apply { setTargetGain(700); enabled = true }
                }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { if (utteranceId?.startsWith("an_") != true) isSpeaking = true }
                    override fun onDone(utteranceId: String?) { if (!analysisDone(utteranceId)) finish(utteranceId) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { if (!analysisDone(utteranceId)) finish(utteranceId) }
                    override fun onError(utteranceId: String?, errorCode: Int) { if (!analysisDone(utteranceId)) finish(utteranceId) }
                    override fun onStop(utteranceId: String?, interrupted: Boolean) { if (!analysisDone(utteranceId)) finish(utteranceId) }
                })
                onReady()
            }
        }
    }

    private fun finish(id: String?) {
        if (id == null) return
        val cb = callbacks.remove(id) ?: return
        isSpeaking = false
        restoreLoudness()
        cb()
    }

    // ---------- voice selection ----------

    // Gender hints for Google / Samsung / other engine voice names. English-India and Bengali sets
    // were corrected after real-device testing (Google's ena/ene/ahp/cxx and bnf/bnb voices sound male).
    private val femaleHints = listOf(
        "female", "#female", "smtf", "-sfg", "-iob", "-iog", "-tpc", "-tpf",
        "-enc", "-end", "-hia", "-hic", "-hif", "-bnm", "-bin", "-tpb", "woman", "girl",
        "lekha", "kalpana", "heera", "veena", "aditi", "priya"
    )
    private val maleHints = listOf(
        "#male", "_male", "-male", "smtm", "-iol", "-iom", "-tpd",
        "-ena", "-ene", "-ahp", "-cxx", "-hid", "-hie", "-bnf", "-bnb", "-bnx",
        "rishi", "hemant", "prabhat", "ravi"
    )

    fun genderGuess(v: Voice): VoiceGender? {
        val n = v.name.lowercase()
        val feats = v.features?.joinToString(",")?.lowercase() ?: ""
        if (feats.contains("gender=female")) return VoiceGender.FEMALE
        if (feats.contains("gender=male")) return VoiceGender.MALE
        if (femaleHints.any { n.contains(it) }) return VoiceGender.FEMALE
        if (maleHints.any { n.contains(it) } && !n.contains("female")) return VoiceGender.MALE
        return null
    }

    /** Installed voices for a language, best quality first (for the Settings voice picker). */
    fun voicesFor(lang: AppLanguage): List<Voice> {
        val all = runCatching { tts?.voices?.toList() }.getOrNull().orEmpty()
        return all.filter {
            it.locale.language == lang.ttsLocale.language &&
                !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }.sortedWith(compareByDescending<Voice> { it.locale.country.equals(lang.ttsLocale.country, true) }
            .thenByDescending { it.quality }.thenBy { it.name })
    }

    private fun score(v: Voice, lang: AppLanguage): Int {
        var s = v.quality
        if (v.locale.country.equals(lang.ttsLocale.country, true)) s += 150
        if (lang == AppLanguage.BENGALI && v.locale.country.equals("BD", true)) s += 100
        if (v.isNetworkConnectionRequired) s += 20
        if (v.latency <= Voice.LATENCY_NORMAL) s += 30
        return s
    }

    private fun analysisDone(id: String?): Boolean {
        if (id == null || !id.startsWith("an_")) return false
        synthWaits.remove(id)?.countDown(); return true
    }

    private fun pitchOf(v: Voice): Float = pitchStore.getFloat(v.name, -1f)

    /** True once every installed voice of this language has been measured. */
    fun isAnalyzed(lang: AppLanguage) = voicesFor(lang).take(MAX_ANALYZE).all { pitchStore.contains(it.name) }

    /**
     * Measures each installed voice once (synthesised silently to a file, never played) and stores its pitch.
     * Female voices sit around 180-260 Hz, male around 85-150 Hz. Run off the main thread.
     */
    fun analyzeVoices(langs: List<AppLanguage> = AppLanguage.entries) {
        val engine = tts ?: return
        if (!ready || !analyzing.compareAndSet(false, true)) return
        try {
            for (lang in langs) for (v in voicesFor(lang).take(MAX_ANALYZE)) {
                if (pitchStore.contains(v.name) || isSpeaking) continue
                val f = File(appCtx.cacheDir, "vp_${v.name.hashCode()}.wav")
                val id = "an_" + UUID.randomUUID()
                val latch = CountDownLatch(1); synthWaits[id] = latch
                val queued = synchronized(engineLock) {
                    if (isSpeaking) false else {
                        engine.voice = v; engine.setPitch(1f); engine.setSpeechRate(1f)
                        engine.synthesizeToFile(analysisSample(lang), Bundle(), f, id) == TextToSpeech.SUCCESS
                    }
                }
                if (!queued) { synthWaits.remove(id); continue }
                latch.await(8, TimeUnit.SECONDS)
                val hz = runCatching { PitchMeter.medianPitch(f) }.getOrDefault(-1f)
                f.delete()
                if (hz > 0) pitchStore.edit().putFloat(v.name, hz).apply()
            }
        } finally { analyzing.set(false) }
    }

    private fun analysisSample(lang: AppLanguage) = when (lang) {
        AppLanguage.ENGLISH -> "Hello, how are you doing today? I am ready to help you."
        AppLanguage.BENGALI -> "হ্যালো, তুমি কেমন আছো? আমি তোমাকে সাহায্য করতে প্রস্তুত।"
        AppLanguage.HINDI -> "नमस्ते, आप कैसे हैं? मैं आपकी मदद के लिए तैयार हूँ।"
    }

    /**
     * Exactly one girl voice and one boy voice per language, always the same ones.
     * Returns the voice and whether it is truly that gender (otherwise pitch is shaped).
     */
    fun pickVoice(lang: AppLanguage, gender: VoiceGender): Pair<Voice?, Boolean> {
        val candidates = voicesFor(lang)
        if (candidates.isEmpty()) return null to false
        val measured = candidates.filter { pitchOf(it) > 0 }
        val female = measured.filter { pitchOf(it) >= GENDER_SPLIT_HZ }
        val male = measured.filter { pitchOf(it) < GENDER_SPLIT_HZ }
        val stable = compareByDescending<Voice> { score(it, lang) }.thenBy { it.name }
        when (gender) {
            VoiceGender.FEMALE -> female.sortedWith(stable).firstOrNull()?.let { return it to true }
            VoiceGender.MALE -> male.sortedWith(stable).firstOrNull()?.let { return it to true }
        }
        if (measured.isNotEmpty()) {
            // Only one gender installed for this language: shape the closest voice's pitch instead.
            val v = if (gender == VoiceGender.MALE) measured.minBy { pitchOf(it) } else measured.maxBy { pitchOf(it) }
            return v to false
        }
        // Not measured yet (first minute after install): best guess from the voice name.
        val guess = candidates.filter { genderGuess(it) == gender }.sortedWith(stable).firstOrNull()
        return if (guess != null) guess to true else candidates.sortedWith(stable).first() to false
    }

    fun clearVoiceCache() { /* selection is recomputed per utterance (cheap) */ }

    // ---------- loudness ----------

    private fun boostLoudness() {
        runCatching {
            if (audio.mode != AudioManager.MODE_NORMAL) audio.mode = AudioManager.MODE_NORMAL
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val target = (max * Prefs.voiceVolume.value).toInt().coerceIn(1, max)
            if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            if (cur < target && restoreVolume < 0) {
                restoreVolume = cur
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
        }
    }

    private fun restoreLoudness() {
        val r = restoreVolume
        if (r >= 0) { restoreVolume = -1; runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, r, 0) } }
    }

    // ---------- speaking ----------

    private fun chunks(text: String): List<String> =
        text.split(Regex("(?<=[.!?।…])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }

    fun speak(text: String, lang: AppLanguage, mood: Mood, onDone: () -> Unit = {}) =
        speakWith(text, lang, mood, null, onDone)

    /** Speak with a specific voice (used by the voice preview in Settings). */
    fun speakWith(text: String, lang: AppLanguage, mood: Mood, forced: Voice?, onDone: () -> Unit = {}) {
        try { speakInternal(text, lang, mood, forced, onDone) } catch (e: Throwable) {
            com.saif.sam.SamApp.instance.record(Thread.currentThread(), e); onDone()
        }
    }

    private fun speakInternal(text: String, lang: AppLanguage, mood: Mood, forced: Voice?, onDone: () -> Unit) =
        synchronized(engineLock) { isSpeaking = true; speakLocked(text, lang, mood, forced, onDone) }

    private fun speakLocked(text: String, lang: AppLanguage, mood: Mood, forced: Voice?, onDone: () -> Unit) {
        val engine = tts
        if (engine == null || !ready || text.isBlank()) { isSpeaking = false; onDone(); return }
        val gender = Prefs.gender.value
        val (voice, exact) = if (forced != null) forced to true else pickVoice(lang, gender)
        if (voice != null) engine.voice = voice else engine.language = lang.ttsLocale.takeIf {
            engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE
        } ?: Locale.US

        val genderPitch = when {
            exact -> 1.0f
            gender == VoiceGender.MALE -> 0.72f
            else -> 1.18f
        }
        engine.setPitch((mood.pitch * genderPitch).coerceIn(0.5f, 2.0f))
        engine.setSpeechRate((mood.rate * Prefs.speechRate.value).coerceIn(0.5f, 2.0f))

        boostLoudness()
        val parts = chunks(text)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            if (sessionId != AudioManager.ERROR) putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, sessionId)
        }
        parts.forEachIndexed { i, part ->
            val id = UUID.randomUUID().toString()
            if (i == parts.lastIndex) callbacks[id] = onDone
            engine.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, id)
            if (i < parts.lastIndex) {
                val pause = when (mood) { Mood.SAD, Mood.SHY, Mood.CARING -> 360L; Mood.EXCITED, Mood.ANGRY -> 110L; else -> 200L }
                engine.playSilentUtterance(pause, TextToSpeech.QUEUE_ADD, UUID.randomUUID().toString())
            }
        }
    }

    companion object {
        const val GENDER_SPLIT_HZ = 160f
        const val MAX_ANALYZE = 10
    }

    fun stop() {
        val pending = callbacks.keys.toList()
        tts?.stop()
        isSpeaking = false
        restoreLoudness()
        pending.forEach { id -> callbacks.remove(id)?.invoke() }
    }

    fun shutdown() {
        callbacks.clear()
        restoreLoudness()
        runCatching { enhancer?.release() }
        tts?.stop(); tts?.shutdown(); tts = null; ready = false
    }
}
