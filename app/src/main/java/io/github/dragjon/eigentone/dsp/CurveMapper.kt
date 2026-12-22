package io.github.dragjon.eigentone.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * DynamicsProcessing EQ bands only have a cutoff and a gain, with no Q. To offer real parametric
 * filters, the combined filter curve is sampled onto many narrow log-spaced bands.
 *
 * Android then works in blocks, on evenly spaced frequencies (bins) [binHz] apart, and each bin takes the gain of the
 * band it falls in. In the bass a bin is far wider than a band, so most bands there reach no bin at all, and the one
 * that does ends half a bin below it. Sampling each band at its own centre put the whole bass half a bin too low. So
 * gains are worked out for the bins, then handed to the bands that reach them.
 */
class CurveMapper(val bandCount: Int, lowLatency: Boolean = false) {
    /**
     * How far apart Android's bins are. It rounds its block up to a power of two, so 48, 96 and 192 kHz all come to
     * this, and 44.1 kHz to 8% less, close enough for the same gains.
     */
    private val binHz = Eq.SAMPLE_RATE / if (lowLatency) BLOCK_LOW_LATENCY else BLOCK_PRECISE

    /** Upper edge of each band. The last one reaches Nyquist so nothing is left unprocessed. */
    val cutoffs: FloatArray = FloatArray(bandCount) { i ->
        (LOW_EDGE * (HIGH_EDGE / LOW_EDGE).pow((i + 1.0) / bandCount)).toFloat()
    }

    /** The last bin each band reaches, by Android's own rounding. A band reaches none when it's the same as the band before. */
    private val lastBins: IntArray = IntArray(bandCount) { i -> (0.5 + cutoffs[i] / binHz).toInt() }

    fun gains(filters: List<Filter>): FloatArray {
        val bass = bassBins(filters)
        return FloatArray(bandCount) { i ->
            val first = if (i == 0) 0 else lastBins[i - 1] + 1
            val last = lastBins[i]
            val db = when {
                // Reaches no bin at 48 kHz, but may at 44.1, so it follows on between its neighbours.
                last < first -> {
                    val at = cutoffs[i] / binHz + 0.5
                    val low = at.toInt()
                    if (low + 1 < bass.size) bass[low] + (bass[low + 1] - bass[low]) * (at - low)
                    else Eq.curveDb(filters, at * binHz)
                }
                last < bass.size -> (first..last).sumOf { bass[it] } / (last - first + 1)
                else -> Eq.curveDb(filters, sqrt((first - 0.5) * (last + 0.5)) * binHz)
            }
            db.coerceIn(MIN_BAND_DB, MAX_BAND_DB).toFloat()
        }
    }

    /**
     * The gain each of the lowest bins needs. A bin is heard over its neighbours too, as each block fades in and out, so
     * a curve that turns within a bin or two comes out flattened. Each pass compares what would be heard with the curve
     * and moves the bins by what's left, within [MAX_CORRECTION_DB], as a very narrow filter can't be reached whatever
     * they're set to.
     */
    private fun bassBins(filters: List<Filter>): DoubleArray {
        val wanted = DoubleArray(BASS_BINS) { Eq.curveDb(filters, aimHz(it)).coerceIn(MIN_BAND_DB, MAX_BAND_DB) }
        val bins = wanted.copyOf()
        val linear = DoubleArray(BASS_BINS)
        repeat(PASSES) {
            for (k in bins.indices) linear[k] = 10.0.pow(bins[k] / 20)
            for (i in bins.indices) {
                val row = spread[i]
                var heard = 0.0
                for (k in row.indices) heard += row[k] * linear[k]
                bins[i] = (bins[i] + STEP * (wanted[i] - 20 * log10(heard)))
                    .coerceIn(wanted[i] - MAX_CORRECTION_DB, wanted[i] + MAX_CORRECTION_DB)
            }
        }
        return bins
    }

    /** Where a bin should match the curve: its own frequency, and for the lowest, 0 Hz, the bass it spills into. */
    private fun aimHz(bin: Int): Double = if (bin == 0) (binHz * 0.4).coerceAtLeast(LOW_EDGE) else bin * binHz

    /** How much of each bin is heard where each should match the curve. Every row adds up to 1. */
    private val spread: Array<DoubleArray> = Array(BASS_BINS) { i ->
        val at = aimHz(i) / binHz
        val row = DoubleArray(BASS_BINS) { k -> leak(at - k) + if (k > 0) leak(at + k) else 0.0 }
        val sum = row.sum()
        DoubleArray(BASS_BINS) { row[it] / sum }
    }

    companion object {
        const val LOW_EDGE = 20.0
        const val HIGH_EDGE = 24_000.0
        const val MIN_BAND_DB = -60.0
        const val MAX_BAND_DB = 36.0

        /** Android's block at 48 kHz for the frame lengths asked for, 20 ms and 10 ms, rounded up to a power of two. */
        const val BLOCK_PRECISE = 1024
        const val BLOCK_LOW_LATENCY = 512

        private const val BASS_BINS = 40
        private const val PASSES = 4
        private const val STEP = 0.8
        private const val MAX_CORRECTION_DB = 3.0

        /** How much a bin is heard this many bins away, from the fade Android gives each block (a square-root Hann). */
        internal fun leak(bins: Double): Double {
            val d = 1 - 4 * bins * bins
            val v = if (abs(d) < 1e-6) PI / 4 else cos(PI * bins) / d
            return 8 / (PI * PI) * v * v
        }
    }
}
