package io.github.dragjon.eigentone.data

import kotlin.math.log10
import kotlin.math.pow

/**
 * The last half minute of the measured output level, for Safe volume's live line. Android's analyser gives the level
 * of the output mix, which may or may not include the phone's volume, so it isn't used as a level at the ear. Only how
 * far the music swings around its own recent average is taken from it, and added to the estimate, which already counts
 * the volume. The line then moves with the music without the volume being counted twice. Each reading keeps the volume
 * it was taken at, and is only compared with others at that volume, so turning the volume doesn't move what has already
 * played (user report), whether or not the analyser includes it. Pure, so it can be tested.
 */
class LiveLevel(private val windowMs: Long = WINDOW_MS) {
    /** A reading: when, and the level then in dB below full scale, or null for silence. */
    class Reading(val atMs: Long, val rmsDb: Float?, val peakDb: Float? = rmsDb, val attenuationDb: Double = 0.0)

    /** The line at the ear, in dBA: its stretches, and the newest reading, or null for silence. */
    class AtEar(val bands: List<List<Band>>, val newestDb: Double?)

    /** How the level spread at one moment, in dB below full scale: 10%, 25%, the middle, 75% and 90%. */
    class Band(val atMs: Long, val lowDb: Float, val lowerDb: Float, val middleDb: Float, val upperDb: Float, val highDb: Float)


    private val readings = ArrayDeque<Reading>()

    /**
     * The average at each volume that's no longer in use, as it was when the volume left it. Worked again from what's
     * left as those readings scrolled away, they'd drift.
     */
    private val settled = HashMap<Int, Float>()

    /** Readings from the last [windowMs], oldest first. */
    val shown: List<Reading> @Synchronized get() = readings.toList()

    /**
     * The stretches of the line, each a run of readings with music playing and none missing. Silence breaks it, and
     * so does a gap with no readings, as while the app was in the background, rather than a straight line being drawn
     * across time nothing was measured.
     */
    @Synchronized
    fun segments(): List<List<Reading>> = segments(readings)

    private fun segments(readings: List<Reading>): List<List<Reading>> {
        val out = mutableListOf<List<Reading>>()
        var run = mutableListOf<Reading>()
        var before: Reading? = null
        for (r in readings) {
            val broken = r.rmsDb == null || (before != null && r.atMs - before.atMs > MAX_GAP_MS)
            if (broken && run.isNotEmpty()) {
                out += run
                run = mutableListOf()
            }
            if (r.rmsDb != null) run += r
            before = r
        }
        if (run.isNotEmpty()) out += run
        return out
    }

    /** Takes a reading. Below [SILENT_DB] counts as silence, a gap in the line, as when music is paused. */
    @Synchronized
    fun add(atMs: Long, rmsDb: Float, peakDb: Float = rmsDb, attenuationDb: Double = 0.0) {
        val playing = rmsDb > SILENT_DB
        val step = step(attenuationDb)
        val before = readings.lastOrNull()?.let { step(it.attenuationDb) }
        if (before != null && before != step) averageDb(before)?.let { settled[before] = it }
        settled.remove(step)
        readings.addLast(Reading(atMs, rmsDb.takeIf { playing }, peakDb.takeIf { playing }, attenuationDb))
        // Kept a little longer than shown, so the 3-second line at the left edge still has its whole 3 seconds to
        // average. Without them its oldest part was re-worked from less music each frame and wobbled (user report).
        // The smoothing reaches a little further back again, to the neighbours of the oldest point shown.
        while (readings.isNotEmpty() && readings.first().atMs < atMs - windowMs - KEPT_BEFORE_MS) readings.removeFirst()
        if (settled.isNotEmpty()) settled.keys.retainAll(readings.mapTo(HashSet()) { step(it.attenuationDb) })
    }

    /** The line at the ear, where [estimate] gives the estimated level with the phone's volume taking off so many dB. */
    @Synchronized
    fun atEar(estimate: (attenuationDb: Double) -> Double): AtEar {
        val averages = HashMap<Int, Float?>()
        val heard = readings.map { r ->
            val step = step(r.attenuationDb)
            val average = averages.getOrPut(step) { settled[step] ?: averageDb(step) }
            val db = if (r.rmsDb == null || average == null) null else atEar(estimate(r.attenuationDb), r.rmsDb, average).toFloat()
            Reading(r.atMs, db, db, r.attenuationDb)
        }
        return AtEar(segments(heard).map(::spread), heard.lastOrNull()?.rmsDb?.toDouble())
    }

    /**
     * How the level spread over the 3 seconds before each moment, every quarter second, as a fan chart draws it: the
     * middle (median), the middle half (25 to 75%) and nearly all of it (10 to 90%). Worked out at fixed times, so
     * the bands keep their shape as they scroll. The last one is at the newest reading, so the line reaches now.
     */
    fun bands(): List<List<Band>> = segments().map(::spread)

    @Synchronized
    fun clear() {
        readings.clear()
        settled.clear()
    }

    /** The energy average of what played in the window, in dB, or null if nothing did. */
    @Synchronized
    fun averageDb(): Float? = averageDb(null)

    /** The same, of only what played at volume [step], or at any for null. */
    private fun averageDb(step: Int?): Float? {
        val from = (readings.lastOrNull()?.atMs ?: 0L) - windowMs
        val playing = readings.filter { it.atMs >= from && (step == null || step(it.attenuationDb) == step) }.mapNotNull { it.rmsDb }
        if (playing.isEmpty()) return null
        val power = playing.sumOf { 10.0.pow(it / 10.0) } / playing.size
        return (10 * log10(power)).toFloat()
    }

    companion object {
        /** A volume to the nearest tenth of a decibel, so readings at the same one are found together. */
        private fun step(attenuationDb: Double): Int = kotlin.math.round(attenuationDb * 10).toInt()

        const val WINDOW_MS = 30_000L

        /** Longer than this between readings is a gap, not music: the analyser reads many times a second. */
        const val MAX_GAP_MS = 1_000L

        /** Quieter than any music, so below it is taken as nothing playing. */
        const val SILENT_DB = -60f

        /** How far the line may stray from the estimate, so one odd reading can't send it off the graph. */
        const val MAX_BELOW_DB = 30.0
        const val MAX_ABOVE_DB = 15.0

        const val BAND_STEP_MS = 250L

        /** The spread of one stretch's readings over [SHORT_TERM_MS] before each step. */
        fun spread(run: List<Reading>): List<Band> {
            val out = ArrayList<Band>()
            if (run.isEmpty()) return out
            val times = ArrayList<Long>()
            var t = (run.first().atMs / BAND_STEP_MS + 1) * BAND_STEP_MS
            while (t < run.last().atMs) {
                times += t
                t += BAND_STEP_MS
            }
            times += run.last().atMs
            var from = 0
            var to = 0
            for (at in times) {
                while (to < run.size && run[to].atMs <= at) to++
                while (run[from].atMs < at - SHORT_TERM_MS) from++
                val levels = (from until to).map { run[it].rmsDb!! }.sorted()
                if (levels.isEmpty()) continue
                out += Band(at, percentile(levels, 0.10), percentile(levels, 0.25), percentile(levels, 0.5), percentile(levels, 0.75), percentile(levels, 0.90))
            }
            return smooth(out)
        }

        /** Steps either side averaged in, about two seconds across, so a band's edge flows rather than stepping. */
        const val SMOOTH_STEPS = 4

        /**
         * Each band averaged with its neighbours. A percentile jumps when one loud or quiet moment enters or leaves
         * the window, which drew blocky edges (user feedback). Only the newest steps change as more arrives.
         */
        fun smooth(bands: List<Band>): List<Band> = bands.indices.map { i ->
            // Weighted to the nearest, falling off evenly either side, so it rounds a jump off rather than ramping it
            // in a straight line, as a plain average did (user feedback: still not smooth).
            val from = maxOf(0, i - SMOOTH_STEPS)
            val to = minOf(bands.size - 1, i + SMOOTH_STEPS)
            fun mean(f: (Band) -> Float): Float {
                var sum = 0.0
                var weights = 0.0
                for (j in from..to) {
                    val weight = (SMOOTH_STEPS + 1 - kotlin.math.abs(j - i)).toDouble()
                    sum += f(bands[j]) * weight
                    weights += weight
                }
                return (sum / weights).toFloat()
            }
            Band(bands[i].atMs, mean { it.lowDb }, mean { it.lowerDb }, mean { it.middleDb }, mean { it.upperDb }, mean { it.highDb })
        }

        /** The level below which [fraction] of the sorted [levels] lie, between readings where it falls between. */
        fun percentile(levels: List<Float>, fraction: Double): Float {
            val at = fraction * (levels.size - 1)
            val below = at.toInt()
            val above = minOf(below + 1, levels.size - 1)
            return (levels[below] + (levels[above] - levels[below]) * (at - below)).toFloat()
        }

        const val SHORT_TERM_MS = 3_000L
        /** How much is kept before the window: the 3 seconds a point looks back over, and the smoothing's reach. */
        const val KEPT_BEFORE_MS = SHORT_TERM_MS + (SMOOTH_STEPS + 1) * BAND_STEP_MS

        /** How far above the line the sound has to be before Safe volume's ring stirs, and where it's at its largest. */
        const val RING_FROM_DB = 3.0
        const val RING_FULL_DB = 12.0

        /**
         * How far Safe volume's ring opens, from 0 at rest to 1, for sound [aboveDb] over the 3-second line. Small rises
         * leave it still, as music is always a decibel or two either side of its line and following that made it jitter
         * (user request). It starts from nothing at the edge, so a rise just past it doesn't make the ring jump.
         */
        fun ringShare(aboveDb: Double): Float = ((aboveDb - RING_FROM_DB) / (RING_FULL_DB - RING_FROM_DB)).coerceIn(0.0, 1.0).toFloat()

        /** The likely level at the ear for a reading: the estimate, moved by how far the music is from its average. */
        fun atEar(estimateDb: Double, rmsDb: Float, averageDb: Float): Double =
            estimateDb + (rmsDb - averageDb).toDouble().coerceIn(-MAX_BELOW_DB, MAX_ABOVE_DB)
    }
}
