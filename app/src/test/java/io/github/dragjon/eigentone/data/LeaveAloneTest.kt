package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Filter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveAloneTest {
    private val listed = setOf("game")

    @Test fun onlyListedAppsAreLeftAlone() {
        assertEquals("game", LeaveAlone.next("game", null, listed).app)
        assertNull(LeaveAlone.next("music", null, listed).app)
        assertNull(LeaveAlone.next(null, null, listed).app)
    }

    @Test fun aPauseHoldsButAnotherAppBringsTheEqBackAtOnce() {
        assertEquals(LeaveAlone.Answer("game", holding = true), LeaveAlone.next(null, "game", listed))
        assertEquals(LeaveAlone.Answer(null), LeaveAlone.next("music", "game", listed))
        // Taken off the list while paused.
        assertEquals(LeaveAlone.Answer(null), LeaveAlone.next(null, "game", emptySet()))
    }

    /** Quiet listening, night mode, the limiter and headroom all go, not only the preset. */
    @Test fun nothingIsLeftOfTheSound() {
        val state = AppState(
            enabled = true, loudness = true, nightMode = 1.0, leveller = 1.0, matchBypass = true,
            current = Preset("user:a", "A", filters = listOf(Filter(id = 1, freq = 60.0, gainDb = 9.0))),
        )
        assertTrue(Processing.target(state, -20.0).effectEnabled)
        val target = Processing.target(LeaveAlone.heard(state, "game"), -20.0)
        assertFalse(target.effectEnabled)
        assertTrue(target.filters.isEmpty())
        assertEquals(0.0, target.inputDb, 1e-9)
        assertFalse(target.limiter)
        assertEquals(state, LeaveAlone.heard(state, null))
    }

    @Test fun theLayerFollowsTheAppPlaying() {
        val state = AppState(appProfiles = mapOf("game" to "user:g"), appLayerId = "user:g")
        val left = LeaveAlone.set(state, "game", true, playing = "game")
        assertEquals(listed, left.leaveAlone)
        assertNull(left.appLayerId)
        assertEquals(state, LeaveAlone.set(left, "game", false, playing = "game"))
        // Another app's layer isn't touched.
        assertEquals("user:g", LeaveAlone.set(state, "music", true, playing = "game").appLayerId)
    }

    @Test fun backupsKeepTheListAndOldOnesStillRead() {
        val state = AppState(leaveAlone = listed)
        val backup = BackupCodec.decode(BackupCodec.encode(state))!!
        assertEquals(setOf("game", "bank"), BackupCodec.merge(AppState(leaveAlone = setOf("bank")), backup).leaveAlone)
        assertTrue(BackupCodec.decode("""{"version":1}""")!!.leaveAlone.isEmpty())
    }
}
