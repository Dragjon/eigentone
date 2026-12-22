package io.github.dragjon.eigentone.dsp

import io.github.dragjon.eigentone.data.Crossfeed
import io.github.dragjon.eigentone.data.RealWidth
import kotlin.math.PI
import kotlin.math.exp

/**
 * The shell stage's blending, widening and crossfeed, on interleaved stereo. Mid is what both channels share, side
 * what differs. Blending keeps less of the side, so 1 leaves both channels the same. Widening raises the side's higher
 * frequencies. Crossfeed takes the side's lows away from each ear, which is the same as feeding them to the other.
 * Kept apart from the stage so it can be unit tested.
 */
class StereoStage(rate: Int) {
    // A gentle high-pass on the side, so widening leaves bass in the centre.
    private val alpha: Float = (1.0 / (2 * PI * RealWidth.CENTRED_BELOW_HZ)).let { rc -> (rc / (rc + 1.0 / rate)).toFloat() }

    // A one-pole low-pass on the side for crossfeed. Its delay is about the time sound takes to the far ear.
    private val lowStep: Float = (1.0 - exp(-2 * PI * Crossfeed.CUTOFF_HZ / rate)).toFloat()

    private var sidePrev = 0f
    private var highPrev = 0f
    private var lowPrev = 0f

    /** Processes the first [n] samples of [buffer] in place, with each amount from 0 to 1. */
    fun process(buffer: FloatArray, n: Int, blend: Float, widen: Float, cross: Float) {
        val keep = 1f - blend
        val extra = (RealWidth.sideGain(widen.toDouble()) - 1.0).toFloat()
        val feed = Crossfeed.feed(cross.toDouble()).toFloat()
        // Crossfeed too: a hard-panned, clipped sound came out up to 2.3 dB past full scale (worked out).
        val limit = (extra + feed) / RealWidth.LIMIT_FULL_AT
        var i = 0
        while (i + 1 < n) {
            val mid = (buffer[i] + buffer[i + 1]) * 0.5f
            var side = (buffer[i] - buffer[i + 1]) * 0.5f * keep
            val high = alpha * (highPrev + side - sidePrev)
            sidePrev = side
            highPrev = high
            lowPrev += lowStep * (side - lowPrev)
            side += extra * high - feed * lowPrev
            if (limit > 0f) {
                buffer[i] = RealWidth.softLimit(mid + side, limit)
                buffer[i + 1] = RealWidth.softLimit(mid - side, limit)
            } else {
                buffer[i] = mid + side
                buffer[i + 1] = mid - side
            }
            i += 2
        }
    }
}
