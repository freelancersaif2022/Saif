package com.saif.sam.control

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Translit

/** Finds installed apps by spoken name in any of the 3 languages, with fuzzy & phonetic matching. */
object AppFinder {
    data class AppInfo(val label: String, val pkg: String)

    private var cache: List<AppInfo> = emptyList()
    private var cacheTime = 0L

    /** Spoken nicknames (English / Bengali / Hindi) -> package names. */
    private val known: Map<String, List<String>> = mapOf(
        "com.google.android.youtube" to listOf("youtube", "you tube", "ইউটিউব", "यूट्यूब"),
        "com.whatsapp" to listOf("whatsapp", "whats app", "হোয়াটসঅ্যাপ", "হোয়াটস অ্যাপ", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप"),
        "com.whatsapp.w4b" to listOf("whatsapp business", "business whatsapp"),
        "com.facebook.katana" to listOf("facebook", "fb", "ফেসবুক", "फेसबुक"),
        "com.facebook.orca" to listOf("messenger", "মেসেঞ্জার", "मैसेंजर"),
        "com.instagram.android" to listOf("instagram", "insta", "ইনস্টাগ্রাম", "ইন্সটাগ্রাম", "इंस्टाग्राम", "इंस्टा"),
        "com.android.chrome" to listOf("chrome", "google chrome", "browser", "ক্রোম", "क्रोम", "ब्राउज़र"),
        "com.google.android.gm" to listOf("gmail", "email", "mail", "জিমেইল", "जीमेल"),
        "com.google.android.apps.maps" to listOf("maps", "google maps", "map", "ম্যাপ", "मैप", "नक्शा"),
        "com.android.vending" to listOf("play store", "playstore", "google play", "google play store", "play stor", "place store", "plays store", "প্লে স্টোর", "প্লেস্টোর", "प्ले स्टोर", "प्लेस्टोर"),
        "org.telegram.messenger" to listOf("telegram", "টেলিগ্রাম", "टेलीग्राम"),
        "com.spotify.music" to listOf("spotify", "স্পটিফাই", "स्पॉटिफाई"),
        "com.zhiliaoapp.musically" to listOf("tiktok", "tik tok", "টিকটক", "टिकटॉक"),
        "com.snapchat.android" to listOf("snapchat", "স্ন্যাপচ্যাট", "स्नैपचैट"),
        "com.twitter.android" to listOf("twitter", "x", "টুইটার", "ट्विटर"),
        "com.netflix.mediaclient" to listOf("netflix", "নেটফ্লিক্স", "नेटफ्लिक्स"),
        "com.google.android.apps.photos" to listOf("photos", "gallery", "google photos", "ফটো", "গ্যালারি", "गैलरी", "फोटो"),
        "com.google.android.apps.youtube.music" to listOf("youtube music", "yt music"),
        "com.google.android.apps.messaging" to listOf("messages", "sms", "মেসেজ", "मैसेज"),
        "com.google.android.dialer" to listOf("phone", "dialer", "ফোন", "ডায়ালার", "फ़ोन", "डायलर"),
        "com.google.android.contacts" to listOf("contacts", "কন্টাক্ট", "कॉन्टैक्ट"),
        "com.google.android.calculator" to listOf("calculator", "ক্যালকুলেটর", "कैलकुलेटर"),
        "com.google.android.calendar" to listOf("calendar", "ক্যালেন্ডার", "कैलेंडर"),
        "com.google.android.deskclock" to listOf("clock", "alarm clock", "ঘড়ি", "घड़ी"),
        "com.android.settings" to listOf("settings", "setting", "সেটিংস", "সেটিং", "सेटिंग्स", "सेटिंग"),
        "com.google.android.apps.nbu.files" to listOf("files", "file manager", "ফাইল", "फाइल"),
        "com.truecaller" to listOf("truecaller", "true caller", "ট্রুকলার", "ट्रूकॉलर"),
        "com.imo.android.imoim" to listOf("imo", "ইমো", "इमो"),
        "com.bKash.customerapp" to listOf("bkash", "বিকাশ"),
        "com.konasl.nagad" to listOf("nagad", "নগদ"),
        "com.phonepe.app" to listOf("phonepe", "phone pe", "फोनपे"),
        "com.google.android.apps.nbu.paisa.user" to listOf("gpay", "google pay", "জিপে", "गूगल पे"),
        "net.one97.paytm" to listOf("paytm", "पेटीएम"),
        "in.amazon.mShop.android.shopping" to listOf("amazon", "আমাজন", "अमेज़न"),
        "com.amazon.mShop.android.shopping" to listOf("amazon", "আমাজন", "अमेज़न"),
        "com.flipkart.android" to listOf("flipkart", "ফ্লিপকার্ট", "फ्लिपकार्ट"),
        "us.zoom.videomeetings" to listOf("zoom", "জুম", "ज़ूम"),
        "com.google.android.apps.meetings" to listOf("meet", "google meet"),
        "com.google.android.googlequicksearchbox" to listOf("google", "গুগল", "गूगल"),
        "com.google.android.keep" to listOf("keep", "notes", "নোট", "नोट्स"),
        "com.linkedin.android" to listOf("linkedin", "লিংকডইন", "लिंक्डइन"),
        "com.pinterest" to listOf("pinterest"),
        "com.discord" to listOf("discord", "ডিসকর্ড"),
        "com.openai.chatgpt" to listOf("chatgpt", "chat gpt"),
        "com.anthropic.claude" to listOf("claude", "ক্লড"),
    )

    /** Play Store package ids for popular apps so "install X" goes straight to the app page. */
    val storeIds: Map<String, String> = known.entries.associate { it.value.first() to it.key }

    fun apps(ctx: Context): List<AppInfo> {
        if (cache.isNotEmpty() && System.currentTimeMillis() - cacheTime < 60_000) return cache
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            else @Suppress("DEPRECATION") pm.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())
        cache = list.map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }.distinctBy { it.pkg }
        cacheTime = System.currentTimeMillis()
        return cache
    }

    fun invalidate() { cache = emptyList() }

    /** Words to bias speech recognition toward: installed app names + nicknames. */
    fun biasWords(ctx: Context): List<String> =
        (apps(ctx).map { it.label } + known.values.flatten().filter { it.all { c -> c.code < 128 } }).distinct().take(400)

    fun isInstalled(ctx: Context, pkg: String): Boolean = apps(ctx).any { it.pkg == pkg }

    fun find(ctx: Context, spoken: String): AppInfo? {
        val q = spoken.trim().lowercase()
        if (q.isBlank()) return null
        val apps = apps(ctx)
        // 1) Known nicknames (installed only)
        for ((pkg, names) in known) {
            if (names.any { it == q || Translit.similarity(q, it) >= 0.9 }) {
                apps.firstOrNull { it.pkg == pkg }?.let { return it }
            }
        }
        // 2) Fuzzy match against every launcher label; usage history breaks ties
        var best: AppInfo? = null; var bestScore = 0.0
        for (a in apps) {
            var s = Translit.similarity(q, a.label)
            if (s > 0) s += minOf(MemoryStore.usage("app:${a.pkg}"), 20) * 0.003
            if (s > bestScore) { bestScore = s; best = a }
        }
        return if (bestScore >= 0.72) best else null
    }

    fun storePackageFor(spoken: String): String? {
        val q = spoken.trim().lowercase()
        for ((pkg, names) in known) if (names.any { it == q || Translit.similarity(q, it) >= 0.9 }) return pkg
        return null
    }

    fun englishNameFor(spoken: String): String {
        val q = spoken.trim().lowercase()
        for ((_, names) in known) if (names.any { it == q || Translit.similarity(q, it) >= 0.9 }) return names.first()
        return spoken
    }
}
