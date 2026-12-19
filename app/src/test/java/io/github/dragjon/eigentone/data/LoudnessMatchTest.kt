package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoudnessMatchTest {
    @Test fun skipsSilence() {
        assertNull(LoudnessMatch.learn(null, -96.0, 0.0, 2.0))
        val known = LoudnessMatch.Learned(-20.0, 100.0)
        assertEquals(known, LoudnessMatch.learn(known, -60.0, 0.0, 2.0))
    }

    // The change Eigentone gave is taken back out, so turning an app down doesn't teach that it's quiet.
    @Test fun learnsTheAppsOwnLevel() {
        val learned = LoudnessMatch.learn(null, -26.0, -6.0, 2.0)!!
        assertEquals(-20.0, learned.db, 1e-9)
    }

    @Test fun averagesUntilSettledThenMovesSlowly() {
        var l: LoudnessMatch.Learned? = null
        repeat(10) { l = LoudnessMatch.learn(l, -20.0, 0.0, 2.0) }
        repeat(10) { l = LoudnessMatch.learn(l, -10.0, 0.0, 2.0) }
        assertEquals(-15.0, l!!.db, 1e-9)
        var settled = LoudnessMatch.Learned(-20.0, 3_000.0)
        settled = LoudnessMatch.learn(settled, -10.0, 0.0, 2.0)!!
        assertTrue(settled.db < -19.9)
    }

    @Test fun meetsInTheMiddleOnlyOnceTwoAreKnown() {
        val one = mapOf("game" to LoudnessMatch.Learned(-10.0, 300.0))
        assertTrue(LoudnessMatch.changesDb(one, emptySet()).isEmpty())
        val two = one + ("podcast" to LoudnessMatch.Learned(-22.0, 300.0)) + ("new" to LoudnessMatch.Learned(-40.0, 30.0))
        val changes = LoudnessMatch.changesDb(two, emptySet())
        assertEquals(-6.0, changes.getValue("game"), 1e-9)
        assertEquals(6.0, changes.getValue("podcast"), 1e-9)
        assertTrue("new" !in changes)
    }

    @Test fun leavesAppsSetByHandAndStaysInRange() {
        val learned = mapOf(
            "loud" to LoudnessMatch.Learned(0.0, 300.0),
            "quiet" to LoudnessMatch.Learned(-40.0, 300.0),
            "mine" to LoudnessMatch.Learned(-20.0, 300.0),
        )
        val changes = LoudnessMatch.changesDb(learned, setOf("mine"))
        assertTrue("mine" !in changes)
        assertEquals(-15.0, changes.getValue("loud"), 1e-9)
        assertEquals(LoudnessMatch.MAX_BOOST_DB, changes.getValue("quiet"), 1e-9)
    }

    @Test fun easesIn() {
        assertEquals(0.2, LoudnessMatch.ease(0.0, 6.0, 2.0), 1e-9)
        assertEquals(5.9, LoudnessMatch.ease(5.9, 5.9, 2.0), 1e-9)
    }

    @Test fun survivesSaving() {
        val l = LoudnessMatch.Learned(-18.25, 240.0)
        assertEquals(l, LoudnessMatch.Learned.parse(l.text()))
        assertNull(LoudnessMatch.Learned.parse("rubbish"))
    }

    @Test fun evenedAppsGiveWayToOnesSetByHand() {
        val state = AppState(enabled = true, evenOutApps = true, appVolumes = mapOf("a" to 0.5))
        assertEquals("a=0.50,b=2.00", AppVolumes.spec(state, mapOf("a" to 6.0, "b" to 6.02)))
        assertEquals("a=0.50", AppVolumes.spec(state.copy(evenOutApps = false), mapOf("b" to 6.0)))
    }
}
