package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FineVolumeTest {
    /** A typical phone: 15 steps, each a little over 3 dB apart near the top and wider lower down. */
    private val reported = mapOf(
        1 to -58.0, 2 to -52.0, 3 to -46.0, 4 to -41.0, 5 to -36.0, 6 to -32.0, 7 to -28.0, 8 to -24.5,
        9 to -21.0, 10 to -17.5, 11 to -14.0, 12 to -10.5, 13 to -7.0, 14 to -3.5, 15 to 0.0,
    )
    private val levels = FineVolume.levels(0, 15, 45.0) { reported[it] }

    @Test
    fun `every percent sits between two of Android's steps and rises evenly`() {
        var last = Double.NEGATIVE_INFINITY
        for (p in 1..100) {
            val s = FineVolume.settingFor(p, 0, 15, levels)
            assertTrue("trim at $p% was ${s.trimDb}", s.trimDb <= 0.0)
            val level = levels[s.index] + s.trimDb
            assertTrue("level fell at $p%", level >= last - 1e-6)
            last = level
            // Never more than one step's worth turned down by Eigentone.
            assertTrue(-s.trimDb <= levels[s.index] - levels[s.index - 1] + 1e-6)
        }
    }

    @Test
    fun `Android's own steps need nothing from Eigentone`() {
        for (index in 1..15) {
            val p = index * 100 / 15
            if (p * 15 % 100 != 0) continue
            assertEquals(FineVolume.Setting(index, 0.0), FineVolume.settingFor(p, 0, 15, levels))
        }
        assertEquals(FineVolume.Setting(15, 0.0), FineVolume.settingFor(100, 0, 15, levels))
        assertEquals(FineVolume.Setting(0, 0.0), FineVolume.settingFor(0, 0, 15, levels))
    }

    @Test
    fun `a setting reads back as the percent it was made from`() {
        for (p in 0..100) {
            val s = FineVolume.settingFor(p, 0, 15, levels)
            assertEquals(p, FineVolume.percentOf(s.index, s.trimDb, 0, 15, levels))
        }
    }

    @Test
    fun `headphones that report 0 dB at every step fall back to even steps`() {
        val flat = FineVolume.levels(0, 15, 45.0) { 0.0 }
        assertEquals(0.0, flat[15], 1e-9)
        assertEquals(-3.0, flat[14], 1e-9)
        val s = FineVolume.settingFor(95, 0, 15, flat)
        assertEquals(15, s.index)
        assertTrue(s.trimDb < 0.0)
    }
}
