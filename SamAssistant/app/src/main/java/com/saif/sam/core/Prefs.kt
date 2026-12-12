package com.saif.sam.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Prefs {
    private lateinit var sp: SharedPreferences

    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = _language
    private val _gender = MutableStateFlow(VoiceGender.FEMALE)
    val gender: StateFlow<VoiceGender> = _gender
    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey
    private val _model = MutableStateFlow(DEFAULT_MODEL)
    val model: StateFlow<String> = _model
    private val _userName = MutableStateFlow("Boss")
    val userName: StateFlow<String> = _userName
    private val _silentBeep = MutableStateFlow(true)
    val silentBeep: StateFlow<Boolean> = _silentBeep
    private val _autoLanguage = MutableStateFlow(true)
    val autoLanguage: StateFlow<Boolean> = _autoLanguage
    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate: StateFlow<Float> = _speechRate

    const val DEFAULT_MODEL = "claude-opus-5-5"
    val MODELS = listOf(
        "claude-opus-5-5" to "Claude Opus 5.5 (smartest)",
        "claude-sonnet-5-5" to "Claude Sonnet 5.5 (balanced)",
        "claude-haiku-5-5" to "Claude Haiku 5.5 (fastest)",
    )

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("sam_prefs", Context.MODE_PRIVATE)
        _language.value = AppLanguage.fromCode(sp.getString("lang", "en"))
        _gender.value = runCatching { VoiceGender.valueOf(sp.getString("gender", "FEMALE")!!) }.getOrDefault(VoiceGender.FEMALE)
        _apiKey.value = sp.getString("api_key", "") ?: ""
        _model.value = sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        _userName.value = sp.getString("user_name", "Boss") ?: "Boss"
        _silentBeep.value = sp.getBoolean("silent_beep", true)
        _autoLanguage.value = sp.getBoolean("auto_lang", true)
        _speechRate.value = sp.getFloat("speech_rate", 1.0f)
    }

    fun setLanguage(l: AppLanguage) { _language.value = l; sp.edit().putString("lang", l.code).apply() }
    fun setGender(g: VoiceGender) { _gender.value = g; sp.edit().putString("gender", g.name).apply() }
    fun setApiKey(k: String) { _apiKey.value = k.trim(); sp.edit().putString("api_key", k.trim()).apply() }
    fun setModel(m: String) { _model.value = m; sp.edit().putString("model", m).apply() }
    fun setUserName(n: String) { val v = n.ifBlank { "Boss" }; _userName.value = v; sp.edit().putString("user_name", v).apply() }
    fun setSilentBeep(b: Boolean) { _silentBeep.value = b; sp.edit().putBoolean("silent_beep", b).apply() }
    fun setAutoLanguage(b: Boolean) { _autoLanguage.value = b; sp.edit().putBoolean("auto_lang", b).apply() }
    fun setSpeechRate(r: Float) { _speechRate.value = r; sp.edit().putFloat("speech_rate", r).apply() }

    var serviceEnabled: Boolean
        get() = sp.getBoolean("service_enabled", false)
        set(v) { sp.edit().putBoolean("service_enabled", v).apply() }
}
