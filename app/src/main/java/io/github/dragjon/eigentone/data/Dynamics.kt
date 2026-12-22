package io.github.dragjon.eigentone.data

import kotlin.math.abs
import kotlin.math.pow
import kotlinx.serialization.Serializable

/** One frequency range of the compressor. */
@Serializable
data class CompressorBand(
    val enabled: Boolean = true,
    val thresholdDb: Double = -24.0,
    val ratio: Double = 2.0,
    val attackMs: Double = 20.0,
    val releaseMs: Double = 200.0,
    val kneeDb: Double = 6.0,
    val makeupDb: Double = 0.0,
) {
    /**
     * The level that comes out for a steady level going in, using the standard soft-knee curve. It's
     * for showing the setting. Real audio also depends on attack and release.
     */
    fun outputDb(inputDb: Double): Double {
        if (!enabled) return inputDb
        val over = inputDb - thresholdDb
        val compressed = when {
            kneeDb > 0 && 2 * abs(over) <= kneeDb -> {
                val into = over + kneeDb / 2
                inputDb + (1 / ratio - 1) * into * into / (2 * kneeDb)
            }
            over <= 0 -> inputDb
            else -> thresholdDb + over / ratio
        }
        return compressed + makeupDb
    }

    /** Keeps values from a backup, or anywhere else outside the app, in the range the controls allow. */
    fun clamped() = copy(
        thresholdDb = limit(thresholdDb, CompressorBand().thresholdDb, Dynamics.THRESHOLD_DB),
        ratio = limit(ratio, CompressorBand().ratio, Dynamics.RATIO),
        attackMs = limit(attackMs, CompressorBand().attackMs, Dynamics.ATTACK_MS),
        releaseMs = limit(releaseMs, CompressorBand().releaseMs, Dynamics.RELEASE_MS),
        kneeDb = limit(kneeDb, CompressorBand().kneeDb, Dynamics.KNEE_DB),
        makeupDb = limit(makeupDb, CompressorBand().makeupDb, Dynamics.MAKEUP_DB),
    )

    private fun limit(value: Double, fallback: Double, range: ClosedFloatingPointRange<Double>) =
        if (value.isFinite()) value.coerceIn(range) else fallback
}

/** A three-band compressor. The crossovers set where the bands meet. */
@Serializable
data class Compressor(
    val enabled: Boolean = false,
    val lowCrossoverHz: Double = 200.0,
    val highCrossoverHz: Double = 2500.0,
    val low: CompressorBand = CompressorBand(),
    val mid: CompressorBand = CompressorBand(),
    val high: CompressorBand = CompressorBand(),
) {
    val bands: List<CompressorBand> get() = listOf(low, mid, high)

    /** With every threshold moved by [db], to follow the music after the preamp. */
    fun shifted(db: Double): Compressor = if (db == 0.0) this else copy(
        low = low.copy(thresholdDb = low.thresholdDb + db),
        mid = mid.copy(thresholdDb = mid.thresholdDb + db),
        high = high.copy(thresholdDb = high.thresholdDb + db),
    )

    fun withBand(index: Int, band: CompressorBand) = when (index) {
        0 -> copy(low = band)
        1 -> copy(mid = band)
        else -> copy(high = band)
    }

    fun clamped() = copy(
        lowCrossoverHz = lowCrossoverHz.takeIf { it.isFinite() }?.coerceIn(Dynamics.LOW_CROSSOVER_HZ) ?: 200.0,
        highCrossoverHz = highCrossoverHz.takeIf { it.isFinite() }?.coerceIn(Dynamics.HIGH_CROSSOVER_HZ) ?: 2500.0,
        low = low.clamped(),
        mid = mid.clamped(),
        high = high.clamped(),
    )
}

data class CompressorStyle(val name: String, val compressor: Compressor)

/**
 * How added bass behaves over time. Natural is a plain lift. Punch lets each hit through and then eases
 * the tail, so kicks stand out. Sustain catches each hit and brings up the tail, so bass is fuller and
 * longer. Designed starting points, not measurements.
 */
@Serializable
enum class BassCharacter { NATURAL, PUNCH, SUSTAIN }

/** How strongly to hold back each range, from 0 for off to 1, and how the added bass behaves. */
data class Tamers(
    val harsh: Double = 0.0,
    val boom: Double = 0.0,
    val bass: BassCharacter = BassCharacter.NATURAL,
    /** How much bass the tone adds, in dB. The character only shapes bass that's been added. */
    val bassAmount: Double = 0.0,
    /** Ranges that dynamic filters turn down when loud, in the order they get a band. */
    val dynamic: List<DynamicRange> = emptyList(),
    /**
     * How far the effect turns the music up or down before the compressor sees it, from the preamp and headroom. The
     * tamers' thresholds move by it, so they watch the music's own level: at a full-scale threshold, a preset turned
     * down 6 dB left the boom tamer with little loud enough to act on (user report).
     */
    val inputDb: Double = 0.0,
)

/** A range a dynamic filter watches, with how it reacts. [id] is the filter's, for showing whether it got a band. */
data class DynamicRange(val id: Int, val lowHz: Double, val highHz: Double, val band: CompressorBand)

/** The limiter's settings, as Android's limiter takes them. */
@Serializable
data class LimiterSettings(
    val attackMs: Double = 1.0,
    val releaseMs: Double = 60.0,
    val ratio: Double = 10.0,
    val thresholdDb: Double = -1.0,
    val postGainDb: Double = 0.0,
) {
    /**
     * Keeps every value in range. Post-gain can't lift the limited peaks past full scale, which is where
     * it would start to clip, so the ceiling never goes above 0 dB.
     */
    fun clamped(): LimiterSettings {
        val threshold = thresholdDb.takeIf { it.isFinite() }?.coerceIn(-12.0, 0.0) ?: -1.0
        return LimiterSettings(
            attackMs = attackMs.takeIf { it.isFinite() }?.coerceIn(0.1, 50.0) ?: 1.0,
            releaseMs = releaseMs.takeIf { it.isFinite() }?.coerceIn(10.0, 1000.0) ?: 60.0,
            ratio = ratio.takeIf { it.isFinite() }?.coerceIn(1.0, 50.0) ?: 10.0,
            thresholdDb = threshold,
            postGainDb = postGainDb.takeIf { it.isFinite() }?.coerceIn(0.0, -threshold) ?: 0.0,
        )
    }

    /** The loudest a peak can come out. */
    val ceilingDb: Double get() = thresholdDb + postGainDb
}

/** One band as the audio effect receives it. */
data class PlannedBand(val cutoffHz: Double, val band: CompressorBand, val active: Boolean)

object Dynamics {
    val THRESHOLD_DB = -60.0..0.0
    val RATIO = 1.0..20.0
    val ATTACK_MS = 0.5..200.0
    val RELEASE_MS = 10.0..2000.0
    val KNEE_DB = 0.0..24.0
    val MAKEUP_DB = 0.0..12.0

    // These can't meet, so the bands always stay in order, which the audio engine requires.
    val LOW_CROSSOVER_HZ = 40.0..800.0
    val HIGH_CROSSOVER_HZ = 1000.0..12000.0

    private const val ACTIVE = 0.001

    /**
     * What a band that should do nothing receives. Android's effect keeps each band's on or off flag but
     * never checks it, so once any band is active it compresses all of them with whatever they hold. At a
     * ratio of 1:1 with no makeup, the result is the same as the input at every level.
     */
    private val UNTOUCHED = CompressorBand(enabled = false, thresholdDb = 0.0, ratio = 1.0, makeupDb = 0.0)

    /** The full set of bands, which leaves room for the tamers beside the compressor's three. */
    const val FULL_BANDS = 6

    /** For a phone that refuses more, which keeps the compressor but can't offer the tamers. */
    const val BASIC_BANDS = 3

    const val BOOM_TOP_HZ = 110.0
    const val HARSH_LOW_HZ = 4000.0
    const val HARSH_HIGH_HZ = 9000.0
    private const val TOP_HZ = 24000.0
    private const val SPARE_FROM_HZ = 20000.0

    /** Low thresholds, because a single narrow range holds much less level than the whole of the music. */
    fun harshBand(amount: Double) = CompressorBand(
        thresholdDb = -22.0 - HARSH_DEPTH_DB * amount,
        ratio = 1.5 + HARSH_RATIO * amount,
        attackMs = 3.0,
        releaseMs = 80.0,
    )

    fun boomBand(amount: Double) = CompressorBand(
        thresholdDb = -14.0 - BOOM_DEPTH_DB * amount,
        ratio = 1.5 + BOOM_RATIO * amount,
        attackMs = 15.0,
        releaseMs = 150.0,
    )

    /**
     * How much further than the compressor a tamer goes, at full, where both share a band. Taking the stronger of
     * the two instead left the boom tamer doing nothing below about half beside the Punchy compressor (user report),
     * so a tamer now always tightens the compressor's own band by its amount.
     */
    private const val BOOM_DEPTH_DB = 12.0
    private const val BOOM_RATIO = 2.5
    private const val HARSH_DEPTH_DB = 14.0
    private const val HARSH_RATIO = 3.5

    /**
     * Combines the compressor and the tamers into the bands the effect has. Where both apply, the band
     * does the stronger of the two, and keeps the compressor's makeup. Always gives exactly [slots] bands
     * in rising order, because the effect's band count is fixed when it's created and can't have gaps.
     */
    fun plan(compressor: Compressor, tamers: Tamers, slots: Int = FULL_BANDS): List<PlannedBand> {
        val harsh = if (slots >= FULL_BANDS) tamers.harsh else 0.0
        val boom = if (slots >= FULL_BANDS) tamers.boom else 0.0
        val character = if (slots >= FULL_BANDS) characterBand(tamers) else null
        // The compressor's crossovers only matter while it runs, which leaves their room to dynamic filters otherwise.
        val edges = if (compressor.enabled) sortedSetOf(compressor.lowCrossoverHz, compressor.highCrossoverHz) else sortedSetOf()
        if (boom > ACTIVE || character != null) edges += BOOM_TOP_HZ
        if (harsh > ACTIVE) {
            edges += HARSH_LOW_HZ
            edges += HARSH_HIGH_HZ
        }
        val placed = placedDynamics(edges, tamers.dynamic, slots)
        placed.forEach { range ->
            if (range.lowHz > LOWEST_HZ) edges += range.lowHz
            if (range.highHz < SPARE_FROM_HZ) edges += range.highHz
        }
        // Spare slots go above hearing. Splitting an audible band would change how it compresses, because
        // a narrower band carries less level and so crosses the threshold less often.
        val spare = slots - edges.size - 1
        val cutoffs = edges.toList() +
            List(spare) { SPARE_FROM_HZ * (TOP_HZ / SPARE_FROM_HZ).pow(it.toDouble() / spare) } +
            TOP_HZ
        return cutoffs.mapIndexed { i, top ->
            val bottom = if (i == 0) LOWEST_HZ else cutoffs[i - 1]
            val own = bandAt(compressor, kotlin.math.sqrt(bottom * top))
            val ownActive = compressor.enabled && own.enabled
            val inBoom = top <= BOOM_TOP_HZ && (boom > ACTIVE || character != null)
            val inHarsh = !inBoom && harsh > ACTIVE && bottom >= HARSH_LOW_HZ && top <= HARSH_HIGH_HZ
            val fixedTamer = when {
                inBoom -> lowBand(boom, character, tamers.inputDb)
                inHarsh -> harshBand(harsh).let { it.copy(thresholdDb = it.thresholdDb + tamers.inputDb) }
                else -> null
            }
            // A dynamic filter shapes every band inside its range. Where it overlaps something else, the stronger wins.
            // A dynamic filter's threshold is measured against the music before the preamp, as the compressor's is.
            val tamer = placed.filter { covers(it, bottom, top) }
                .map { it.band.copy(thresholdDb = it.band.thresholdDb + tamers.inputDb) }
                .fold(fixedTamer) { acc, b -> if (acc == null) b else stronger(acc, b) }
            val band = when {
                tamer == null -> own
                !ownActive -> tamer
                else -> {
                    // A tamer goes further than the compressor by its amount, so every amount is heard.
                    val (depth, more) = when {
                        inBoom && boom > ACTIVE -> BOOM_DEPTH_DB * boom to BOOM_RATIO * boom
                        inHarsh -> HARSH_DEPTH_DB * harsh to HARSH_RATIO * harsh
                        else -> 0.0 to 0.0
                    }
                    own.copy(
                        thresholdDb = minOf(own.thresholdDb - depth, tamer.thresholdDb),
                        ratio = maxOf(own.ratio + more, tamer.ratio),
                        // Punch works by letting each hit's start through, so its slower attack is kept.
                        attackMs = if (inBoom && character != null && tamers.bass == BassCharacter.PUNCH) maxOf(own.attackMs, tamer.attackMs)
                            else minOf(own.attackMs, tamer.attackMs),
                        releaseMs = minOf(own.releaseMs, tamer.releaseMs),
                        // A bass character brings back what it takes. Left out, choosing one beside the compressor or
                        // night mode only turned the bass down.
                        makeupDb = if (inBoom && character != null) (own.makeupDb + character.makeupDb).coerceAtMost(MAKEUP_DB.endInclusive) else own.makeupDb,
                    )
                }
            }
            val active = ownActive || tamer != null
            PlannedBand(top, if (active) band else UNTOUCHED, active)
        }
    }

    private const val LOWEST_HZ = 20.0
    private const val EDGE_SLACK_HZ = 0.01

    /** Whether a band lies inside a dynamic range. Ranges reaching the ends of hearing take the outermost bands too. */
    private fun covers(range: DynamicRange, bottom: Double, top: Double): Boolean {
        val low = if (range.lowHz <= LOWEST_HZ) LOWEST_HZ else range.lowHz
        val high = if (range.highHz >= SPARE_FROM_HZ) TOP_HZ else range.highHz
        return bottom >= low - EDGE_SLACK_HZ && top <= high + EDGE_SLACK_HZ
    }

    /** The harder-working of two bands: lower threshold, higher ratio and faster timing. */
    private fun stronger(a: CompressorBand, b: CompressorBand) = a.copy(
        thresholdDb = minOf(a.thresholdDb, b.thresholdDb),
        ratio = maxOf(a.ratio, b.ratio),
        attackMs = minOf(a.attackMs, b.attackMs),
        releaseMs = minOf(a.releaseMs, b.releaseMs),
    )

    /**
     * The dynamic filters that get bands, in order, while each one's edges still fit beside what's already
     * there. A phone with only the basic bands has no room for any.
     */
    fun placedDynamics(taken: Set<Double>, dynamic: List<DynamicRange>, slots: Int = FULL_BANDS): List<DynamicRange> {
        if (slots < FULL_BANDS) return emptyList()
        val edges = taken.toSortedSet()
        return dynamic.filter { range ->
            val needed = listOfNotNull(range.lowHz.takeIf { it > LOWEST_HZ }, range.highHz.takeIf { it < SPARE_FROM_HZ }).filterNot { it in edges }
            // One band always sits above the last edge, so there's room for slots - 1 edges in all.
            if (edges.size + needed.size <= slots - 1) {
                edges += needed
                true
            } else {
                false
            }
        }
    }

    /** Which dynamic filters get a band with these settings, for saying so beside one that doesn't. */
    fun placedIds(compressor: Compressor, tamers: Tamers, slots: Int = FULL_BANDS): Set<Int> {
        val edges = if (compressor.enabled) mutableSetOf(compressor.lowCrossoverHz, compressor.highCrossoverHz) else mutableSetOf()
        if (tamers.boom > ACTIVE || characterBand(tamers) != null) edges += BOOM_TOP_HZ
        if (tamers.harsh > ACTIVE) {
            edges += HARSH_LOW_HZ
            edges += HARSH_HIGH_HZ
        }
        return placedDynamics(edges, tamers.dynamic, slots).map { it.id }.toSet()
    }

    /** How hard the bass character shapes the bass that's been added, in dB of added bass. */
    private const val CHARACTER_FULL_DB = 6.0
    private const val PUNCH_MAKEUP_PER_DB = 0.5
    private const val SUSTAIN_MAKEUP_PER_DB = 0.6
    private const val MAX_CHARACTER_MAKEUP_DB = 6.0

    /**
     * The band that gives added bass its character, or null for a plain lift. Punch has a slow attack, so a
     * hit's start gets through before the tail is eased, then makeup brings the level back, which leaves
     * the hit standing out. Sustain catches each hit at once and lets go slowly, then makeup lifts the
     * tail, which fills the bass out.
     */
    fun characterBand(tamers: Tamers): CompressorBand? {
        if (tamers.bass == BassCharacter.NATURAL || tamers.bassAmount <= ACTIVE) return null
        val depth = (tamers.bassAmount / CHARACTER_FULL_DB).coerceIn(0.0, 1.0)
        return when (tamers.bass) {
            BassCharacter.PUNCH -> CompressorBand(
                thresholdDb = -20.0 - 10.0 * depth,
                ratio = 1.5 + 2.0 * depth,
                attackMs = 30.0,
                releaseMs = 90.0,
                makeupDb = (tamers.bassAmount * PUNCH_MAKEUP_PER_DB).coerceAtMost(MAX_CHARACTER_MAKEUP_DB) * depth,
            )
            BassCharacter.SUSTAIN -> CompressorBand(
                thresholdDb = -24.0 - 12.0 * depth,
                ratio = 2.0 + 2.5 * depth,
                attackMs = 3.0,
                releaseMs = 350.0,
                makeupDb = (tamers.bassAmount * SUSTAIN_MAKEUP_PER_DB).coerceAtMost(MAX_CHARACTER_MAKEUP_DB) * depth,
            )
            BassCharacter.NATURAL -> null
        }
    }

    /** The deep bass band: the boom tamer, the bass character, or both, where the tamer's control wins. */
    private fun lowBand(boom: Double, characterAtFull: CompressorBand?, inputDb: Double): CompressorBand {
        val tamer = if (boom > ACTIVE) boomBand(boom).let { it.copy(thresholdDb = it.thresholdDb + inputDb) } else null
        // Sustain's makeup otherwise lifted a preset turned down by its preamp, as night mode's did.
        val character = characterAtFull?.let { it.copy(thresholdDb = it.thresholdDb + inputDb) }
        return when {
            tamer == null -> character!!
            character == null -> tamer
            else -> character.copy(thresholdDb = minOf(character.thresholdDb, tamer.thresholdDb), ratio = maxOf(character.ratio, tamer.ratio))
        }
    }

    /** A typical level for music in a band, used to estimate what compression does to loudness. */
    private const val TYPICAL_LEVEL_DB = -18.0

    private const val MAX_MAKEUP_STEP_DB = 1.5
    private const val MAX_THRESHOLD_STEP_DB = 6.0
    private const val MAX_RATIO_STEP = 1.5

    /**
     * Roughly how much the compressor changes the level at this frequency, for music at a typical level.
     * Real music varies, so this is only good enough for matching loudness, not for measuring it.
     */
    fun gainDb(compressor: Compressor, hz: Double, levelDb: Double): Double {
        if (!compressor.enabled) return 0.0
        val band = bandAt(compressor, hz)
        val input = TYPICAL_LEVEL_DB + levelDb
        return band.outputDb(input) - input
    }

    fun bandAt(compressor: Compressor, hz: Double): CompressorBand = when {
        hz <= compressor.lowCrossoverHz -> compressor.low
        hz <= compressor.highCrossoverHz -> compressor.mid
        else -> compressor.high
    }

    class Step(val bands: List<PlannedBand>, val done: Boolean)

    /**
     * The next bands to send when moving to [target], so a change is a quick fade rather than a jump in level. Works
     * from what was last sent, so a new target simply continues from where the sound is. Timing settings change at
     * once, because they make no sound by themselves.
     *
     * Android forgets how loud every band is whenever any band's edge moves, so a compressor at work lets go at once
     * and then clamps down again, heard as a click on changing preset (user report). So when the edges differ, the
     * bands first fade to doing nothing, the edges move while there's nothing to hear, and the new ones fade in. The
     * tamers and dynamic filters go the same way, as they're bands like the compressor's.
     */
    fun next(sent: List<PlannedBand>?, target: List<PlannedBand>, instant: Boolean = false): Step {
        if (instant || sent == null || sent.size != target.size || sent == target) return Step(target, done = true)
        if (sent.map { it.cutoffHz } == target.map { it.cutoffHz }) return towards(sent, target)
        if (sent.all(::neutral)) {
            val waiting = target.map(::neutralised)
            return if (target.all(::neutral)) Step(target, done = true) else Step(waiting, done = false)
        }
        return Step(towards(sent, sent.map(::neutralised)).bands, done = false)
    }

    /** Whether a band leaves the sound as it is. */
    private fun neutral(planned: PlannedBand) = !planned.active || (planned.band.ratio <= 1.0001 && abs(planned.band.makeupDb) < 1e-4)

    /** The same band doing nothing, ready to fade from or to. */
    private fun neutralised(planned: PlannedBand) =
        if (planned.active) planned.copy(band = planned.band.copy(ratio = 1.0, makeupDb = 0.0)) else planned

    /** A step from [sent] towards [target], with the same edges. A band that's off behaves like one that changes nothing. */
    private fun towards(sent: List<PlannedBand>, target: List<PlannedBand>): Step {
        var steps = 1.0
        fun need(value: Double) {
            steps = maxOf(steps, kotlin.math.ceil(value - 1e-6))
        }
        val pairs = sent.zip(target)
        for ((a, b) in pairs) {
            need(abs(b.band.makeupDb - a.band.makeupDb) / MAX_MAKEUP_STEP_DB)
            need(abs(kotlin.math.ln(b.band.ratio / a.band.ratio)) / kotlin.math.ln(MAX_RATIO_STEP))
            if (a.active && b.active) need(abs(b.band.thresholdDb - a.band.thresholdDb) / MAX_THRESHOLD_STEP_DB)
        }
        if (steps <= 1.0) return Step(target, done = true)

        fun move(from: Double, to: Double) = from + (to - from) / steps
        return Step(
            pairs.map { (a, b) ->
                if (!a.active && !b.active) return@map b
                val shape = if (b.active) b.band else a.band
                PlannedBand(
                    b.cutoffHz,
                    shape.copy(
                        enabled = true,
                        ratio = a.band.ratio * (b.band.ratio / a.band.ratio).pow(1 / steps),
                        makeupDb = move(a.band.makeupDb, b.band.makeupDb),
                        thresholdDb = if (a.active && b.active) move(a.band.thresholdDb, b.band.thresholdDb) else shape.thresholdDb,
                    ),
                    active = true,
                )
            },
            done = false,
        )
    }

    /**
     * What the phone's single compressor should do. Night mode wins, because it protects against
     * sudden loud moments, then the manual compressor, then the leveller.
     *
     * Night mode and the leveller are set to leave music at a typical level as it was, lifting what's quieter and
     * lowering what's louder. [inputDb] is how far the preamp and headroom move the music before the compressor sees
     * it, and their thresholds move with it: at full-scale thresholds, a preset turned down 6 dB came out about 4.5 dB
     * louder at full night mode (user report), as most of the music sat below the point where it's left alone. The
     * manual compressor's thresholds move too, so they're measured against the music before the preamp, and
     * automatic headroom changing as the EQ is edited no longer changes how hard it works (user decision).
     */
    fun resolve(night: Double, leveller: Double, compressor: Compressor, inputDb: Double = 0.0): Compressor = when {
        night > ACTIVE -> amountBased(night, threshold = -30.0, ratio = 3.0, makeup = 9.0, attack = 8.0, release = 120.0, inputDb)
        compressor.enabled -> compressor.clamped().shifted(inputDb)
        leveller > ACTIVE -> amountBased(leveller, threshold = -24.0, ratio = 2.0, makeup = 6.0, attack = 50.0, release = 1000.0, inputDb)
        else -> Compressor()
    }

    /** Night mode reacts quickly to tame sudden moments. The leveller is slow, so it evens out whole passages. */
    private fun amountBased(
        amount: Double,
        threshold: Double,
        ratio: Double,
        makeup: Double,
        attack: Double,
        release: Double,
        inputDb: Double,
    ): Compressor {
        val band = CompressorBand(
            thresholdDb = threshold * amount + inputDb,
            ratio = 1.0 + ratio * amount,
            attackMs = attack,
            releaseMs = release,
            makeupDb = makeup * amount,
        )
        return Compressor(enabled = true, low = band, mid = band, high = band)
    }

    /** Designed starting points to adjust by ear. They aren't measurements or anyone's known settings. */
    val styles = listOf(
        CompressorStyle(
            "Gentle",
            CompressorBand(thresholdDb = -24.0, ratio = 2.0, attackMs = 20.0, releaseMs = 200.0, makeupDb = 2.0).let {
                Compressor(enabled = true, low = it, mid = it, high = it)
            },
        ),
        CompressorStyle(
            "Punchy",
            Compressor(
                enabled = true,
                low = CompressorBand(thresholdDb = -20.0, ratio = 3.0, attackMs = 30.0, releaseMs = 120.0, makeupDb = 3.0),
                mid = CompressorBand(thresholdDb = -22.0, ratio = 2.5, attackMs = 30.0, releaseMs = 150.0, makeupDb = 2.0),
                high = CompressorBand(thresholdDb = -24.0, ratio = 2.0, attackMs = 15.0, releaseMs = 150.0, makeupDb = 1.5),
            ),
        ),
        CompressorStyle(
            "Clear speech",
            Compressor(
                enabled = true,
                low = CompressorBand(thresholdDb = -30.0, ratio = 4.0, attackMs = 10.0, releaseMs = 150.0),
                mid = CompressorBand(thresholdDb = -28.0, ratio = 3.0, attackMs = 5.0, releaseMs = 120.0, makeupDb = 5.0),
                high = CompressorBand(thresholdDb = -30.0, ratio = 2.0, attackMs = 5.0, releaseMs = 120.0, makeupDb = 3.0),
            ),
        ),
    )
}
