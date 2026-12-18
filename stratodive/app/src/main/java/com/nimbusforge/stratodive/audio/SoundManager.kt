package com.nimbusforge.stratodive.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.nimbusforge.stratodive.R

enum class Sfx { CLICK, STAR, RING, HIT, CHUTE, LAND, SHIELD, WIN, LOSE }

/** Sound effects through SoundPool, looping music and wind through MediaPlayer/SoundPool. No vibration anywhere. */
class SoundManager(private val context: Context) {
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attrs).build()
    private val ids = HashMap<Sfx, Int>()
    private var windId = 0
    private var windStream = 0
    private var music: MediaPlayer? = null

    var soundOn = true
        set(v) { field = v; if (!v) stopWind() }
    var musicOn = true
        set(v) { field = v; if (v) resumeMusic() else pauseMusic() }

    private var musicWanted = false

    init {
        ids[Sfx.CLICK] = pool.load(context, R.raw.sfx_click, 1)
        ids[Sfx.STAR] = pool.load(context, R.raw.sfx_star, 1)
        ids[Sfx.RING] = pool.load(context, R.raw.sfx_ring, 1)
        ids[Sfx.HIT] = pool.load(context, R.raw.sfx_hit, 1)
        ids[Sfx.CHUTE] = pool.load(context, R.raw.sfx_chute, 1)
        ids[Sfx.LAND] = pool.load(context, R.raw.sfx_land, 1)
        ids[Sfx.SHIELD] = pool.load(context, R.raw.sfx_shield, 1)
        ids[Sfx.WIN] = pool.load(context, R.raw.sfx_win, 1)
        ids[Sfx.LOSE] = pool.load(context, R.raw.sfx_lose, 1)
        windId = pool.load(context, R.raw.sfx_wind, 1)
    }

    fun play(s: Sfx, vol: Float = 1f) {
        if (!soundOn) return
        val id = ids[s] ?: return
        pool.play(id, vol, vol, 1, 0, 1f)
    }

    fun startWind(vol: Float = 0.35f) {
        if (!soundOn) return
        if (windStream != 0) { pool.setVolume(windStream, vol, vol); return }
        windStream = pool.play(windId, vol, vol, 0, -1, 1f)
    }

    fun windVolume(vol: Float) { if (windStream != 0) pool.setVolume(windStream, vol, vol) }

    fun stopWind() {
        if (windStream != 0) pool.stop(windStream)
        windStream = 0
    }

    fun startMusic() {
        musicWanted = true
        if (!musicOn) return
        try {
            if (music == null) {
                music = MediaPlayer.create(context, R.raw.music_theme)?.apply {
                    isLooping = true
                    setVolume(0.55f, 0.55f)
                }
            }
            music?.let { if (!it.isPlaying) it.start() }
        } catch (_: Exception) { }
    }

    private fun resumeMusic() { if (musicWanted) startMusic() }

    fun pauseMusic() {
        try { music?.let { if (it.isPlaying) it.pause() } } catch (_: Exception) { }
    }

    fun onPause() { pauseMusic(); stopWind() }
    fun onResume() { resumeMusic() }

    fun release() {
        stopWind()
        pool.release()
        music?.release()
        music = null
    }
}
