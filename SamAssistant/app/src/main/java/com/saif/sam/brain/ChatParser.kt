package com.saif.sam.brain

import com.saif.sam.brain.Action.Type
import com.saif.sam.core.Translit

/**
 * Understands messaging-app commands in English, Bengali and Hindi (and Banglish / Hinglish):
 *   "open WhatsApp and send hello to the first chat"   "whatsapp second chat call"
 *   "হোয়াটসঅ্যাপে প্রথম চ্যাটে হাই পাঠাও"               "मैसेंजर पर दूसरी चैट में नमस्ते भेजो"
 *   "send hi to Rahul on Messenger"                    "मैसेंजर पर राहुल को कॉल करो"
 */
object ChatParser {

    private val apps: List<Pair<String, List<String>>> = listOf(
        "WhatsApp Business" to listOf("whatsapp business", "business whatsapp"),
        "WhatsApp" to listOf("whatsapp", "whats app", "watsapp", "হোয়াটসঅ্যাপ", "হোয়াটস অ্যাপ", "হোয়াটসঅ্যাপে", "হোয়াটসআপ", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप", "व्हाट्सअप"),
        "Messenger" to listOf("messenger", "fb messenger", "মেসেঞ্জার", "মেসেঞ্জারে", "ম্যাসেঞ্জার", "मैसेंजर", "मेसेंजर"),
        "Telegram" to listOf("telegram", "টেলিগ্রাম", "टेलीग्राम", "टेलिग्राम"),
        "Instagram" to listOf("instagram", "insta", "ইনস্টাগ্রাম", "ইন্সটাগ্রাম", "इंस्टाग्राम"),
        "imo" to listOf("imo", "ইমো", "इमो"),
        "Signal" to listOf("signal", "সিগন্যাল", "सिग्नल"),
        "Snapchat" to listOf("snapchat", "স্ন্যাপচ্যাট", "स्नैपचैट"),
    )

    private val ordinals: List<Pair<Int, List<String>>> = listOf(
        1 to listOf("first", "1st", "pehla", "pehli", "pahla", "pahli", "prothom", "প্রথম", "পহেলা", "पहला", "पहली", "पहले"),
        2 to listOf("second", "2nd", "dusra", "dusri", "doosra", "ditiyo", "dwitiyo", "দ্বিতীয়", "দ্বিতীয়", "दूसरा", "दूसरी", "दूसरे"),
        3 to listOf("third", "3rd", "teesra", "tisra", "tisri", "teesri", "tritiyo", "তৃতীয়", "তৃতীয়", "तीसरा", "तीसरी", "तीसरे"),
        4 to listOf("fourth", "4th", "chautha", "chauthi", "choturtho", "চতুর্থ", "चौथा", "चौथी", "चौथे"),
        5 to listOf("fifth", "5th", "panchva", "ponchom", "পঞ্চম", "पांचवा", "पांचवीं", "पाँचवाँ", "पांचवें", "पाँचवीं"),
        6 to listOf("sixth", "6th", "ষষ্ঠ", "छठा", "छठी"),
        7 to listOf("seventh", "7th", "সপ্তম", "सातवां", "सातवीं"),
        8 to listOf("eighth", "8th", "অষ্টম", "आठवां", "आठवीं"),
        9 to listOf("ninth", "9th", "নবম", "नौवां", "नौवीं"),
        10 to listOf("tenth", "10th", "দশম", "दसवां", "दसवीं"),
    )
    private val numberWords = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "এক" to 1, "দুই" to 2, "তিন" to 3, "চার" to 4, "পাঁচ" to 5,
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5,
    )

    private val chatWords = listOf("chat", "chats", "conversation", "person", "contact", "inbox", "চ্যাট", "চ্যাটে", "চ্যাটের", "ব্যক্তি", "জন", "चैट", "बातचीत", "व्यक्ति", "बंदे", "बंदा")
    private val callWords = listOf("call", "ring", "dial", "phone", "কল", "ফোন", "कॉल", "फोन", "फ़ोन", "koro call", "call koro", "call karo")
    private val videoWords = listOf("video", "ভিডিও", "वीडियो", "विडियो")
    private val sendWords = listOf("send", "message", "msg", "text", "type", "write", "say", "tell", "reply",
        "পাঠাও", "পাঠিয়ে", "পাঠা", "লিখে", "লিখো", "লেখো", "মেসেজ", "ম্যাসেজ", "বলো", "বলে দাও", "জানাও",
        "भेजो", "भेज", "लिखो", "लिख", "मैसेज", "मेसेज", "बोलो", "कहो", "बता दो", "pathao", "pathiye", "bhejo", "bhej", "likho", "bolo")

    private fun norm(raw: String) = Translit.asciiDigits(raw).lowercase()
        .replace(Regex("[,.!?।॥\"“”]+"), " ").replace(Regex("\\s+"), " ").trim()

    private fun containsWord(t: String, w: String): Boolean =
        if (w.all { it.code < 128 }) Regex("(^|[^a-z])${Regex.escape(w)}($|[^a-z])").containsMatchIn(t) else t.contains(w)

    fun appIn(t: String): String? = apps.firstOrNull { (_, names) -> names.any { containsWord(t, it) } }?.first

    fun ordinalIn(t: String): Int? {
        for ((n, words) in ordinals) if (words.any { containsWord(t, it) }) return n
        // "chat 2", "number 3", "২ নম্বর", "3 नंबर", "chat number two"
        Regex("(?:chat|number|no|নম্বর|নাম্বার|नंबर|नम्बर)\\s*(\\d{1,2})").find(t)?.let { return it.groupValues[1].toInt() }
        Regex("(\\d{1,2})\\s*(?:number|no|নম্বর|নাম্বার|नंबर|नम्बर)").find(t)?.let { return it.groupValues[1].toInt() }
        for ((w, n) in numberWords) {
            if (Regex("(?:^|\\s)${Regex.escape(w)}\\s*(?:number|নম্বর|নাম্বার|नंबर|नम्बर)").containsMatchIn(t) ||
                Regex("(?:chat|number|নম্বর|नंबर)\\s+${Regex.escape(w)}(?:\\s|$)").containsMatchIn(t)) return n
        }
        return null
    }

    fun parse(raw: String): Action? {
        val t = norm(raw)
        val app = appIn(t) ?: return null
        val ord = ordinalIn(t)
        val isVideo = videoWords.any { containsWord(t, it) } && callWords.any { containsWord(t, it) }
        val isCall = callWords.any { containsWord(t, it) }
        val isSend = sendWords.any { containsWord(t, it) }
        val mentionsChat = chatWords.any { containsWord(t, it) }
        val name = if (ord == null) personName(raw, t) else ""
        if (ord == null && name.isBlank() && !mentionsChat) return null // e.g. plain "open WhatsApp"
        val pos = ord ?: if (name.isBlank()) 1 else -1

        return when {
            isCall -> Action(Type.CHAT_CALL, app, if (isVideo) "video" else "", pos, name)
            isSend -> {
                val text = messageText(raw, t, name)
                if (text.isBlank()) Action(Type.CHAT_OPEN, app, "", pos, name) else Action(Type.CHAT_SEND, app, text, pos, name)
            }
            else -> Action(Type.CHAT_OPEN, app, "", pos, name)
        }
    }

    // ---------- person name (when no position is given) ----------
    private fun personName(raw: String, t: String): String {
        // English: "send hi to rahul on messenger", "call rahul on whatsapp", "message rahul on telegram saying hi"
        Regex("\\bto ([a-z][a-z.' ]{1,30}?)(?: on| in| at| via| saying| that|$)").find(t)?.let { m ->
            val n = m.groupValues[1].trim()
            if (n.isNotBlank() && chatWords.none { n.contains(it) } && apps.none { (_, ns) -> ns.any { n.contains(it) } }) return n
        }
        Regex("^(?:please )?(?:call|video call|message|text|open chat with|open|chat with) ([a-z][a-z.' ]{1,30}?) (?:on|in|at|via) ").find(t)?.let { m ->
            val n = m.groupValues[1].trim()
            if (apps.none { (_, ns) -> ns.any { n.contains(it) } } && chatWords.none { n == it } && n !in setOf("the", "my")) return n
        }
        // Bengali: "...রাহুলকে হাই পাঠাও" ; Hindi: "...राहुल को हाय भेजो"
        Regex("(\\S+)কে(?:\\s|$)").find(t)?.let { m ->
            val n = m.groupValues[1]
            if (n.length >= 2 && apps.none { (_, ns) -> ns.any { n.contains(it) || it.contains(n) } } && chatWords.none { n.contains(it) }) return n
        }
        Regex("(\\S+(?:\\s\\S+)?)\\s+को(?:\\s|$)").find(t)?.let { m ->
            var n = m.groupValues[1]
            // drop an app word or postposition that slipped in front ("मैसेंजर पर राहुल")
            n = n.split(' ').last { it !in setOf("पर", "में", "से") }
            if (n.length >= 2 && apps.none { (_, ns) -> ns.any { n.contains(it) } } && chatWords.none { n.contains(it) } &&
                ordinals.none { (_, ws) -> ws.contains(n) }) return n
        }
        return ""
    }

    // ---------- message text ----------
    private val tailJunk = Regex(
        "\\s+(?:to|in|on|at|for)\\s+(?:the\\s+)?(?:(?:first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|\\d{1,2}(?:st|nd|rd|th)?)\\s+)?(?:chat|person|conversation|contact)\\b.*$|" +
            "\\s+(?:on|in|via)\\s+(?:whatsapp|whats app|messenger|telegram|instagram|insta|imo|signal|snapchat)\\b.*$",
        RegexOption.IGNORE_CASE
    )
    private val leadJunk = Regex(
        "^(?:(?:to|in|on)\\s+(?:the\\s+)?(?:(?:first|second|third|fourth|fifth|\\d{1,2}(?:st|nd|rd|th)?)\\s+)?(?:chat|person|conversation)\\s*|(?:on|in|via)\\s+(?:whatsapp|whats app|messenger|telegram|instagram|insta|imo|signal|snapchat)\\s*)+",
        RegexOption.IGNORE_CASE
    )

    private fun messageText(raw: String, t: String, name: String): String {
        val hasIndic = raw.any { it.code in 0x0900..0x09FF }
        val verbLast = Regex("(?:karo|koro|kar do|kore dao|bhejo|bhej do|pathao|pathiye dao|likho)$").containsMatchIn(t)
        val english = if (hasIndic || verbLast) null else Regex("\\b(?:send|message|msg|text|type|write|saying|say|tell|reply)\\b", RegexOption.IGNORE_CASE).find(raw)
        if (english != null) {
            // English: the message follows the send verb.
            val m = Regex("\\b(?:send|message|msg|text|type|write|saying|say|tell|reply)\\b(?:\\s+(?:him|her|them))?(?:\\s+(?:a\\s+)?(?:message|msg))?(?:\\s+(?:saying|that))?\\s+(.+)$", RegexOption.IGNORE_CASE)
                .findAll(raw.trim()).lastOrNull { it.groupValues[1].isNotBlank() } ?: return ""
            var s = m.groupValues[1].trim()
            s = leadJunk.replace(s, "").trim()
            s = tailJunk.replace(s, "").trim()
            if (name.isNotBlank()) {
                s = Regex("^(?:to\\s+)?${Regex.escape(name)}\\s+(?:saying\\s+|that\\s+)?", RegexOption.IGNORE_CASE).replace(s, "")
                s = Regex("\\s+to\\s+${Regex.escape(name)}$", RegexOption.IGNORE_CASE).replace(s, "")
            }
            s = s.replace(Regex("^(?:saying|that)\\s+", RegexOption.IGNORE_CASE), "")
            return s.trim().trim('"', '\'')
        }
        // Bengali / Hindi / Banglish / Hinglish: verb comes last; remove app, position, chat words, name, verbs -> the rest is the message.
        var s = " $t "
        val remove = mutableListOf<String>()
        apps.forEach { remove += it.second }
        ordinals.forEach { remove += it.second }
        remove += listOf(
            "লিখে পাঠাও", "পাঠিয়ে দাও", "মেসেজ পাঠাও", "মেসেজ করো", "মেসেজ দাও", "ম্যাসেজ করো", "লিখে দাও", "বলে দাও", "পাঠাও", "লিখো", "লেখো", "বলো", "জানাও", "মেসেজ", "ম্যাসেজ",
            "खोलकर", "खोल के", "खोलो", "खुले", "মেসেজটা",
            "भेज दो", "मैसेज करो", "मैसेज भेजो", "लिख दो", "बता दो", "भेजो", "लिखो", "बोलो", "कहो", "मैसेज", "मेसेज",
            "খুলে", "খোলো", "এবং", "আর", "তারপর", "और", "फिर",
            "চ্যাটে", "চ্যাটের", "চ্যাট", "चैट", "নম্বর", "নাম্বার", "नंबर", "नम्बर",
            "bhej do", "bhejo", "bhej", "pathiye dao", "likhe pathao", "pathao", "likho", "message karo", "message koro", "msg karo",
            "kholo", "khule", "kholke", "aur", "ar", "tarpor", "chat", "number", "open",
        )
        if (name.isNotBlank()) { remove += name + "কে"; remove += name }
        for (r in remove.sortedByDescending { it.length }) {
            // whole words only for short / Latin words, so a message like "আরো কিছু" isn't cut apart
            s = if (r.length <= 3 || r.all { it.code < 128 }) s.replace(Regex("(?<=\\s)${Regex.escape(r)}(?=\\s)"), " ")
            else s.replace(r, " ")
            s = " " + s.trim() + " "
        }
        s = s.replace(Regex("(?<=\\s)(?:এ|তে|কে|যে|पर|में|को|कि|से|e|te|ke|ko|pe|par|me|mein|a|the|to|in|on)(?=\\s)"), " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }
}
