package com.saif.sam.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Handler
import android.os.Looper
import android.os.Process
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Ultra-low-power human-voice detector used while SAM sleeps.
 *
 * Instead of streaming the mic to the speech recognizer non-stop (heavy on battery and data),
 * SAM listens locally to raw audio and only wakes the recognizer when it hears something that
 * looks like a human voice: energy clearly above the room's noise floor, sustained, and with a
 * speech-like zero-crossing rate (filters fans, clicks, hiss, rustle). Noise suppression on top.
 */
class VoiceGate(private val onVoice: () -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    private var thread: Thread? = null

    val isRunning get() = running

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val rate = 16000
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, 3200) * 2)
        }.getOrNull() ?: return false
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }
        val ns = runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true } else null }.getOrNull()
        val agc = runCatching { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(rec.audioSessionId)?.apply { enabled = false } else null }.getOrNull()
        runCatching { rec.startRecording() }.onFailure { rec.release(); ns?.release(); agc?.release(); return false }
        running = true
        thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val frame = ShortArray(320) // 20 ms
            var noiseFloor = 120.0
            var voiced = 0
            var warmup = 15 // learn the room for ~300 ms first
            try {
                while (running) {
                    val n = rec.read(frame, 0, frame.size)
                    if (n <= 0) { Thread.sleep(20); continue }
                    var sum = 0.0; var zc = 0
                    for (i in 0 until n) {
                        val s = frame[i].toDouble(); sum += s * s
                        if (i > 0 && (frame[i] >= 0) != (frame[i - 1] >= 0) && abs(frame[i] - frame[i - 1]) > 40) zc++
                    }
                    val rms = sqrt(sum / n)
                    val zcr = zc.toDouble() / n
                    if (warmup > 0) { noiseFloor = noiseFloor * 0.7 + rms * 0.3; warmup--; continue }
                    val speechLike = rms > maxOf(noiseFloor * 3.0, 260.0) && zcr in 0.015..0.32
                    if (speechLike) {
                        voiced++
                        if (voiced >= 5) { // ~100 ms of sustained voice
                            running = false
                            main.post(onVoice)
                            break
                        }
                    } else {
                        voiced = maxOf(0, voiced - 1)
                        // Adapt slowly to the room (only while quiet) so steady noise never triggers.
                        noiseFloor = if (rms < noiseFloor) noiseFloor * 0.9 + rms * 0.1 else noiseFloor * 0.995 + rms * 0.005
                        noiseFloor = noiseFloor.coerceIn(40.0, 4000.0)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { rec.stop() }; rec.release()
                runCatching { ns?.release() }; runCatching { agc?.release() }
            }
        }, "sam-voice-gate").apply { isDaemon = true; start() }
        return true
    }

    /** Stops listening and waits briefly so the microphone is free for the speech recognizer. */
    fun stop() {
        running = false
        val t = thread ?: return
        thread = null
        runCatching { t.join(300) }
    }
}
