package io.github.dragjon.eigentone.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Undo in a listening test takes back one answer completely, however far in, even the one that finished the test. */
class UndoAnswerTest {
    @Test
    fun findMySoundGoesBackThroughEveryAnswer() {
        repeat(20) { seed ->
            val random = Random(seed)
            val finder = SoundFinder(Tone())
            val seen = mutableListOf<Triple<Round?, Int, Tone>>()
            while (!finder.isDone) {
                seen += Triple(finder.current, finder.roundNumber, finder.result())
                finder.choose(Choice.entries.random(random))
            }
            for (was in seen.reversed()) {
                finder.undo()
                assertEquals(was, Triple(finder.current, finder.roundNumber, finder.result()))
            }
            finder.undo()
            assertEquals(1, finder.roundNumber)
        }
    }

    @Test
    fun refineAsksTheSamePairAgainAndForgetsTheAnswer() {
        val refiner = Refiner(3L)
        val random = Random(3)
        val seen = mutableListOf<Pair<RefinePair?, List<Double>>>()
        while (!refiner.isDone) {
            seen += refiner.current to refiner.result()
            refiner.choose(Choice.entries.random(random))
        }
        val end = refiner.answered
        for (was in seen.reversed()) {
            refiner.undo()
            assertEquals(was, refiner.current to refiner.result())
        }
        assertEquals(0, refiner.answered)
        assertEquals(0 to 0, refiner.consistency)
        assertEquals(seen.size, end)
    }

    @Test
    fun theHearingCheckGoesBackAcrossFrequenciesAndEars() {
        val test = HearingTest(listOf(500.0, 1000.0))
        val random = Random(5)
        val seen = mutableListOf<List<Any?>>()
        fun now() = listOf(test.ear, test.hz, test.levelDb, test.attempt, test.stepNumber, test.result().thresholds)
        while (!test.isDone) {
            seen += now()
            test.answer(random.nextBoolean())
        }
        for (was in seen.reversed()) {
            test.undo()
            assertEquals(was, now())
        }
    }

    @Test
    fun thePeakFinderGoesBackEvenAcrossItsStages() {
        val finder = PeakFinder(Random(7))
        val random = Random(7)
        val seen = mutableListOf<List<Any?>>()
        fun now() = listOf(finder.question, finder.answered, finder.total, finder.marks().map { it.hz to it.gainDb })
        while (!finder.isDone) {
            seen += now()
            if (finder.question is PeakFinder.Question.Spot) finder.answer(if (random.nextInt(3) == 0) SpotAnswer.SAME else SpotAnswer.STANDS_OUT)
            else finder.pick(SidePick.entries.random(random))
        }
        assertFalse(finder.marks().isEmpty())
        for (was in seen.reversed()) {
            finder.undo()
            assertEquals(was, now())
        }
        assertNotNull(finder.question)
    }
}
