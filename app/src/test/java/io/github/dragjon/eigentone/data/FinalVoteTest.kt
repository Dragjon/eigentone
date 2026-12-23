package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.data.FinalVote.Vote
import io.github.dragjon.eigentone.data.FinalVote.Vote.ORIGINAL
import io.github.dragjon.eigentone.data.FinalVote.Vote.REFINED
import io.github.dragjon.eigentone.data.FinalVote.Vote.UNSURE
import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalVoteTest {
    private fun after(vararg votes: Vote) = FinalVote(votes.toList()).refinedWins

    @Test fun theRefinedSoundHasToBePickedMoreOften() {
        for (a in Vote.entries) for (b in Vote.entries) for (c in Vote.entries) {
            val all = listOf(a, b, c)
            val wins = all.count { it == REFINED } > all.count { it == ORIGINAL }
            assertEquals("$all", wins, FinalVote(all).refinedWins)
            // Ending early never gives another answer than going on would have.
            for (n in 0..2) FinalVote(all.take(n)).refinedWins?.let { assertEquals("$all after $n", wins, it) }
        }
    }

    @Test fun itEndsAsSoonAsItsSettled() {
        assertNull(after())
        assertNull(after(REFINED))
        assertNull(after(ORIGINAL))
        assertEquals(true, after(REFINED, REFINED))
        assertEquals(false, after(ORIGINAL, ORIGINAL))
        assertEquals(false, after(ORIGINAL, UNSURE))
        assertNull(after(REFINED, UNSURE))
        assertNull(FinalVote(listOf(REFINED, UNSURE)).undo().refinedWins)
    }

    /** Saved beside the old preset, the refined one has to be what loads when the headphones next connect. */
    @Test fun theRefinedPresetTakesTheOldOnesPlaceOnThisOutputOnly() {
        val quiet = Profiles.modeKey("bt:buds", ListeningMode.entries.last())
        val state = AppState(outputProfiles = mapOf("bt:buds" to "user:old", quiet to "user:old", "bt:buds2" to "user:old", "speaker" to "flat"))
        val moved = Profiles.moved(state, "bt:buds", "user:old", "user:new")
        assertEquals(mapOf("bt:buds" to "user:new", quiet to "user:new", "bt:buds2" to "user:old", "speaker" to "flat"), moved.outputProfiles)
        assertEquals(state, Profiles.moved(state, "bt:buds", "user:other", "user:new"))
    }

    /** Faders and tone are taste, so only a preset's own filters or imported curve count as a correction. */
    @Test fun onlyFiltersAndCurvesCountAsACorrection() {
        val plain = Preset("user:a", "A", 0.0, emptyList(), tone = Tone(bassDb = 4.0))
        assertEquals(false, plain.hasCorrection)
        assertEquals(true, plain.copy(tone = Tone(importedCurve = listOf(ShapePoint(100.0, 2.0)))).hasCorrection)
    }

    /** Pink noise has far more treble than music, so a treble boost was turned down by 1.9 dB where music gains 0.3. */
    @Test fun loudnessIsJudgedOnMusicNotPinkNoise() {
        fun adds(type: FilterType, hz: Double) = Processing.estimatedLoudnessDb(listOf(Filter(1, type, hz, 4.0, 0.5)), 0.0)
        val treble = adds(FilterType.HIGH_SHELF, 4000.0)
        val bass = adds(FilterType.LOW_SHELF, 150.0)
        assertTrue("treble $treble bass $bass", treble in 0.1..0.7 && bass in 0.9..2.4)
        assertEquals(0.0, Processing.musicDb(1000.0), 1e-9)
        assertEquals(-5.9, Processing.musicDb(4000.0), 0.3)
    }
}
