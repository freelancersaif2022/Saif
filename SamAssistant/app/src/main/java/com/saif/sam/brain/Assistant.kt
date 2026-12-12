package com.saif.sam.brain

import android.content.Context
import com.saif.sam.brain.Action.Type
import com.saif.sam.control.DeviceController
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Mood
import com.saif.sam.core.MoodEngine
import com.saif.sam.core.Phrases
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.core.VoiceGender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The orchestrator: understands what you said, updates SAM's mood, runs phone actions,
 * learns new phrases, and produces the spoken answer in the right language.
 */
class Assistant(private val ctx: Context) {

    data class Response(
        val text: String,
        val lang: AppLanguage,
        val mood: Mood,
        val sleepAfter: Boolean = false,
        val silent: Boolean = false,
        val acted: Boolean = false, // a phone action ran (panel steps aside so you can see the result)
    )

    private val device = DeviceController(ctx)

    /** Language SAM should answer in: the script you spoke in, else your selected language. */
    private fun replyLanguage(text: String): AppLanguage {
        val selected = Prefs.language.value
        if (!Prefs.autoLanguage.value) return selected
        return when (AppLanguage.detect(text)) {
            AppLanguage.BENGALI -> AppLanguage.BENGALI
            AppLanguage.HINDI -> AppLanguage.HINDI
            else -> selected
        }
    }

    /** Of the recognizer's alternatives, prefer one SAM understands as a command or has learned. */
    fun pickBest(alternatives: List<String>): String {
        for (alt in alternatives.take(5)) {
            if (CommandParser.parse(alt) != null || MemoryStore.alias(alt) != null || MemoryStore.learnedAction(alt) != null) return alt
        }
        return alternatives.first()
    }

    suspend fun handle(rawText: String): Response {
        val text = rawText.trim()
        val lang = replyLanguage(text)
        val mood = MoodEngine.react(text, SamState.mood.value)
        MoodEngine.set(mood)

        // 1) Teaching a custom shortcut
        parseTeach(text)?.let { (trigger, command) ->
            MemoryStore.addAlias(trigger, command)
            return finish(text, Response(Phrases.moody("taught", lang, Mood.HAPPY, trigger, command), lang, Mood.HAPPY))
        }

        // 2) Custom shortcut / learned phrase / built-in parser
        val aliasCommand = MemoryStore.alias(text)
        val action = aliasCommand?.let { CommandParser.parse(it) }
            ?: Action.fromJson(MemoryStore.learnedAction(text))
            ?: CommandParser.parse(text)

        if (action != null) return finish(text, run(action, text, lang, mood, learnedFrom = null))

        // 3) Conversation / complex requests -> AI brain
        if (!Prefs.hasBrainKey()) return finish(text, offlineChat(text, lang, mood))
        return try {
            val reply = withContext(Dispatchers.IO) {
                when (Prefs.provider.value) {
                    com.saif.sam.core.AiProvider.OPENROUTER -> OpenRouterBrain.respond(aliasCommand ?: text, lang, mood)
                    com.saif.sam.core.AiProvider.CLAUDE -> ClaudeBrain.respond(aliasCommand ?: text, lang, mood)
                }
            }
            MoodEngine.set(reply.mood)
            if (reply.action != null) {
                val r = run(reply.action, text, lang, reply.mood, learnedFrom = text)
                // Prefer Claude's own emotional sentence when it gave one, but keep failure messages.
                val say = if (reply.text.isNotBlank() && !r.text.contains("?") && r.mood == reply.mood) reply.text else r.text
                finish(text, r.copy(text = say))
            } else finish(text, Response(reply.text, lang, reply.mood))
        } catch (e: ClaudeBrain.NoKeyException) {
            finish(text, offlineChat(text, lang, mood))
        } catch (e: OpenRouterBrain.ApiException) {
            com.saif.sam.SamApp.instance.record(Thread.currentThread(), e)
            val key = when (e.code) { 401, 403 -> "bad_key"; 402 -> "no_credit"; 429, 502, 503 -> "busy_ai"; else -> "net_err" }
            finish(text, Response(Phrases.moody(key, lang, Mood.SAD), lang, Mood.SAD))
        } catch (e: Throwable) {
            finish(text, Response(Phrases.moody("net_err", lang, Mood.SAD), lang, Mood.SAD))
        }
    }

    private fun finish(userText: String, r: Response): Response {
        MemoryStore.addTurn("user", userText)
        if (r.text.isNotBlank()) MemoryStore.addTurn("assistant", r.text)
        return r
    }

    private suspend fun run(a: Action, text: String, lang: AppLanguage, mood: Mood, learnedFrom: String?): Response {
        when (a.type) {
            Type.SLEEP -> return Response(Phrases.moody("sleep", lang, mood), lang, mood, sleepAfter = true)
            Type.STOP -> return Response("", lang, mood, sleepAfter = true, silent = true)
            Type.REMEMBER -> { MemoryStore.addFact(a.arg); return Response(Phrases.moody("remembered", lang, mood), lang, mood) }
            Type.RECALL -> {
                val f = MemoryStore.facts()
                return Response(if (f.isEmpty()) Phrases.get("recall_none", lang) else Phrases.get("recall", lang, f.takeLast(8).joinToString(". ")), lang, mood)
            }
            Type.FORGET_ALL -> { MemoryStore.forgetAll(); return Response(Phrases.get("forgot", lang), lang, Mood.SAD) }
            Type.SET_LANGUAGE -> {
                val l = AppLanguage.fromCode(a.arg)
                Prefs.setLanguage(l)
                return Response(Phrases.moody("lang_set", l, Mood.HAPPY), l, Mood.HAPPY)
            }
            Type.VOICE_FEMALE -> { device.applyVoiceGender(VoiceGender.FEMALE); return Response(Phrases.get("voice_f", lang), lang, Mood.HAPPY) }
            Type.VOICE_MALE -> { device.applyVoiceGender(VoiceGender.MALE); return Response(Phrases.get("voice_m", lang), lang, Mood.HAPPY) }
            else -> Unit
        }
        SamState.actionStarted()
        val outcome = withContext(Dispatchers.Main) { device.execute(contextualize(a), lang, mood) }
        // Learning: remember how this phrase maps to an action so next time it's instant and offline.
        if (learnedFrom != null && outcome.success) MemoryStore.learn(learnedFrom, a.toJson())
        return Response(outcome.say, lang, if (outcome.success) mood else Mood.SAD, sleepAfter = outcome.sleepAfter, acted = outcome.success)
    }

    private val browsers = setOf("com.android.chrome", "com.opera.mini.native", "com.opera.browser", "org.mozilla.firefox",
        "com.microsoft.emmx", "com.brave.browser", "com.sec.android.app.sbrowser", "com.heytap.browser", "com.UCMobile.intl")

    private fun homePackage(): String = runCatching {
        ctx.packageManager.resolveActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0)
            ?.activityInfo?.packageName
    }.getOrNull() ?: ""

    /**
     * Keeps SAM focused on the app you're using: "search X" while YouTube is open searches YouTube,
     * in Play Store searches the store, in Spotify searches Spotify, in any other app uses its search box.
     */
    private fun contextualize(a: Action): Action {
        val fg = com.saif.sam.control.SamAccessibilityService.instance?.currentPackage?.takeIf { it.isNotBlank() }
            ?: com.saif.sam.control.DeviceController.lastOpened.takeIf { System.currentTimeMillis() - com.saif.sam.control.DeviceController.lastOpenedAt < 10 * 60_000 }
            ?: return a
        val explicitYt = a.arg2 == "yt"
        val search = a.type == Type.WEB_SEARCH || (a.type == Type.YOUTUBE_SEARCH && !explicitYt)
        val genericPlay = a.type == Type.YOUTUBE_PLAY && !explicitYt
        return when {
            fg == "com.google.android.youtube" && search -> Action(Type.YOUTUBE_SEARCH, a.arg, "yt")
            fg == "com.android.vending" && (search || a.type == Type.YOUTUBE_SEARCH) -> Action(Type.STORE_SEARCH, a.arg)
            fg == "com.spotify.music" && (search || genericPlay) -> Action(Type.IN_APP_SEARCH, a.arg, fg)
            fg == "com.google.android.apps.youtube.music" && (search || genericPlay) -> Action(Type.IN_APP_SEARCH, a.arg, fg)
            fg in browsers || fg == homePackage() || fg == ctx.packageName -> a
            search -> Action(Type.IN_APP_SEARCH, a.arg, fg)
            else -> a
        }
    }

    private fun offlineChat(text: String, lang: AppLanguage, mood: Mood): Response {
        val t = text.lowercase()
        fun has(vararg w: String) = w.any { t.contains(it) }
        val key = when {
            mood == Mood.ANGRY -> "angry_reply"
            mood == Mood.SHY -> "shy_reply"
            mood == Mood.CARING -> "caring_reply"
            has("sorry", "দুঃখিত", "সরি", "माफ", "सॉरी") -> "sorry_reply"
            has("how are you", "how r u", "কেমন আছ", "কেমন আছো", "कैसे हो", "कैसी हो", "कैसे हैं") -> "how_are_you"
            has("who are you", "your name", "তুমি কে", "তোমার নাম", "तुम कौन", "आप कौन", "तुम्हारा नाम", "आपका नाम") -> "intro"
            has("thank", "ধন্যবাদ", "থ্যাংক", "धन्यवाद", "शुक्रिया", "थैंक") -> "thanks"
            has("joke", "জোকস", "জোক", "হাসাও", "चुटकुला", "जोक") -> "joke"
            has("hello", "hi ", "hey", "হ্যালো", "হাই", "নমস্কার", "সালাম", "আসসালামু", "नमस्ते", "हेलो", "हाय") || t == "hi" -> "greet"
            else -> "no_brain"
        }
        return Response(Phrases.moody(key, lang, mood), lang, mood)
    }

    /** "When I say X, do Y" in English / Bengali / Hindi. */
    private fun parseTeach(text: String): Pair<String, String>? {
        val t = text.trim().trimEnd('.', '!', '।')
        val patterns = listOf(
            Regex("^(?:when|whenever|if) i say (.+?)(?:,| then)\\s*(?:you )?(?:should |please )?(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:when|whenever|if) i say [\"“]?(.+?)[\"”]? (?:you )?(?:should |please )?((?:open|turn|play|call|set|start|lock|take|send|go|switch|search|mute|show|read).+)$", RegexOption.IGNORE_CASE),
            Regex("^যখন (?:আমি )?(.+?) (?:বলব|বলবো|বলি)(?:,)? (?:তখন )?(.+)$"),
            Regex("^जब (?:भी )?(?:मैं )?(.+?) (?:बोलूँ|बोलूं|बोलू|कहूँ|कहूं|बोलूँगा|बोलूंगा|बोलूँगी|बोलूंगी)(?:,)? (?:तो |तब )?(.+)$"),
        )
        for (p in patterns) p.find(t)?.let { m ->
            val trigger = m.groupValues[1].trim().trim('"', '“', '”')
            val command = m.groupValues[2].trim()
            if (trigger.isNotBlank() && command.isNotBlank()) return trigger to command
        }
        return null
    }
}
