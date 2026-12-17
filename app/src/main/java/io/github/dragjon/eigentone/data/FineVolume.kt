package io.github.dragjon.eigentone.data

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Volume in 1% steps rather than Android's own, which are about 7% apart on most phones (tester feedback). Android's
 * step is set to the one just above the chosen level, and Eigentone turns the sound down by the rest, so the level
 * moves evenly from one step to the next. Pure, so it can be tested; the steps' levels come from Android.
 */
object FineVolume {
    const val PERCENT = 100

    /** Below the quietest step there's only silence, so the first step fades in from this far under it. */
    private const val FADE_IN_DB = 24.0

    /** Android's levels for each step are used only if they're believable: rising, and spanning at least this. */
    private const val LEAST_SPAN_DB = 10.0

    /** What to set: Android's [index], and how far below it Eigentone takes the sound, in dB (0 or less). */
    data class Setting(val index: Int, val trimDb: Double)

    /**
     * Each step's level in dB below full, from [min] to [max], from Android's [reported] levels where they make sense.
     * Some Bluetooth headphones set their volume themselves and report 0 dB at every step, so then the steps are
     * spread evenly over [fallbackRangeDb], as the rest of the app assumes.
     */
    fun levels(min: Int, max: Int, fallbackRangeDb: Double, reported: (Int) -> Double?): DoubleArray {
        val fromAndroid = DoubleArray(max + 1) { i -> if (i < maxOf(min, 1)) Double.NaN else reported(i) ?: Double.NaN }
        val audible = (maxOf(min, 1)..max).map { fromAndroid[it] }
        val believable = audible.all { it.isFinite() } &&
            audible.zipWithNext().all { (a, b) -> b > a } &&
            audible.last() - audible.first() >= LEAST_SPAN_DB
        val levels = if (believable) fromAndroid else DoubleArray(max + 1) { i -> -fallbackRangeDb * (1.0 - i.toDouble() / max) }
        // Every level is relative to the loudest step, so the top of the slider is full volume.
        val top = levels[max]
        val first = maxOf(min, 1)
        return DoubleArray(max + 1) { i ->
            when {
                i >= first -> levels[i] - top
                else -> levels[first] - top - FADE_IN_DB
            }
        }
    }

    /** What to set for [percent], from 0 (the quietest step, silent when that's mute) to 100 (full). */
    fun settingFor(percent: Int, min: Int, max: Int, levels: DoubleArray): Setting {
        if (max <= min) return Setting(max, 0.0)
        val at = min + percent.coerceIn(0, PERCENT) * (max - min) / PERCENT.toDouble()
        val index = ceil(at - 1e-9).toInt().coerceIn(min, max)
        if (index == min) return Setting(min, 0.0)
        val below = index - 1
        val part = at - below
        val wanted = levels[below] + part * (levels[index] - levels[below])
        return Setting(index, kotlin.math.round((wanted - levels[index]).coerceAtMost(0.0) * 100) / 100 + 0.0)
    }

    /** The percent that [index] with [trimDb] below it stands for, the reverse of [settingFor]. */
    fun percentOf(index: Int, trimDb: Double, min: Int, max: Int, levels: DoubleArray): Int {
        if (max <= min) return PERCENT
        val i = index.coerceIn(min, max)
        val step = if (i > min) levels[i] - levels[i - 1] else 0.0
        val part = if (trimDb >= 0.0 || step <= 0.0) 1.0 else (1.0 + trimDb / step).coerceIn(0.0, 1.0)
        val at = if (i == min) min.toDouble() else i - 1 + part
        return ((at - min) / (max - min) * PERCENT).roundToInt().coerceIn(0, PERCENT)
    }
}
