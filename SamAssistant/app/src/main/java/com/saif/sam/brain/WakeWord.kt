package com.saif.sam.brain

import com.saif.sam.core.Translit

/**
 * Detects "Hey Sam" in English, Bengali (হেই স্যাম / হে স্যাম) and Hindi (हे सैम / हेय सैम),
 * tolerant of the ways recognizers mishear it ("hey some", "hey sem", "hey shyam", "hesam"...).
 * Returns the words spoken after the wake phrase (may be empty), or null if no wake word.
 */
object WakeWord {
    private val heyWords = setOf("hey", "hei", "hay", "he", "hi", "hai", "hy", "ay", "a", "ok", "okay", "hello", "helo", "e", "ei", "ae", "yo")
    private fun isSam(w: String): Boolean {
        val sk = Translit.skeleton(w)
        val lat = Translit.toLatin(w).filter { it.isLetter() }
        return sk == "sm" || lat in setOf("sam", "saam", "sem", "sham", "shyam", "syam", "syaam", "some", "sum", "sammy", "samm", "sain", "saim", "saem", "sem")
    }

    fun detect(text: String): String? {
        val words = text.lowercase().replace(Regex("[,.!?।]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        for (i in words.indices) {
            val w = words[i]
            val lat = Translit.toLatin(w).filter { it.isLetter() }
            // merged forms: "heysam", "hesam", "হেস্যাম"
            if (lat.matches(Regex("(hey|hei|hay|he|hi|hai|ok)(sam|saam|syam|syaam|sem|sham|shyam)"))) {
                return words.drop(i + 1).joinToString(" ")
            }
            if (isSam(w)) {
                val prev = words.getOrNull(i - 1)?.let { Translit.toLatin(it).filter { c -> c.isLetter() } }
                val greeted = prev != null && prev in heyWords
                // Accept a bare "Sam" only when it starts the utterance (e.g. "Sam, open YouTube").
                if (greeted || i == 0) return words.drop(i + 1).joinToString(" ")
            }
        }
        return null
    }
}
