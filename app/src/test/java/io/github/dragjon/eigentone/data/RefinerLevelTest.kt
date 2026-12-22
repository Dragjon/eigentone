package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Refine my sound plays both versions equally loud, so its result must not come out lower or higher as a whole (user report). */
class RefinerLevelTest {
    private fun loudness(p: Preset) = Processing.estimatedLoudnessDb(Processing.presetFilters(p), 0.0)

    @Test
    fun `a refined sound is as loud as the one it started from, with the same shape`() {
        // Lower mids cut by less than everything else, which was drawn as the same curve lower down.
        val change = listOf(-1.0, -1.0, -0.5, -0.5, -0.5, -0.5, -1.0, -1.0, -1.5, -1.5)
        val shaped = BuiltIns.flat.copy(tone = Tone(graphicDb = List(31) { (it % 7) - 3.0 }, graphicBands = 31, bassDb = 4.0))
        for (start in listOf(BuiltIns.flat, shaped)) {
            val level = Refiner.levelled(start, change)
            assertEquals(loudness(start), loudness(start.copy(tone = Refiner.apply(start.tone, level))), 0.1)
            for (i in change.indices) assertEquals(change[i] - change[0], level[i] - level[0], 0.101)
            assertTrue("lower mids are the boost: $level", level[3] > 0 && level[9] < 0)
        }
    }

    @Test
    fun `lower all over is no change`() {
        assertEquals(List(10) { 0.0 }, Refiner.levelled(BuiltIns.flat, List(10) { -2.0 }))
    }
}
