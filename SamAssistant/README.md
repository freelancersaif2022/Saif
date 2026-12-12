# SAM: your personal voice assistant for Android

Kotlin + Jetpack Compose. Say **"Hey Sam"** (or **হেই স্যাম** / **हे सैम**) and talk in **English, Bengali or Hindi**.

**APK:** `release/SAM-v1.0.apk` (Android 8.0+)

## First-time setup (2 minutes)
1. Install the APK (allow "Install unknown apps" for your file manager or browser).
2. Open SAM, go to **Setup**, tap **Grant all basic permissions**, then tap each remaining card:
   - **Accessibility control** (needed for full phone control). On Android 13+, if the toggle is greyed out, go to *App info › ⋮ › Allow restricted settings* and then enable it.
   - Device admin, Modify system settings, Do Not Disturb access, Notification access, Display over other apps, Unrestricted battery.
3. **Settings › AI brain**: paste your Anthropic API key so SAM can hold real, emotional conversations. Phone commands work without it.
4. Tap the **power** button on the Assistant tab. SAM goes to sleep and waits for "Hey Sam".
5. For the best voices, install Google *Speech Services* and download the Bengali and Hindi voices (Settings › Text-to-speech) plus the offline speech packs in the Google app.

## What it does
- **Wake word and sleep**: "Hey Sam" wakes it ("Yes Boss, I'm here"). After about 10 s of silence, or when you say "sleep" / "bye" / "ঘুমাও" / "सो जाओ", it goes back to sleep.
- **3 languages**: pick one in the app or say "speak Bengali". With auto-detect on, it answers in whichever language you spoke.
- **Girl or boy voice** (girl by default). Mood shapes the voice: happy, excited, shy, sad, angry, caring. The orb colour and the pitch, speed and pauses all change with mood.
- **Phone control**: open any app, install or uninstall from Play Store, YouTube search/play/next/pause, volume, silent/vibrate/general, brightness, flashlight, lock, screenshot, home/back/recents, Wi-Fi/Bluetooth, DND, rotation, calls (call, answer, end), SMS and WhatsApp messages, alarms and timers, time/date/battery, maps navigation, Google search, camera/selfie/photo, scroll, tap on-screen text, type text, read notifications.
- **Learns and remembers (stored on the phone)**: "remember that…", custom shortcuts ("When I say good night, turn off the flashlight"), and every phrase the AI works out is saved so it runs instantly and offline next time.

## Build
```
./gradlew assembleRelease     # -> app/build/outputs/apk/release/app-release.apk
./gradlew testReleaseUnitTest # wake-word + EN/BN/HI command parsing tests
```
