package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Filter
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * How loud headphones are likely playing, in dBA, and how long that's safe for each week (user request). Android
 * doesn't tell an app the level at the ear, so it's an estimate built from three parts:
 *
 * 1. The headphones at full volume, from [HeadphoneLevels]: per model for wired ones, else 100 dBA. Measured phones and
 *    players at full volume range from about 91 to 121 dBA (Portnuff et al.; Fligor and Cox 2004), and the EU caps
 *    players at 100 dBA (EN 50332-3, IEC 62368-1).
 * 2. How far below full the phone's volume is.
 * 3. What Eigentone's sound does to the level, A-weighted: the EQ, loudness compensation and compressor, worked out
 *    over music with equal energy in every octave, as the standards' programme noise roughly has.
 *
 * A-weighting is what every hearing-safety limit uses (WHO-ITU H.870, IEC 62368-1, EN 50332), because it tracks the
 * risk: the ear canal resonates at about 2 to 4 kHz and the cochlea there is the most easily damaged, while deep bass
 * counts far less, about 30 dB less at 50 Hz. The weekly allowance follows H.870's standard mode: 80 dBA for 40 hours,
 * halving for every 3 dB louder. Pure, so it can be tested.
 */
object SafeVolume {
    const val SAFE_DBA = 80.0

    /** H.870's mode for children, who it asks to be kept to a third of the sound. */
    const val KIDS_SAFE_DBA = 75.0

    /** How far past the safe level it starts warning. */
    const val WARN_ABOVE_DB = 5.0

    /** Where it starts warning: the EU's default limit for players, which warn before going past it. */
    const val LOUD_DBA = 85.0
    private const val SAFE_WEEK_HOURS = 40.0
    private const val HALVING_DB = 3.0

    /** The octave bands shown, by their centres, 31.5 Hz to 16 kHz. */
    val OCTAVES = listOf(31.5, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    private const val POINTS_PER_OCTAVE = 12

    enum class Zone { SAFE, CAREFUL, LOUD }

    /**
     * The likely level at the ear, in dBA: the headphones' level at full volume ([HeadphoneLevels]), less how far
     * below full the volume is, plus what the sound adds or takes.
     */
    fun levelDb(fullDba: Double, attenuationDb: Double, soundDb: Double): Double = fullDba - attenuationDb.coerceAtLeast(0.0) + soundDb

    /** How many hours a week [levelDb] is safe for, where [safeDba] is safe for 40. */
    fun weeklyHours(levelDb: Double, safeDba: Double = SAFE_DBA): Double = SAFE_WEEK_HOURS / 2.0.pow((levelDb - safeDba) / HALVING_DB)

    fun zone(levelDb: Double, safeDba: Double = SAFE_DBA): Zone = when {
        levelDb >= safeDba + WARN_ABOVE_DB -> Zone.LOUD
        levelDb >= safeDba -> Zone.CAREFUL
        else -> Zone.SAFE
    }

    /**
     * Each octave's share of the A-weighted energy reaching the ear, as a part of what flat sound at the same volume
     * would give, so the flat shares add up to 1 and a boost shows as a taller bar. With no filters and no level
     * change, it's the flat sound itself.
     */
    fun bands(filters: List<Filter> = emptyList(), inputDb: Double = 0.0, compressor: Compressor = Compressor()): DoubleArray {
        val raw = OCTAVES.map { energy(it, filters, inputDb, compressor) }
        val flat = flatTotal
        return DoubleArray(raw.size) { raw[it] / flat }
    }

    /** What the sound does to the A-weighted level, in dB, from its [bands]. */
    fun soundDb(bands: DoubleArray): Double = 10 * log10(bands.sum().coerceAtLeast(1e-12))

    /** What Eigentone adds beyond the EQ: the limiter's post-gain, when it's on. */
    fun postGainDb(state: AppState): Double = if (state.limiter) state.limiterSettings().postGainDb.coerceAtLeast(0.0) else 0.0

    private val flatTotal: Double by lazy { OCTAVES.sumOf { energy(it, emptyList(), 0.0, Compressor()) } }

    /** One octave's A-weighted energy, averaged over points across it, for music with equal energy per octave. */
    private fun energy(centre: Double, filters: List<Filter>, inputDb: Double, compressor: Compressor): Double {
        val low = centre / sqrt(2.0)
        var sum = 0.0
        for (i in 0 until POINTS_PER_OCTAVE) {
            val hz = low * 2.0.pow((i + 0.5) / POINTS_PER_OCTAVE)
            val level = Eq.curveDb(filters, hz) + inputDb
            val heard = level + Dynamics.gainDb(compressor, hz, level) + Processing.aWeightDb(hz)
            sum += 10.0.pow(heard / 10)
        }
        return sum / POINTS_PER_OCTAVE
    }
}
