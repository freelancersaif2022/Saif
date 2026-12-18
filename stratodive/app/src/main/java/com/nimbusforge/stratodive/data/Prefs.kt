package com.nimbusforge.stratodive.data

import android.content.Context
import android.content.SharedPreferences

/** Small persistent store for progress and audio settings. */
class Prefs(private val sp: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("stratodive", Context.MODE_PRIVATE))

    var unlocked: Int
        get() = sp.getInt("unlocked", 1)
        set(v) = sp.edit().putInt("unlocked", v).apply()

    var soundOn: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) = sp.edit().putBoolean("sound", v).apply()

    var musicOn: Boolean
        get() = sp.getBoolean("music", true)
        set(v) = sp.edit().putBoolean("music", v).apply()

    fun stars(level: Int): Int = sp.getInt("stars_$level", 0)
    fun best(level: Int): Int = sp.getInt("best_$level", 0)

    fun saveResult(level: Int, stars: Int, score: Int) {
        val e = sp.edit()
        if (stars > stars(level)) e.putInt("stars_$level", stars)
        if (score > best(level)) e.putInt("best_$level", score)
        if (level + 1 > unlocked && level < 10) e.putInt("unlocked", level + 1)
        e.apply()
    }

    fun totalStars(): Int = (1..10).sumOf { stars(it) }
}
