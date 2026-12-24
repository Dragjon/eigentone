package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Spectrum
import kotlin.math.log10
import kotlin.math.pow

/**
 * The level Eigentone's sound comes out at, worked out from the music's own level. Android's meter can only hear the
 * music before the EQ: it goes first on the output and effects like the EQ last, however they're added. Shown as it
 * was read, the meter missed clipping the EQ caused, and stayed red whatever was turned down. Pure, so it can be tested.
 */
class OutputEstimate private constructor(
    private val ears: List<DoubleArray>,
    private val dynamics: Compressor,
    private val limiter: LimiterSettings?,
) {
    /** What a reading comes out as, with [spectrum] the music's bands at that moment, or null if there are none. */
    fun of(peakDb: Float, rmsDb: Float, spectrum: FloatArray?): Pair<Float, Float> {
        val bands = spectrum?.takeIf { s -> s.size == BANDS && s.any { it > 0f } }
        val loudest = bands?.max() ?: 0f
        var peak = Double.NEGATIVE_INFINITY
        var power = 0.0
        var weights = 0.0
        for (gains in ears) for (i in 0 until BANDS) {
            val level = bands?.get(i) ?: 0f
            // The average moves by what's done to the frequencies that are playing, the loud ones most.
            val weight = 10.0.pow(level * Spectrum.RANGE_DB / 10)
            power += weight * 10.0.pow((through(rmsDb + gains[i], i) - rmsDb) / 10)
            weights += weight
            // A peak could be at any frequency with much in it, so it takes the most added to one of those. That errs
            // on the side of warning, but a boost where nothing's playing doesn't count.
            if ((loudest - level) * Spectrum.RANGE_DB <= PEAK_WITHIN_DB) peak = maxOf(peak, through(peakDb + gains[i], i))
        }
        var rms = rmsDb + 10 * log10(power / weights)
        if (limiter != null) {
            val over = peak - limiter.thresholdDb
            if (over > 0) peak = limiter.thresholdDb + over / limiter.ratio
            // Held by the limiter, so it's never shown as going over.
            peak = (peak + limiter.postGainDb).coerceAtMost(0.0)
            rms += limiter.postGainDb
        }
        return peak.toFloat() to minOf(rms, peak).toFloat()
    }

    private fun through(db: Double, band: Int): Double = if (dynamics.enabled) Dynamics.bandAt(dynamics, hz(band)).outputDb(db) else db

    companion object {
        /** The analyser's own bands. */
        const val BANDS = 64

        /** How far below the loudest frequency one can be and still make a peak. */
        private const val PEAK_WITHIN_DB = 20.0

        private fun hz(band: Int) = Eq.logFreq((band + 0.5) / BANDS)

        /** For the sound as it's heard now, or null when Eigentone isn't changing it. */
        fun from(state: AppState, attenuationDb: Double, outputKey: String, scheduledNight: Boolean): OutputEstimate? {
            if (!state.enabled || state.bypass) return null
            val target = Processing.target(state, attenuationDb, scheduledNight, outputKey)
            if (!target.effectEnabled) return null
            val ears = listOf(target.filters, target.rightFilters).distinct().map { filters ->
                DoubleArray(BANDS) { Eq.curveDb(filters, hz(it)) + target.inputDb }
            }
            return OutputEstimate(ears, target.dynamics, target.limiterSettings.takeIf { target.limiter })
        }
    }
}
