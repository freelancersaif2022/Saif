package com.saif.sam.brain

import com.saif.sam.core.AppLanguage
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Mood
import com.saif.sam.core.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * SAM's brain through OpenRouter (one prepaid key, no identity verification), running Claude Haiku 5.5.
 * Uses Android's built-in HTTPS + JSON, so it needs no extra libraries on the phone.
 */
object OpenRouterBrain {
    private const val BASE = "https://openrouter.ai/api/v1"
    const val DEFAULT_MODEL = "anthropic/claude-haiku-5.5"

    class ApiException(val code: Int, message: String) : Exception(message)

    @Volatile private var resolvedModel: String? = null
    /** Speed options (no thinking, fastest provider). Dropped automatically if OpenRouter ever rejects them. */
    @Volatile private var useSpeedOptions = true

    private fun open(path: String, method: String, key: String?): HttpURLConnection =
        (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 40_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (key != null) setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("X-Title", "SAM Assistant")
        }

    private fun readBody(c: HttpURLConnection): Pair<Int, String> {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else (c.errorStream ?: c.inputStream)
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return code to body
    }

    private fun errorMessage(body: String): String =
        runCatching { JSONObject(body).getJSONObject("error").optString("message") }.getOrNull()?.ifBlank { null } ?: body.take(300)

    /** Builds the chat request (OpenAI-compatible format used by OpenRouter). */
    fun buildRequest(model: String, userText: String, lang: AppLanguage, mood: Mood): JSONObject {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", ClaudeBrain.systemPrompt(lang, mood)))
        var expectUser = true
        for ((role, text) in MemoryStore.history().takeLast(12)) {
            if (role == "user" && expectUser) { messages.put(JSONObject().put("role", "user").put("content", text)); expectUser = false }
            else if (role == "assistant" && !expectUser) { messages.put(JSONObject().put("role", "assistant").put("content", text)); expectUser = true }
        }
        if (!expectUser) messages.put(JSONObject().put("role", "assistant").put("content", "{\"reply\": \"Okay.\", \"mood\": \"NORMAL\", \"action\": null}"))
        messages.put(JSONObject().put("role", "user").put("content", userText))
        val body = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("max_tokens", 500)
            .put("temperature", 0.8)
        if (useSpeedOptions) {
            body.put("reasoning", JSONObject().put("enabled", false))           // answer straight away, no thinking pause
            body.put("provider", JSONObject().put("sort", "latency"))           // route to the quickest server
        }
        return body
    }

    /** Finds OpenRouter's current Claude Haiku model id in case the default name ever changes. */
    private fun findHaikuModel(): String? = runCatching {
        val c = open("/models", "GET", null)
        val (code, body) = readBody(c)
        if (code !in 200..299) return null
        val data = JSONObject(body).getJSONArray("data")
        val ids = (0 until data.length()).map { data.getJSONObject(it).getString("id") }
            .filter { it.startsWith("anthropic/") && it.contains("haiku") && !it.contains(":") }
        // Highest version first, e.g. claude-haiku-5.5 > claude-haiku-4.5
        ids.maxByOrNull { id -> Regex("(\\d+)(?:[.-](\\d+))?").findAll(id).lastOrNull()?.let { m ->
            (m.groupValues[1].toIntOrNull() ?: 0) * 100 + (m.groupValues[2].toIntOrNull() ?: 0) } ?: 0 }
    }.getOrNull()

    fun respond(userText: String, lang: AppLanguage, mood: Mood): ClaudeBrain.Reply {
        val key = Prefs.openRouterKey.value
        if (key.isBlank()) throw ClaudeBrain.NoKeyException()
        var model = resolvedModel ?: DEFAULT_MODEL
        var attempt = 0
        while (true) {
            attempt++
            val c = open("/chat/completions", "POST", key)
            c.doOutput = true
            c.outputStream.use { it.write(buildRequest(model, userText, lang, mood).toString().toByteArray()) }
            val (code, body) = readBody(c) // connection is kept alive and reused for the next reply
            if (code in 200..299) {
                resolvedModel = model
                val root = JSONObject(body)
                val choice = root.optJSONArray("choices")?.optJSONObject(0)
                val content = choice?.optJSONObject("message")?.optString("content").orEmpty()
                if (content.isBlank() && root.has("error")) throw ApiException(500, errorMessage(body))
                return ClaudeBrain.parse(content, lang)
            }
            // Speed options not accepted: retry once without them.
            if (code == 400 && useSpeedOptions && (body.contains("reasoning", true) || body.contains("provider", true))) {
                useSpeedOptions = false; attempt = 0; continue
            }
            // Model name not recognised: look up OpenRouter's current Claude Haiku id once and retry.
            if ((code == 400 || code == 404) && attempt == 1) {
                val alt = findHaikuModel()
                if (alt != null && alt != model) { model = alt; continue }
            }
            throw ApiException(code, errorMessage(body))
        }
    }

    /** Opens the secure connection early (when you say "Hey Sam") so the reply comes back faster. */
    fun prewarm() {
        if (Prefs.openRouterKey.value.isBlank()) return
        Thread({ runCatching { readBody(open("/key", "GET", Prefs.openRouterKey.value)) } }, "sam-prewarm").apply { isDaemon = true; start() }
    }

    /** Remaining prepaid credit in US dollars, or null if it can't be read. */
    fun remainingCredit(): Double? = runCatching {
        val key = Prefs.openRouterKey.value
        if (key.isBlank()) return null
        val (code, body) = readBody(open("/credits", "GET", key))
        if (code !in 200..299) return null
        val d = JSONObject(body).getJSONObject("data")
        d.optDouble("total_credits", 0.0) - d.optDouble("total_usage", 0.0)
    }.getOrNull()
}
