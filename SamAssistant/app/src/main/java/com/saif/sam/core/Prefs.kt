package com.saif.sam.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { LIGHT, DARK, SYSTEM }
enum class AiProvider(val label: String) { OPENROUTER("OpenRouter"), CLAUDE("Anthropic") }
enum class UnlockType(val label: String) { SWIPE("Swipe"), PIN("PIN"), PATTERN("Pattern"), PASSWORD("Password") }

object Prefs {
    private lateinit var sp: SharedPreferences

    /** SAM's brain: Claude Haiku 5.5, fastest and cheapest, ideal for voice. */
    const val MODEL = "claude-haiku-5-5"

    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = _language
    private val _gender = MutableStateFlow(VoiceGender.FEMALE)
    val gender: StateFlow<VoiceGender> = _gender
    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey
    private val _openRouterKey = MutableStateFlow("")
    val openRouterKey: StateFlow<String> = _openRouterKey
    private val _provider = MutableStateFlow(AiProvider.OPENROUTER)
    val provider: StateFlow<AiProvider> = _provider
    private val _userName = MutableStateFlow("Boss")
    val userName: StateFlow<String> = _userName
    private val _silentBeep = MutableStateFlow(true)
    val silentBeep: StateFlow<Boolean> = _silentBeep
    private val _autoLanguage = MutableStateFlow(true)
    val autoLanguage: StateFlow<Boolean> = _autoLanguage
    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate: StateFlow<Float> = _speechRate
    private val _voiceVolume = MutableStateFlow(0.9f)
    val voiceVolume: StateFlow<Float> = _voiceVolume
    private val _theme = MutableStateFlow(ThemeMode.LIGHT)
    val theme: StateFlow<ThemeMode> = _theme
    private val _batterySaver = MutableStateFlow(true)
    val batterySaver: StateFlow<Boolean> = _batterySaver
    private val _bubble = MutableStateFlow(true)
    val bubble: StateFlow<Boolean> = _bubble
    private val _voiceOverrides = MutableStateFlow<Map<String, String>>(emptyMap())
    val voiceOverrides: StateFlow<Map<String, String>> = _voiceOverrides
    private val _unlockType = MutableStateFlow(UnlockType.PIN)
    val unlockType: StateFlow<UnlockType> = _unlockType
    private val _unlockSecret = MutableStateFlow("")
    val unlockSecret: StateFlow<String> = _unlockSecret
    private val _unlockConfigured = MutableStateFlow(false)
    val unlockConfigured: StateFlow<Boolean> = _unlockConfigured

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("sam_prefs", Context.MODE_PRIVATE)
        _language.value = AppLanguage.fromCode(sp.getString("lang", "en"))
        _gender.value = runCatching { VoiceGender.valueOf(sp.getString("gender", "FEMALE")!!) }.getOrDefault(VoiceGender.FEMALE)
        _apiKey.value = sp.getString("api_key", "") ?: ""
        _openRouterKey.value = sp.getString("or_key", "") ?: ""
        _provider.value = runCatching { AiProvider.valueOf(sp.getString("ai_provider", "OPENROUTER")!!) }.getOrDefault(AiProvider.OPENROUTER)
        _userName.value = sp.getString("user_name", "Boss") ?: "Boss"
        _silentBeep.value = sp.getBoolean("silent_beep", true)
        _autoLanguage.value = sp.getBoolean("auto_lang", true)
        _speechRate.value = sp.getFloat("speech_rate", 1.0f)
        _voiceVolume.value = sp.getFloat("voice_volume", 0.9f)
        _theme.value = runCatching { ThemeMode.valueOf(sp.getString("theme", "LIGHT")!!) }.getOrDefault(ThemeMode.LIGHT)
        _bubble.value = sp.getBoolean("bubble", true)
        _batterySaver.value = sp.getBoolean("battery_saver", true)
        _voiceOverrides.value = sp.getStringSet("voice_overrides", emptySet()).orEmpty()
            .mapNotNull { e -> e.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        _unlockType.value = runCatching { UnlockType.valueOf(sp.getString("unlock_type", "PIN")!!) }.getOrDefault(UnlockType.PIN)
        _unlockSecret.value = sp.getString("unlock_secret", "") ?: ""
        _unlockConfigured.value = sp.getBoolean("unlock_on", false)
    }

    fun setLanguage(l: AppLanguage) { _language.value = l; sp.edit().putString("lang", l.code).apply() }
    fun setGender(g: VoiceGender) { _gender.value = g; sp.edit().putString("gender", g.name).apply() }
    fun setApiKey(k: String) { _apiKey.value = k.trim(); sp.edit().putString("api_key", k.trim()).apply() }
    fun setOpenRouterKey(k: String) { _openRouterKey.value = k.trim(); sp.edit().putString("or_key", k.trim()).apply() }
    fun setProvider(p: AiProvider) { _provider.value = p; sp.edit().putString("ai_provider", p.name).apply() }

    /** True when the selected AI brain has a key. */
    fun hasBrainKey(): Boolean = when (_provider.value) {
        AiProvider.OPENROUTER -> _openRouterKey.value.isNotBlank()
        AiProvider.CLAUDE -> _apiKey.value.isNotBlank()
    }

    fun setUserName(n: String) { val v = n.ifBlank { "Boss" }; _userName.value = v; sp.edit().putString("user_name", v).apply() }
    fun setSilentBeep(b: Boolean) { _silentBeep.value = b; sp.edit().putBoolean("silent_beep", b).apply() }
    fun setAutoLanguage(b: Boolean) { _autoLanguage.value = b; sp.edit().putBoolean("auto_lang", b).apply() }
    fun setSpeechRate(r: Float) { _speechRate.value = r; sp.edit().putFloat("speech_rate", r).apply() }
    fun setVoiceVolume(v: Float) { _voiceVolume.value = v; sp.edit().putFloat("voice_volume", v).apply() }
    fun setTheme(t: ThemeMode) { _theme.value = t; sp.edit().putString("theme", t.name).apply() }
    fun setBatterySaver(b: Boolean) { _batterySaver.value = b; sp.edit().putBoolean("battery_saver", b).apply() }
    fun setBubble(b: Boolean) { _bubble.value = b; sp.edit().putBoolean("bubble", b).apply() }

    private fun voiceKey(l: AppLanguage, g: VoiceGender) = "${l.code}_${g.name}"
    fun voiceOverride(l: AppLanguage, g: VoiceGender): String? = _voiceOverrides.value[voiceKey(l, g)]
    fun setVoiceOverride(l: AppLanguage, g: VoiceGender, voiceName: String?) {
        val m = _voiceOverrides.value.toMutableMap()
        if (voiceName == null) m.remove(voiceKey(l, g)) else m[voiceKey(l, g)] = voiceName
        _voiceOverrides.value = m
        sp.edit().putStringSet("voice_overrides", m.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    fun setUnlock(type: UnlockType, code: String, secret: String) {
        _unlockType.value = type; _unlockSecret.value = secret.trim()
        val enc = if (type == UnlockType.SWIPE) "" else SecureStore.encrypt(code)
        _unlockConfigured.value = true
        sp.edit().putString("unlock_type", type.name).putString("unlock_secret", secret.trim())
            .putString("unlock_code", enc).putBoolean("unlock_on", true).apply()
    }

    fun clearUnlock() {
        _unlockConfigured.value = false
        sp.edit().remove("unlock_code").putBoolean("unlock_on", false).apply()
    }

    fun unlockCode(): String = sp.getString("unlock_code", "")?.takeIf { it.isNotBlank() }?.let { SecureStore.decrypt(it) } ?: ""

    var serviceEnabled: Boolean
        get() = sp.getBoolean("service_enabled", false)
        set(v) { sp.edit().putBoolean("service_enabled", v).apply() }
}
