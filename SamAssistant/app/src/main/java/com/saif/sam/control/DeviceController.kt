package com.saif.sam.control

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.saif.sam.brain.Action
import com.saif.sam.brain.Action.Type
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Mood
import com.saif.sam.core.Phrases
import com.saif.sam.core.Prefs
import com.saif.sam.core.VoiceGender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Executes [Action]s on the phone and returns what SAM should say about it. */
class DeviceController(private val ctx: Context) {

    data class Outcome(val say: String, val success: Boolean = true, val sleepAfter: Boolean = false)

    companion object {
        @Volatile var lastOpened: String = ""
        @Volatile var lastOpenedAt: Long = 0
    }

    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private var torchOn = false

    private fun a11y() = SamAccessibilityService.instance

    private fun launch(intent: Intent): Boolean = runCatching {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    }.getOrDefault(false)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    fun execute(a: Action, lang: AppLanguage, mood: Mood): Outcome {
        fun say(key: String, vararg args: String) = Phrases.moody(key, lang, mood, *args)
        MemoryStore.bumpUsage("cmd:${a.type.name}")
        return try {
            when (a.type) {
                Type.OPEN_APP -> openApp(a.arg, lang, mood)
                Type.CLOSE_APP -> { a11y()?.global(AccessibilityService.GLOBAL_ACTION_HOME) ?: launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); Outcome(say("done")) }
                Type.INSTALL_APP -> installApp(a.arg, lang, mood)
                Type.UNINSTALL_APP -> uninstallApp(a.arg, lang, mood)
                Type.YOUTUBE_PLAY -> youtube(a.arg, play = true, lang = lang, mood = mood)
                Type.YOUTUBE_SEARCH -> youtube(a.arg, play = false, lang = lang, mood = mood)
                Type.MEDIA_NEXT -> { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT); Outcome(say("next"), sleepAfter = true) }
                Type.MEDIA_PREV -> { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS); Outcome(say("prev"), sleepAfter = true) }
                Type.MEDIA_PAUSE -> { mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE); Outcome(say("paused")) }
                Type.MEDIA_PLAY -> { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY); Outcome(say("resumed"), sleepAfter = true) }
                Type.SWIPE_NEXT -> { val s = a11y() ?: return Outcome(say("need_access"), false); s.swipeUp(); Outcome(say("next"), sleepAfter = true) }

                Type.VOLUME_UP -> { repeat(2) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, if (it == 1) AudioManager.FLAG_SHOW_UI else 0) }; Outcome(say("vol_up")) }
                Type.VOLUME_DOWN -> { repeat(2) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, if (it == 1) AudioManager.FLAG_SHOW_UI else 0) }; Outcome(say("vol_down")) }
                Type.VOLUME_MAX -> { setVolume(100); Outcome(say("vol_max")) }
                Type.VOLUME_MUTE -> { setVolume(0); Outcome(say("vol_mute")) }
                Type.VOLUME_SET -> { setVolume(a.num.coerceIn(0, 100)); Outcome(say("vol_set", a.num.coerceIn(0, 100).toString())) }

                Type.RINGER_SILENT -> ringer(AudioManager.RINGER_MODE_SILENT, "silent", lang, mood)
                Type.RINGER_VIBRATE -> ringer(AudioManager.RINGER_MODE_VIBRATE, "vibrate", lang, mood)
                Type.RINGER_NORMAL -> ringer(AudioManager.RINGER_MODE_NORMAL, "general", lang, mood)
                Type.DND_ON, Type.DND_OFF -> {
                    if (!nm.isNotificationPolicyAccessGranted) { launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return Outcome(say("need_dnd"), false) }
                    nm.setInterruptionFilter(if (a.type == Type.DND_ON) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
                    Outcome(say("done"))
                }

                Type.BRIGHTNESS_UP -> brightness(delta = +25, lang = lang, mood = mood)
                Type.BRIGHTNESS_DOWN -> brightness(delta = -25, lang = lang, mood = mood)
                Type.BRIGHTNESS_SET -> brightness(set = a.num.coerceIn(0, 100), lang = lang, mood = mood)
                Type.BRIGHTNESS_AUTO -> {
                    if (!Settings.System.canWrite(ctx)) return needWrite(lang, mood)
                    Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC)
                    Outcome(say("bright_auto"))
                }
                Type.ROTATE_ON, Type.ROTATE_OFF -> {
                    if (!Settings.System.canWrite(ctx)) return needWrite(lang, mood)
                    Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (a.type == Type.ROTATE_ON) 1 else 0)
                    Outcome(say("done"))
                }

                Type.FLASH_ON -> torch(true, lang, mood)
                Type.FLASH_OFF -> torch(false, lang, mood)

                Type.LOCK -> lock(lang, mood)
                Type.UNLOCK -> unlock(a.arg, lang, mood)
                Type.SCREENSHOT -> {
                    val s = a11y() ?: return Outcome(say("need_access"), false)
                    // Wait a moment so SAM's own speech bubble / panel isn't in the shot.
                    main.postDelayed({ s.global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) }, 900)
                    Outcome(say("screenshot"))
                }
                Type.HOME -> globalOrNeed(AccessibilityService.GLOBAL_ACTION_HOME, lang, mood)
                Type.BACK -> globalOrNeed(AccessibilityService.GLOBAL_ACTION_BACK, lang, mood)
                Type.RECENTS -> globalOrNeed(AccessibilityService.GLOBAL_ACTION_RECENTS, lang, mood)
                Type.NOTIFICATIONS -> globalOrNeed(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, lang, mood)
                Type.QUICK_SETTINGS -> globalOrNeed(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, lang, mood)
                Type.POWER_MENU -> globalOrNeed(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, lang, mood)
                Type.READ_NOTIFICATIONS -> readNotifications(lang, mood)

                Type.WIFI_ON, Type.WIFI_OFF -> wifi(a.type == Type.WIFI_ON, lang, mood)
                Type.BLUETOOTH_ON, Type.BLUETOOTH_OFF -> bluetooth(a.type == Type.BLUETOOTH_ON, lang, mood)
                Type.MOBILE_DATA -> { launch(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) || launch(Intent(Settings.ACTION_WIRELESS_SETTINGS)); Outcome(say("settings_open", "mobile data")) }
                Type.AIRPLANE -> { launch(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); a11y()?.setSwitch(listOf("airplane", "flight", "aeroplane"), !airplaneOn()); Outcome(say("settings_open", "airplane")) }
                Type.LOCATION -> { launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); Outcome(say("settings_open", "location")) }
                Type.HOTSPOT -> { launch(Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings")) || launch(Intent(Settings.ACTION_WIRELESS_SETTINGS)); Outcome(say("settings_open", "hotspot")) }
                Type.SETTINGS -> settingsPage(a.arg, lang, mood)

                Type.CALL -> call(a.arg, lang, mood)
                Type.ANSWER_CALL -> answerCall(lang, mood)
                Type.END_CALL -> endCall(lang, mood)
                Type.SMS -> sms(a.arg, a.arg2, lang, mood)
                Type.WHATSAPP -> whatsapp(a.arg, a.arg2, lang, mood)
                Type.CHAT_OPEN -> chat(a, SamAccessibilityService.ChatMode.OPEN, lang, mood)
                Type.CHAT_SEND -> chat(a, SamAccessibilityService.ChatMode.SEND, lang, mood)
                Type.CHAT_CALL -> chat(a, if (a.arg2.contains("video", true)) SamAccessibilityService.ChatMode.VIDEO else SamAccessibilityService.ChatMode.CALL, lang, mood)

                Type.ALARM -> alarm(a.arg, lang, mood)
                Type.TIMER -> timer(a.num, lang, mood)
                Type.TIME -> {
                    val pattern = if (lang == AppLanguage.ENGLISH) "h:mm a" else "h:mm"
                    Outcome(say("time", SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())))
                }
                Type.DATE -> Outcome(say("date", SimpleDateFormat("EEEE, d MMMM yyyy", lang.ttsLocale).format(Date())))
                Type.BATTERY -> {
                    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    val charging = bm.isCharging
                    Outcome(say("battery", pct.toString(), if (charging) Phrases.get("charging", lang) else ""))
                }

                Type.WEB_SEARCH -> {
                    val ok = launch(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, a.arg)) ||
                        launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(a.arg))))
                    Outcome(say("searching", a.arg), ok)
                }
                Type.STORE_SEARCH -> {
                    val ok = launch(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(a.arg) + "&c=apps")).setPackage("com.android.vending"))
                    Outcome(say("searching", a.arg), ok)
                }
                Type.IN_APP_SEARCH -> inAppSearch(a.arg, a.arg2, lang, mood)
                Type.NAVIGATE -> {
                    val ok = launch(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(a.arg)))) ||
                        launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(a.arg))))
                    Outcome(say("navigating", a.arg), ok, sleepAfter = true)
                }
                Type.OPEN_URL -> {
                    val url = if (a.arg.startsWith("http")) a.arg else "https://${a.arg}"
                    Outcome(say("opening", a.arg), launch(Intent(Intent.ACTION_VIEW, Uri.parse(url))))
                }
                Type.CAMERA -> { launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); Outcome(say("camera"), sleepAfter = true) }
                Type.SELFIE -> {
                    launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                        .putExtra("android.intent.extras.CAMERA_FACING", 1)
                        .putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                        .putExtra("android.intent.extra.USE_FRONT_CAMERA", true))
                    Outcome(say("camera"), sleepAfter = true)
                }
                Type.TAKE_PHOTO -> {
                    launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                    a11y()?.cameraShutter()
                    Outcome(say("photo"), sleepAfter = true)
                }

                Type.SCROLL_DOWN -> { val s = a11y() ?: return Outcome(say("need_access"), false); s.scroll(true); Outcome(say("done")) }
                Type.SCROLL_UP -> { val s = a11y() ?: return Outcome(say("need_access"), false); s.scroll(false); Outcome(say("done")) }
                Type.CLICK -> {
                    val s = a11y() ?: return Outcome(say("need_access"), false)
                    if (s.clickText(listOf(a.arg))) Outcome(say("clicked", a.arg)) else Outcome(say("not_on_screen", a.arg), false)
                }
                Type.TYPE -> {
                    val s = a11y() ?: return Outcome(say("need_access"), false)
                    if (s.typeText(a.arg)) Outcome(say("typed")) else Outcome(say("failed"), false)
                }

                // Handled by the Assistant itself (memory / persona); kept here for completeness.
                Type.REMEMBER, Type.RECALL, Type.FORGET_ALL, Type.SET_LANGUAGE, Type.VOICE_FEMALE,
                Type.VOICE_MALE, Type.SLEEP, Type.STOP -> Outcome(say("done"))
            }
        } catch (e: SecurityException) {
            Outcome(say("failed"), false)
        } catch (e: Exception) {
            Outcome(say("failed"), false)
        }
    }

    // ---------------- apps ----------------

    private fun inAppSearch(query: String, pkg: String, lang: AppLanguage, mood: Mood): Outcome {
        if (pkg == "com.spotify.music" && launch(Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + Uri.encode(query))).setPackage(pkg)))
            return Outcome(Phrases.moody("searching", lang, mood, query))
        val s = a11y()
        if (s != null && s.inAppSearch(query)) return Outcome(Phrases.moody("searching", lang, mood, query))
        // No search box found: fall back to Google.
        launch(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, query))
        return Outcome(Phrases.moody("searching", lang, mood, query))
    }

    private fun openApp(name: String, lang: AppLanguage, mood: Mood): Outcome {
        val app = AppFinder.find(ctx, name)
            ?: return Outcome(Phrases.moody("app_not_found", lang, mood, name), false)
        val intent = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
            ?: return Outcome(Phrases.moody("failed", lang, mood), false)
        launch(intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        lastOpened = app.pkg; lastOpenedAt = System.currentTimeMillis()
        MemoryStore.bumpUsage("app:${app.pkg}")
        return Outcome(Phrases.moody("opening", lang, mood, app.label), sleepAfter = false)
    }

    private fun installApp(name: String, lang: AppLanguage, mood: Mood): Outcome {
        val pkg = AppFinder.storePackageFor(name)
        val ok = if (pkg != null) {
            launch(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).setPackage("com.android.vending"))
        } else {
            launch(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(AppFinder.englishNameFor(name)) + "&c=apps")).setPackage("com.android.vending"))
        }
        if (!ok) return Outcome(Phrases.moody("failed", lang, mood), false)
        val s = a11y()
        if (s != null) {
            if (pkg == null) {
                // From search results: open the first result, then press Install.
                s.addTask(SamAccessibilityService.Task("store_first", setOf("com.android.vending"), 12_000) { root ->
                    val install = findByText(root, listOf("install", "ইনস্টল করুন", "इंस्टॉल करें"), exact = true)
                    if (install != null) { clickNode(install); true } else false
                })
            } else s.autoInstall()
            AppFinder.invalidate()
        }
        return Outcome(Phrases.moody("installing", lang, mood, AppFinder.englishNameFor(name)))
    }

    private fun uninstallApp(name: String, lang: AppLanguage, mood: Mood): Outcome {
        val app = AppFinder.find(ctx, name) ?: return Outcome(Phrases.moody("app_not_found", lang, mood, name), false)
        launch(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")))
        a11y()?.confirmDialog()
        AppFinder.invalidate()
        return Outcome(Phrases.moody("uninstalling", lang, mood, app.label))
    }

    private fun youtube(query: String, play: Boolean, lang: AppLanguage, mood: Mood): Outcome {
        val yt = "com.google.android.youtube"
        val installed = AppFinder.isInstalled(ctx, yt)
        val ok = if (installed) {
            launch(Intent(Intent.ACTION_SEARCH).setPackage(yt).putExtra("query", query)) ||
                launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))).setPackage(yt))
        } else launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com/results?search_query=" + Uri.encode(query))))
        if (!ok) return Outcome(Phrases.moody("failed", lang, mood), false)
        if (play && installed) a11y()?.youtubePlayFirst()
        lastOpened = yt; lastOpenedAt = System.currentTimeMillis()
        MemoryStore.bumpUsage("app:$yt")
        return Outcome(Phrases.moody(if (play) "yt_play" else "yt_search", lang, mood, query), sleepAfter = play)
    }

    private fun mediaKey(code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    // ---------------- sound & display ----------------

    private fun setVolume(pct: Int) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * pct / 100f).toInt(), AudioManager.FLAG_SHOW_UI)
    }

    private fun ringer(mode: Int, key: String, lang: AppLanguage, mood: Mood): Outcome {
        if (!nm.isNotificationPolicyAccessGranted && mode != AudioManager.RINGER_MODE_NORMAL) {
            launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return Outcome(Phrases.moody("need_dnd", lang, mood), false)
        }
        return try {
            if (mode == AudioManager.RINGER_MODE_NORMAL && nm.isNotificationPolicyAccessGranted &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }
            audio.ringerMode = mode
            Outcome(Phrases.moody(key, lang, mood))
        } catch (e: SecurityException) {
            launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            Outcome(Phrases.moody("need_dnd", lang, mood), false)
        }
    }

    private fun needWrite(lang: AppLanguage, mood: Mood): Outcome {
        launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        return Outcome(Phrases.moody("need_write", lang, mood), false)
    }

    private fun brightness(delta: Int = 0, set: Int? = null, lang: AppLanguage, mood: Mood): Outcome {
        if (!Settings.System.canWrite(ctx)) return needWrite(lang, mood)
        val cr = ctx.contentResolver
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        val cur = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128) * 100 / 255
        val target = (set ?: (cur + delta)).coerceIn(2, 100)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (target * 255 / 100).coerceIn(3, 255))
        return Outcome(
            when {
                set != null -> Phrases.moody("bright_set", lang, mood, target.toString())
                delta > 0 -> Phrases.moody("bright_up", lang, mood)
                else -> Phrases.moody("bright_down", lang, mood)
            }
        )
    }

    private fun torch(on: Boolean, lang: AppLanguage, mood: Mood): Outcome {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: return Outcome(Phrases.moody("failed", lang, mood), false)
        cm.setTorchMode(id, on)
        torchOn = on
        return Outcome(Phrases.moody(if (on) "torch_on" else "torch_off", lang, mood))
    }

    private fun lock(lang: AppLanguage, mood: Mood): Outcome {
        if (SamDeviceAdmin.isActive(ctx)) {
            main.postDelayed({ (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).lockNow() }, 1200)
            return Outcome(Phrases.moody("locked", lang, mood), sleepAfter = true)
        }
        val s = a11y()
        if (s != null && SamAccessibilityService.supportsLockAndScreenshot) {
            main.postDelayed({ s.global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) }, 1200)
            return Outcome(Phrases.moody("locked", lang, mood), sleepAfter = true)
        }
        return Outcome(Phrases.moody("need_access", lang, mood), false)
    }

    @Suppress("DEPRECATION")
    private fun unlock(sentence: String, lang: AppLanguage, mood: Mood): Outcome {
        val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        if (!km.isKeyguardLocked) return Outcome(Phrases.moody("already_unlocked", lang, mood))
        val secret = Prefs.unlockSecret.value
        if (secret.isNotBlank() && !sentence.lowercase().contains(secret.lowercase())) return Outcome(Phrases.moody("unlock_secret", lang, mood), false)
        val type = Prefs.unlockType.value
        if (km.isDeviceSecure && !Prefs.unlockConfigured.value) return Outcome(Phrases.moody("unlock_setup", lang, mood), false)
        val s = a11y() ?: return Outcome(Phrases.moody("need_access", lang, mood), false)
        runCatching {
            (ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP or android.os.PowerManager.ON_AFTER_RELEASE,
                "sam:unlock"
            ).acquire(8000)
        }
        launch(Intent(ctx, com.saif.sam.ui.UnlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
        val code = if (km.isDeviceSecure) Prefs.unlockCode() else ""
        main.postDelayed({ s.unlock(if (km.isDeviceSecure) type else com.saif.sam.core.UnlockType.SWIPE, code) }, 500)
        return Outcome(Phrases.moody("unlocking", lang, mood))
    }

    private fun globalOrNeed(action: Int, lang: AppLanguage, mood: Mood): Outcome {
        val s = a11y() ?: return Outcome(Phrases.moody("need_access", lang, mood), false)
        return if (s.global(action)) Outcome(Phrases.moody("done", lang, mood)) else Outcome(Phrases.moody("failed", lang, mood), false)
    }

    private fun readNotifications(lang: AppLanguage, mood: Mood): Outcome {
        if (!SamNotificationListener.isEnabled(ctx)) {
            launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            return Outcome(Phrases.moody("need_access", lang, mood), false)
        }
        val items = SamNotificationListener.recent.take(5)
        if (items.isEmpty()) return Outcome(Phrases.moody("notif_none", lang, mood))
        val text = items.joinToString(". ") { "${it.app}: ${it.title} ${it.text}".trim() }
        return Outcome(Phrases.moody("notif", lang, mood, text))
    }

    private fun airplaneOn() = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    @Suppress("DEPRECATION")
    private fun wifi(on: Boolean, lang: AppLanguage, mood: Mood): Outcome {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            wm.isWifiEnabled = on
            return Outcome(Phrases.moody("done", lang, mood))
        }
        if (wm.isWifiEnabled == on) return Outcome(Phrases.moody("done", lang, mood))
        launch(Intent(Settings.Panel.ACTION_WIFI))
        a11y()?.setSwitch(listOf("wi-fi", "wifi", "ওয়াই", "वाई"), on)
        return Outcome(Phrases.moody("settings_open", lang, mood, "Wi-Fi"))
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun bluetooth(on: Boolean, lang: AppLanguage, mood: Mood): Outcome {
        val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
            ?: return Outcome(Phrases.moody("failed", lang, mood), false)
        val canDirect = Build.VERSION.SDK_INT < 33 && (Build.VERSION.SDK_INT < 31 || granted(Manifest.permission.BLUETOOTH_CONNECT))
        if (canDirect) {
            if (on) adapter.enable() else adapter.disable()
            return Outcome(Phrases.moody("done", lang, mood))
        }
        if (adapter.isEnabled == on) return Outcome(Phrases.moody("done", lang, mood))
        launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        a11y()?.setSwitch(listOf("bluetooth", "ব্লুটুথ", "ब्लूटूथ", "use bluetooth"), on)
        return Outcome(Phrases.moody("settings_open", lang, mood, "Bluetooth"))
    }

    private fun settingsPage(page: String, lang: AppLanguage, mood: Mood): Outcome {
        val action = when (page) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        launch(Intent(action))
        return Outcome(Phrases.moody("settings_open", lang, mood, if (page == "main") "" else page))
    }

    // ---------------- phone & messages ----------------

    private fun call(who: String, lang: AppLanguage, mood: Mood): Outcome {
        val c = ContactFinder.find(ctx, who) ?: return Outcome(Phrases.moody("contact_nf", lang, mood, who), false)
        val uri = Uri.parse("tel:" + Uri.encode(c.number))
        val ok = if (granted(Manifest.permission.CALL_PHONE)) launch(Intent(Intent.ACTION_CALL, uri)) else launch(Intent(Intent.ACTION_DIAL, uri))
        return Outcome(Phrases.moody("calling", lang, mood, c.name), ok, sleepAfter = true)
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun answerCall(lang: AppLanguage, mood: Mood): Outcome {
        if (!granted(Manifest.permission.ANSWER_PHONE_CALLS)) return Outcome(Phrases.moody("failed", lang, mood), false)
        (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
        return Outcome(Phrases.moody("answer", lang, mood), sleepAfter = true)
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun endCall(lang: AppLanguage, mood: Mood): Outcome {
        if (!granted(Manifest.permission.ANSWER_PHONE_CALLS) || Build.VERSION.SDK_INT < 28) return Outcome(Phrases.moody("failed", lang, mood), false)
        (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).endCall()
        return Outcome(Phrases.moody("endcall", lang, mood))
    }

    @Suppress("DEPRECATION")
    private fun sms(who: String, text: String, lang: AppLanguage, mood: Mood): Outcome {
        val c = ContactFinder.find(ctx, who) ?: return Outcome(Phrases.moody("contact_nf", lang, mood, who), false)
        if (!granted(Manifest.permission.SEND_SMS)) {
            launch(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(c.number))).putExtra("sms_body", text))
            return Outcome(Phrases.moody("done", lang, mood))
        }
        val sm = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
        sm.sendMultipartTextMessage(c.number, null, sm.divideMessage(text), null, null)
        return Outcome(Phrases.moody("sms_sent", lang, mood, c.name))
    }

    private fun whatsapp(who: String, text: String, lang: AppLanguage, mood: Mood): Outcome {
        val c = ContactFinder.find(ctx, who) ?: return Outcome(Phrases.moody("contact_nf", lang, mood, who), false)
        val number = c.number.filter { it.isDigit() || it == '+' }.removePrefix("+")
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$number&text=" + Uri.encode(text))
        val pkg = if (AppFinder.isInstalled(ctx, "com.whatsapp")) "com.whatsapp" else "com.whatsapp.w4b"
        if (!launch(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))) return Outcome(Phrases.moody("failed", lang, mood), false)
        a11y()?.whatsappSend()
        return Outcome(Phrases.moody("wa_sent", lang, mood, c.name))
    }

    // ---------------- messaging app chats ----------------

    private fun chat(a: Action, mode: SamAccessibilityService.ChatMode, lang: AppLanguage, mood: Mood): Outcome {
        val app = AppFinder.find(ctx, a.arg.ifBlank { "WhatsApp" })
            ?: return Outcome(Phrases.moody("app_not_found", lang, mood, a.arg), false)
        val s = a11y() ?: return Outcome(Phrases.moody("need_access", lang, mood), false)
        val intent = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
            ?: return Outcome(Phrases.moody("failed", lang, mood), false)
        // Start from the app's home (chat list), not whatever screen was open last.
        launch(intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))
        lastOpened = app.pkg; lastOpenedAt = System.currentTimeMillis()
        MemoryStore.bumpUsage("app:${app.pkg}")
        s.chatFlow(app.pkg, if (a.num > 0) a.num else 1, a.arg3, a.arg2, mode)
        val who = a.arg3.ifBlank { chatLabel(a.num, lang) }
        val key = when (mode) {
            SamAccessibilityService.ChatMode.OPEN -> "chat_open"
            SamAccessibilityService.ChatMode.SEND -> "chat_send"
            else -> "chat_call"
        }
        return Outcome(Phrases.moody(key, lang, mood, who, app.label), sleepAfter = mode == SamAccessibilityService.ChatMode.CALL || mode == SamAccessibilityService.ChatMode.VIDEO)
    }

    private fun chatLabel(n: Int, lang: AppLanguage): String {
        val i = if (n > 0) n else 1
        return when (lang) {
            AppLanguage.ENGLISH -> listOf("first", "second", "third", "fourth", "fifth").getOrElse(i - 1) { "number $i" } + " chat"
            AppLanguage.BENGALI -> listOf("প্রথম", "দ্বিতীয়", "তৃতীয়", "চতুর্থ", "পঞ্চম").getOrElse(i - 1) { "$i নম্বর" } + " চ্যাট"
            AppLanguage.HINDI -> listOf("पहली", "दूसरी", "तीसरी", "चौथी", "पाँचवीं").getOrElse(i - 1) { "$i नंबर" } + " चैट"
        }
    }

    // ---------------- clock ----------------

    private fun alarm(hhmm: String, lang: AppLanguage, mood: Mood): Outcome {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return Outcome(Phrases.moody("failed", lang, mood), false)
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val ok = launch(Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "SAM").putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        val spoken = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date().apply { hours = h; minutes = m })
        return Outcome(Phrases.moody("alarm", lang, mood, spoken), ok)
    }

    private fun timer(seconds: Int, lang: AppLanguage, mood: Mood): Outcome {
        val s = seconds.coerceAtLeast(1)
        val ok = launch(Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, s).putExtra(AlarmClock.EXTRA_MESSAGE, "SAM").putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        val spoken = when {
            s % 3600 == 0 -> "${s / 3600} hour" + if (s / 3600 > 1) "s" else ""
            s % 60 == 0 -> "${s / 60} minute" + if (s / 60 > 1) "s" else ""
            else -> "$s seconds"
        }
        return Outcome(Phrases.moody("timer", lang, mood, spoken), ok)
    }

    fun applyVoiceGender(g: VoiceGender) = Prefs.setGender(g)
}
