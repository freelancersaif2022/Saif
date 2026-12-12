# SAM: your personal voice assistant for Android

Kotlin + Jetpack Compose. Say **"Hey Sam"** (or **হেই স্যাম** / **हे सैम**) and talk in **English, Bengali or Hindi**.

**APK:** `release/SAM-v2.3.apk` (Android 8.0+, installs over earlier versions)

## First-time setup (2 minutes)
1. Install the APK (allow "Install unknown apps" for your file manager or browser).
2. Open SAM, go to **Setup**, tap **Grant all basic permissions**, then tap each remaining card:
   - **Accessibility control** (needed for full phone control). On Android 13+, if the toggle is greyed out, go to *App info › ⋮ › Allow restricted settings* and then enable it.
   - Device admin, Modify system settings, Do Not Disturb access, Notification access, Display over other apps, Unrestricted battery.
3. **Settings › AI brain**: paste your Anthropic API key (SAM uses Claude Haiku 5.5, the fastest model). Phone commands work without it.
4. Tap the **power** button on the Assistant tab. SAM goes to sleep and waits for "Hey Sam".
5. For the best voices, install Google *Speech Services* and download the Bengali and Hindi voices (Settings › Text-to-speech) plus the offline speech packs in the Google app.

## New in 2.3
- Messaging apps by voice: open / message / call (voice or video) the 1st, 2nd, 3rd… chat or a named person in WhatsApp, Messenger, Telegram, Instagram, imo… in English, Bengali, Hindi, Hinglish and Banglish
- Exactly one girl and one boy voice per language, picked by measuring each voice's real pitch (fixes boy voice turning into a girl voice in Bengali)
- "Hey Sam" always heard while the screen is on; battery saver only when the screen is off
- Faster replies: shorter end-of-speech wait, AI connection pre-opened on wake, no-thinking fast routing on OpenRouter

## New in 2.2
- AI brain via OpenRouter (Claude Haiku 5.5): one prepaid key, no identity verification; balance check in Settings

## New in 2.1
- Battery saver listening: a tiny on-device voice detector wakes speech recognition only when a human voice is heard
- Full-screen dimmed overlay with just the orb and Listening / Speaking; tap anywhere to close; hides after 7 s of silence
- Clean home screen (orb + status only) and an icon-only sliding dock
- SAM stays focused on the open app: "search X" searches inside YouTube, Play Store, Spotify or any app's search box
- More accurate voice unlock: waits for the keypad to settle, ignores the clock/battery text, exact pattern grid, IME enter
- New green app icon and light launch screen; English replies use "Yeah"/"Umm" instead of "Hmm"
- Crash-proofing: background errors no longer close the app; the last error report appears in Settings (copy & share)

## New in 2.0
- Light mode by default with a dark mode option; green theme; floating pill navigation
- **Floating bubble** over every app: tap it and SAM pops up in the centre with the background dimmed
- **7-second rule**: after "Hey Sam", say your command; if you stay silent for 7 s SAM goes back to sleep
- **Voice unlock**: "unlock phone" / "ফোন আনলক করো" / "फ़ोन अनलॉक करो" types your saved PIN, pattern or password (encrypted with Android Keystore; optional secret word; never retries)
- Voice picker with preview for each language (choose the exact girl / boy voice)
- Louder, balanced speech (media stream + loudness boost + voice volume slider)
- Better listening: words biased toward your app names, instant wake, best-guess alternatives, any word order or Hinglish/Banglish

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
