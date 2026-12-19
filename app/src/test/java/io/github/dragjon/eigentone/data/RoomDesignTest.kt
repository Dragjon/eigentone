package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Convolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.log10

class RoomDesignTest {
    /** Level in dB of [x] between two times, as a mean square. */
    private fun db(x: FloatArray, fromS: Double, toS: Double): Double {
        val a = (fromS * 48_000).toInt(); val b = (toS * 48_000).toInt().coerceAtMost(x.size)
        var s = 0.0
        for (i in a until b) s += x[i] * x[i]
        return 10 * log10(s / (b - a) + 1e-30)
    }

    @Test
    fun idRoundTrips() {
        val d = RoomDesign(12.5, 1.25, 0.3, 4.0, 50.0)
        assertEquals(d, RoomDesign.parse(d.id()))
        assertTrue(Studio.valid(d.id()))
        assertEquals(RoomDesign.MAX_SIZE, RoomDesign.parse("design:s=999")!!.sizeM, 0.0)
    }

    @Test
    fun diesAwayAtTheReverbTime() {
        val decay = 1.0
        val p = RoomDesign(sizeM = 15.0, decayS = decay, brightness = 0.5, distanceM = 4.0).render()
        val ll = p[Convolver.LL]!!
        // Measured on the tail, from 0.2 s to 0.6 s: lows dominate, so close to 60 dB a reverb time.
        val drop = db(ll, 0.2, 0.3) - db(ll, 0.5, 0.6)
        val perSecond = drop / 0.3
        assertTrue("drop $perSecond dB/s", perSecond in 40.0..90.0)
    }

    @Test
    fun theNearEarHearsItsSpeakerFirstAndLouder() {
        val p = RoomDesign(sizeM = 6.0, decayS = 0.4, distanceM = 2.0, spreadDeg = 60.0).render()
        val ll = p[Convolver.LL]!!; val lr = p[Convolver.LR]!!
        val firstLL = ll.indexOfFirst { abs(it) > 1e-4f }
        val firstLR = lr.indexOfFirst { abs(it) > 1e-4f }
        assertTrue("near $firstLL far $firstLR", firstLL < firstLR)
        assertTrue(ll.maxOf { abs(it) } > lr.maxOf { abs(it) })
    }

    @Test
    fun aLongerDecayMakesALongerResponse() {
        val short = ImpulseResponse.Paths(ImpulseResponse.levelled(ImpulseResponse.trimmed(RoomDesign(decayS = 0.3).render())))
        val long = ImpulseResponse.Paths(ImpulseResponse.levelled(ImpulseResponse.trimmed(RoomDesign(decayS = 2.0).render())))
        assertTrue(long.seconds > short.seconds * 2)
        assertTrue(long.seconds <= ImpulseResponse.MAX_S + 0.001)
    }
}
