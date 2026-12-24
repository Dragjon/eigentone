package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutputEstimateTest {
    private val bass = Preset("user:b", "B", filters = listOf(Filter(1, FilterType.LOW_SHELF, freq = 100.0, gainDb = 9.0)))
    private val free = AppState(enabled = true, autoHeadroom = false, limiter = false)

    /** Music falling away either side of [around]. */
    private fun music(around: Double) = FloatArray(OutputEstimate.BANDS) {
        val octaves = kotlin.math.abs(kotlin.math.ln(Eq.logFreq((it + 0.5) / OutputEstimate.BANDS) / around) / kotlin.math.ln(2.0))
        (0.9 - octaves * 0.12).coerceAtLeast(0.0).toFloat()
    }

    private fun level(state: AppState, peak: Float, spectrum: FloatArray?): OutputLevel {
        val (p, r) = OutputEstimate.from(state, 0.0, "speaker", false)!!.of(peak, peak - 12f, spectrum)
        return OutputLevel(p, r)
    }

    @Test fun aLoudSongOnFlatIsJustLoud() {
        val out = level(free, 0f, music(80.0))
        assertEquals(0f, out.peakDb, 0.01f)
        assertEquals(-12f, out.rmsDb, 0.01f)
        assertEquals(false, out.goesOver)
    }

    @Test fun aBoostWithNothingHoldingItGoesOverUntilThePreampMakesRoom() {
        assertEquals(true, level(free.copy(current = bass), -0.2f, music(60.0)).goesOver)
        assertEquals(false, level(free.copy(current = bass.copy(preampDb = -10.0)), -0.2f, music(60.0)).goesOver)
        assertEquals(false, level(free.copy(current = bass, autoHeadroom = true), 0f, music(60.0)).goesOver)
        assertEquals(false, level(free.copy(current = bass, limiter = true), 0f, music(60.0)).goesOver)
    }

    @Test fun aBoostWhereNothingPlaysDoesNotCount() {
        assertEquals(false, level(free.copy(current = bass), 0f, music(6000.0)).goesOver)
    }

    @Test fun thePreampMovesBothLevels() {
        val out = level(free.copy(current = BuiltIns.flat.copy(preampDb = -8.0)), -1f, null)
        assertEquals(-9f, out.peakDb, 0.05f)
        assertEquals(-21f, out.rmsDb, 0.05f)
    }

    @Test fun offOrBypassedTheMusicIsShownAsItIs() {
        assertNull(OutputEstimate.from(free.copy(enabled = false), 0.0, "speaker", false))
        assertNull(OutputEstimate.from(free.copy(bypass = true), 0.0, "speaker", false))
    }
}
