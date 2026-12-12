package com.saif.sam

import com.saif.sam.brain.Action.Type
import com.saif.sam.brain.CommandParser
import com.saif.sam.brain.WakeWord
import com.saif.sam.core.Translit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainTest {

    private fun t(text: String) = CommandParser.parse(text)?.type

    @Test fun wakeWord() {
        assertEquals("", WakeWord.detect("Hey Sam"))
        assertEquals("open youtube", WakeWord.detect("hey sam open youtube"))
        assertEquals("", WakeWord.detect("hey some"))
        assertEquals("", WakeWord.detect("হেই স্যাম"))
        assertEquals("", WakeWord.detect("হে স্যাম"))
        assertEquals("ইউটিউব খোলো", WakeWord.detect("হেই স্যাম ইউটিউব খোলো"))
        assertEquals("", WakeWord.detect("हे सैम"))
        assertEquals("टॉर्च जलाओ", WakeWord.detect("हे सैम टॉर्च जलाओ"))
        assertNotNull(WakeWord.detect("Sam, what time is it"))
        assertNull(WakeWord.detect("the weather is nice today"))
        assertNull(WakeWord.detect("I like samosa"))
        assertNull(WakeWord.detect("this is the same thing"))
    }

    @Test fun appMatching() {
        assertTrue(Translit.similarity("ইউটিউব", "YouTube") > 0.72)
        assertTrue(Translit.similarity("यूट्यूब", "YouTube") > 0.72)
        assertTrue(Translit.similarity("whatsapp", "WhatsApp") > 0.9)
        assertTrue(Translit.similarity("फेसबुक", "Facebook") > 0.72)
        assertTrue(Translit.similarity("ক্যামেরা", "Camera") > 0.72)
        assertTrue(Translit.similarity("youtube", "Calculator") < 0.6)
    }

    @Test fun english() {
        assertEquals(Type.OPEN_APP, t("open whatsapp"))
        assertEquals(Type.YOUTUBE_PLAY, t("play arijit singh songs on youtube"))
        assertEquals(Type.YOUTUBE_PLAY, t("play lofi music"))
        assertEquals(Type.OPEN_APP, t("open youtube"))
        assertEquals(Type.MEDIA_NEXT, t("next video"))
        assertEquals(Type.FLASH_ON, t("turn on the flashlight"))
        assertEquals(Type.FLASH_OFF, t("turn off torch"))
        assertEquals(Type.VOLUME_UP, t("volume up"))
        assertEquals(Type.VOLUME_DOWN, t("decrease the volume"))
        assertEquals(Type.VOLUME_SET, t("set volume to 50"))
        assertEquals(Type.BRIGHTNESS_SET, t("brightness 40 percent"))
        assertEquals(Type.BRIGHTNESS_UP, t("increase brightness"))
        assertEquals(Type.RINGER_SILENT, t("put my phone on silent"))
        assertEquals(Type.RINGER_VIBRATE, t("vibrate mode"))
        assertEquals(Type.RINGER_NORMAL, t("general mode"))
        assertEquals(Type.LOCK, t("lock the phone"))
        assertEquals(Type.SCREENSHOT, t("take a screenshot"))
        assertEquals(Type.INSTALL_APP, t("install telegram from play store"))
        assertEquals(Type.UNINSTALL_APP, t("uninstall tiktok"))
        assertEquals(Type.CALL, t("call mom"))
        assertEquals(Type.SMS, t("send a message to rahul saying I am late"))
        assertEquals(Type.ALARM, t("set an alarm for 6:30 am"))
        assertEquals(Type.TIMER, t("set a timer for 5 minutes"))
        assertEquals(Type.TIME, t("what time is it"))
        assertEquals(Type.BATTERY, t("how much battery is left"))
        assertEquals(Type.SLEEP, t("go to sleep"))
        assertEquals(Type.REMEMBER, t("remember that my car is on level 2"))
        assertEquals(Type.SET_LANGUAGE, t("speak bengali"))
        assertEquals(Type.VOICE_MALE, t("use male voice"))
        assertEquals(Type.WIFI_ON, t("turn on wifi"))
        assertEquals(Type.BLUETOOTH_OFF, t("turn off bluetooth"))
        assertEquals(Type.NAVIGATE, t("navigate to dhaka airport"))
        assertEquals(Type.SCROLL_DOWN, t("scroll down"))
        assertEquals(Type.HOME, t("go home"))
        assertNull(t("tell me about black holes"))
    }

    @Test fun bengali() {
        assertEquals(Type.OPEN_APP, t("হোয়াটসঅ্যাপ খোলো"))
        assertEquals(Type.YOUTUBE_PLAY, t("ইউটিউবে রবীন্দ্র সংগীত চালাও"))
        assertEquals(Type.FLASH_ON, t("টর্চ জ্বালাও"))
        assertEquals(Type.FLASH_OFF, t("টর্চ বন্ধ করো"))
        assertEquals(Type.VOLUME_UP, t("ভলিউম বাড়াও"))
        assertEquals(Type.VOLUME_DOWN, t("আওয়াজ কমাও"))
        assertEquals(Type.RINGER_SILENT, t("ফোন সাইলেন্ট করো"))
        assertEquals(Type.BRIGHTNESS_DOWN, t("ব্রাইটনেস কমাও"))
        assertEquals(Type.TIME, t("কটা বাজে"))
        assertEquals(Type.LOCK, t("ফোন লক করো"))
        assertEquals(Type.MEDIA_NEXT, t("পরের ভিডিও"))
        assertEquals(Type.SLEEP, t("ঘুমাও"))
        assertEquals(Type.INSTALL_APP, t("টেলিগ্রাম ইনস্টল করো"))
        assertEquals(Type.SET_LANGUAGE, t("বাংলায় কথা বলো"))
    }

    @Test fun hindi() {
        assertEquals(Type.OPEN_APP, t("इंस्टाग्राम खोलो"))
        assertEquals(Type.YOUTUBE_PLAY, t("यूट्यूब पर अरिजीत सिंह के गाने चलाओ"))
        assertEquals(Type.FLASH_ON, t("टॉर्च जलाओ"))
        assertEquals(Type.FLASH_OFF, t("टॉर्च बंद करो"))
        assertEquals(Type.VOLUME_UP, t("आवाज़ बढ़ाओ"))
        assertEquals(Type.VOLUME_DOWN, t("वॉल्यूम कम करो"))
        assertEquals(Type.RINGER_VIBRATE, t("फ़ोन वाइब्रेट पर करो"))
        assertEquals(Type.TIME, t("कितने बजे हैं"))
        assertEquals(Type.MEDIA_NEXT, t("अगला वीडियो"))
        assertEquals(Type.CALL, t("पापा को कॉल करो"))
        assertEquals(Type.SLEEP, t("सो जाओ"))
        assertEquals(Type.SET_LANGUAGE, t("हिंदी में बात करो"))
    }

    @Test fun entities() {
        assertEquals("whatsapp", CommandParser.parse("open whatsapp")?.arg)
        assertEquals("arijit singh songs", CommandParser.parse("play arijit singh songs on youtube")?.arg)
        assertEquals("রবীন্দ্র সংগীত", CommandParser.parse("ইউটিউবে রবীন্দ্র সংগীত চালাও")?.arg)
        assertEquals("पापा", CommandParser.parse("पापा को कॉल करो")?.arg)
        assertEquals("06:30", CommandParser.parse("set an alarm for 6:30 am")?.arg)
        assertEquals(300, CommandParser.parse("set a timer for 5 minutes")?.num)
        assertEquals("telegram", CommandParser.parse("install telegram from play store")?.arg)
    }

    @Test fun freedomAndUnlock() {
        // any word order
        assertEquals(Type.FLASH_ON, t("flashlight on"))
        assertEquals(Type.FLASH_ON, t("on the flashlight"))
        assertEquals(Type.FLASH_ON, t("on flashlight"))
        assertEquals(Type.FLASH_ON, t("torch jalao"))
        assertEquals(Type.FLASH_OFF, t("torch band karo"))
        assertEquals(Type.FLASH_OFF, t("flashlight off koro"))
        assertEquals(Type.VOLUME_UP, t("volume barao"))
        assertEquals(Type.VOLUME_DOWN, t("awaz kam karo"))
        assertEquals(Type.OPEN_APP, t("youtube kholo"))
        assertEquals(Type.OPEN_APP, t("open play store"))
        assertEquals("play store", CommandParser.parse("open play store")?.arg)
        assertEquals(Type.OPEN_APP, t("please open the play store for me"))
        assertEquals(Type.BRIGHTNESS_UP, t("make the screen brighter brightness up"))
        // unlock in 3 languages, never confused with lock
        assertEquals(Type.UNLOCK, t("unlock phone"))
        assertEquals(Type.UNLOCK, t("unlock my phone mango"))
        assertEquals(Type.UNLOCK, t("ফোন আনলক করো"))
        assertEquals(Type.UNLOCK, t("লক খোলো"))
        assertEquals(Type.UNLOCK, t("फ़ोन अनलॉक करो"))
        assertEquals(Type.UNLOCK, t("लॉक खोलो"))
        assertEquals(Type.UNLOCK, t("phone lock kholo"))
        assertEquals(Type.LOCK, t("lock phone"))
        assertEquals(Type.LOCK, t("ফোন লক করো"))
    }
}
