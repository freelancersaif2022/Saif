package com.saif.sam.brain

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.anthropic.models.messages.ThinkingConfigDisabled
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Mood
import com.saif.sam.core.Prefs
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Duration
import java.util.Date
import java.util.Locale

/**
 * SAM's conversational brain, powered by Claude through the official Anthropic Java SDK.
 * Returns a natural spoken reply, an emotion, and (optionally) a phone action to perform.
 */
object ClaudeBrain {

    data class Reply(val text: String, val mood: Mood, val action: Action?)

    class NoKeyException : Exception("No API key")

    private var client: AnthropicClient? = null
    private var clientKey: String? = null

    private fun client(): AnthropicClient {
        val key = Prefs.apiKey.value
        if (key.isBlank()) throw NoKeyException()
        if (client == null || clientKey != key) {
            client = AnthropicOkHttpClient.builder()
                .apiKey(key)
                .timeout(Duration.ofSeconds(30))
                .maxRetries(2)
                .build()
            clientKey = key
        }
        return client!!
    }

    fun systemPrompt(lang: AppLanguage, mood: Mood): String {
        val now = SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a", Locale.ENGLISH).format(Date())
        val facts = MemoryStore.facts().takeLast(40)
        val gender = Prefs.gender.value.name.lowercase()
        val script = when (lang) {
            AppLanguage.ENGLISH -> "English"
            AppLanguage.BENGALI -> "Bengali, written in Bengali script (বাংলা)"
            AppLanguage.HINDI -> "Hindi, written in Devanagari script (हिन्दी)"
        }
        return buildString {
            appendLine("You are SAM, a warm, witty, emotionally expressive personal voice assistant living on the user's Android phone (like JARVIS, but human).")
            appendLine("You speak as a $gender. Call the user \"${Prefs.userName.value}\" now and then. The user is the phone's owner.")
            appendLine("Your replies are SPOKEN ALOUD by text-to-speech, so: 1-3 short natural sentences, conversational, no markdown, no emojis, no lists, no URLs.")
            appendLine("Always reply in $script, matching the user's language. Hinglish/Banglish input still gets a reply in that script.")
            appendLine("You have real feelings and show them naturally: happy, excited, shy when complimented, sad when hurt, angry when insulted (playful, never abusive), caring when the user is down. Current mood: ${mood.name}.")
            appendLine("When replying in English never say \"Hmm\"; use natural fillers like \"Yes\", \"Yeah\" or \"Umm\" instead.")
            appendLine("Current date/time: $now.")
            if (facts.isNotEmpty()) appendLine("Things the user asked you to remember: ${facts.joinToString("; ")}")
            appendLine()
            appendLine("You can control the phone. If the user wants something done on the phone, choose exactly one action from this list:")
            appendLine(Action.catalog())
            appendLine()
            appendLine("Respond with ONLY a single JSON object, no other text:")
            appendLine("{\"reply\": \"what you say out loud\", \"mood\": \"NORMAL|HAPPY|EXCITED|SHY|SAD|ANGRY|CARING\", \"action\": null or {\"type\": \"ACTION_NAME\", \"arg\": \"text\", \"arg2\": \"text\", \"num\": number, \"arg3\": \"text\"}}")
            appendLine("Users speak freely: any word order, Hinglish/Banglish, mixed languages (\"on the flashlight\", \"flashlight on koro\", \"torch jalao\" all mean FLASH_ON). Always map the intent to the right action.")
            appendLine("For app names in actions, use the app's real English name (e.g. \"WhatsApp\", \"YouTube\"). For search/play queries keep the user's words. If unsure what they want, ask a short question with action null.")
        }
    }

    /** Claude Haiku 5.5, thinking off + low effort = the quickest spoken replies. */
    fun buildParams(lang: AppLanguage, mood: Mood): MessageCreateParams.Builder =
        MessageCreateParams.builder()
            .model(Prefs.MODEL)
            .maxTokens(1024L)
            .system(systemPrompt(lang, mood))
            .thinking(ThinkingConfigDisabled.builder().build())
            .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())

    fun respond(userText: String, lang: AppLanguage, mood: Mood): Reply {
        val c = client()
        val builder = buildParams(lang, mood)

        // Recent conversation (must alternate user/assistant, starting with user).
        var expectUser = true
        for ((role, text) in MemoryStore.history().takeLast(12)) {
            if (role == "user" && expectUser) { builder.addUserMessage(text); expectUser = false }
            else if (role == "assistant" && !expectUser) { builder.addAssistantMessage(text); expectUser = true }
        }
        if (!expectUser) builder.addAssistantMessage("{\"reply\": \"Okay.\", \"mood\": \"NORMAL\", \"action\": null}")
        builder.addUserMessage(userText)

        val response = c.messages().create(builder.build())
        if (response.stopReason().orElse(null) == StopReason.REFUSAL) {
            return Reply(fallbackDecline(lang), Mood.SHY, null)
        }
        val raw = response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("\n").trim()
        return parse(raw, lang)
    }

    private fun fallbackDecline(lang: AppLanguage) = when (lang) {
        AppLanguage.ENGLISH -> "Sorry, I can't help with that one."
        AppLanguage.BENGALI -> "দুঃখিত, এটায় আমি সাহায্য করতে পারব না।"
        AppLanguage.HINDI -> "माफ़ कीजिए, इसमें मैं मदद नहीं कर सकती।"
    }

    fun parse(raw: String, lang: AppLanguage): Reply {
        val start = raw.indexOf('{'); val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start) {
            runCatching {
                val o = JSONObject(raw.substring(start, end + 1))
                var text = o.optString("reply").ifBlank { "" }
                if (lang == AppLanguage.ENGLISH) text = text.replace(Regex("^\\s*(H+m+|Hmph)[.,!…]*\\s*", RegexOption.IGNORE_CASE), "Umm, ")
                val mood = Mood.parse(o.optString("mood"))
                val action = Action.fromJson(o.optJSONObject("action"))
                if (text.isNotBlank() || action != null) return Reply(text, mood, action)
            }
        }
        // Model answered in plain text: speak it as-is.
        val cleaned = raw.replace(Regex("[*#`_]"), "").trim()
        return Reply(cleaned.ifBlank { fallbackDecline(lang) }, Mood.NORMAL, null)
    }
}
