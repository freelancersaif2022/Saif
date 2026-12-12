package com.saif.sam.core

/**
 * Decides SAM's emotional reaction to what you say (in English, Bengali or Hindi).
 * The AI brain can also set the mood; the mood relaxes back to normal after a few turns.
 */
object MoodEngine {
    private var turnsInMood = 0

    private val insult = listOf(
        "stupid", "idiot", "useless", "dumb", "shut up", "hate you", "bad girl", "bad boy", "worst", "nonsense", "fool",
        "বোকা", "গাধা", "পাগল", "ফালতু", "বাজে", "চুপ কর", "ঘৃণা", "অকাজের",
        "बेवकूफ", "पागल", "बकवास", "गधा", "चुप कर", "नफरत", "बेकार", "फालतू",
        "bokachoda", "pagol", "faltu", "bewakoof", "bakwas", "pagal"
    )
    private val compliment = listOf(
        "love you", "beautiful", "cute", "sweet", "pretty", "i like you", "you are smart", "good girl", "good boy", "awesome", "amazing", "best",
        "ভালোবাসি", "সুন্দর", "কিউট", "মিষ্টি", "দারুণ", "অসাধারণ", "ভালো লাগে",
        "प्यार", "सुंदर", "खूबसूरत", "क्यूट", "प्यारी", "शानदार", "कमाल", "अच्छी लगती",
        "bhalobashi", "sundor", "pyar", "sundar"
    )
    private val sadUser = listOf(
        "i am sad", "i'm sad", "feeling low", "depressed", "lonely", "i am tired", "cry", "upset", "bad day", "miss you",
        "মন খারাপ", "দুঃখ", "একা", "কান্না", "ক্লান্ত", "ভালো লাগছে না",
        "उदास", "दुखी", "अकेला", "अकेली", "रोना", "थका", "अच्छा नहीं लग",
        "mon kharap", "udaas", "udas"
    )
    private val happyUser = listOf(
        "thank", "great", "nice", "good job", "well done", "haha", "lol", "happy", "yay", "funny", "joke",
        "ধন্যবাদ", "থ্যাংক", "খুশি", "হাহা", "বাহ", "মজা",
        "धन्यवाद", "शुक्रिया", "थैंक", "खुश", "हाहा", "वाह", "मज़ा", "मजा",
        "dhonnobad", "shukriya"
    )
    private val sorry = listOf("sorry", "দুঃখিত", "সরি", "माफ", "सॉरी", "maaf")

    fun react(text: String, current: Mood): Mood {
        val t = text.lowercase()
        val next = when {
            sorry.any { t.contains(it) } && (current == Mood.ANGRY || current == Mood.SAD) -> Mood.SHY
            insult.any { t.contains(it) } -> if (current == Mood.ANGRY) Mood.SAD else Mood.ANGRY
            compliment.any { t.contains(it) } -> Mood.SHY
            sadUser.any { t.contains(it) } -> Mood.CARING
            happyUser.any { t.contains(it) } -> Mood.HAPPY
            else -> null
        }
        if (next != null) { turnsInMood = 0; return next }
        turnsInMood++
        return if (turnsInMood >= 3) Mood.NORMAL else current
    }

    fun set(m: Mood) { turnsInMood = 0; SamState.setMood(m) }
}
