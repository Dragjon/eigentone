package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveLevelTest {
    @Test fun keepsTheLastHalfMinuteAndWhatItsOldestPointNeeds() {
        val live = LiveLevel()
        for (t in 0L..60_000L step 250) live.add(t, -20f)
        assertEquals(LiveLevel.WINDOW_MS + LiveLevel.KEPT_BEFORE_MS, live.shown.last().atMs - live.shown.first().atMs)
    }

    @Test fun theLeftEdgeKeepsItsWholeThreeSecondsAsItScrolls() {
        val live = LiveLevel()
        for (t in 0L..40_000L step 100) live.add(t, if ((t / 1000) % 2 == 0L) -10f else -30f)
        val at = 12_000L
        val before = live.bands().single().first { it.atMs == at }.middleDb
        for (t in 40_100L..42_000L step 100) live.add(t, -20f)
        assertEquals(before, live.bands().single().first { it.atMs == at }.middleDb, 1e-4f)
    }

    @Test fun theAverageIsOnlyOfWhatIsShown() {
        val live = LiveLevel()
        for (t in 0L..2_000L step 100) live.add(t, -5f)
        for (t in 2_100L..32_100L step 100) live.add(t, -30f)
        assertEquals(-30f, live.averageDb()!!, 1e-3f)
    }

    @Test fun silenceIsAGapAndDoesNotCountInTheAverage() {
        val live = LiveLevel()
        live.add(0, -20f)
        live.add(100, -90f)
        assertNull(live.shown[1].rmsDb)
        assertEquals(-20f, live.averageDb()!!, 1e-4f)
    }

    @Test fun nothingPlayingHasNoAverage() {
        val live = LiveLevel()
        live.add(0, -96f)
        assertNull(live.averageDb())
    }

    @Test fun theAverageIsByEnergySoLoudMomentsCountMore() {
        val live = LiveLevel()
        live.add(0, -10f)
        live.add(100, -30f)
        // Power average of 0.1 and 0.001 is 0.0505, about -13 dB, not the -20 dB of averaging decibels.
        assertEquals(-12.97f, live.averageDb()!!, 0.01f)
    }

    @Test fun theLineMovesWithTheMusicAroundTheEstimate() {
        assertEquals(78.0, LiveLevel.atEar(78.0, -20f, -20f), 1e-9)
        assertEquals(84.0, LiveLevel.atEar(78.0, -14f, -20f), 1e-9)
        assertEquals(72.0, LiveLevel.atEar(78.0, -26f, -20f), 1e-9)
    }

    /** Whether the analyser reads before the phone's volume or after it. */
    @Test fun turningTheVolumeLeavesWhatWasHeardWhereItWas() {
        for (included in listOf(false, true)) {
            val live = LiveLevel()
            val estimate = { attenuation: Double -> 90.0 - attenuation }
            fun play(from: Long, to: Long, attenuation: Double) {
                for (t in from until to step 100) live.add(t, (if (t / 1000 % 2 == 0L) -14f else -20f) - (if (included) attenuation.toFloat() else 0f), attenuationDb = attenuation)
            }
            play(0, 15_000, 20.0)
            fun at(ms: Long) = live.atEar(estimate).bands.flatten().first { it.atMs == ms }.middleDb
            val before = at(9_000)
            play(15_000, 25_000, 8.0)
            assertEquals(before, at(9_000), 0.01f)
            assertEquals(before + 12f, at(23_000), 1.5f)
            // Still there with most of the earlier music scrolled away.
            play(25_000, 38_000, 8.0)
            assertEquals(before, at(9_000), 0.01f)
        }
    }

    @Test fun oneOddReadingCannotSendItOffTheGraph() {
        assertEquals(78.0 + LiveLevel.MAX_ABOVE_DB, LiveLevel.atEar(78.0, 0f, -50f), 1e-9)
        assertEquals(78.0 - LiveLevel.MAX_BELOW_DB, LiveLevel.atEar(78.0, -59f, -10f), 1e-9)
    }

    @Test fun aGapBreaksTheLineRatherThanJoiningAcrossIt() {
        val live = LiveLevel()
        for (t in 0L..1000L step 100) live.add(t, -20f)
        // Ten seconds with no readings, as with the app in the background.
        for (t in 11_000L..12_000L step 100) live.add(t, -20f)
        assertEquals(2, live.segments().size)
    }

    @Test fun silenceBreaksTheLineToo() {
        val live = LiveLevel()
        live.add(0, -20f)
        live.add(100, -20f)
        live.add(200, -90f)
        live.add(300, -20f)
        assertEquals(listOf(2, 1), live.segments().map { it.size })
    }

    @Test fun percentilesInterpolate() {
        val levels = listOf(-40f, -30f, -20f, -10f, 0f)
        assertEquals(-20f, LiveLevel.percentile(levels, 0.5), 1e-4f)
        assertEquals(-35f, LiveLevel.percentile(levels, 0.125), 1e-4f)
        assertEquals(0f, LiveLevel.percentile(levels, 1.0), 1e-4f)
    }

    @Test fun bandsNestAroundTheMiddle() {
        val live = LiveLevel()
        for (t in 0L..6_000L step 50) live.add(t, -30f + (t % 1000) / 50f)
        for (b in live.bands().single()) {
            assertEquals(true, b.lowDb <= b.lowerDb && b.lowerDb <= b.middleDb && b.middleDb <= b.upperDb && b.upperDb <= b.highDb)
        }
    }

    @Test fun bandsKeepTheirTimesAsMoreArrivesAndReachNow() {
        val live = LiveLevel()
        for (t in 0L..5_030L step 30) live.add(t, -20f)
        val first = live.bands().single().map { it.atMs }
        assertEquals(5_010L, first.last())
        live.add(5_060, -20f)
        val second = live.bands().single().map { it.atMs }
        assertEquals(first.dropLast(1), second.dropLast(1))
        assertEquals(5_060L, second.last())
    }

    @Test fun smoothingTakesTheStepOutOfAJump() {
        val step = (0 until 20).map { i -> val db = if (i < 10) -30f else -10f; LiveLevel.Band(i * 250L, db, db, db, db, db) }
        val smoothed = LiveLevel.smooth(step).map { it.middleDb }
        // The jump between the 10th and 11th is spread over the steps either side, and the ends keep their level.
        assertEquals(-30f, smoothed.first(), 1e-4f)
        assertEquals(-10f, smoothed.last(), 1e-4f)
        assertEquals(true, smoothed.zipWithNext().all { (a, b) -> b - a <= 8f + 1e-4f })
    }

    /** Music always wavers a little round its line, so the ring only opens for real hits, without a jump at the edge. */
    @org.junit.Test
    fun theRingStaysStillForSmallRisesAndOpensSmoothlyForHits() {
        for (small in listOf(-20.0, 0.0, 1.5, 3.0)) org.junit.Assert.assertEquals(0f, LiveLevel.ringShare(small), 0f)
        org.junit.Assert.assertTrue(LiveLevel.ringShare(3.2) in 0.001f..0.05f)
        org.junit.Assert.assertTrue(LiveLevel.ringShare(9.0) > LiveLevel.ringShare(6.0))
        org.junit.Assert.assertEquals(1f, LiveLevel.ringShare(12.0), 0f)
        org.junit.Assert.assertEquals(1f, LiveLevel.ringShare(40.0), 0f)
    }
}
