package io.github.dragjon.eigentone.dsp

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class ConvolverTest {
    private fun direct(x: FloatArray, h: FloatArray?): FloatArray {
        val y = FloatArray(x.size)
        if (h == null) return y
        for (n in x.indices) {
            var s = 0.0
            for (k in h.indices) if (n - k >= 0) s += h[k] * x[n - k]
            y[n] = s.toFloat()
        }
        return y
    }

    @Test
    fun fftRoundTrips() {
        val fft = Fft(64)
        val r = Random(1)
        val re = FloatArray(64) { r.nextFloat() }
        val im = FloatArray(64) { r.nextFloat() }
        val a = re.copyOf(); val b = im.copyOf()
        fft.transform(re, im)
        fft.transform(re, im, inverse = true)
        for (i in 0 until 64) {
            assertEquals(a[i], re[i], 1e-5f)
            assertEquals(b[i], im[i], 1e-5f)
        }
    }

    @Test
    fun matchesDirectConvolutionOnEveryPath() {
        val r = Random(7)
        val block = 16
        val ll = FloatArray(70) { r.nextFloat() - 0.5f }
        val lr = FloatArray(9) { r.nextFloat() - 0.5f }
        val rl: FloatArray? = null
        val rr = FloatArray(33) { r.nextFloat() - 0.5f }
        val conv = Convolver(arrayOf(ll, lr, rl, rr), block)
        val blocks = 12
        val inL = FloatArray(block * blocks) { r.nextFloat() - 0.5f }
        val inR = FloatArray(block * blocks) { r.nextFloat() - 0.5f }
        val outL = FloatArray(inL.size)
        val outR = FloatArray(inL.size)
        val oL = FloatArray(block); val oR = FloatArray(block)
        for (b in 0 until blocks) {
            conv.process(inL.copyOfRange(b * block, b * block + block), inR.copyOfRange(b * block, b * block + block), oL, oR)
            oL.copyInto(outL, b * block); oR.copyInto(outR, b * block)
        }
        val wantL = direct(inL, ll).zip(direct(inR, rl).toList()) { a, b -> a + b }
        val wantR = direct(inL, lr).zip(direct(inR, rr).toList()) { a, b -> a + b }
        for (i in inL.indices) {
            assertEquals("left $i", wantL[i], outL[i], 1e-4f)
            assertEquals("right $i", wantR[i], outR[i], 1e-4f)
        }
    }
}

class StudioStreamTest {
    private fun run(s: StudioStream, input: FloatArray, chunks: List<Int>): FloatArray {
        val buf = input.copyOf()
        var at = 0
        var c = 0
        while (at < buf.size) {
            val n = minOf(chunks[c++ % chunks.size], buf.size - at)
            val part = buf.copyOfRange(at, at + n)
            s.process(part, n)
            part.copyInto(buf, at)
            at += n
        }
        return buf
    }

    /** Each ear: the sum of each channel convolved with its path, directly. */
    private fun direct(paths: Array<FloatArray?>, input: FloatArray): FloatArray {
        val frames = input.size / 2
        val out = FloatArray(input.size)
        for (t in 0 until frames) for (path in 0 until 4) {
            val h = paths[path] ?: continue
            val from = if (path == 0 || path == 1) 0 else 1
            val to = if (path == 0 || path == 2) 0 else 1
            var acc = 0f
            for (k in h.indices) if (t - k >= 0) acc += h[k] * input[(t - k) * 2 + from]
            out[t * 2 + to] += acc
        }
        return out
    }

    /** Started from the sound the stage has been holding back, the plain sound carries on with nothing skipped. */
    @Test
    fun primedItCarriesOnFromTheHeldBackSound() {
        val s = StudioStream(arrayOf(floatArrayOf(0.5f), null, null, floatArrayOf(0.5f)), block = 8, threaded = false, head = 4)
        s.mix = 0f
        s.prime(floatArrayOf(1f, 2f, 3f, 4f), floatArrayOf(-1f, -2f, -3f, -4f))
        val input = FloatArray(16) { i -> if (i % 2 == 0) 5f + i / 2 else -(5f + i / 2) }
        s.process(input, input.size)
        for (t in 0 until 8) {
            assertEquals(1f + t, input[t * 2], 1e-4f)
            assertEquals(-(1f + t), input[t * 2 + 1], 1e-4f)
        }
    }

    @Test
    fun dryAtNoMixIsTheInputAHeadBlockLate() {
        val s = StudioStream(arrayOf(floatArrayOf(0.5f), null, null, floatArrayOf(0.5f)), block = 8, threaded = false, head = 4, fadeIn = false)
        s.mix = 0f
        val input = FloatArray(64) { it.toFloat() }
        val buf = run(s, input, listOf(6, 10, 2, 46))
        for (i in 8 until 64) assertEquals(input[i - 8], buf[i], 1e-4f)
    }

    @Test
    fun aLongResponseIsExactlyTheDirectConvolution() {
        val rnd = java.util.Random(3)
        // Longer than the head, so the tail is used, and of an odd length.
        val paths = arrayOf<FloatArray?>(
            FloatArray(77) { rnd.nextFloat() - 0.5f }, FloatArray(50) { rnd.nextFloat() - 0.5f },
            null, FloatArray(13) { rnd.nextFloat() - 0.5f },
        )
        val input = FloatArray(1200) { rnd.nextFloat() - 0.5f }
        val want = direct(paths, input)
        for (threaded in listOf(false, true)) {
            val s = StudioStream(paths, block = 16, threaded = threaded, head = 4, fadeIn = false)
            s.mix = 1f
            val got = run(s, input, listOf(24, 6, 30, 2))
            s.close()
            // A head block of 4 frames is 8 interleaved samples.
            for (i in 8 until input.size) assertEquals("threaded=$threaded at $i", want[i - 8], got[i], 1e-4f)
        }
    }
}
