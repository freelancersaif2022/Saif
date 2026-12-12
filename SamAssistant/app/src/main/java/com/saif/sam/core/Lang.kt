package com.saif.sam.core

import java.util.Locale

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val speechTag: String,
    val ttsLocale: Locale,
) {
    ENGLISH("en", "English", "English", "en-IN", Locale("en", "IN")),
    BENGALI("bn", "Bengali", "বাংলা", "bn-IN", Locale("bn", "IN")),
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN", Locale("hi", "IN"));

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: ENGLISH

        /** Guess the language of an utterance from its script. */
        fun detect(text: String): AppLanguage? {
            var bn = 0; var hi = 0; var latin = 0
            for (c in text) {
                when (c.code) {
                    in 0x0980..0x09FF -> bn++
                    in 0x0900..0x097F -> hi++
                    in 0x41..0x7A -> latin++
                }
            }
            return when {
                bn > hi && bn > latin -> BENGALI
                hi > bn && hi > latin -> HINDI
                latin > 0 -> ENGLISH
                else -> null
            }
        }
    }
}

enum class VoiceGender { FEMALE, MALE }
