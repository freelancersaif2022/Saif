package com.saif.sam.voice

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.Mood
import com.saif.sam.core.Prefs
import com.saif.sam.core.VoiceGender
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Human-like speech: picks the best natural voice for the language and gender,
 * then shapes pitch / speed / pauses to express SAM's mood.
 */
class VoiceOutput(context: Context, private val onReady: () -> Unit = {}) {
    private var tts: TextToSpeech? = null
    @Volatile var ready = false
        private set
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()
    @Volatile var isSpeaking = false
        private set
    private var lastUtteranceId: String? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { isSpeaking = true }
                    override fun onDone(utteranceId: String?) { finish(utteranceId) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { finish(utteranceId) }
                    override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId) }
                    override fun onStop(utteranceId: String?, interrupted: Boolean) { finish(utteranceId) }
                })
                onReady()
            }
        }
    }

    private fun finish(id: String?) {
        if (id == null) return
        // Only the last chunk of an utterance group fires the completion callback.
        val cb = callbacks.remove(id) ?: return
        isSpeaking = false
        cb()
    }

    private val femaleHints = listOf(
        "female", "#female", "smtf", "-sfg", "-iob", "-iog", "-tpc", "-tpf", "-ahp", "-cxx", "-ena", "-ene",
        "-hia", "-hic", "-hif", "-bnf", "-bnb", "-tpb", "woman", "girl", "lekha", "kalpana", "heera", "veena", "aditi", "priya"
    )
    private val maleHints = listOf(
        "#male", "_male", "-male", "smtm", "-iol", "-iom", "-tpd", "-end", "-enc", "-hid", "-hie", "-bnm", "-bin",
        "man", "boy", "rishi", "hemant", "prabhat", "ravi"
    )

    private fun genderOf(v: Voice): VoiceGender? {
        val n = v.name.lowercase()
        val feats = v.features?.joinToString(",")?.lowercase() ?: ""
        if (feats.contains("gender=female") || femaleHints.any { n.contains(it) }) return VoiceGender.FEMALE
        if (feats.contains("gender=male") || maleHints.any { n.contains(it) && !n.contains("female") }) return VoiceGender.MALE
        return null
    }

    private val voiceCache = HashMap<String, Pair<Voice?, Boolean>>()

    /** Returns the chosen voice and whether its gender is a real match (otherwise we shape pitch). */
    private fun pickVoice(lang: AppLanguage, gender: VoiceGender): Pair<Voice?, Boolean> {
        val key = "${lang.code}-${gender.name}"
        voiceCache[key]?.let { return it }
        val engine = tts ?: return null to false
        val all = runCatching { engine.voices?.toList() }.getOrNull().orEmpty()
        val langCode = lang.ttsLocale.language
        val candidates = all.filter { it.locale.language == langCode && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
        fun score(v: Voice): Int {
            var s = v.quality
            if (v.locale.country.equals(lang.ttsLocale.country, true)) s += 150
            if (lang == AppLanguage.BENGALI && v.locale.country.equals("BD", true)) s += 100
            if (v.isNetworkConnectionRequired) s += 20 // network voices sound more natural
            if (v.latency <= Voice.LATENCY_NORMAL) s += 30
            return s
        }
        val matching = candidates.filter { genderOf(it) == gender }
        val result = if (matching.isNotEmpty()) matching.maxBy(::score) to true
        else candidates.maxByOrNull(::score) to false
        voiceCache[key] = result
        return result
    }

    fun clearVoiceCache() = voiceCache.clear()

    /** Splits text into natural sentences so pauses between them sound human. */
    private fun chunks(text: String): List<String> =
        text.split(Regex("(?<=[.!?।…])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }

    fun speak(text: String, lang: AppLanguage, mood: Mood, onDone: () -> Unit = {}) {
        val engine = tts
        if (engine == null || !ready || text.isBlank()) { onDone(); return }
        val gender = Prefs.gender.value
        val (voice, exact) = pickVoice(lang, gender)
        if (voice != null) engine.voice = voice else engine.language = lang.ttsLocale.takeIf {
            engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE
        } ?: Locale.US

        // Gender shaping when no dedicated voice of that gender is installed.
        val genderPitch = when {
            exact -> 1.0f
            gender == VoiceGender.MALE -> 0.78f
            else -> 1.1f
        }
        engine.setPitch((mood.pitch * genderPitch).coerceIn(0.5f, 2.0f))
        engine.setSpeechRate((mood.rate * Prefs.speechRate.value).coerceIn(0.5f, 2.0f))

        val parts = chunks(text)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f) }
        parts.forEachIndexed { i, part ->
            val id = UUID.randomUUID().toString()
            if (i == parts.lastIndex) { callbacks[id] = onDone; lastUtteranceId = id }
            engine.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, id)
            // Emotional pause: sad / shy voices breathe a little longer between sentences.
            if (i < parts.lastIndex) {
                val pause = when (mood) { Mood.SAD, Mood.SHY, Mood.CARING -> 380L; Mood.EXCITED, Mood.ANGRY -> 120L; else -> 220L }
                engine.playSilentUtterance(pause, TextToSpeech.QUEUE_ADD, UUID.randomUUID().toString())
            }
        }
    }

    fun stop() {
        val pending = callbacks.keys.toList()
        tts?.stop()
        isSpeaking = false
        pending.forEach { id -> callbacks.remove(id)?.invoke() }
    }

    fun shutdown() {
        callbacks.clear()
        tts?.stop(); tts?.shutdown(); tts = null; ready = false
    }

    fun availableVoicesSummary(lang: AppLanguage): String {
        val all = runCatching { tts?.voices?.toList() }.getOrNull().orEmpty()
        val list = all.filter { it.locale.language == lang.ttsLocale.language }
        return if (list.isEmpty()) "No ${lang.displayName} voice installed" else "${list.size} ${lang.displayName} voices"
    }
}
