package com.saif.sam.brain

import org.json.JSONObject

/** Everything SAM can do on the phone. Serializable so learned phrases can be stored in memory. */
data class Action(val type: Type, val arg: String = "", val arg2: String = "", val num: Int = -1, val arg3: String = "") {

    enum class Type(val desc: String) {
        OPEN_APP("open an installed app; arg=app name"),
        CLOSE_APP("close the current app / go home"),
        INSTALL_APP("install an app from Play Store; arg=app name"),
        UNINSTALL_APP("uninstall an app; arg=app name"),
        YOUTUBE_PLAY("search YouTube and play the first video; arg=query"),
        YOUTUBE_SEARCH("search YouTube; arg=query"),
        MEDIA_NEXT("next video/song"),
        MEDIA_PREV("previous video/song"),
        MEDIA_PAUSE("pause media"),
        MEDIA_PLAY("resume media"),
        SWIPE_NEXT("swipe up to next reel/short"),
        VOLUME_UP("volume up"), VOLUME_DOWN("volume down"), VOLUME_MAX("volume max"),
        VOLUME_MUTE("mute"), VOLUME_SET("set volume; num=0..100"),
        RINGER_SILENT("silent mode"), RINGER_VIBRATE("vibrate mode"), RINGER_NORMAL("general/normal ring mode"),
        BRIGHTNESS_UP("brightness up"), BRIGHTNESS_DOWN("brightness down"),
        BRIGHTNESS_SET("set brightness; num=0..100"), BRIGHTNESS_AUTO("auto brightness"),
        FLASH_ON("flashlight on"), FLASH_OFF("flashlight off"),
        LOCK("lock the phone screen"), UNLOCK("unlock the phone with the saved PIN/pattern/password; arg=the user's full sentence"), SCREENSHOT("take a screenshot"),
        HOME("go to home screen"), BACK("go back"), RECENTS("show recent apps"),
        NOTIFICATIONS("open notification shade"), QUICK_SETTINGS("open quick settings"), POWER_MENU("show power menu"),
        READ_NOTIFICATIONS("read out the latest notifications"),
        WIFI_ON("turn wifi on"), WIFI_OFF("turn wifi off"),
        BLUETOOTH_ON("turn bluetooth on"), BLUETOOTH_OFF("turn bluetooth off"),
        MOBILE_DATA("open mobile data settings"), AIRPLANE("open airplane mode settings"),
        LOCATION("open location settings"), HOTSPOT("open hotspot settings"),
        DND_ON("do not disturb on"), DND_OFF("do not disturb off"),
        ROTATE_ON("auto rotate on"), ROTATE_OFF("auto rotate off"),
        CALL("phone call; arg=contact name or number"),
        ANSWER_CALL("answer ringing call"), END_CALL("end/reject call"),
        SMS("send SMS; arg=contact, arg2=message"),
        WHATSAPP("send WhatsApp message to a phone contact; arg=contact, arg2=message"),
        CHAT_OPEN("open a chat in a messaging app (WhatsApp, Messenger, Telegram, Instagram...); arg=app name, num=chat position from the top (1=first) or -1, arg3=person name if named instead of a position"),
        CHAT_SEND("send a message in a messaging app; arg=app name, num=chat position (1=first) or -1, arg3=person name if named, arg2=the message text"),
        CHAT_CALL("voice or video call from a messaging app chat; arg=app name, num=chat position (1=first) or -1, arg3=person name if named, arg2=\"video\" for video call else empty"),
        ALARM("set alarm; arg=HH:MM 24h"),
        TIMER("start timer; num=seconds"),
        TIME("tell current time"), DATE("tell today's date"), BATTERY("tell battery level"),
        WEB_SEARCH("search for something (SAM searches inside the app that's open: YouTube, Play Store, Spotify, any app; else Google); arg=query"),
        STORE_SEARCH("search the Play Store; arg=query"),
        IN_APP_SEARCH("search inside the currently open app; arg=query"),
        NAVIGATE("navigate with maps; arg=place"),
        OPEN_URL("open a website; arg=url"),
        CAMERA("open camera"), TAKE_PHOTO("take a photo"), SELFIE("open front camera"),
        SCROLL_DOWN("scroll down"), SCROLL_UP("scroll up"),
        CLICK("tap on-screen item; arg=visible text"),
        TYPE("type text into the focused field; arg=text"),
        REMEMBER("remember a fact; arg=fact"),
        RECALL("say what you remember"),
        FORGET_ALL("clear memory"),
        SET_LANGUAGE("change language; arg=en|bn|hi"),
        VOICE_FEMALE("switch to female voice"), VOICE_MALE("switch to male voice"),
        SLEEP("stop listening and sleep until Hey Sam"),
        STOP("stop talking"),
        SETTINGS("open a system settings page; arg=wifi|bluetooth|display|sound|battery|apps|storage|main"),
    }

    fun toJson(): JSONObject = JSONObject().put("type", type.name).put("arg", arg).put("arg2", arg2).put("num", num).put("arg3", arg3)

    companion object {
        fun fromJson(o: JSONObject?): Action? {
            if (o == null) return null
            val t = runCatching { Type.valueOf(o.optString("type").uppercase()) }.getOrNull() ?: return null
            return Action(t, o.optString("arg"), o.optString("arg2"), o.optInt("num", -1), o.optString("arg3"))
        }

        fun catalog(): String = Type.entries.joinToString("\n") { "- ${it.name}: ${it.desc}" }
    }
}
