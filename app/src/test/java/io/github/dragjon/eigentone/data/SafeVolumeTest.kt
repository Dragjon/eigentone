package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeVolumeTest {
    @Test
    fun `80 dBA is safe for 40 hours a week and every 3 dB halves it`() {
        assertEquals(40.0, SafeVolume.weeklyHours(80.0), 1e-9)
        assertEquals(20.0, SafeVolume.weeklyHours(83.0), 1e-9)
        assertEquals(12.6, SafeVolume.weeklyHours(85.0), 0.1)
    }

    @Test
    fun `the level follows the volume and what the sound adds or takes`() {
        assertEquals(100.0, SafeVolume.levelDb(100.0, 0.0, 0.0), 1e-9)
        assertEquals(80.0, SafeVolume.levelDb(100.0, 20.0, 0.0), 1e-9)
        assertEquals(85.0, SafeVolume.levelDb(100.0, 20.0, 5.0), 1e-9)
        assertEquals(75.0, SafeVolume.levelDb(100.0, 20.0, -5.0), 1e-9)
    }

    @Test
    fun `it warns from 85 dBA`() {
        assertEquals(SafeVolume.Zone.SAFE, SafeVolume.zone(79.9))
        assertEquals(SafeVolume.Zone.CAREFUL, SafeVolume.zone(84.9))
        assertEquals(SafeVolume.Zone.LOUD, SafeVolume.zone(85.0))
    }

    @Test
    fun `flat sound adds nothing`() {
        assertEquals(0.0, SafeVolume.soundDb(SafeVolume.bands()), 1e-9)
    }

    @Test
    fun `a boost at 3 kHz counts for far more than the same boost in deep bass`() {
        fun boost(hz: Double) = listOf(Filter(id = 1, type = FilterType.BELL, freq = hz, gainDb = 9.0, q = 1.0))
        val bass = SafeVolume.soundDb(SafeVolume.bands(boost(50.0)))
        val presence = SafeVolume.soundDb(SafeVolume.bands(boost(3000.0)))
        assertTrue("bass $bass, presence $presence", presence > bass + 1.5)
        assertTrue(bass < 0.5)
    }

    @Test
    fun `turning everything down lowers the level by the same`() {
        assertEquals(-6.0, SafeVolume.soundDb(SafeVolume.bands(emptyList(), -6.0)), 1e-6)
    }
}
