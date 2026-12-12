package com.saif.sam.core

/** Localized, mood-aware spoken lines. Each entry: English, Bengali, Hindi variants. {0} {1} = arguments. */
object Phrases {
    private data class L(val en: List<String>, val bn: List<String>, val hi: List<String>)

    private val table: Map<String, L> = mapOf(
        "wake" to L(
            listOf("Yes {u}, I'm here.", "I'm here {u}. Tell me.", "Hey {u}! What can I do for you?", "Yes {u}, I'm listening."),
            listOf("হ্যাঁ {u}, আমি আছি।", "বলো {u}, আমি শুনছি।", "এই তো {u}, আমি এখানে। কী করতে হবে?", "হ্যাঁ {u}, বলো।"),
            listOf("हाँ {u}, मैं यहाँ हूँ।", "बोलो {u}, मैं सुन रही हूँ।", "हाँ {u}, बताइए क्या करना है?", "जी {u}, मैं हाज़िर हूँ।"),
        ),
        "wake_m" to L(
            listOf("Yes {u}, I'm here.", "I'm here {u}. Tell me."),
            listOf("হ্যাঁ {u}, আমি আছি।", "বলো {u}, আমি শুনছি।"),
            listOf("हाँ {u}, मैं यहाँ हूँ।", "बोलो {u}, मैं सुन रहा हूँ।"),
        ),
        "sleep" to L(
            listOf("Okay, call me if you need me.", "Alright, I'll be right here. Just say Hey Sam."),
            listOf("ঠিক আছে, দরকার হলে ডেকো।", "আচ্ছা, হেই স্যাম বললেই চলে আসব।"),
            listOf("ठीक है, ज़रूरत हो तो बुला लेना।", "अच्छा, हे सैम बोलते ही आ जाऊँगी।"),
        ),
        "done" to L(
            listOf("Done.", "Done {u}.", "All set.", "Okay, done."),
            listOf("হয়ে গেছে।", "করে দিলাম {u}।", "ঠিক আছে, হয়ে গেছে।"),
            listOf("हो गया।", "कर दिया {u}।", "ठीक है, हो गया।"),
        ),
        "opening" to L(
            listOf("Opening {0}.", "Sure, opening {0}.", "Okay, {0} is opening."),
            listOf("{0} খুলছি।", "ঠিক আছে, {0} খুলে দিচ্ছি।"),
            listOf("{0} खोल रही हूँ।", "ठीक है, {0} खोल दिया।"),
        ),
        "app_not_found" to L(
            listOf("I couldn't find {0} on your phone. Should I search the Play Store? Say: install {0}."),
            listOf("তোমার ফোনে {0} পেলাম না। প্লে স্টোর থেকে নামাতে বলো: {0} ইনস্টল করো।"),
            listOf("आपके फ़ोन में {0} नहीं मिला। प्ले स्टोर से लेना है तो बोलो: {0} इंस्टॉल करो।"),
        ),
        "installing" to L(
            listOf("Opening Play Store and installing {0}.", "Okay, getting {0} from the Play Store."),
            listOf("প্লে স্টোর থেকে {0} ইনস্টল করছি।"),
            listOf("प्ले स्टोर से {0} इंस्टॉल कर रही हूँ।"),
        ),
        "uninstalling" to L(
            listOf("Okay, uninstalling {0}."), listOf("{0} আনইনস্টল করছি।"), listOf("{0} अनइंस्टॉल कर रही हूँ।"),
        ),
        "yt_play" to L(
            listOf("Playing {0} on YouTube.", "Okay, playing {0}."),
            listOf("ইউটিউবে {0} চালাচ্ছি।", "ঠিক আছে, {0} চালিয়ে দিলাম।"),
            listOf("यूट्यूब पर {0} चला रही हूँ।", "ठीक है, {0} चला दिया।"),
        ),
        "yt_search" to L(
            listOf("Searching {0} on YouTube."), listOf("ইউটিউবে {0} খুঁজছি।"), listOf("यूट्यूब पर {0} खोज रही हूँ।"),
        ),
        "next" to L(listOf("Next one.", "Playing next."), listOf("পরেরটা চালাচ্ছি।"), listOf("अगला चला रही हूँ।")),
        "prev" to L(listOf("Going back to the previous one."), listOf("আগেরটা চালাচ্ছি।"), listOf("पिछला चला रही हूँ।")),
        "paused" to L(listOf("Paused."), listOf("থামিয়ে দিলাম।"), listOf("रोक दिया।")),
        "resumed" to L(listOf("Playing."), listOf("চালু করলাম।"), listOf("चला दिया।")),
        "vol_up" to L(listOf("Volume up.", "Turning it up."), listOf("ভলিউম বাড়িয়ে দিলাম।"), listOf("आवाज़ बढ़ा दी।")),
        "vol_down" to L(listOf("Volume down.", "Turning it down."), listOf("ভলিউম কমিয়ে দিলাম।"), listOf("आवाज़ कम कर दी।")),
        "vol_max" to L(listOf("Volume at maximum."), listOf("ভলিউম ফুল করে দিলাম।"), listOf("आवाज़ फुल कर दी।")),
        "vol_mute" to L(listOf("Muted."), listOf("মিউট করে দিলাম।"), listOf("म्यूट कर दिया।")),
        "vol_set" to L(listOf("Volume set to {0} percent."), listOf("ভলিউম {0} পার্সেন্ট করলাম।"), listOf("आवाज़ {0} प्रतिशत कर दी।")),
        "silent" to L(listOf("Phone is on silent."), listOf("ফোন সাইলেন্ট করে দিলাম।"), listOf("फ़ोन साइलेंट कर दिया।")),
        "vibrate" to L(listOf("Vibrate mode on."), listOf("ভাইব্রেশন মোড চালু।"), listOf("वाइब्रेट मोड चालू।")),
        "general" to L(listOf("Back to general mode."), listOf("জেনারেল মোডে দিলাম।"), listOf("जनरल मोड चालू।")),
        "need_dnd" to L(
            listOf("I need Do Not Disturb access for that. Please allow it in the screen I opened."),
            listOf("এর জন্য ডু নট ডিস্টার্ব পারমিশন লাগবে। খোলা স্ক্রিনে অনুমতি দাও।"),
            listOf("इसके लिए डू नॉट डिस्टर्ब की अनुमति चाहिए। खुली स्क्रीन में इजाज़त दें।"),
        ),
        "bright_up" to L(listOf("Brightness up."), listOf("ব্রাইটনেস বাড়িয়ে দিলাম।"), listOf("ब्राइटनेस बढ़ा दी।")),
        "bright_down" to L(listOf("Brightness down."), listOf("ব্রাইটনেস কমিয়ে দিলাম।"), listOf("ब्राइटनेस कम कर दी।")),
        "bright_set" to L(listOf("Brightness set to {0} percent."), listOf("ব্রাইটনেস {0} পার্সেন্ট করলাম।"), listOf("ब्राइटनेस {0} प्रतिशत कर दी।")),
        "bright_auto" to L(listOf("Auto brightness on."), listOf("অটো ব্রাইটনেস চালু।"), listOf("ऑटो ब्राइटनेस चालू।")),
        "need_write" to L(
            listOf("I need permission to modify system settings. Please allow it."),
            listOf("সিস্টেম সেটিংস বদলানোর অনুমতি লাগবে। অনুমতি দাও।"),
            listOf("सिस्टम सेटिंग बदलने की अनुमति चाहिए। कृपया इजाज़त दें।"),
        ),
        "torch_on" to L(listOf("Flashlight on.", "Torch is on."), listOf("টর্চ জ্বালিয়ে দিলাম।"), listOf("टॉर्च जला दी।")),
        "torch_off" to L(listOf("Flashlight off."), listOf("টর্চ বন্ধ করে দিলাম।"), listOf("टॉर्च बंद कर दी।")),
        "locked" to L(listOf("Locking the phone."), listOf("ফোন লক করছি।"), listOf("फ़ोन लॉक कर रही हूँ।")),
        "unlocking" to L(listOf("Unlocking your phone.", "Okay, unlocking."), listOf("ফোন আনলক করছি।"), listOf("फ़ोन अनलॉक कर रही हूँ।")),
        "already_unlocked" to L(listOf("Your phone is already unlocked."), listOf("ফোন তো খোলাই আছে।"), listOf("फ़ोन तो पहले से अनलॉक है।")),
        "unlock_setup" to L(
            listOf("Please set up phone unlock in SAM's Settings first."),
            listOf("আগে SAM এর সেটিংসে ফোন আনলক সেট করো।"),
            listOf("पहले SAM की सेटिंग में फ़ोन अनलॉक सेट करें।"),
        ),
        "unlock_secret" to L(listOf("Say the secret word with it to unlock."), listOf("আনলক করতে গোপন শব্দটা বলো।"), listOf("अनलॉक करने के लिए सीक्रेट शब्द बोलिए।")),
        "screenshot" to L(listOf("Screenshot taken."), listOf("স্ক্রিনশট নিলাম।"), listOf("स्क्रीनशॉट ले लिया।")),
        "need_access" to L(
            listOf("Please turn on SAM in Accessibility settings first, then I can do that."),
            listOf("আগে অ্যাক্সেসিবিলিটি সেটিংসে SAM চালু করো, তাহলে পারব।"),
            listOf("पहले एक्सेसिबिलिटी सेटिंग में SAM चालू करें, फिर मैं कर पाऊँगी।"),
        ),
        "calling" to L(listOf("Calling {0}."), listOf("{0} কে কল করছি।"), listOf("{0} को कॉल कर रही हूँ।")),
        "contact_nf" to L(listOf("I couldn't find {0} in your contacts."), listOf("কন্টাক্টে {0} পেলাম না।"), listOf("कॉन्टैक्ट में {0} नहीं मिला।")),
        "sms_sent" to L(listOf("Message sent to {0}."), listOf("{0} কে মেসেজ পাঠিয়ে দিলাম।"), listOf("{0} को मैसेज भेज दिया।")),
        "wa_sent" to L(listOf("Sending WhatsApp message to {0}."), listOf("{0} কে হোয়াটসঅ্যাপ মেসেজ পাঠাচ্ছি।"), listOf("{0} को व्हाट्सऐप मैसेज भेज रही हूँ।")),
        "chat_open" to L(listOf("Opening {0} on {1}."), listOf("{1} এ {0} খুলছি।"), listOf("{1} पर {0} खोल रही हूँ।")),
        "chat_send" to L(listOf("Sending your message to {0} on {1}."), listOf("{1} এ {0} তে মেসেজ পাঠাচ্ছি।"), listOf("{1} पर {0} में मैसेज भेज रही हूँ।")),
        "chat_call" to L(listOf("Calling {0} on {1}."), listOf("{1} এ {0} তে কল করছি।"), listOf("{1} पर {0} को कॉल कर रही हूँ।")),
        "answer" to L(listOf("Answering the call."), listOf("কল ধরছি।"), listOf("कॉल उठा रही हूँ।")),
        "endcall" to L(listOf("Call ended."), listOf("কল কেটে দিলাম।"), listOf("कॉल काट दी।")),
        "alarm" to L(listOf("Alarm set for {0}."), listOf("{0} এ অ্যালার্ম সেট করলাম।"), listOf("{0} का अलार्म लगा दिया।")),
        "timer" to L(listOf("Timer started for {0}."), listOf("{0} এর টাইমার চালু করলাম।"), listOf("{0} का टाइमर चालू कर दिया।")),
        "time" to L(listOf("It's {0}."), listOf("এখন {0} বাজে।"), listOf("अभी {0} बजे हैं।")),
        "date" to L(listOf("Today is {0}."), listOf("আজ {0}।"), listOf("आज {0} है।")),
        "battery" to L(listOf("Battery is at {0} percent{1}."), listOf("ব্যাটারি {0} পার্সেন্ট{1}।"), listOf("बैटरी {0} प्रतिशत है{1}।")),
        "charging" to L(listOf(" and charging"), listOf(", চার্জ হচ্ছে"), listOf(", चार्ज हो रही है")),
        "searching" to L(listOf("Searching for {0}."), listOf("{0} খুঁজছি।"), listOf("{0} खोज रही हूँ।")),
        "navigating" to L(listOf("Starting navigation to {0}."), listOf("{0} যাওয়ার রাস্তা দেখাচ্ছি।"), listOf("{0} का रास्ता दिखा रही हूँ।")),
        "settings_open" to L(listOf("Opening {0} settings."), listOf("{0} সেটিংস খুলছি।"), listOf("{0} सेटिंग खोल रही हूँ।")),
        "remembered" to L(
            listOf("Got it, I'll remember that.", "Okay, saved in my memory."),
            listOf("ঠিক আছে, মনে রাখলাম।", "মেমোরিতে রেখে দিলাম।"),
            listOf("ठीक है, याद रख लिया।", "मेमोरी में सेव कर लिया।"),
        ),
        "recall_none" to L(listOf("You haven't told me anything to remember yet."), listOf("তুমি এখনো কিছু মনে রাখতে বলোনি।"), listOf("आपने अभी तक कुछ याद रखने को नहीं कहा।")),
        "recall" to L(listOf("Here's what I remember: {0}"), listOf("আমার মনে আছে: {0}"), listOf("मुझे याद है: {0}")),
        "forgot" to L(listOf("Okay, I cleared my memory."), listOf("ঠিক আছে, সব ভুলে গেলাম।"), listOf("ठीक है, सब भूल गई।")),
        "taught" to L(
            listOf("Learned! When you say {0}, I'll {1}."),
            listOf("শিখে নিলাম! তুমি {0} বললে আমি {1} করব।"),
            listOf("सीख लिया! आप {0} बोलेंगे तो मैं {1} करूँगी।"),
        ),
        "lang_set" to L(listOf("Okay, I'll speak English now."), listOf("ঠিক আছে, এখন থেকে বাংলায় কথা বলব।"), listOf("ठीक है, अब मैं हिंदी में बात करूँगी।")),
        "voice_f" to L(listOf("Okay, switching to my female voice."), listOf("ঠিক আছে, মেয়ের কণ্ঠে কথা বলব।"), listOf("ठीक है, अब लड़की की आवाज़ में बोलूँगी।")),
        "voice_m" to L(listOf("Okay, switching to male voice."), listOf("ঠিক আছে, ছেলের কণ্ঠে কথা বলব।"), listOf("ठीक है, अब लड़के की आवाज़ में बोलूँगा।")),
        "no_brain" to L(
            listOf("I can do phone commands offline, but for real conversation please add your Claude API key in Settings."),
            listOf("ফোনের কাজ আমি অফলাইনে পারি, কিন্তু আসল গল্প করতে সেটিংসে Claude API key দাও।"),
            listOf("फ़ोन के काम मैं ऑफ़लाइन कर सकती हूँ, पर असली बातचीत के लिए सेटिंग में Claude API key डालें।"),
        ),
        "net_err" to L(
            listOf("Sorry, I couldn't reach my brain. Check the internet and try again."),
            listOf("দুঃখিত, ইন্টারনেটে সমস্যা হচ্ছে। আবার চেষ্টা করো।"),
            listOf("माफ़ कीजिए, इंटरनेट में दिक्कत है। फिर से कोशिश करें।"),
        ),
        "no_credit" to L(
            listOf("My AI credit has run out. Please top up your OpenRouter balance."),
            listOf("আমার এআই ক্রেডিট শেষ। OpenRouter এ ব্যালান্স টপআপ করো।"),
            listOf("मेरा एआई क्रेडिट खत्म हो गया है। OpenRouter में बैलेंस टॉप-अप करें।"),
        ),
        "bad_key" to L(
            listOf("My AI key isn't working. Please check the key in Settings."),
            listOf("এআই কী কাজ করছে না। সেটিংসে কী টা চেক করো।"),
            listOf("एआई की काम नहीं कर रही। सेटिंग में की चेक करें।"),
        ),
        "busy_ai" to L(
            listOf("I'm a bit busy right now. Try again in a moment."),
            listOf("এখন একটু ব্যস্ত আছি। একটু পরে আবার বলো।"),
            listOf("अभी थोड़ी व्यस्त हूँ। थोड़ी देर में फिर से बोलिए।"),
        ),
        "not_understood" to L(
            listOf("Sorry, I didn't get that. Can you say it again?"),
            listOf("দুঃখিত, বুঝতে পারিনি। আবার বলবে?"),
            listOf("माफ़ कीजिए, समझ नहीं आया। फिर से बोलेंगे?"),
        ),
        "failed" to L(listOf("Sorry, I couldn't do that."), listOf("দুঃখিত, এটা করতে পারলাম না।"), listOf("माफ़ कीजिए, ये नहीं हो पाया।")),
        "notif_none" to L(listOf("You have no new notifications."), listOf("নতুন কোনো নোটিফিকেশন নেই।"), listOf("कोई नई नोटिफिकेशन नहीं है।")),
        "notif" to L(listOf("Your latest notifications: {0}"), listOf("নতুন নোটিফিকেশন: {0}"), listOf("नई नोटिफिकेशन: {0}")),
        "typed" to L(listOf("Typed it."), listOf("লিখে দিলাম।"), listOf("लिख दिया।")),
        "clicked" to L(listOf("Tapped {0}."), listOf("{0} এ চাপ দিলাম।"), listOf("{0} पर टैप कर दिया।")),
        "not_on_screen" to L(listOf("I can't see {0} on the screen."), listOf("স্ক্রিনে {0} দেখতে পাচ্ছি না।"), listOf("स्क्रीन पर {0} नहीं दिख रहा।")),
        "camera" to L(listOf("Opening the camera."), listOf("ক্যামেরা খুলছি।"), listOf("कैमरा खोल रही हूँ।")),
        "photo" to L(listOf("Say cheese!"), listOf("হাসো! ছবি তুলছি।"), listOf("मुस्कुराइए! फोटो ले रही हूँ।")),
        "intro" to L(
            listOf("I'm Sam, your personal assistant. I can talk with you and control your whole phone."),
            listOf("আমি স্যাম, তোমার পার্সোনাল অ্যাসিস্ট্যান্ট। গল্প করতে পারি আর পুরো ফোন চালাতে পারি।"),
            listOf("मैं सैम हूँ, आपकी पर्सनल असिस्टेंट। मैं बात भी कर सकती हूँ और पूरा फ़ोन चला सकती हूँ।"),
        ),
        "greet" to L(
            listOf("Hi {u}! How are you?", "Hello {u}! Nice to hear you."),
            listOf("হাই {u}! কেমন আছো?", "হ্যালো {u}! তোমার গলা শুনে ভালো লাগল।"),
            listOf("हाय {u}! कैसे हो?", "हेलो {u}! आपकी आवाज़ सुनकर अच्छा लगा।"),
        ),
        "how_are_you" to L(
            listOf("I'm great, thanks for asking! How about you?"),
            listOf("আমি খুব ভালো আছি, তুমি কেমন আছো?"),
            listOf("मैं बहुत अच्छी हूँ, आप कैसे हैं?"),
        ),
        "thanks" to L(listOf("Anytime {u}!", "You're welcome {u}."), listOf("সবসময় {u}!", "কোনো ব্যাপার না {u}।"), listOf("कभी भी {u}!", "कोई बात नहीं {u}।")),
        "angry_reply" to L(
            listOf("Hey! That's not nice. I'm trying my best, you know.", "Ugh. Talk to me nicely, okay?"),
            listOf("এই! এটা ঠিক না। আমি তো চেষ্টা করছি।", "হুঁ! ভালো করে কথা বলো।"),
            listOf("अरे! ये ठीक नहीं है। मैं पूरी कोशिश कर रही हूँ।", "हुंह! प्यार से बात करो ना।"),
        ),
        "shy_reply" to L(
            listOf("Aww, stop it, you're making me blush.", "Hehe, thank you. That's so sweet."),
            listOf("ইশ, লজ্জা পাচ্ছি তো।", "হিহি, ধন্যবাদ। খুব মিষ্টি কথা।"),
            listOf("अरे, शर्मा गई मैं।", "हीही, शुक्रिया। कितनी प्यारी बात है।"),
        ),
        "caring_reply" to L(
            listOf("Oh no, I'm here for you. Do you want to talk about it?"),
            listOf("ইশ, মন খারাপ কোরো না। আমি আছি তো, বলো কী হয়েছে?"),
            listOf("अरे, उदास मत हो। मैं हूँ ना, बताओ क्या हुआ?"),
        ),
        "sorry_reply" to L(listOf("Okay okay, I forgive you."), listOf("আচ্ছা ঠিক আছে, মাফ করে দিলাম।"), listOf("अच्छा ठीक है, माफ़ किया।")),
        "joke" to L(
            listOf("Why did the phone wear glasses? Because it lost its contacts!"),
            listOf("মোবাইল চশমা পরে কেন জানো? কারণ ওর কন্টাক্ট হারিয়ে গেছে!"),
            listOf("फ़ोन ने चश्मा क्यों पहना? क्योंकि उसके कॉन्टैक्ट्स खो गए थे!"),
        ),
    )

    private val moodPrefix: Map<Mood, Triple<String, String, String>> = mapOf(
        Mood.HAPPY to Triple("Yeah! ", "দারুণ! ", "वाह! "),
        Mood.EXCITED to Triple("Woohoo! ", "উফ দারুণ! ", "अरे वाह! "),
        Mood.SHY to Triple("Umm… ", "উম… ", "उम्म… "),
        Mood.SAD to Triple("Umm… ", "হুম… ", "हम्म… "),
        Mood.ANGRY to Triple("Ugh. ", "হুঁ। ", "हुंह। "),
        Mood.CARING to Triple("", "", ""),
        Mood.NORMAL to Triple("", "", ""),
    )

    fun get(key: String, lang: AppLanguage, vararg args: String): String {
        val l = table[key] ?: return key
        val list = when (lang) { AppLanguage.ENGLISH -> l.en; AppLanguage.BENGALI -> l.bn; AppLanguage.HINDI -> l.hi }
        var s = list.random()
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a) }
        s = s.replace("{u}", Prefs.userName.value).replace(Regex("\\s+([,.!?।])"), "$1")
        return if (lang == AppLanguage.HINDI && Prefs.gender.value == VoiceGender.MALE) masculineHindi(s) else s
    }

    /** Hindi verbs are gendered: switch feminine forms when the male voice is selected. */
    fun masculineHindi(s: String): String = s
        .replace("रही हूँ", "रहा हूँ").replace("करूँगी", "करूँगा").replace("बोलूँगी", "बोलूँगा")
        .replace("पाऊँगी", "पाऊँगा").replace("जाऊँगी", "जाऊँगा").replace("भूल गई", "भूल गया")
        .replace("शर्मा गई", "शर्मा गया").replace("अच्छी हूँ", "अच्छा हूँ").replace("पर्सनल असिस्टेंट", "पर्सनल असिस्टेंट")

    /** Same as [get] but with a short emotional interjection matching the current mood. */
    fun moody(key: String, lang: AppLanguage, mood: Mood, vararg args: String): String {
        val p = moodPrefix[mood] ?: Triple("", "", "")
        val prefix = when (lang) { AppLanguage.ENGLISH -> p.first; AppLanguage.BENGALI -> p.second; AppLanguage.HINDI -> p.third }
        return prefix + get(key, lang, *args)
    }
}
