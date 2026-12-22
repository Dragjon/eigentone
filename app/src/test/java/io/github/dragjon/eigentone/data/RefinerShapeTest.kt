package io.github.dragjon.eigentone.data

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Refine my sound with listeners unlike its own model: one with a taste as research finds them, mostly bass and
 * treble, answering noisily, and one with no preference at all. Its results were poor for both (user report).
 */
class RefinerShapeTest {
    private fun harmanTaste(r: Random): List<Double> {
        val bass = (r.nextDouble() * 2 - 1) * 4.0
        val treble = (r.nextDouble() * 2 - 1) * 3.0
        return Refiner.FREQS.map { f -> bass / (1 + (f / 120.0) * (f / 120.0)) + treble / (1 + (5000.0 / f) * (5000.0 / f)) }
    }

    private fun session(seed: Int, taste: List<Double>?, sharpness: Double): List<Double> {
        val refiner = Refiner(seed.toLong())
        val r = Random(seed * 31 + 7)
        while (!refiner.isDone) {
            val pair = refiner.current!!
            refiner.choose(
                if (taste == null) {
                    if (r.nextDouble() < 0.2) Choice.NO_PREFERENCE else if (r.nextBoolean()) Choice.A else Choice.B
                } else {
                    fun score(x: List<Double>) = -0.08 * sharpness * x.indices.sumOf { (x[it] - taste[it]) * (x[it] - taste[it]) }
                    val p = Refiner.probabilities(score(pair.a) - score(pair.b), 0.6)
                    val u = r.nextDouble()
                    if (u < p[0]) Choice.A else if (u < p[0] + p[1]) Choice.B else Choice.NO_PREFERENCE
                },
            )
        }
        return refiner.result()
    }

    private fun rms(x: List<Double>, y: List<Double> = List(x.size) { 0.0 }) = sqrt(x.indices.sumOf { (x[it] - y[it]) * (x[it] - y[it]) } / x.size)

    @Test
    fun `a bass and treble taste is found, even from noisy answers`() {
        val r = Random(99)
        val tastes = List(30) { harmanTaste(r) }
        val untouched = tastes.map { rms(it) }.average()
        val noisy = tastes.mapIndexed { i, t -> rms(session(i + 1, t, 0.4), t) }.average()
        val steady = tastes.mapIndexed { i, t -> rms(session(i + 1, t, 1.0), t) }.average()
        // Before, 1.01 and 0.80 dB off, against 1.11 dB for leaving the sound alone.
        assertTrue("noisy listeners left %.2f dB off, untouched %.2f".format(noisy, untouched), noisy < 0.65 && noisy < untouched * 0.6)
        assertTrue("steady listeners left %.2f dB off".format(steady), steady < 0.45)
    }

    @Test
    fun `answers with no preference behind them give little change`() {
        val size = (1..30).map { rms(session(it, null, 1.0)) }.average()
        // Before, a 1.8 dB curve made of noise.
        assertTrue("a %.2f dB curve from guesses".format(size), size < 1.3)
    }

    @Test
    fun `level matching turns a bass boost down by about what it adds to loudness`() {
        // A-weighting counted 63 Hz 26 dB down and barely turned a bass boost down, so it played louder and won.
        val boosted = Refiner.apply(BuiltIns.flat.tone, listOf(4.0, 4.0, 3.0, 1.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0))
        val matched = SoundFinder.levelMatched(BuiltIns.flat, boosted, BuiltIns.flat, autoHeadroom = false)
        // What A-weighting would have turned it down by: its loudness rise, weighted as it was.
        val filters = Processing.presetFilters(BuiltIns.flat.copy(tone = boosted))
        fun aLoudness(curve: (Double) -> Double): Double {
            var w = 0.0
            var t = 0.0
            for (i in 0..400) {
                val f = io.github.dragjon.eigentone.dsp.Eq.logFreq(i / 400.0)
                val k = Math.pow(10.0, Processing.aWeightDb(f) / 10)
                w += k * Math.pow(10.0, curve(f) / 10)
                t += k
            }
            return 10 * kotlin.math.log10(w / t)
        }
        val aDown = aLoudness { io.github.dragjon.eigentone.dsp.Eq.curveDb(filters, it) } - aLoudness { 0.0 }
        assertTrue("turned down %.2f dB, A-weighting %.2f".format(-matched.tone.trimDb, aDown), -matched.tone.trimDb > 0.5 && -matched.tone.trimDb > aDown * 2)
    }
}
