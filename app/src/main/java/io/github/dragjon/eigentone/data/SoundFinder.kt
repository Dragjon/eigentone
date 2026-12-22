package io.github.dragjon.eigentone.data

/** One quality the listening test asks about. Ranges follow published preference research. */
enum class Trait(val title: String, val question: String) {
    BASS("Bass", "Which has the right amount of bass?"),
    VOCALS("Vocals", "Which makes voices and instruments clearer?"),
    TREBLE("Treble", "Which has the right amount of detail, without being sharp?"),
    SPACE("Space", "Which feels better: more focused, or more spacious?"),
}

enum class Choice { A, B, NO_PREFERENCE }

/** The two versions being compared. */
data class Round(val trait: Trait, val a: Double, val b: Double)

/**
 * A short listening test that settles each [Trait] by A or B choices, in the style of an eye test. The two sides
 * always stay [gaps] apart, so every question can be heard: the answer moves where they sit, not how far apart they
 * are. Halving the gap instead left later questions a dB or so apart, under level matching, and people heard no
 * difference at all (user report). It finds a preference for these headphones and this music, not an objectively
 * best sound.
 *
 * Two answers say which stretch a taste sits in rather than where in it, so the middle of that stretch is what's kept.
 * Keeping the side picked instead could only give 0 or 4 dB, and someone wanting 2 got one or the other. On simulated
 * listeners it lands about a sixth closer, and repeats itself better.
 *
 * "No preference" always moves towards the smaller change, because no audible benefit means no reason
 * to alter the sound.
 */
class SoundFinder(private val base: Tone) {
    // Olive and Welti's listener groups want about 2 dB less or 4-6 dB more bass than Harman's target, so the sides, up
    // to a whole gap either way, reach most of that.
    private val gaps = mapOf(Trait.BASS to 4.0, Trait.VOCALS to 4.0, Trait.TREBLE to 4.0)
    private val traits = Trait.entries
    private var traitIndex = 0
    // Where the two sides of this trait's question sit between, and which of its questions this is.
    private var centre = 0.0
    private var ladderStep = 0
    private var spaceStep = 0
    private var spaceWide = false
    private val answers = mutableMapOf<Trait, Double>()
    private var answered = 0

    /** Everything an answer can change, kept before each one so it can be taken back. */
    private class Past(val trait: Int, val centre: Double, val ladder: Int, val space: Int, val wide: Boolean, val answers: Map<Trait, Double>, val answered: Int)

    private val past = ArrayDeque<Past>()

    /** Takes back the last answer, so its question is asked again. */
    fun undo() {
        val was = past.removeLastOrNull() ?: return
        traitIndex = was.trait
        centre = was.centre
        ladderStep = was.ladder
        spaceStep = was.space
        spaceWide = was.wide
        answers.clear()
        answers += was.answers
        answered = was.answered
    }

    val totalRounds: Int = LADDER_ROUNDS * gaps.size + SPACE_ROUNDS
    val roundNumber: Int get() = answered + 1
    val isDone: Boolean get() = traitIndex >= traits.size

    val current: Round?
        get() {
            val trait = traits.getOrNull(traitIndex) ?: return null
            if (trait == Trait.SPACE) {
                return if (spaceStep == 0) Round(trait, 0.0, SPACE_FIRST) else Round(trait, SPACE_LOW, SPACE_HIGH)
            }
            val half = gaps.getValue(trait) / 2
            return Round(trait, centre - half, centre + half)
        }

    fun choose(choice: Choice) {
        val round = current ?: return
        past.addLast(Past(traitIndex, centre, ladderStep, spaceStep, spaceWide, answers.toMap(), answered))
        answered++
        if (round.trait == Trait.SPACE) {
            chooseSpace(choice)
            return
        }
        val picked = when (choice) {
            Choice.A -> round.a
            Choice.B -> round.b
            // Whichever is the smaller change. On the first question both are, so it's no change at all, and the
            // trait is settled without asking again.
            Choice.NO_PREFERENCE -> if (kotlin.math.abs(round.a) == kotlin.math.abs(round.b)) 0.0
                else if (kotlin.math.abs(round.a) < kotlin.math.abs(round.b)) round.a else round.b
        }
        if (ladderStep == 0 && choice != Choice.NO_PREFERENCE) {
            // The second question sits either side of the one chosen, still a whole gap apart.
            centre = picked
            ladderStep = 1
            return
        }
        if (ladderStep == 0) answered += LADDER_ROUNDS - 1
        // The first answer said which way. The side picked now says how far: past it, or somewhere short of it. No
        // preference between them keeps the smaller change.
        val gap = gaps.getValue(round.trait)
        answers[round.trait] = when {
            ladderStep == 0 -> 0.0
            kotlin.math.abs(picked) >= gap -> kotlin.math.sign(picked) * gap * OUTER
            else -> kotlin.math.sign(centre) * gap * INNER
        }
        traitIndex++
        centre = 0.0
        ladderStep = 0
    }

    private fun chooseSpace(choice: Choice) {
        if (spaceStep == 0) {
            if (choice == Choice.B) {
                spaceWide = true
                spaceStep = 1
            } else {
                // Skips the follow-up, which is why the test can end a question early.
                answered = totalRounds
                answers[Trait.SPACE] = 0.0
                traitIndex++
            }
            return
        }
        answers[Trait.SPACE] = when (choice) {
            Choice.A -> SPACE_LOW
            Choice.B -> SPACE_HIGH
            Choice.NO_PREFERENCE -> SPACE_FIRST
        }
        traitIndex++
    }

    /** The sound with every answer so far, without the comparison in progress. */
    fun result(): Tone = tone(emptyMap())

    /** The sound to play for one side of the current comparison. */
    fun preview(side: Choice): Tone {
        val round = current ?: return result()
        val value = if (side == Choice.B) round.b else round.a
        return tone(mapOf(round.trait to value))
    }

    /** What each answer changed, for the summary. */
    fun answer(trait: Trait): Double = answers[trait] ?: 0.0

    private fun tone(overrides: Map<Trait, Double>): Tone {
        fun value(trait: Trait) = overrides[trait] ?: answers[trait] ?: 0.0
        val bass = value(Trait.BASS)
        return base.copy(
            bassDb = (base.bassDb + bass).coerceIn(-Processing.MAX_TONE_DB, Processing.MAX_TONE_DB),
            // The usual shelf mostly moves the deep bass, under what earbuds and phone speakers give much of, so the
            // test's bass reaches up to where it's heard, and is saved that way. A bass already set keeps its own.
            bassHz = if (bass != 0.0 && base.bassDb == 0.0) BASS_HZ else base.bassHz,
            vocalsDb = (base.vocalsDb + value(Trait.VOCALS)).coerceIn(-Processing.MAX_TONE_DB, Processing.MAX_TONE_DB),
            trebleDb = (base.trebleDb + value(Trait.TREBLE)).coerceIn(-Processing.MAX_TONE_DB, Processing.MAX_TONE_DB),
            surround = if (Trait.SPACE in overrides || Trait.SPACE in answers) value(Trait.SPACE) else base.surround,
        )
    }

    companion object {
        private const val LADDER_ROUNDS = 2

        /** Where a taste is taken to be, in gaps, when the second answer was the larger or the smaller change. */
        private const val OUTER = 0.875
        private const val INNER = 0.25
        private const val SPACE_ROUNDS = 2
        /** Where the test's bass shelf turns, high enough to be heard on earbuds and phone speakers. */
        const val BASS_HZ = 160.0
        private const val SPACE_FIRST = 0.6
        private const val SPACE_LOW = 0.35
        private const val SPACE_HIGH = 0.85

        /**
         * Adjusts the level so both sides of a comparison sound about equally loud. Otherwise the
         * louder one tends to win, whatever its tone. Compared in full against [reference], using the
         * level each would really play at. Only changes a temporary trim, so saving can't keep it.
         * [belowDb] plays it that much under the reference, see [roomFor].
         */
        fun levelMatched(preset: Preset, tone: Tone, reference: Preset, autoHeadroom: Boolean = true, belowDb: Double = 0.0): Preset {
            val candidate = preset.copy(tone = tone.copy(trimDb = 0.0))
            fun loudness(p: Preset): Double {
                val filters = Processing.presetFilters(p)
                return Processing.estimatedLoudnessDb(filters, Processing.inputOf(p, filters, autoHeadroom), p.tone.compressor)
            }
            val goal = loudness(reference) - belowDb
            val filters = Processing.presetFilters(candidate)
            val input = Processing.inputOf(candidate, filters, autoHeadroom)
            fun at(trim: Double) = Processing.estimatedLoudnessDb(filters, input + trim, candidate.tone.compressor)

            val trim = if (candidate.tone.compressor.enabled) {
                // A compressor makes level changes come out smaller, so the answer has to be searched for.
                var low = MIN_TRIM_DB
                var high = MAX_TRIM_UP_DB
                repeat(TRIM_SEARCH_STEPS) {
                    val middle = (low + high) / 2
                    if (at(middle) < goal) low = middle else high = middle
                }
                (low + high) / 2
            } else {
                (goal - at(0.0)).coerceAtMost(MAX_TRIM_UP_DB)
            }
            return candidate.copy(tone = candidate.tone.copy(trimDb = trim))
        }

        /**
         * How far to turn a whole test down so none of [tones] is matched to a level past full scale, for
         * [levelMatched]. A boosted side otherwise peaked about 3 dB over, and the limiter worked on that side only, so
         * the two differed by more than their tone.
         */
        fun roomFor(start: Preset, tones: List<Tone>, autoHeadroom: Boolean): Double {
            fun over(p: Preset): Double {
                val filters = Processing.presetFilters(p)
                val peak = (0..PEAK_POINTS).maxOf { io.github.dragjon.eigentone.dsp.Eq.curveDb(filters, io.github.dragjon.eigentone.dsp.Eq.logFreq(it.toDouble() / PEAK_POINTS)) }
                return (peak + Processing.inputOf(p, filters, autoHeadroom)).coerceAtLeast(0.0)
            }
            // Where the sound itself already goes past, that's how it's played, and what it's compared with.
            val worst = tones.maxOfOrNull { over(levelMatched(start, it, start, autoHeadroom)) } ?: 0.0
            return (worst - over(start)).coerceIn(0.0, MAX_ROOM_DB)
        }
        private const val PEAK_POINTS = 60
        private const val MAX_ROOM_DB = 6.0

        /** Every side the first questions play, for [roomFor]. */
        fun widest(tone: Tone): List<Tone> = listOf(-FIRST_SIDE_DB, FIRST_SIDE_DB, 2 * FIRST_SIDE_DB).flatMap { db ->
            listOf(tone.copy(bassDb = tone.bassDb + db, bassHz = if (tone.bassDb == 0.0) BASS_HZ else tone.bassHz), tone.copy(vocalsDb = tone.vocalsDb + db), tone.copy(trebleDb = tone.trebleDb + db))
        }
        private const val FIRST_SIDE_DB = 2.0

        /**
         * The same sound with its Strength built in, at 100%. Strength scales the faders and tone controls a test moves,
         * so at half strength each pair played at half its size, and at none both sides were the same.
         */
        fun atFullStrength(tone: Tone): Tone {
            val s = tone.strength
            if (s == 1.0) return tone
            return tone.copy(
                strength = 1.0,
                // Never quite none, which would take the preset's passes out too.
                correction = (tone.correction * s).coerceAtLeast(if (tone.correction > 0) 0.001 else 0.0),
                graphicDb = tone.graphicDb.map { it * s },
                graphicDetail = tone.graphicDetail?.let { d -> FaderDetail(d.bands, d.gains.map { it * s }) },
                bassTunerDb = tone.bassTunerDb * s,
                bassDb = tone.bassDb * s,
                trebleDb = tone.trebleDb * s,
                vocalsDb = tone.vocalsDb * s,
            )
        }

        /** A match usually only undoes what headroom took away, and the limiter covers anything beyond. */
        private const val MAX_TRIM_UP_DB = 12.0
        private const val MIN_TRIM_DB = -48.0
        private const val TRIM_SEARCH_STEPS = 14
    }
}
