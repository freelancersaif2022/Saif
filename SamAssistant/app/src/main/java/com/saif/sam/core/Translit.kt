package com.saif.sam.core

import java.text.Normalizer

/**
 * Rough Bengali / Devanagari -> Latin transliteration plus a "consonant skeleton".
 * Lets "ইউটিউব খোলো", "यूट्यूब खोलो" and "youtube kholo" all match the app label "YouTube".
 */
object Translit {
    private val map: Map<Char, String> = buildMap {
        // ---- Devanagari ----
        val dev = mapOf(
            'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ii", 'उ' to "u", 'ऊ' to "uu", 'ऋ' to "ri",
            'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऍ' to "e",
            'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
            'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
            'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
            'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
            'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "bh", 'म' to "m",
            'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
            'ा' to "aa", 'ि' to "i", 'ी' to "ii", 'ु' to "u", 'ू' to "uu", 'ृ' to "ri",
            'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ॅ' to "e",
            'ं' to "n", 'ँ' to "n", 'ः' to "h", '्' to "", '़' to "",
            '०' to "0", '१' to "1", '२' to "2", '३' to "3", '४' to "4", '५' to "5", '६' to "6", '७' to "7", '८' to "8", '९' to "9",
        )
        // ---- Bengali ----
        val bn = mapOf(
            'অ' to "o", 'আ' to "a", 'ই' to "i", 'ঈ' to "i", 'উ' to "u", 'ঊ' to "u", 'ঋ' to "ri",
            'এ' to "e", 'ঐ' to "oi", 'ও' to "o", 'ঔ' to "ou",
            'ক' to "k", 'খ' to "kh", 'গ' to "g", 'ঘ' to "gh", 'ঙ' to "ng",
            'চ' to "ch", 'ছ' to "chh", 'জ' to "j", 'ঝ' to "jh", 'ঞ' to "n",
            'ট' to "t", 'ঠ' to "th", 'ড' to "d", 'ঢ' to "dh", 'ণ' to "n",
            'ত' to "t", 'থ' to "th", 'দ' to "d", 'ধ' to "dh", 'ন' to "n",
            'প' to "p", 'ফ' to "f", 'ব' to "b", 'ভ' to "bh", 'ম' to "m",
            'য' to "j", 'র' to "r", 'ল' to "l", 'শ' to "sh", 'ষ' to "sh", 'স' to "s", 'হ' to "h",
            'ৎ' to "t",
            'া' to "a", 'ি' to "i", 'ী' to "i", 'ু' to "u", 'ূ' to "u", 'ৃ' to "ri",
            'ে' to "e", 'ৈ' to "oi", 'ো' to "o", 'ৌ' to "ou",
            'ং' to "ng", 'ঁ' to "n", 'ঃ' to "h", '্' to "", '়' to "",
            '০' to "0", '১' to "1", '২' to "2", '৩' to "3", '৪' to "4", '৫' to "5", '৬' to "6", '৭' to "7", '৮' to "8", '৯' to "9",
        )
        putAll(dev); putAll(bn)
    }

    fun toLatin(input: String): String {
        val s = Normalizer.normalize(input, Normalizer.Form.NFC)
            .replace("\u09A1\u09BC", "r").replace("\u09DC", "r")
            .replace("\u09A2\u09BC", "rh").replace("\u09DD", "rh")
            .replace("\u09AF\u09BC", "y").replace("\u09DF", "y")
            .replace("\u0921\u093C", "r").replace("\u0922\u093C", "rh")
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            // Bengali "্য" (ya-phala) after a consonant: keep as 'y' so স্যাম -> "syam"
            if (c == '্' && i + 1 < s.length && s[i + 1] == 'য') { sb.append('y'); i += 2; continue }
            sb.append(map[c] ?: c.lowercaseChar().toString())
            i++
        }
        return sb.toString().lowercase()
    }

    /** Converts Bengali/Devanagari digits to ASCII so "৫০" / "५०" parse as 50. */
    fun asciiDigits(s: String): String = buildString {
        for (c in s) append(
            when (c.code) {
                in 0x09E6..0x09EF -> ('0' + (c.code - 0x09E6))
                in 0x0966..0x096F -> ('0' + (c.code - 0x0966))
                else -> c
            }
        )
    }

    /** Consonant skeleton used for fuzzy, script-independent matching. */
    fun skeleton(input: String): String {
        var s = toLatin(input)
        s = s.replace(Regex("c(?=[eiy])"), "s").replace("sh", "s").replace("ph", "f").replace("ck", "k").replace("q", "k")
            .replace("x", "ks").replace("v", "w").replace("z", "j").replace("c", "k")
        val sb = StringBuilder()
        for (ch in s) {
            if (!ch.isLetterOrDigit()) continue
            if (ch in "aeiouyhw") continue
            if (sb.isNotEmpty() && sb.last() == ch) continue
            sb.append(ch)
        }
        return sb.toString()
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** 0..1 similarity between a spoken name and a target label. */
    fun similarity(spoken: String, target: String): Double {
        val a = toLatin(spoken).filter { it.isLetterOrDigit() }
        val b = toLatin(target).filter { it.isLetterOrDigit() }
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val sa = skeleton(spoken); val sb = skeleton(target)
        var score = 0.0
        if (sa.isNotEmpty() && sa == sb) score = maxOf(score, 0.92)
        if (b.length >= 3 && (a.contains(b) || b.startsWith(a) && a.length >= 3)) score = maxOf(score, 0.85)
        val d = levenshtein(a, b)
        score = maxOf(score, 1.0 - d.toDouble() / maxOf(a.length, b.length))
        if (sa.length >= 2 && sb.length >= 2) {
            val ds = levenshtein(sa, sb)
            score = maxOf(score, (1.0 - ds.toDouble() / maxOf(sa.length, sb.length)) * 0.88)
        }
        return score
    }
}
