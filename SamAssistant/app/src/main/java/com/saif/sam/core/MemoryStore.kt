package com.saif.sam.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * SAM's local, on-device memory (a private JSON file inside app storage).
 *  - facts:   things you told SAM to remember
 *  - learned: phrases SAM worked out (via the AI brain) mapped to actions, so next time they run instantly & offline
 *  - aliases: custom voice shortcuts you taught ("when I say good night, turn off the flashlight")
 *  - usage:   how often you use each app / command (used to prefer the right app on fuzzy names)
 *  - history: recent conversation for natural follow-ups
 */
object MemoryStore {
    private lateinit var file: File
    private val lock = Any()
    private var root = JSONObject().put("facts", JSONArray()).put("history", JSONArray())
        .put("learned", JSONObject()).put("aliases", JSONObject()).put("usage", JSONObject())

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "sam_memory.json")
        root = runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
        for (k in listOf("facts", "history")) if (!root.has(k)) root.put(k, JSONArray())
        for (k in listOf("learned", "aliases", "usage")) if (!root.has(k)) root.put(k, JSONObject())
    }

    private fun save() {
        if (!::file.isInitialized) return
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(root.toString())
            tmp.renameTo(file)
        }
    }

    fun normalize(s: String): String =
        Translit.asciiDigits(s).lowercase().replace(Regex("[\\p{Punct}।॥]+"), " ").replace(Regex("\\s+"), " ").trim()

    // ---- facts ----
    fun addFact(fact: String) = synchronized(lock) {
        val arr = root.getJSONArray("facts")
        for (i in 0 until arr.length()) if (arr.getString(i).equals(fact, true)) return
        arr.put(fact)
        while (arr.length() > 200) arr.remove(0)
        save()
    }

    fun facts(): List<String> = synchronized(lock) {
        val arr = root.getJSONArray("facts"); List(arr.length()) { arr.getString(it) }
    }

    fun forgetAll() = synchronized(lock) {
        root.put("facts", JSONArray()); root.put("learned", JSONObject())
        root.put("aliases", JSONObject()); root.put("history", JSONArray())
        save()
    }

    // ---- learned phrase -> action ----
    fun learn(phrase: String, action: JSONObject) = synchronized(lock) {
        val key = normalize(phrase)
        if (key.length < 2) return
        val learned = root.getJSONObject("learned")
        learned.put(key, action)
        if (learned.length() > 500) learned.keys().asSequence().firstOrNull()?.let { learned.remove(it) }
        save()
    }

    /** Exact match first, then a close fuzzy match, so slight rewordings still hit what SAM learned. */
    fun learnedAction(phrase: String): JSONObject? = synchronized(lock) {
        val learned = root.getJSONObject("learned")
        val key = normalize(phrase)
        learned.optJSONObject(key)?.let { return it }
        if (key.length < 6) return null
        var best: String? = null; var bestScore = 0.0
        for (k in learned.keys()) {
            val d = Translit.levenshtein(key, k)
            val score = 1.0 - d.toDouble() / maxOf(key.length, k.length)
            if (score > bestScore) { bestScore = score; best = k }
        }
        return if (bestScore >= 0.88) best?.let { learned.optJSONObject(it) } else null
    }

    fun learnedCount(): Int = synchronized(lock) { root.getJSONObject("learned").length() }

    // ---- aliases (custom shortcuts) ----
    fun addAlias(trigger: String, command: String) = synchronized(lock) {
        root.getJSONObject("aliases").put(normalize(trigger), command); save()
    }

    fun alias(phrase: String): String? = synchronized(lock) {
        val a = root.getJSONObject("aliases")
        val key = normalize(phrase)
        if (a.has(key)) a.getString(key) else null
    }

    fun aliases(): Map<String, String> = synchronized(lock) {
        val a = root.getJSONObject("aliases")
        a.keys().asSequence().associateWith { a.getString(it) }
    }

    fun removeAlias(trigger: String) = synchronized(lock) { root.getJSONObject("aliases").remove(trigger); save() }

    // ---- usage stats ----
    fun bumpUsage(key: String) = synchronized(lock) {
        val u = root.getJSONObject("usage"); u.put(key, u.optInt(key, 0) + 1); save()
    }

    fun usage(key: String): Int = synchronized(lock) { root.getJSONObject("usage").optInt(key, 0) }

    // ---- conversation history ----
    fun addTurn(role: String, text: String) = synchronized(lock) {
        val h = root.getJSONArray("history")
        h.put(JSONObject().put("role", role).put("text", text))
        while (h.length() > 24) h.remove(0)
        save()
    }

    fun history(): List<Pair<String, String>> = synchronized(lock) {
        val h = root.getJSONArray("history")
        List(h.length()) { val o = h.getJSONObject(it); o.getString("role") to o.getString("text") }
    }
}
