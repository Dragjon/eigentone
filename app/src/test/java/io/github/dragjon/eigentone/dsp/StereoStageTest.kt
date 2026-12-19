package io.github.dragjon.eigentone.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** Crossfeed as the shell stage runs it, on tones panned hard left. */
class StereoStageTest {
    private val rate = 48000

    /** Levels in dB of the left and right ears for a tone of [hz] at [left] and [right], after the stage. */
    private fun ears(hz: Double, left: Float, right: Float, cross: Float, blend: Float = 0f, widen: Float = 0f): Pair<Double, Double> {
        val stage = StereoStage(rate)
        val frames = rate // One second, the first half let settle.
        val buffer = FloatArray(frames * 2) { i ->
            val s = (0.5 * sin(2 * PI * hz * (i / 2) / rate)).toFloat()
            if (i % 2 == 0) s * left else s * right
        }
        // Small chunks, as the stage reads them.
        var at = 0
        while (at < buffer.size) {
            val n = minOf(256, buffer.size - at)
            val chunk = buffer.copyOfRange(at, at + n)
            stage.process(chunk, n, blend, widen, cross)
            chunk.copyInto(buffer, at)
            at += n
        }
        fun level(channel: Int): Double {
            var sum = 0.0
            for (f in frames / 2 until frames) sum += buffer[f * 2 + channel].toDouble().let { it * it }
            return 10 * log10(sum / (frames / 2) + 1e-30)
        }
        val input = 20 * log10(0.5 / sqrt(2.0))
        return (level(0) - input) to (level(1) - input)
    }

    @Test fun offPassesTheSoundThroughUntouched() {
        val stage = StereoStage(rate)
        val sound = FloatArray(512) { sin(it * 0.37f) * if (it % 2 == 0) 0.8f else 0.1f }
        val out = sound.copyOf()
        stage.process(out, out.size, 0f, 0f, 0f)
        for (i in sound.indices) assertEquals(sound[i], out[i], 1e-6f)
    }

    @Test fun fullCrossfeedSendsLowsToTheFarEar() {
        val (near, far) = ears(100.0, 1f, 0f, cross = 1f)
        // Without crossfeed the far ear hears nothing. At full it's bs2b's strongest, 4.5 dB below the near ear.
        assertTrue("far ear ${far - near} dB below", far - near in -5.0..-4.0)
        assertTrue("near ear $near dB", near in -5.0..-3.0)
    }

    @Test fun highsStayOnTheirOwnSide() {
        val (near, far) = ears(8000.0, 1f, 0f, cross = 1f)
        assertTrue("far ear ${far - near} dB below", far - near < -25.0)
        assertEquals(0.0, near, 0.3)
    }

    @Test fun moreCrossfeedFeedsMore() {
        val (_, weak) = ears(100.0, 1f, 0f, cross = 0.3f)
        val (_, strong) = ears(100.0, 1f, 0f, cross = 1f)
        assertTrue("$weak then $strong", strong > weak + 6.0)
    }

    @Test fun centredSoundIsUntouched() {
        for (hz in listOf(60.0, 1000.0, 8000.0)) {
            val (l, r) = ears(hz, 1f, 1f, cross = 1f)
            assertEquals(0.0, l, 0.01)
            assertEquals(0.0, r, 0.01)
        }
    }

    @Test fun worksAlongsideWidening() {
        val (near, far) = ears(100.0, 1f, 0f, cross = 1f, widen = 1f)
        assertTrue("far ear ${far - near} dB below", far - near in -12.0..-6.0)
    }
}
