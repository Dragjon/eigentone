package io.github.dragjon.eigentone.data

import kotlin.math.abs
import kotlinx.serialization.Serializable

enum class Ear(val label: String) { LEFT("left"), RIGHT("right") }

/**
 * A quick listening check that finds how quiet a tone can be before each ear stops hearing it, using
 * the common "down 10, up 5" method: the quietest level heard twice while coming up from silence, so one lucky guess
 * can't set it. Levels are relative to full scale and the phone's volume, so they
 * only mean something compared with each other. It isn't a hearing test in the medical sense.
 */
class HearingTest(
    private val frequencies: List<Double> = DEFAULT_FREQUENCIES,
) {
    private data class Step(val ear: Ear, val hz: Double)

    private val steps = Ear.entries.flatMap { ear -> frequencies.map { Step(ear, it) } }
    private var stepIndex = 0
    private var level = START_DB
    private var quietestHeard: Double? = null

    /** The levels heard on the way up, after a miss, which are the ones that count. */
    private val heardRising = mutableListOf<Double>()
    private var missedLast = false
    private var misses = 0
    private var answersThisStep = 0
    private val thresholds = mutableMapOf<Pair<Ear, Double>, Double>()

    /** Everything an answer can change, kept before each one so it can be taken back. */
    private class Past(
        val step: Int, val level: Double, val quietest: Double?, val rising: List<Double>,
        val missedLast: Boolean, val misses: Int, val answers: Int, val thresholds: Map<Pair<Ear, Double>, Double>,
    )

    private val past = ArrayDeque<Past>()

    /** Takes back the last answer, so its tone is played again, even one that finished an ear or a frequency. */
    fun undo() {
        val was = past.removeLastOrNull() ?: return
        stepIndex = was.step
        level = was.level
        quietestHeard = was.quietest
        heardRising.clear()
        heardRising += was.rising
        missedLast = was.missedLast
        misses = was.misses
        answersThisStep = was.answers
        thresholds.clear()
        thresholds += was.thresholds
    }

    val isDone: Boolean get() = stepIndex >= steps.size
    val ear: Ear? get() = steps.getOrNull(stepIndex)?.ear
    val hz: Double? get() = steps.getOrNull(stepIndex)?.hz

    /** The level to play, which can never go above [CEILING_DB]. */
    val levelDb: Double get() = level
    val progress: Float get() = stepIndex.toFloat() / steps.size

    /** Which ear and frequency this is, counting from 1, out of [stepCount]. */
    val stepNumber: Int get() = (stepIndex + 1).coerceAtMost(steps.size)
    val stepCount: Int get() = steps.size

    /** Which tone this is for the current ear and frequency, counting from 1. */
    val attempt: Int get() = answersThisStep + 1

    fun answer(heard: Boolean) {
        val step = steps.getOrNull(stepIndex) ?: return
        past.addLast(Past(stepIndex, level, quietestHeard, heardRising.toList(), missedLast, misses, answersThisStep, thresholds.toMap()))
        answersThisStep++
        val played = level
        if (heard) {
            quietestHeard = minOf(quietestHeard ?: level, level)
            if (missedLast || level <= FLOOR_DB) heardRising += level
            misses = 0
            level = (level - STEP_DOWN_DB).coerceAtLeast(FLOOR_DB)
        } else {
            misses++
            level = (level + STEP_UP_DB).coerceAtMost(CEILING_DB)
        }
        missedLast = !heard
        val heardTwice = heard && heardRising.count { it == played } >= TIMES_HEARD
        val outOfRange = !heard && quietestHeard == null && misses >= MISSES_TO_GIVE_UP
        if (heardTwice || outOfRange || answersThisStep >= MAX_ANSWERS) {
            // Answers too uneven to settle leave the middle of what was heard on the way up.
            thresholds[step.ear to step.hz] =
                if (heardTwice) played else heardRising.sorted().let { it.getOrNull(it.size / 2) } ?: quietestHeard ?: CEILING_DB
            stepIndex++
            level = START_DB
            quietestHeard = null
            heardRising.clear()
            missedLast = false
            misses = 0
            answersThisStep = 0
        }
    }

    fun result(): HearingResult = HearingResult(
        Ear.entries.associateWith { ear -> frequencies.associateWith { hz -> thresholds[ear to hz] ?: CEILING_DB } },
    )

    companion object {
        val DEFAULT_FREQUENCIES = listOf(250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0)
        const val START_DB = -40.0

        /** Well below full scale, so a tone can't be uncomfortably loud at a normal music volume. */
        const val CEILING_DB = -15.0
        const val FLOOR_DB = -90.0
        private const val STEP_DOWN_DB = 10.0
        private const val STEP_UP_DB = 5.0
        private const val TIMES_HEARD = 2
        private const val MISSES_TO_GIVE_UP = 6
        private const val MAX_ANSWERS = 18
    }
}

/**
 * A finished check, kept because the curve saved from one only holds the average of both ears. Each
 * point's level is the quietest tone heard at that frequency, not a change to the sound.
 */
@Serializable
data class HearingRecord(
    val left: List<ShapePoint> = emptyList(),
    val right: List<ShapePoint> = emptyList(),
    val headphones: String = "",
    val measuredAt: Long = 0,
) {
    /** Null if the two ears don't cover the same frequencies, which could only come from an edited backup. */
    fun result(): HearingResult? {
        if (left.isEmpty() || left.map { it.hz }.toSet() != right.map { it.hz }.toSet()) return null
        return HearingResult(
            mapOf(
                Ear.LEFT to left.associate { it.hz to it.db },
                Ear.RIGHT to right.associate { it.hz to it.db },
            ),
        )
    }

    companion object {
        fun of(result: HearingResult, headphones: String, measuredAt: Long): HearingRecord {
            fun points(ear: Ear) = result.thresholds[ear].orEmpty().map { (hz, level) -> ShapePoint(hz, level) }
            return HearingRecord(points(Ear.LEFT), points(Ear.RIGHT), headphones, measuredAt)
        }
    }
}

data class HearingResult(val thresholds: Map<Ear, Map<Double, Double>>) {

    /**
     * A gentle curve that lifts the frequencies heard least well, relative to the listener's own
     * typical level and to how well a normal ear hears each one ([EqualLoudness.thresholdDb]). Without that, an ear
     * with nothing wrong was given up to 4.5 dB of lift in the bass and top, and a cut around 4 kHz. It only corrects half the difference, because full correction sounds unnatural.
     * The Bluetooth earbuds' own tuning is part of the measurement, so this suits those earbuds.
     */
    fun shapePoints(): List<ShapePoint> {
        val frequencies = thresholds.values.first().keys.sorted()
        // Nothing heard, or everything at the quietest there is, says nothing about one frequency against another.
        val all = thresholds.values.flatMap { it.values }
        if (all.all { it >= HearingTest.CEILING_DB } || all.all { it <= HearingTest.FLOOR_DB }) return frequencies.map { ShapePoint(it, 0.0) }
        val averages = frequencies.map { hz -> thresholds.values.map { it.getValue(hz) }.average() - EqualLoudness.thresholdDb(hz) }
        val typical = averages.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
        return frequencies.zip(averages).map { (hz, level) ->
            ShapePoint(hz, (((level - typical) * CORRECTION).coerceIn(-MAX_LIFT_DB, MAX_LIFT_DB) * 2).let { kotlin.math.round(it) / 2 })
        }
    }

    /** The largest gap between the two ears at any one frequency. */
    fun largestEarDifferenceDb(): Double {
        val left = thresholds[Ear.LEFT] ?: return 0.0
        val right = thresholds[Ear.RIGHT] ?: return 0.0
        return left.keys.maxOfOrNull { hz -> abs(left.getValue(hz) - (right[hz] ?: left.getValue(hz))) } ?: 0.0
    }

    /** Below this, one 5 dB step could just be a missed beep, so a correction isn't suggested. */
    fun earCorrectionIsRecommended(): Boolean = largestEarDifferenceDb() >= MIN_EAR_DIFFERENCE_DB

    /**
     * Each ear's results compared with the listener's typical level and a normal ear's, for showing side by side. Lower
     * means that ear needed a louder tone, as on an audiogram. Uses the same form as a correction, so it
     * draws the same way.
     */
    fun earLevels(): EarCorrection {
        fun level(hz: Double, level: Double) = level - EqualLoudness.thresholdDb(hz)
        val all = thresholds.values.flatMap { ear -> ear.map { (hz, db) -> level(hz, db) } }.sorted()
        val typical = if (all.isEmpty()) 0.0 else (all[(all.size - 1) / 2] + all[all.size / 2]) / 2
        fun points(ear: Ear) = thresholds[ear].orEmpty().toSortedMap().map { (hz, db) -> ShapePoint(hz, kotlin.math.round((typical - level(hz, db)) * 2) / 2) }
        return EarCorrection(left = points(Ear.LEFT), right = points(Ear.RIGHT))
    }

    /** Moves each ear towards the middle of the two, frequency by frequency, closing half of the gap. */
    fun earCorrection(): EarCorrection {
        val left = thresholds.getValue(Ear.LEFT)
        val right = thresholds.getValue(Ear.RIGHT)
        fun offsets(mine: Map<Double, Double>, other: Map<Double, Double>) = mine.keys.sorted().map { hz ->
            val offset = (mine.getValue(hz) - other.getValue(hz)) / 2 * CORRECTION
            ShapePoint(hz, kotlin.math.round(offset.coerceIn(-MAX_LIFT_DB, MAX_LIFT_DB) * 2) / 2)
        }
        return EarCorrection(left = offsets(left, right), right = offsets(right, left))
    }

    companion object {
        private const val CORRECTION = 0.5
        private const val MAX_LIFT_DB = 6.0
        private const val MIN_EAR_DIFFERENCE_DB = 10.0
    }
}
