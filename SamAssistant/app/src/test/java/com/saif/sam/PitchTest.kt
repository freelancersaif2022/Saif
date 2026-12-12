package com.saif.sam

import com.saif.sam.voice.PitchMeter
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PitchTest {
    /** Voice-like signal: fundamental + harmonics. */
    private fun voice(f0: Double, rate: Int = 24000, secs: Double = 1.0) = FloatArray((rate * secs).toInt()) { i ->
        val t = i.toDouble() / rate
        (6000 * (sin(2 * PI * f0 * t) + 0.6 * sin(4 * PI * f0 * t) + 0.4 * sin(6 * PI * f0 * t) + 0.2 * sin(8 * PI * f0 * t))).toFloat()
    }

    @Test fun maleVoice() = assertEquals(110f, PitchMeter.median(voice(110.0), 24000), 6f)
    @Test fun femaleVoice() = assertEquals(220f, PitchMeter.median(voice(220.0), 24000), 10f)
    @Test fun highFemale() = assertEquals(260f, PitchMeter.median(voice(260.0), 24000), 12f)
}
