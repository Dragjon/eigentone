package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.data.TrueBalance.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrueBalanceTest {
    private val on = AppState(enabled = true, balances = mapOf("bt:earbuds" to 0.3))

    @Test
    fun wantedIsTheOutputsOwnAndNoneWhenTheSoundIsPlain() {
        assertEquals(0.3, TrueBalance.wanted(on, "bt:earbuds", suspended = false), 0.0)
        assertEquals(0.0, TrueBalance.wanted(on, "speaker", suspended = false), 0.0)
        assertEquals(0.0, TrueBalance.wanted(on.copy(bypass = true), "bt:earbuds", suspended = false), 0.0)
        assertEquals(0.0, TrueBalance.wanted(on.copy(enabled = false), "bt:earbuds", suspended = false), 0.0)
        assertEquals(0.0, TrueBalance.wanted(on, "bt:earbuds", suspended = true), 0.0)
    }

    @Test
    fun setsItWhenCentredAndFollowsChanges() {
        assertEquals(Step.WRITE, TrueBalance.step(want = 0.3, owned = false, current = 0.0, written = 0.0, changed = true))
        assertEquals(Step.WRITE, TrueBalance.step(want = -0.2, owned = true, current = 0.3, written = 0.3, changed = true))
        assertEquals(Step.NONE, TrueBalance.step(want = 0.3, owned = true, current = 0.3, written = 0.3, changed = true))
    }

    @Test
    fun handsItBackWhenNoLongerWanted() {
        assertEquals(Step.RELEASE, TrueBalance.step(want = 0.0, owned = true, current = 0.3, written = 0.3, changed = true))
        assertTrue(TrueBalance.leftOn(want = 0.0, owned = true, current = 0.3))
        assertFalse(TrueBalance.leftOn(want = 0.0, owned = false, current = 0.3))
    }

    @Test
    fun leavesABalanceChosenInAndroidAlone() {
        // Set in Android's settings before: not taken over.
        assertEquals(Step.NONE, TrueBalance.step(want = 0.3, owned = false, current = -0.4, written = 0.0, changed = true))
        assertEquals(Step.NONE, TrueBalance.step(want = 0.0, owned = false, current = -0.4, written = 0.0, changed = true))
        // Changed there after Eigentone set it: Eigentone lets go.
        assertEquals(Step.FORGET, TrueBalance.step(want = 0.3, owned = true, current = -0.4, written = 0.3, changed = false))
        // Centred there while wanted: stays centred until Eigentone's balance changes.
        assertEquals(Step.NONE, TrueBalance.step(want = 0.3, owned = false, current = 0.0, written = 0.0, changed = false))
    }

    @Test
    fun activeOnlyWhileAndroidHasEigentonesBalance() {
        assertTrue(TrueBalance.active(want = 0.3, owned = true, current = 0.3))
        assertFalse(TrueBalance.active(want = 0.3, owned = true, current = 0.0))
        assertFalse(TrueBalance.active(want = 0.3, owned = false, current = 0.3))
    }
}
