package io.github.dragjon.eigentone.data

import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Find my sound must send A and B to the engine as different sounds, or the test is pointless (tester report). */
class FinderComparisonTest {
    private fun sides(state: AppState, finder: SoundFinder): Pair<ProcessingTarget, ProcessingTarget> {
        val start = state.current
        fun heard(choice: Choice) = Processing.target(
            state.copy(current = SoundFinder.levelMatched(start, finder.preview(choice), start, state.autoHeadroom)),
            attenuationDb = 0.0,
        )
        return heard(Choice.A) to heard(Choice.B)
    }

    @Test
    fun `every question's two sides sound different`() {
        val state = AppState()
        val finder = SoundFinder(state.current.tone)
        var rounds = 0
        while (!finder.isDone) {
            val (a, b) = sides(state, finder)
            assertNotEquals("round ${finder.current?.trait} had the same sound on both sides", a, b)
            finder.choose(if (rounds % 2 == 0) Choice.B else Choice.A)
            rounds++
        }
    }

    @Test
    fun `an app preset layered over the sound is left out while comparing, as the engine does`() {
        val bassy = BuiltIns.all.first { it.id != AppState().current.id }
        val layered = AppState(stackAppPresets = true, stackMethod = StackMethod.LARGER, appLayerId = bassy.id)
        // What the engine plays while a comparison is open: the same state without the layer.
        val comparing = layered.copy(appLayerId = null)
        val finder = SoundFinder(comparing.current.tone)
        while (!finder.isDone) {
            val (a, b) = sides(comparing, finder)
            assertNotEquals(a, b)
            finder.choose(Choice.A)
        }
    }
}
