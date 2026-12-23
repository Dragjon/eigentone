package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterChannel
import io.github.dragjon.eigentone.dsp.FilterType
import io.github.dragjon.eigentone.dsp.GraphicEq
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow

/** What full-scale music could do with these settings. */
enum class ClipRisk {
    NONE,

    /** Peaks go over, and the limiter holds them back, which can flatten them slightly. */
    HELD,

    /** Peaks go over with nothing to stop them, so they can distort. */
    CLIPPING,
}

data class EffectState(val name: String, val on: Boolean)

data class PeakEstimate(val peakDb: Double, val risk: ClipRisk)

/** What the audio effect should do right now. */
data class ProcessingTarget(
    val filters: List<Filter>,
    val inputDb: Double,
    val limiter: Boolean,
    val nightMode: Double,
    val effectEnabled: Boolean,
    val limiterThresholdDb: Double = -1.0,
    val surround: Double = 0.0,
    val leveller: Double = 0.0,
    /** Differs from [filters], which is then the left ear, only while ear correction is on. */
    val rightFilters: List<Filter> = filters,
    /** What the compressor does, once night mode, the leveller and manual settings are resolved. */
    val dynamics: Compressor = Compressor(),
    val tamers: Tamers = Tamers(),
    val limiterSettings: LimiterSettings = LimiterSettings(),
)

/** Turns the user's settings into the final processing. Pure, so it can be unit tested. */
object Processing {
    const val MAX_TONE_DB = 12.0

    private const val SHELF_Q = 0.71
    private const val VOCALS_HZ = 2500.0
    private const val VOCALS_Q = 0.7

    fun toneFilters(
        bassDb: Double,
        trebleDb: Double,
        vocalsDb: Double = 0.0,
        bassHz: Double = Tone.DEFAULT_BASS_HZ,
    ): List<Filter> = listOfNotNull(
        if (bassDb != 0.0) Filter(-1, FilterType.LOW_SHELF, bassHz, bassDb, SHELF_Q) else null,
        if (trebleDb != 0.0) Filter(-2, FilterType.HIGH_SHELF, 8000.0, trebleDb, SHELF_Q) else null,
        if (vocalsDb != 0.0) Filter(-6, FilterType.BELL, VOCALS_HZ, vocalsDb, VOCALS_Q) else null,
    )

    /**
     * Equal-loudness compensation for this volume, as one curve, from the ISO 226 contours. [usualDb] is the
     * volume, in dB below full, where nothing is added.
     */
    fun loudnessFilters(attenuationDb: Double, strength: Double, usualDb: Double = EqualLoudness.DEFAULT_USUAL_DB): List<Filter> =
        curveFilter(LOUDNESS_CURVE_ID, EqualLoudness.correction(EqualLoudness.quieter(attenuationDb, usualDb), strength))

    /** A shelf with an adjustable corner, for shaping the low end independently of the preset. */
    fun bassTunerFilters(gainDb: Double, freqHz: Double): List<Filter> =
        if (gainDb != 0.0) listOf(Filter(-5, FilterType.LOW_SHELF, freqHz, gainDb, SHELF_Q)) else emptyList()

    /** How much to turn the left channel down. Balance towards the right (above 0) makes the left quieter. */
    fun leftTrimDb(balance: Double): Double = sideTrimDb(balance)

    /** How much to turn the right channel down. Balance towards the left (below 0) makes the right quieter. */
    fun rightTrimDb(balance: Double): Double = sideTrimDb(-balance)

    private fun sideTrimDb(amount: Double): Double =
        if (amount <= 0) 0.0 else 20 * log10(kotlin.math.max(1.0 - amount, MIN_SIDE_LEVEL))

    /**
     * The preset's own sound, which the faders sit on: its filters, an imported curve and a headphone
     * target, at the preset's strength. Not the faders or the tone controls, which are changes on top.
     */
    fun fixedFilters(preset: Preset): List<Filter> {
        val tone = preset.tone
        val filterScale = tone.strength * tone.correction
        return scaled(preset, preset.filters.filter { it.channel == FilterChannel.BOTH }) +
            curveFilter(IMPORTED_CURVE_ID, tone.importedCurve, filterScale) +
            curveFilter(TARGET_CURVE_ID, HeadphoneTargets.change(HeadphoneTarget.of(tone.targetId), tone.correctionInfo), filterScale)
    }

    /** The preset's filters at its strength and correction amount, with an unused pass dropped. */
    private fun scaled(preset: Preset, filters: List<Filter>): List<Filter> {
        val tone = preset.tone
        val filterScale = tone.strength * tone.correction
        return filters.map { filter ->
            if (filterScale != 1.0 && filter.type.hasGain) filter.copy(gainDb = filter.gainDb * filterScale) else filter
        }.filterNot { tone.correction == 0.0 && !it.type.hasGain }
    }

    /**
     * Filters set to one channel only, as left and right. They're left out of [presetFilters], which
     * is the sound both channels share, and added to each side by [channelFilters].
     */
    fun sidedFilters(preset: Preset): Pair<List<Filter>, List<Filter>> {
        val sided = scaled(preset, preset.filters.filter { it.channel != FilterChannel.BOTH })
        return sided.filter { it.channel == FilterChannel.LEFT } to sided.filter { it.channel == FilterChannel.RIGHT }
    }

    /** The ranges the preset's dynamic filters watch, in filter order, which is the order they get bands in. */
    fun dynamicRanges(preset: Preset): List<DynamicRange> =
        if (preset.tone.strength == 0.0 || preset.tone.correction == 0.0) emptyList() else preset.filters
            .filter { it.enabled && it.canBeDynamic && it.dynamic != null }
            .map { f ->
                val d = f.dynamic!!.clamped()
                val range = f.dynamicRange()
                DynamicRange(
                    f.id, range.start, range.endInclusive,
                    CompressorBand(thresholdDb = d.thresholdDb, ratio = d.ratio, attackMs = DYNAMIC_ATTACK_MS, releaseMs = DYNAMIC_RELEASE_MS),
                )
            }

    /** Everything a preset contributes: its filters and its tone adjustments. */
    fun presetFilters(preset: Preset): List<Filter> {
        val tone = preset.tone
        val scale = tone.strength
        return fixedFilters(preset) +
            GraphicEq.filters(
                GraphicEq.normalized(tone.graphicDb, tone.graphicBands).map { it * scale },
                tone.graphicBands,
            ) +
            bassTunerFilters(tone.bassTunerDb * scale, tone.bassTunerHz) +
            toneFilters(tone.bassDb * scale, tone.trebleDb * scale, tone.vocalsDb * scale, tone.bassHz)
    }

    /** The room to use, which steps aside for Bypass and for tests that need the plain sound. */
    fun reverbFor(state: AppState, suspended: Boolean): ReverbRoom =
        if (!state.enabled || state.bypass || suspended) ReverbRoom.OFF else state.current.tone.reverb

    /**
     * The preset, an app's preset layered over it, and loudness compensation, which follows the volume and the output
     * rather than the preset.
     */
    fun effectiveFilters(state: AppState, attenuationDb: Double, outputKey: String = ""): List<Filter> =
        presetFilters(state.current) + layerFilters(state) +
            if (state.loudness) loudnessFilters(attenuationDb, state.loudnessStrengthFor(outputKey), state.usualVolumeDb(outputKey)) else emptyList()

    /**
     * What the playing app's preset adds over the device's, by [AppState.stackMethod]. Only its curve: its faders,
     * filters, tone controls and correction, at its own strength. Its compressor, width, reverb and tamers aren't
     * used, since Android gives Eigentone one of each, so the device's preset keeps those. Adding is exact, so its
     * filters are used as they are; the other ways need both curves, so they're worked out point by point as one
     * curve over the device's.
     */
    fun layerFilters(state: AppState): List<Filter> {
        val layer = state.appLayer() ?: return emptyList()
        val own = presetFilters(layer).filter { it.enabled }
        if (state.stackMethod == StackMethod.ADD) return own.map { it.copy(id = LAYER_ID_OFFSET - kotlin.math.abs(it.id)) }
        val base = presetFilters(state.current)
        val points = List(LAYER_POINTS + 1) { i ->
            val hz = Eq.logFreq(i.toDouble() / LAYER_POINTS)
            val device = Eq.curveDb(base, hz)
            ShapePoint(hz, state.stackMethod.combine(device, Eq.curveDb(own, hz)) - device)
        }
        return curveFilter(LAYER_CURVE_ID, points)
    }

    /** What the playing app's preset adds to the level, combined with the device preset's the same way as the curve. */
    fun layerLevelDb(state: AppState): Double {
        val layer = state.appLayer() ?: return 0.0
        val device = preampOf(state.current)
        return state.stackMethod.combine(device, preampOf(layer)) - device
    }

    /**
     * A preset's level belongs to its correction, so turning the correction down takes the matching
     * level change with it. Otherwise removing a correction would leave the sound needlessly quiet.
     */
    fun preampOf(preset: Preset): Double = preset.preampDb * preset.tone.correction

    /** The level going into the EQ for this preset, including any preview trim and an app preset's level over it. */
    /**
     * The level automatic headroom holds the preamp to, or null when the preamp is what's heard. Headroom keeps the
     * level at minus the largest boost at most, so anywhere above that the slider moved and nothing changed (user
     * report: above 0 dB, and it holds as much below 0 when the largest boost is bigger).
     */
    fun heldPreampDb(state: AppState): Double? {
        val preamp = preampOf(state.current)
        if (!state.autoHeadroom) return null
        val held = Eq.inputGainDb(presetFilters(state.current), preamp, autoHeadroom = true)
        return held.takeIf { it < preamp - 0.05 }
    }

    fun inputOf(preset: Preset, filters: List<Filter>, autoHeadroom: Boolean, layerDb: Double = 0.0): Double =
        Eq.inputGainDb(filters, preampOf(preset) + layerDb, autoHeadroom) + preset.tone.trimDb

    private fun curveFilter(id: Int, points: List<ShapePoint>, scale: Double = 1.0): List<Filter> =
        if (points.isEmpty() || scale == 0.0) {
            emptyList()
        } else {
            listOf(Filter(id, FilterType.CURVE, curve = points.map { it.hz to it.db * scale }))
        }

    /** The whole preset as one curve including its level, in the form other EQ apps can read. */
    fun exportCurve(preset: Preset): List<ShapePoint> {
        val filters = presetFilters(preset)
        val level = preampOf(preset)
        return List(EXPORT_POINTS) { i ->
            val hz = kotlin.math.round(Eq.logFreq(i.toDouble() / (EXPORT_POINTS - 1)))
            ShapePoint(hz, Eq.curveDb(filters, hz) + level)
        }
    }

    /**
     * Each channel's filters, when they differ: ear correction for this output and stereo width. Null
     * when both channels get the same sound.
     */
    fun channelFilters(
        state: AppState,
        outputKey: String,
        filters: List<Filter>,
        /** False while real width runs through shell access, which replaces the EQ's leaning. */
        leanWidth: Boolean = true,
    ): Pair<List<Filter>, List<Filter>>? {
        val ears = state.earsFor(outputKey)?.takeIf { it.enabled }
        val width = state.current.tone.surround.takeIf { it > 0.0 && !state.phoneSurround && leanWidth }
        val (onlyLeft, onlyRight) = sidedFilters(state.current)
        if (ears == null && width == null && onlyLeft.isEmpty() && onlyRight.isEmpty()) return null
        val (sharedLeft, sharedRight) = if (ears == null) filters to filters else earCurves(filters, ears)
        val left = sharedLeft + onlyLeft
        val right = sharedRight + onlyRight
        if (width == null) return left to right
        val (leanLeft, leanRight) = StereoWidth.curves(width)
        return (left + curveFilter(WIDTH_CURVE_ID, leanLeft)) to (right + curveFilter(WIDTH_CURVE_ID, leanRight))
    }

    /**
     * The main effects and whether each is on, for the top of the screen. The compressor's place shows
     * whichever of night mode, the compressor or the leveller is really running.
     */
    fun effectStates(state: AppState, outputKey: String, scheduledNight: Boolean = false): List<EffectState> {
        val active = activeEffects(state, outputKey, scheduledNight)
        val dynamics = active.firstOrNull { it == "Night" || it == "Comp" || it == "Level" }
        val space = active.firstOrNull { it == "Width" || it == "Surround" }
        return buildList {
            add(EffectState(dynamics ?: "Comp", dynamics != null))
            add(EffectState(space ?: if (state.phoneSurround) "Surround" else "Width", space != null))
            add(EffectState("Ears", "Ears" in active))
            add(EffectState("Reverb", "Reverb" in active))
            if ("Tame" in active) add(EffectState("Tame", true))
        }
    }

    /** What the shell helper is running now, which only the engine knows, for [stripEffects]. */
    data class ShellRunning(val mono: Boolean = false, val width: Boolean = false, val crossfeed: Boolean = false, val studio: Boolean = false)

    /**
     * Every effect for the status strip, in the order the sound passes through them (as the audio chain in Settings
     * draws it), each on only while it's really acting on the sound. The strip shows the ones that are on, since with
     * this many a row of off icons said little (user decision).
     */
    fun stripEffects(state: AppState, outputKey: String, scheduledNight: Boolean, shell: ShellRunning): List<EffectState> {
        val live = state.enabled && !state.bypass
        val active = activeEffects(state, outputKey, scheduledNight)
        val dynamics = active.firstOrNull { it == "Night" || it == "Comp" || it == "Level" }
        val kind = state.widthKind
        return buildList {
            add(EffectState("Mono", live && shell.mono))
            if (kind == WidthKind.REAL) add(EffectState("Width", live && shell.width))
            add(EffectState("Crossfeed", live && shell.crossfeed))
            add(EffectState("Studio", live && shell.studio))
            add(EffectState("Reverb", "Reverb" in active))
            add(EffectState("Ears", "Ears" in active))
            add(EffectState("Quiet", live && state.loudness))
            if (kind == WidthKind.GENTLE) add(EffectState("Width", "Width" in active))
            add(EffectState("Tame", "Tame" in active))
            add(EffectState(dynamics ?: "Comp", dynamics != null))
            if (kind == WidthKind.PHONE) add(EffectState("Surround", "Surround" in active))
        }
    }

    /**
     * Short names for what's changing the sound right now, for the top of the screen. The compressor
     * entries follow [Dynamics.resolve], so something that's on but overridden isn't listed.
     */
    fun activeEffects(state: AppState, outputKey: String, scheduledNight: Boolean = false): List<String> {
        if (!state.enabled || state.bypass) return emptyList()
        val tone = state.current.tone
        return buildList {
            when {
                state.nightMode > 0.001 || scheduledNight -> add("Night")
                tone.compressor.enabled -> add("Comp")
                state.leveller > 0.001 -> add("Level")
            }
            if (tone.harshTamer > 0.0 || tone.boomTamer > 0.0) add("Tame")
            if (tone.surround > 0.0) add(if (state.phoneSurround) "Surround" else "Width")
            if (state.earsFor(outputKey)?.enabled == true) add("Ears")
            if (tone.reverb != ReverbRoom.OFF) add("Reverb")
        }
    }

    /**
     * The highest level these settings could reach with music at full scale. It's worked out from the
     * settings, because Android doesn't report levels from inside the effect, so it's a worst case
     * rather than a measurement of what's playing.
     */
    fun peakEstimate(state: AppState, attenuationDb: Double, outputKey: String, scheduledNight: Boolean): PeakEstimate {
        val target = target(state, attenuationDb, scheduledNight, outputKey)
        if (state.bypass || !target.effectEnabled) return PeakEstimate(Double.NEGATIVE_INFINITY, ClipRisk.NONE)
        var peak = Double.NEGATIVE_INFINITY
        for (filters in listOf(target.filters, target.rightFilters)) {
            for (i in 0..PEAK_STEPS) {
                val hz = Eq.logFreq(i.toDouble() / PEAK_STEPS)
                val level = Eq.curveDb(filters, hz) + target.inputDb
                val out = if (target.dynamics.enabled) Dynamics.bandAt(target.dynamics, hz).outputDb(level) else level
                peak = maxOf(peak, out)
            }
        }
        val risk = when {
            peak <= OVER_MARGIN_DB -> ClipRisk.NONE
            target.limiter -> ClipRisk.HELD
            else -> ClipRisk.CLIPPING
        }
        return PeakEstimate(peak, risk)
    }

    /** The preset as ordinary filters, or null if it uses faders or a curve, which filters can't express. */
    fun exportFilters(preset: Preset): List<Filter>? =
        presetFilters(preset).takeIf { list -> list.isNotEmpty() && list.all { Eq.canExport(it) } && preset.filters.all { it.channel == FilterChannel.BOTH } }

    /** Each ear's filters: the same sound, plus that ear's own correction. */
    fun earCurves(filters: List<Filter>, ears: EarCorrection): Pair<List<Filter>, List<Filter>> =
        (filters + curveFilter(EAR_CURVE_ID, ears.left)) to (filters + curveFilter(EAR_CURVE_ID, ears.right))

    fun target(
        state: AppState,
        attenuationDb: Double,
        scheduledNight: Boolean = false,
        outputKey: String = "",
        leanWidth: Boolean = true,
    ): ProcessingTarget {
        val filters = effectiveFilters(state, attenuationDb, outputKey)
        val layerDb = layerLevelDb(state)
        // The volume between Android's steps. It's volume, not part of the sound, so Bypass keeps it too.
        val volume = state.volumeTrimDb.coerceAtMost(0.0)
        val input = inputOf(state.current, filters, state.autoHeadroom, layerDb)
        val night = if (scheduledNight) maxOf(state.nightMode, state.nightSchedule.amount) else state.nightMode
        val dynamics = Dynamics.resolve(night, state.leveller, state.current.tone.compressor, input + volume)
        if (!state.bypass) {
            val channels = channelFilters(state, outputKey, filters, leanWidth)
            val (left, right) = channels ?: (filters to filters)
            // One level for both ears. Separate levels would shift the balance across every frequency.
            val shared = if (channels == null) {
                input
            } else {
                min(inputOf(state.current, left, state.autoHeadroom, layerDb), inputOf(state.current, right, state.autoHeadroom, layerDb))
            }
            // Night mode and the leveller follow the level the effect really gives the compressor.
            val dynamics = if (shared == input) dynamics else Dynamics.resolve(night, state.leveller, state.current.tone.compressor, shared + volume)
            return ProcessingTarget(
                left, shared + volume, state.limiter,
                nightMode = night,
                effectEnabled = true,
                limiterThresholdDb = state.limiterThresholdDb,
                limiterSettings = state.limiterSettings(),
                // Only the phone's own effect needs this. Stereo width is already in the channels' filters.
                surround = if (state.phoneSurround) state.current.tone.surround else 0.0,
                leveller = state.leveller,
                rightFilters = right,
                dynamics = dynamics,
                tamers = Tamers(
                    state.current.tone.harshTamer,
                    state.current.tone.boomTamer,
                    state.current.tone.bassCharacter,
                    (state.current.tone.bassDb * state.current.tone.strength).coerceAtLeast(0.0),
                    dynamicRanges(state.current),
                    inputDb = shared + volume,
                ),
            )
        }
        if (!state.matchBypass) {
            // Still on while the volume sits between steps, only to turn it down; otherwise out of the way entirely.
            return ProcessingTarget(emptyList(), volume, limiter = false, nightMode = 0.0, effectEnabled = volume < 0.0)
        }
        // Flat sound at about the same loudness as the EQ, so comparisons aren't swayed by volume.
        // Never boosted, because a flat signal already peaks at full scale.
        return ProcessingTarget(
            filters = emptyList(),
            inputDb = min(0.0, estimatedLoudnessDb(filters, input, dynamics)) + volume,
            limiter = state.limiter,
            nightMode = 0.0,
            effectEnabled = true,
            limiterThresholdDb = state.limiterThresholdDb,
            limiterSettings = state.limiterSettings(),
        )
    }

    /**
     * Approximate perceived level change on average music ([musicDb]), K-weighted as ITU-R BS.1770 measures programme
     * loudness. Pink noise stood in for music before. It has far more treble, so a treble boost was turned down too
     * far and a bass boost too little: pairs meant to be equally loud were 1.1 dB apart on average, 3.3 at most
     * (docs/research/listening-tests.md). A-weighting was used before that. It counts 63 Hz 26 dB down, where music at listening
     * level is only about 3 dB down, so a bass boost was barely turned down to match. The side with more bass played
     * louder, and "louder sounds better" steered every comparison: a listener who always picked the louder side got
     * +5 dB of bass and a 5 dB scooped middle from Refine my sound (user report of poor results).
     */
    fun estimatedLoudnessDb(filters: List<Filter>, inputDb: Double, compressor: Compressor = Compressor()): Double {
        var weighted = 0.0
        var total = 0.0
        for (i in 0..LOUDNESS_STEPS) {
            val freq = Eq.logFreq(i.toDouble() / LOUDNESS_STEPS)
            val weight = LOUDNESS_WEIGHTS[i]
            val level = Eq.curveDb(filters, freq) + inputDb
            weighted += weight * 10.0.pow((level + Dynamics.gainDb(compressor, freq, level)) / 10)
            total += weight
        }
        return 10 * log10(weighted / total)
    }

    /** K-weighting, in dB, at [f]: ITU-R BS.1770's two filters, as specified at 48 kHz. */
    fun kWeightDb(f: Double): Double {
        fun biquadDb(b0: Double, b1: Double, b2: Double, a1: Double, a2: Double): Double {
            val w = 2 * Math.PI * f / 48000.0
            val c1 = kotlin.math.cos(w)
            val c2 = kotlin.math.cos(2 * w)
            val s1 = kotlin.math.sin(w)
            val s2 = kotlin.math.sin(2 * w)
            val num = (b0 + b1 * c1 + b2 * c2).pow(2) + (b1 * s1 + b2 * s2).pow(2)
            val den = (1 + a1 * c1 + a2 * c2).pow(2) + (a1 * s1 + a2 * s2).pow(2)
            return 10 * log10(num / den)
        }
        return biquadDb(1.53512485958697, -2.69169618940638, 1.19839281085285, -1.69065929318241, 0.73248077421585) +
            biquadDb(1.0, -2.0, 1.0, -1.99004745483398, 0.99007225036621)
    }

    /**
     * How much average music has at [f] beside pink noise, in dB, level at 1 kHz. Read off the average spectrum of
     * commercial recordings from 1950 to 2010 (Pestana, Ma and Reiss, AES 135, figure 1). Brighter and duller music
     * comes within half a decibel of the loudness this gives.
     */
    fun musicDb(f: Double): Double = GraphicEq.interpolate(MUSIC_SPECTRUM, f)

    private val MUSIC_SPECTRUM = listOf(
        20.0 to -26.0, 31.0 to -21.0, 40.0 to -13.0, 50.0 to -5.0, 70.0 to 4.5, 100.0 to 6.0, 200.0 to 5.0, 500.0 to 2.0,
        1000.0 to 0.0, 2000.0 to -3.0, 4000.0 to -6.0, 5000.0 to -9.0, 8000.0 to -11.0, 10000.0 to -13.0, 13000.0 to -19.0,
        16000.0 to -26.0, 20000.0 to -34.0,
    )

    /** What each step of the spectrum adds to loudness: how much music has there, by how much it counts. */
    private val LOUDNESS_WEIGHTS: DoubleArray by lazy {
        DoubleArray(LOUDNESS_STEPS + 1) { i -> Eq.logFreq(i.toDouble() / LOUDNESS_STEPS).let { 10.0.pow((kWeightDb(it) + musicDb(it)) / 10) } }
    }

    /** How much the ear counts each frequency for hearing risk, in dB: A-weighting, IEC 61672, as dBA limits use. */
    fun aWeightDb(f: Double): Double {
        val f2 = f * f
        val numerator = 12194.0 * 12194.0 * f2 * f2
        val denominator = (f2 + 20.6 * 20.6) *
            kotlin.math.sqrt((f2 + 107.7 * 107.7) * (f2 + 737.9 * 737.9)) *
            (f2 + 12194.0 * 12194.0)
        return 20 * log10(numerator / denominator) + 2.0
    }

    private const val MIN_SIDE_LEVEL = 0.001
    private const val DYNAMIC_ATTACK_MS = 10.0
    private const val DYNAMIC_RELEASE_MS = 150.0
    private const val LOUDNESS_STEPS = 120
    private const val EXPORT_POINTS = 127
    private const val PEAK_STEPS = 240
    private const val OVER_MARGIN_DB = 0.5
    private const val IMPORTED_CURVE_ID = -101
    private const val LOUDNESS_CURVE_ID = -3
    private const val TARGET_CURVE_ID = -104
    private const val EAR_CURVE_ID = -102
    private const val WIDTH_CURVE_ID = -103
    private const val LAYER_CURVE_ID = -105
    /** An app preset's own filters get ids below this, so they never share one with the device preset's. */
    private const val LAYER_ID_OFFSET = -1000
    /** How finely a combined layer is worked out: a 24th of an octave across the range. */
    private const val LAYER_POINTS = 240
}
