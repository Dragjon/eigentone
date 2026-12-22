package io.github.dragjon.eigentone.data

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * Moves the sound towards a new setting in small steps, so a preset change is a quick morph rather than
 * a jump. All bands and the input level arrive together, so if the old and new settings are each safe
 * from clipping, so is every step between them. Pure, so it can be unit tested.
 */
object GainRamp {
    /**
     * Changes up to this size go straight through, so dragging a fader doesn't lag behind the finger. Larger ones are
     * made in steps of this size, at most [MAX_STEPS] of them, about 25 ms apart. In 4 dB steps a preset change or
     * Bypass was heard as a few jumps, and in 1.5 dB steps without a limit, a big one took 350 ms and felt late.
     */
    const val MAX_STEP_DB = 2f

    /** Every move is done in this many steps at most, about 150 ms, however far it goes. */
    const val MAX_STEPS = 6

    class Step(val left: FloatArray, val right: FloatArray, val inputDb: Float, val done: Boolean)

    /**
     * The next values to send. Works from what was last sent, so a new target arriving halfway through
     * simply continues from where the sound is. Anything not sent yet is NaN, which goes straight to its
     * target, as there's no earlier sound to move from.
     */
    /**
     * The step for a move from what was sent to a new target, kept for the whole move, so it's made in at most
     * [MAX_STEPS] even steps. Worked out again at each step, the steps shrank as the sound neared the end.
     */
    fun stepFor(sentLeft: FloatArray, sentRight: FloatArray, sentInputDb: Float, left: FloatArray, right: FloatArray, inputDb: Float): Float {
        val largest = largest(sentLeft, sentRight, sentInputDb, left, right, inputDb)
        return if (largest.isNaN()) MAX_STEP_DB else max(MAX_STEP_DB, largest / MAX_STEPS)
    }

    private fun largest(sentLeft: FloatArray, sentRight: FloatArray, sentInputDb: Float, left: FloatArray, right: FloatArray, inputDb: Float): Float {
        var largest = abs(inputDb - sentInputDb)
        for (i in left.indices) {
            largest = max(largest, abs(left[i] - sentLeft[i]))
            largest = max(largest, abs(right[i] - sentRight[i]))
        }
        return largest
    }

    fun next(
        sentLeft: FloatArray,
        sentRight: FloatArray,
        sentInputDb: Float,
        left: FloatArray,
        right: FloatArray,
        inputDb: Float,
        instant: Boolean = false,
        stepDb: Float = MAX_STEP_DB,
    ): Step {
        val unsent = sentInputDb.isNaN() || sentLeft.any { it.isNaN() } || sentRight.any { it.isNaN() }
        if (instant || unsent) return Step(left, right, inputDb, done = true)

        val largest = largest(sentLeft, sentRight, sentInputDb, left, right, inputDb)
        // A hair off, so rounding along the way doesn't add a step.
        val steps = ceil(largest / max(stepDb, MAX_STEP_DB) - 1e-3f).toInt()
        if (steps <= 1) return Step(left, right, inputDb, done = true)

        fun move(from: Float, to: Float) = from + (to - from) / steps
        return Step(
            left = FloatArray(left.size) { move(sentLeft[it], left[it]) },
            right = FloatArray(right.size) { move(sentRight[it], right[it]) },
            inputDb = move(sentInputDb, inputDb),
            done = false,
        )
    }
}
