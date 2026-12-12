package com.saif.sam.brain

import com.saif.sam.brain.Action.Type
import com.saif.sam.core.Translit

/**
 * Fast, offline, rule-based understanding of phone commands in English, Bengali and Hindi
 * (including Hinglish / Banglish typed in Latin letters). Anything it can't parse goes to the AI brain.
 */
object CommandParser {

    private class Ctx(raw: String) {
        val t: String = Translit.asciiDigits(raw).lowercase()
            .replace(Regex("[,.!?।॥\"'“”]+"), " ").replace(Regex("\\s+"), " ").trim()
        val words = t.split(' ').filter { it.isNotBlank() }

        fun has(vararg w: String): Boolean = w.any { contains(it) }

        fun contains(w: String): Boolean =
            if (w.all { it.code < 128 }) Regex("(^|[^a-z])${Regex.escape(w)}($|[^a-z])").containsMatchIn(t)
            else t.contains(w)

        fun number(): Int? = Regex("(\\d{1,3})").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val short get() = words.size <= 4

        /** Removes the given words / particles and returns what's left (the "entity"). */
        fun strip(vararg remove: String): String {
            var s = " $t "
            val sorted = remove.sortedByDescending { it.length }
            for (r in sorted) {
                s = if (r.all { it.code < 128 }) s.replace(Regex("(?<=\\s)${Regex.escape(r)}(?=\\s)"), " ")
                else s.replace(r, " ")
            }
            return s.replace(Regex("\\s+"), " ").trim()
        }
    }

    // ---- shared vocab ----
    private val ON = arrayOf("on", "turn on", "switch on", "enable", "start", "activate", "chalu", "jalao", "jala", "jalaw", "jwalao", "on koro", "on karo", "chalu koro", "chalu karo", "চালু", "অন", "জ্বালাও", "জ্বালিয়ে", "জালাও", "চালাও", "चालू", "ऑन", "जलाओ", "जला", "शुरू", "स्टार्ट")
    private val OFF = arrayOf("off", "turn off", "switch off", "disable", "deactivate", "bondho", "bujhao", "band", "band karo", "bondho koro", "nivao", "nibhao", "off koro", "off karo", "বন্ধ", "অফ", "নেভাও", "নিভিয়ে", "নিভাও", "बंद", "ऑफ", "बुझाओ", "बुझा")
    private val UP = arrayOf("up", "increase", "raise", "louder", "more", "higher", "high", "barao", "badhao", "bariye", "baraw", "badha", "zyada", "jyada", "beshi", "tez", "বাড়াও", "বাড়িয়ে", "বাড়া", "বেশি", "বাড়াও", "बढ़ाओ", "बढ़ा", "बढाओ", "ज्यादा", "ज़्यादा", "तेज", "ऊपर")
    private val DOWN = arrayOf("down", "decrease", "lower", "reduce", "less", "low", "quieter", "komao", "kam", "kamao", "komiye", "kom", "dheere", "dhire", "ghatao", "কমাও", "কমিয়ে", "কম", "कम", "घटाओ", "धीमा", "धीमी", "नीचे")
    private val MAX = arrayOf("max", "maximum", "full", "highest", "100", "ফুল", "সর্বোচ্চ", "পুরো", "फुल", "पूरा", "पूरी", "सबसे ज्यादा")
    private val MIN = arrayOf("min", "minimum", "lowest", "সবচেয়ে কম", "सबसे कम")
    private val FILLER = arrayOf(
        "please", "can you", "could you", "would you", "for me", "now", "the", "a", "an", "app", "application", "sam", "hey", "ok",
        "koro", "karo", "kar", "do", "dao", "de", "plz", "pls",
        "করো", "কর", "করে", "দাও", "দে", "তো", "একটু", "প্লিজ", "এখন", "অ্যাপ", "অ্যাপটা", "টা", "টি",
        "करो", "कर", "करना", "दो", "दीजिए", "ज़रा", "जरा", "प्लीज", "अभी", "ऐप", "एप", "वाला", "को"
    )

    fun parse(raw: String): Action? {
        val c = Ctx(raw)
        if (c.t.isBlank()) return null

        // ---------- sleep / stop ----------
        if (c.short && c.has("go to sleep", "sleep", "goodbye", "bye", "bye bye", "stop listening", "that's all", "thats all", "good night sam",
                "ঘুমাও", "ঘুমিয়ে পড়ো", "বিদায়", "বাই", "আর কিছু না", "সো জাও", "सो जाओ", "सो जा", "बाय", "अलविदा", "बस इतना", "बस", "ghumao", "ghumiye poro", "so jao", "so ja", "alvida"))
            return Action(Type.SLEEP)
        if (c.short && c.has("stop", "shut up", "be quiet", "quiet", "silence", "চুপ", "থামো", "থাম", "চুপ করো", "चुप", "रुको", "चुप हो जाओ", "chup")
            && !c.has("music", "song", "video", "গান", "ভিডিও", "गाना", "वीडियो"))
            return Action(Type.STOP)

        // ---------- unlock (before "lock") ----------
        if (c.has("unlock", "un lock", "open the lock", "open lock", "আনলক", "আন লক", "লক খোলো", "লক খুলে", "লক খোল", "অনলক",
                "अनलॉक", "अन लॉक", "लॉक खोलो", "लॉक खोल", "lock kholo", "lock khulo", "lock khol"))
            return Action(Type.UNLOCK, c.t)

        // ---------- messaging apps: open / message / call the Nth chat or a named person ----------
        ChatParser.parse(raw)?.let { return it }

        // ---------- memory ----------
        Regex("^(?:please )?remember(?: that)? (.+)$").find(c.t)?.let { return Action(Type.REMEMBER, it.groupValues[1]) }
        if (c.has("মনে রাখো", "মনে রেখো", "याद रखो", "याद रखना", "mone rakho", "yaad rakho")) {
            val fact = c.strip("মনে রাখো", "মনে রেখো", "याद रखो", "याद रखना", "mone rakho", "yaad rakho", "যে", "कि")
            if (fact.isNotBlank()) return Action(Type.REMEMBER, fact)
        }
        if (c.has("what do you remember", "what do you know about me", "tell me what you remember", "কী মনে আছে", "কি মনে আছে", "আমার সম্পর্কে কী জানো", "क्या याद है", "मेरे बारे में क्या जानती", "मेरे बारे में क्या जानते"))
            return Action(Type.RECALL)
        if (c.has("forget everything", "clear your memory", "clear memory", "সব ভুলে যাও", "মেমোরি মুছে", "सब भूल जाओ", "मेमोरी साफ"))
            return Action(Type.FORGET_ALL)

        // ---------- language & voice ----------
        val langWords = c.has("speak", "talk", "language", "reply", "কথা বলো", "কথা বল", "ভাষা", "বলো", "बात करो", "बोलो", "भाषा", "kotha bolo", "baat karo")
        if (langWords || c.short) {
            if (c.has("bengali", "bangla", "বাংলা", "বাংলায়", "बंगाली", "बांग्ला")) return Action(Type.SET_LANGUAGE, "bn")
            if (c.has("hindi", "हिंदी", "हिन्दी", "হিন্দি", "হিন্দিতে")) return Action(Type.SET_LANGUAGE, "hi")
            if (c.has("english", "ইংরেজি", "ইংলিশ", "इंग्लिश", "अंग्रेजी", "अंग्रेज़ी")) return Action(Type.SET_LANGUAGE, "en")
        }
        if (c.has("voice", "ভয়েস", "কণ্ঠ", "গলা", "आवाज़", "आवाज", "वॉइस")) {
            if (c.has("male voice", "boy", "man", "ছেলে", "পুরুষ", "लड़का", "लड़के", "मर्द", "पुरुष", "male") && !c.has("female")) return Action(Type.VOICE_MALE)
            if (c.has("female", "girl", "woman", "মেয়ে", "মহিলা", "लड़की", "औरत", "महिला")) return Action(Type.VOICE_FEMALE)
        }

        // ---------- flashlight ----------
        val torch = c.has("flashlight", "flash light", "torch", "torchlight", "flash", "torch light", "tourch", "টর্চ", "ফ্ল্যাশ", "ফ্লাশ", "ফ্ল্যাশলাইট", "টর্চলাইট", "टॉर्च", "टार्च", "फ्लैश", "फ्लैशलाइट") ||
            (c.has("light", "লাইট", "बत्ती", "लाइट") && !c.has("brightness", "ব্রাইটনেস", "ब्राइटनेस") && (c.has(*ON) || c.has(*OFF)))
        if (torch) return Action(if (c.has(*OFF)) Type.FLASH_OFF else Type.FLASH_ON)

        // ---------- ringer modes ----------
        if (c.has("silent", "সাইলেন্ট", "साइलेंट", "সাইলেন্ট মোড")) return Action(if (c.has(*OFF)) Type.RINGER_NORMAL else Type.RINGER_SILENT)
        if (c.has("vibrate", "vibration", "vibrator", "ভাইব্রেট", "ভাইব্রেশন", "ভাইব্রেটর", "वाइब्रेट", "वाइब्रेशन", "वाईब्रेट")) return Action(if (c.has(*OFF)) Type.RINGER_NORMAL else Type.RINGER_VIBRATE)
        if (c.has("general mode", "normal mode", "ring mode", "ringer", "sound mode", "general", "জেনারেল", "নরমাল", "রিং মোড", "जनरल", "नॉर्मल", "रिंग मोड")) return Action(Type.RINGER_NORMAL)
        if (c.has("do not disturb", "dnd", "ডু নট ডিস্টার্ব", "डू नॉट डिस्टर्ब", "डीएनडी")) return Action(if (c.has(*OFF)) Type.DND_OFF else Type.DND_ON)

        // ---------- brightness ----------
        if (c.has("brightness", "bright", "dim", "screen light", "ব্রাইটনেস", "উজ্জ্বলতা", "ব্রাইট", "ब्राइटनेस", "चमक", "रोशनी", "ब्राइट")) {
            val n = c.number()
            return when {
                c.has("auto", "automatic", "অটো", "ऑटो") -> Action(Type.BRIGHTNESS_AUTO)
                c.has(*MAX) -> Action(Type.BRIGHTNESS_SET, num = 100)
                c.has(*MIN) -> Action(Type.BRIGHTNESS_SET, num = 5)
                n != null -> Action(Type.BRIGHTNESS_SET, num = n.coerceIn(0, 100))
                c.has(*DOWN) || c.has("dim") -> Action(Type.BRIGHTNESS_DOWN)
                else -> Action(Type.BRIGHTNESS_UP)
            }
        }

        // ---------- volume ----------
        val volWord = c.has("volume", "sound", "awaz", "awaaz", "awaj", "awaj", "aawaz", "sound", "আওয়াজ", "ভলিউম", "সাউন্ড", "শব্দ", "आवाज", "आवाज़", "वॉल्यूम", "वॉल्युम", "साउंड", "वॉल्यूम")
        if (volWord || (c.short && c.has("louder", "quieter", "mute", "unmute", "মিউট", "म्यूट"))) {
            val n = c.number()
            return when {
                c.has("unmute", "আনমিউট", "अनम्यूट") -> Action(Type.VOLUME_SET, num = 50)
                c.has("mute", "মিউট", "म्यूट") -> Action(Type.VOLUME_MUTE)
                c.has(*MAX) -> Action(Type.VOLUME_MAX)
                n != null -> Action(Type.VOLUME_SET, num = n.coerceIn(0, 100))
                c.has(*DOWN) || c.has("quieter") -> Action(Type.VOLUME_DOWN)
                c.has(*UP) || c.has("louder") -> Action(Type.VOLUME_UP)
                else -> null
            }?.let { return it }
        }

        // ---------- connectivity ----------
        if (c.has("wifi", "wi-fi", "wi fi", "ওয়াইফাই", "ওয়াই ফাই", "ওয়াইফাই", "वाईफाई", "वाई फाई", "वाइफाइ", "वाईफ़ाई"))
            return Action(if (c.has(*OFF)) Type.WIFI_OFF else Type.WIFI_ON)
        if (c.has("bluetooth", "ব্লুটুথ", "ব্লু টুথ", "ब्लूटूथ", "ब्लुटूथ"))
            return Action(if (c.has(*OFF)) Type.BLUETOOTH_OFF else Type.BLUETOOTH_ON)
        if (c.has("airplane", "aeroplane", "flight mode", "plane mode", "এয়ারপ্লেন", "ফ্লাইট মোড", "বিমান", "फ्लाइट मोड", "एयरप्लेन", "हवाई जहाज")) return Action(Type.AIRPLANE)
        if (c.has("mobile data", "internet data", "data on", "data off", "মোবাইল ডাটা", "ডাটা", "ডেটা", "मोबाइल डेटा", "डेटा", "डाटा")) return Action(Type.MOBILE_DATA)
        if (c.has("hotspot", "হটস্পট", "हॉटस्पॉट")) return Action(Type.HOTSPOT)
        if (c.has("location", "gps", "লোকেশন", "লোকেশান", "लोकेशन", "जीपीएस") && (c.has(*ON) || c.has(*OFF) || c.has("settings"))) return Action(Type.LOCATION)
        if (c.has("auto rotate", "rotation", "rotate", "রোটেশন", "রোটেট", "रोटेशन", "रोटेट")) return Action(if (c.has(*OFF)) Type.ROTATE_OFF else Type.ROTATE_ON)

        // ---------- system navigation ----------
        if (c.has("screenshot", "screen shot", "স্ক্রিনশট", "স্ক্রিন শট", "स्क्रीनशॉट", "स्क्रीन शॉट")) return Action(Type.SCREENSHOT)
        if (c.has("lock", "লক", "लॉक") && !c.has("unlock", "আনলক", "अनलॉक", "clock", "ঘড়ি")) return Action(Type.LOCK)
        if (c.has("power menu", "power off", "shutdown", "shut down", "restart", "reboot", "switch off the phone", "ফোন বন্ধ", "রিস্টার্ট", "फ़ोन बंद", "फोन बंद", "रीस्टार्ट"))
            return Action(Type.POWER_MENU)
        if (c.has("notification", "notifications", "নোটিফিকেশন", "নোটিফিকেশান", "नोटिफिकेशन", "सूचना")) {
            return if (c.has("read", "what", "any", "check", "পড়ো", "পড়ে", "কী", "কি", "পড়", "पढ़ो", "पढ़", "क्या", "सुनाओ", "শোনাও")) Action(Type.READ_NOTIFICATIONS)
            else Action(Type.NOTIFICATIONS)
        }
        if (c.has("quick settings", "control center", "কুইক সেটিংস", "क्विक सेटिंग")) return Action(Type.QUICK_SETTINGS)
        if (c.has("recent apps", "recents", "recent", "রিসেন্ট", "रीसेंट", "हाल के ऐप")) return Action(Type.RECENTS)
        if (c.short && c.has("go home", "home screen", "home", "হোম", "হোমে যাও", "होम", "होम स्क्रीन")) return Action(Type.HOME)
        if (c.short && c.has("go back", "back", "ফিরে যাও", "পিছনে যাও", "পেছনে", "ব্যাক", "पीछे जाओ", "वापस जाओ", "बैक", "पीछे")) return Action(Type.BACK)

        // ---------- calls ----------
        if (c.has("answer", "pick up", "receive", "উঠাও", "ধরো", "রিসিভ", "उठाओ", "रिसीव") && c.has("call", "phone", "কল", "ফোন", "कॉल", "फोन", "फ़ोन", "answer", "pick up"))
            return Action(Type.ANSWER_CALL)
        if (c.has("hang up", "end call", "end the call", "cut the call", "reject", "decline", "কেটে দাও", "কল কাটো", "কাটো", "काट दो", "कॉल काटो", "काटो"))
            return Action(Type.END_CALL)

        // ---------- messaging ----------
        Regex("(?:send )?(?:a )?whats ?app(?: message)?(?: to)? (.+?) (?:saying|that says|that|say|ki|je) (.+)").find(c.t)?.let {
            return Action(Type.WHATSAPP, it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("(?:send )?(?:an? )?(?:sms|message|text)(?: message)?(?: to)? (.+?) (?:saying|that says|that|say) (.+)").find(c.t)?.let {
            return Action(Type.SMS, it.groupValues[1].trim(), it.groupValues[2].trim())
        }

        if (c.has("call", "dial", "কল", "ফোন করো", "ফোন দাও", "कॉल", "फोन करो", "फ़ोन करो", "फोन लगाओ") && !c.has("alarm", "অ্যালার্ম", "अलार्म")) {
            val who = c.strip("call", "dial", "phone", "make a", "give a", "to", "ke", "ko", "kore", "karo", "koro",
                "কল", "ফোন", "কে", "করো", "কর", "দাও", "লাগাও", "কॉল", "कॉल", "फोन", "फ़ोन", "को", "करो", "कर", "लगाओ", "दो", *FILLER)
            if (who.isNotBlank()) return Action(Type.CALL, who)
        }

        // ---------- alarm / timer ----------
        if (c.has("timer", "টাইমার", "टाइमर")) {
            val n = c.number() ?: 1
            val secs = when {
                c.has("second", "seconds", "sec", "সেকেন্ড", "सेकंड", "सेकेंड") -> n
                c.has("hour", "hours", "ঘণ্টা", "ঘন্টা", "घंटे", "घंटा") -> n * 3600
                else -> n * 60
            }
            return Action(Type.TIMER, num = secs)
        }
        if (c.has("alarm", "অ্যালার্ম", "এলার্ম", "অ্যালার্ম", "अलार्म", "wake me", "উঠিয়ে দিও", "जगा देना")) {
            parseTime(c)?.let { return Action(Type.ALARM, it) }
        }

        // ---------- info ----------
        if (c.has("what time", "the time", "time is it", "time now", "current time", "কটা বাজে", "কয়টা বাজে", "কত বাজে", "সময় কত", "টাইম কত", "कितने बजे", "टाइम क्या", "समय क्या", "क्या टाइम", "kota baje", "koyta baje", "kitne baje", "time koto", "time kya")
            || (c.short && c.has("time", "সময়", "টাইম", "टाइम", "समय")))
            return Action(Type.TIME)
        if (c.has("what's the date", "what is the date", "today's date", "what day is it", "which day", "date today", "আজ কত তারিখ", "তারিখ", "আজ কী বার", "আজ কি বার", "তারিখ কত", "आज कौन सा दिन", "तारीख", "आज क्या तारीख", "डेट"))
            return Action(Type.DATE)
        if (c.has("battery", "charge level", "how much charge", "ব্যাটারি", "চার্জ কত", "बैटरी", "चार्ज कितना", "चार्ज कितनी")) return Action(Type.BATTERY)

        // ---------- media controls ----------
        if (c.has("reel", "reels", "short", "shorts", "রিল", "শর্টস", "रील", "शॉर्ट्स") && c.has("next", "পরের", "নেক্সট", "अगला", "अगली", "नेक्स्ट", "swipe", "skip"))
            return Action(Type.SWIPE_NEXT)
        if (c.words.size <= 5 && c.has("next video", "next song", "next one", "next", "skip", "পরের", "পরেরটা", "নেক্সট", "স্কিপ", "अगला", "अगली", "नेक्स्ट", "स्किप", "agla", "porer"))
            return Action(Type.MEDIA_NEXT)
        if (c.words.size <= 5 && c.has("previous", "last song", "আগের", "আগেরটা", "পূর্বের", "पिछला", "पिछली", "पहले वाला"))
            return Action(Type.MEDIA_PREV)
        if (c.words.size <= 5 && c.has("pause", "stop the music", "stop music", "stop video", "stop song", "পজ", "থামাও", "গান বন্ধ", "ভিডিও বন্ধ", "पॉज़", "पॉज", "गाना बंद", "वीडियो बंद", "रोको"))
            return Action(Type.MEDIA_PAUSE)
        if (c.words.size <= 4 && c.has("resume", "continue", "play again", "আবার চালাও", "চালু রাখো", "फिर से चलाओ", "रिज्यूम", "चालू रखो") || c.t == "play")
            return Action(Type.MEDIA_PLAY)

        // ---------- YouTube ----------
        val ytWords = arrayOf("youtube", "you tube", "u tube", "ইউটিউব", "ইউ টিউব", "ইউটিউবে", "यूट्यूब", "यूटयूब", "यू ट्यूब", "यूट्यूब पर")
        val playWords = arrayOf("play", "chalao", "bajao", "lagao", "চালাও", "বাজাও", "চালিয়ে", "বাজিয়ে", "প্লে", "शुरू करो", "चलाओ", "बजाओ", "लगाओ", "प्ले", "सुनाओ", "শোনাও")
        val searchWords = arrayOf("search", "find", "look for", "khojo", "khujo", "সার্চ", "খোঁজো", "খুঁজে", "খোজো", "सर्च", "खोजो", "ढूंढो", "ढूँढो")
        if (c.has(*ytWords)) {
            val q = c.strip(*ytWords, *playWords, *searchWords, "on", "in", "at", "open", "and", "then", "for", "video", "videos",
                "e", "te", "er", "pe", "par", "mein", "me", "kholo", "khol", "khulo", "khule", "open koro", "open karo", "এ", "তে", "এর", "পর", "খুলে", "খোলো", "খোল", "ভিডিও", "পে", "पर", "में", "खोलो", "खोल के", "वीडियो", *FILLER)
            return when {
                q.isBlank() -> Action(Type.OPEN_APP, "YouTube")
                c.has(*searchWords) && !c.has(*playWords) -> Action(Type.YOUTUBE_SEARCH, q, "yt")
                else -> Action(Type.YOUTUBE_PLAY, q, "yt")
            }
        }

        // ---------- install / uninstall ----------
        val uninstallWords = arrayOf("uninstall", "remove app", "delete app", "আনইনস্টল", "আন ইনস্টল", "अनइंस्टॉल", "अनइंस्टाल", "डिलीट करो")
        if (c.has(*uninstallWords)) {
            val app = c.strip(*uninstallWords, "remove", "delete", *FILLER)
            if (app.isNotBlank()) return Action(Type.UNINSTALL_APP, app)
        }
        val installWords = arrayOf("install", "download", "get me", "ইনস্টল", "ইন্সটল", "ইনস্টাল", "ডাউনলোড", "নামাও", "इंस्टॉल", "इंस्टाल", "डाउनलोड")
        if (c.has(*installWords)) {
            val app = c.strip(*installWords, "from", "play store", "playstore", "google play", "store", "the", "থেকে", "প্লে স্টোর", "প্লেস্টোর", "से", "प्ले स्टोर", "प्लेस्टोर", *FILLER)
            if (app.isNotBlank()) return Action(Type.INSTALL_APP, app)
        }

        // ---------- camera ----------
        if (c.has("selfie", "সেলফি", "सेल्फी", "सेल्फ़ी")) return Action(Type.SELFIE)
        if (c.has("take a photo", "take photo", "take a picture", "take picture", "click a photo", "click photo", "ছবি তোলো", "ছবি তুলো", "ফটো তোলো", "ছবি তোল", "फोटो खींचो", "फोटो लो", "फ़ोटो खींचो", "तस्वीर लो"))
            return Action(Type.TAKE_PHOTO)

        // ---------- maps / web ----------
        Regex("(?:navigate|directions|take me|route|way) (?:to )?(.+)").find(c.t)?.let { return Action(Type.NAVIGATE, it.groupValues[1]) }
        if (c.has("যাওয়ার রাস্তা", "যাবার রাস্তা", "নিয়ে চলো", "কা রাস্তা", "का रास्ता", "ले चलो", "जाने का रास्ता")) {
            val place = c.strip("যাওয়ার রাস্তা", "যাবার রাস্তা", "নিয়ে চলো", "দেখাও", "का रास्ता", "ले चलो", "जाने का रास्ता", "दिखाओ", "এ", "में", *FILLER)
            if (place.isNotBlank()) return Action(Type.NAVIGATE, place)
        }
        Regex("^(?:search|google|look up|find|search for|search google for)(?: for)? (.+)").find(c.t)?.let { return Action(Type.WEB_SEARCH, it.groupValues[1]) }
        if (c.has("সার্চ করো", "গুগল করো", "খোঁজো", "খুঁজে দাও", "सर्च करो", "गूगल करो", "खोजो", "ढूंढो")) {
            val q = c.strip("সার্চ করো", "গুগল করো", "খোঁজো", "খুঁজে দাও", "গুগলে", "सर्च करो", "गूगल करो", "गूगल पर", "खोजो", "ढूंढो", *FILLER)
            if (q.isNotBlank()) return Action(Type.WEB_SEARCH, q)
        }
        Regex("([a-z0-9-]+(?:\\.| dot )(?:com|in|org|net|io|bd|co))").find(c.t)?.let {
            return Action(Type.OPEN_URL, it.groupValues[1].replace(" dot ", "."))
        }

        // ---------- screen interaction ----------
        if (c.has("scroll", "স্ক্রল", "स्क्रॉल") || (c.short && c.has("নিচে যাও", "উপরে যাও", "नीचे जाओ", "ऊपर जाओ"))) {
            return if (c.has("up", "উপরে", "ওপরে", "ऊपर")) Action(Type.SCROLL_UP) else Action(Type.SCROLL_DOWN)
        }
        Regex("^(?:click|tap|press|select)(?: on)? (.+)").find(c.t)?.let { return Action(Type.CLICK, it.groupValues[1]) }
        if (c.has("ক্লিক করো", "চাপ দাও", "ট্যাপ করো", "क्लिक करो", "दबाओ", "टैप करो")) {
            val what = c.strip("ক্লিক করো", "চাপ দাও", "ট্যাপ করো", "এ", "তে", "क्लिक करो", "दबाओ", "टैप करो", "पर", *FILLER)
            if (what.isNotBlank()) return Action(Type.CLICK, what)
        }
        Regex("^(?:type|write)(?: down)? (.+)").find(c.t)?.let { return Action(Type.TYPE, it.groupValues[1]) }

        // ---------- camera (plain) ----------
        if (c.short && c.has("camera", "ক্যামেরা", "कैमरा")) return Action(Type.CAMERA)

        // ---------- generic "play X" ----------
        val mentionsStore = c.has("play store", "playstore", "google play", "প্লে স্টোর", "প্লেস্টোর", "प्ले स्टोर", "प्लेस्टोर")
        if (c.has(*playWords) && !mentionsStore) {
            val q = c.strip(*playWords, "song", "music", "video", "গান", "গানটা", "ভিডিও", "गाना", "गाने", "वीडियो", "some", "কিছু", "कुछ", *FILLER)
            if (q.isNotBlank()) return Action(Type.YOUTUBE_PLAY, q)
        }

        // ---------- close ----------
        if (c.has("close", "exit", "kill", "ক্লোজ", "বেরিয়ে যাও", "क्लोज", "बाहर निकलो") || (c.has("বন্ধ করো", "बंद करो") && c.has("app", "অ্যাপ", "ऐप")))
            return Action(Type.CLOSE_APP)

        // ---------- open app / settings ----------
        val openWords = arrayOf("open", "launch", "start", "run", "go to", "kholo", "khol", "khulo", "khule dao", "open koro", "open karo", "খোলো", "খোল", "খুলো", "খুলে দাও", "ওপেন", "চালু করো", "লঞ্চ", "खोलो", "खोल", "ओपन", "शुरू करो", "चालू करो", "लॉन्च")
        if (c.has(*openWords)) {
            val app = c.strip(*openWords, "my", "আমার", "मेरा", "मेरी", *FILLER)
            if (app.isNotBlank()) {
                settingsPage(app)?.let { return Action(Type.SETTINGS, it) }
                return Action(Type.OPEN_APP, app)
            }
        }
        return null
    }

    private fun settingsPage(name: String): String? {
        val n = name.lowercase()
        if (!(n.contains("setting") || n.contains("সেটিং") || n.contains("सेटिंग"))) return null
        return when {
            n.contains("wifi") || n.contains("ওয়াইফাই") || n.contains("वाईफाई") -> "wifi"
            n.contains("bluetooth") || n.contains("ব্লুটুথ") || n.contains("ब्लूटूथ") -> "bluetooth"
            n.contains("display") || n.contains("ডিসপ্লে") || n.contains("डिस्प्ले") -> "display"
            n.contains("sound") || n.contains("সাউন্ড") || n.contains("साउंड") -> "sound"
            n.contains("battery") || n.contains("ব্যাটারি") || n.contains("बैटरी") -> "battery"
            n.contains("app") || n.contains("অ্যাপ") || n.contains("ऐप") -> "apps"
            n.contains("storage") || n.contains("স্টোরেজ") || n.contains("स्टोरेज") -> "storage"
            n.contains("accessibility") -> "accessibility"
            else -> "main"
        }
    }

    /** Extracts an alarm time as "HH:MM" (24h) from English / Bengali / Hindi phrasing. */
    private fun parseTime(c: Ctx): String? {
        val m = Regex("(\\d{1,2})(?:[:. ](\\d{2}))?\\s*(am|pm|a m|p m)?").find(c.t) ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val ampm = m.groupValues[3]
        val pm = ampm.startsWith("p") || c.has("evening", "night", "afternoon", "বিকাল", "বিকেল", "সন্ধ্যা", "রাত", "দুপুর", "शाम", "रात", "दोपहर")
        val am = ampm.startsWith("a") || c.has("morning", "সকাল", "भोर", "सुबह")
        if (pm && h < 12) h += 12
        if (am && h == 12) h = 0
        if (h !in 0..23 || min !in 0..59) return null
        return "%02d:%02d".format(h, min)
    }
}
