package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.GraphicEq
import kotlin.math.round

/**
 * Whether an edited preset still matches its saved one, for the unsaved bar, "edited" labels and the list's marks.
 * Not plain equality, which counted a setting put back as an edit (tester feedback): ten faders that were never set
 * and ten set to 0 dB are the same, the finer faders kept aside while fewer show are only a copy of what's there,
 * and a slider dragged back can land a hair away, 0.6000000238 for 0.6. So both are put in one form first.
 */
object PresetSame {
    /** Finer than any control sets: faders step 0.1 dB, sliders 1 %. */
    private const val PLACES = 1e4

    fun same(a: Preset?, b: Preset?): Boolean = when {
        a == null || b == null -> a == b
        else -> canonical(a) == canonical(b)
    }

    fun edited(saved: Preset?, current: Preset): Boolean = saved != null && !same(saved, current)

    internal fun canonical(p: Preset): Preset {
        val t = p.tone
        val faders = GraphicEq.normalized(t.graphicDb, t.graphicBands).map(::r)
        val flat = GraphicEq.isFlat(faders)
        return p.copy(
            preampDb = r(p.preampDb),
            filters = p.filters.map { f ->
                f.copy(freq = r(f.freq), gainDb = r(f.gainDb), q = r(f.q), dynamic = f.dynamic?.let { it.copy(thresholdDb = r(it.thresholdDb), ratio = r(it.ratio)) })
            },
            tone = t.copy(
                bassDb = r(t.bassDb), bassHz = r(t.bassHz), trebleDb = r(t.trebleDb), vocalsDb = r(t.vocalsDb),
                bassTunerDb = r(t.bassTunerDb), bassTunerHz = r(t.bassTunerHz),
                // Flat faders are the same at any count; otherwise the count matters, as it changes the sound.
                graphicDb = if (flat) emptyList() else faders,
                graphicBands = if (flat) GraphicEq.DEFAULT_BANDS else t.graphicBands,
                graphicDetail = null,
                shape = if (flat) null else t.shape?.let { it.copy(faders = it.faders.map(::r)) },
                surround = r(t.surround), crossfeed = r(t.crossfeed), studioMix = r(t.studioMix), mono = r(t.mono), strength = r(t.strength), correction = r(t.correction),
                // A preview's level match, never saved.
                trimDb = 0.0,
                harshTamer = r(t.harshTamer), boomTamer = r(t.boomTamer),
                reverbAmount = r(t.reverbAmount),
                compressor = t.compressor.let { c -> c.copy(lowCrossoverHz = r(c.lowCrossoverHz), highCrossoverHz = r(c.highCrossoverHz), low = band(c.low), mid = band(c.mid), high = band(c.high)) },
            ),
        )
    }

    private fun band(b: CompressorBand) = b.copy(
        thresholdDb = r(b.thresholdDb), ratio = r(b.ratio), attackMs = r(b.attackMs), releaseMs = r(b.releaseMs),
        kneeDb = r(b.kneeDb), makeupDb = r(b.makeupDb),
    )

    private fun r(v: Double): Double = round(v * PLACES) / PLACES
}
