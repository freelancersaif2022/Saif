package com.saif.sam.voice

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** Estimates the median fundamental frequency (voice pitch) of a 16-bit PCM WAV file. */
object PitchMeter {
    fun medianPitch(file: File): Float {
        val bytes = file.readBytes()
        if (bytes.size < 64) return -1f
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var rate = 22050; var bits = 16; var dataStart = -1; var dataLen = 0
        var p = 12
        while (p + 8 <= bytes.size) {
            val id = String(bytes, p, 4, Charsets.US_ASCII)
            val len = bb.getInt(p + 4)
            if (id == "fmt ") { rate = bb.getInt(p + 12); bits = bb.getShort(p + 22).toInt() }
            if (id == "data") { dataStart = p + 8; dataLen = minOf(len.takeIf { it > 0 } ?: Int.MAX_VALUE, bytes.size - dataStart); break }
            p += 8 + len + (len and 1)
            if (len < 0) break
        }
        if (dataStart < 0 || bits != 16) return -1f
        val n = dataLen / 2
        val x = FloatArray(n) { bb.getShort(dataStart + it * 2).toFloat() }
        return median(x, rate)
    }

    fun median(x: FloatArray, rate: Int): Float {
        val frame = (rate * 0.04).toInt()        // 40 ms
        val hop = frame / 2
        val minLag = rate / 400; val maxLag = rate / 70  // 70..400 Hz
        val pitches = ArrayList<Float>()
        var i = 0
        while (i + frame + maxLag < x.size) {
            var energy = 0.0
            for (k in 0 until frame) energy += x[i + k] * x[i + k]
            if (sqrt(energy / frame) > 400) {
                val norms = DoubleArray(maxLag + 2)
                var best = 0.0
                for (lag in minLag..maxLag) {
                    var r = 0.0; var e2 = 0.0
                    for (k in 0 until frame) { r += x[i + k] * x[i + k + lag]; e2 += x[i + k + lag] * x[i + k + lag] }
                    norms[lag] = r / (sqrt(energy * e2) + 1e-9)
                    if (norms[lag] > best) best = norms[lag]
                }
                // Take the SHORTEST lag that peaks almost as high as the best one: avoids picking 1/2 or 1/3 of the real pitch.
                var bestLag = -1
                for (lag in minLag + 1..maxLag) {
                    if (norms[lag] >= best * 0.9 && norms[lag] >= norms[lag - 1] && norms[lag] >= norms[lag + 1]) { bestLag = lag; break }
                }
                if (bestLag > 0) best = norms[bestLag]
                if (best > 0.55 && bestLag > 0) pitches += rate.toFloat() / bestLag
            }
            i += hop
        }
        if (pitches.size < 3) return -1f
        pitches.sort()
        return pitches[pitches.size / 2]
    }
}
