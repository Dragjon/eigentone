package io.github.dragjon.eigentone.dsp

import io.github.dragjon.eigentone.data.ImpulseResponse
import io.github.dragjon.eigentone.data.StudioLibrary
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10
import kotlin.random.Random

/**
 * Studio as loud as the plain sound at every mix, as heard. A straight blend lost up to 3.5 dB between the ends, and
 * levelling that weighed every frequency the same left rooms up to 2.7 dB quiet (both measured on every room).
 */
class StudioLevelTest {
    private fun pink(n: Int, seed: Int): FloatArray {
        val r = Random(seed); var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
        return FloatArray(n) {
            val w = r.nextDouble(-1.0, 1.0)
            b0 = 0.99765 * b0 + w * 0.0990460; b1 = 0.96300 * b1 + w * 0.2965164; b2 = 0.57000 * b2 + w * 1.0526913
            ((b0 + b1 + b2 + w * 0.1848) * 0.05).toFloat()
        }
    }

    private fun level(paths: Array<FloatArray?>, mix: Float, wide: Boolean): Double {
        val frames = 48000 * 10
        val l = pink(frames, 1); val r = if (wide) pink(frames, 2) else l
        val buf = FloatArray(frames * 2) { if (it % 2 == 0) l[it / 2] else r[it / 2] }
        val s = StudioStream(paths, threaded = false, fadeIn = false).apply { this.mix = mix }
        var i = 0
        while (i < buf.size) { val n = minOf(960, buf.size - i); val c = buf.copyOfRange(i, i + n); s.process(c, n); c.copyInto(buf, i); i += n }
        s.close()
        // Loudness-weighted (BS.1770's K weighting), skipping the first 5 s so the longest echo has built up.
        fun k(x: FloatArray, stride: Int, off: Int): DoubleArray {
            val a = kw(); val y = DoubleArray(frames); var z = DoubleArray(8)
            for (f in 0 until frames) { var v = x[f * stride + off].toDouble()
                for (s in 0..1) { val c = a[s]; val o = c[0] * v + z[s * 4] ; 
                    val zz = z; val b0 = c[0]; val b1 = c[1]; val b2 = c[2]; val a1 = c[3]; val a2 = c[4]
                    val out = b0 * v + zz[s * 4]; zz[s * 4] = b1 * v - a1 * out + zz[s * 4 + 1]; zz[s * 4 + 1] = b2 * v - a2 * out; v = out }
                y[f] = v }
            return y
        }
        val ol = k(buf, 2, 0); val or = k(buf, 2, 1); val il = k(l, 1, 0); val ir = k(r, 1, 0)
        var out = 0.0; var inp = 0.0
        for (f in 48000 * 5 until frames) { out += ol[f] * ol[f] + or[f] * or[f]; inp += il[f] * il[f] + ir[f] * ir[f] }
        return 10 * log10(out / inp)
    }

    /** BS.1770 K weighting at 48 kHz: a high shelf, then a high-pass. Each as b0, b1, b2, a1, a2. */
    private fun kw() = arrayOf(
        doubleArrayOf(1.53512485958697, -2.69169618940638, 1.19839281085285, -1.69065929318241, 0.73248077421585),
        doubleArrayOf(1.0, -2.0, 1.0, -1.99004745483398, 0.99007225036621),
    )

    @Test
    fun everyDesignedRoomMakesSound() {
        // The Arena's speakers were so far away its direct sound missed the reflections' window, and it was silent.
        for (room in StudioLibrary.rooms) {
            val paths = ImpulseResponse.levelled(ImpulseResponse.trimmed(room.design.render()))
            assertTrue(room.key, paths.any { p -> p != null && p.any { it != 0f } })
        }
    }

    @Test
    fun studioIsAsLoudAsThePlainSoundAtEveryMix() {
        val rooms = listOf(
            "forest" to ImpulseResponse.prepare(java.io.File("src/main/assets/studio/real_forest.wav").readBytes()).paths,
            "speakers_room" to ImpulseResponse.prepare(java.io.File("src/main/assets/studio/speakers_room.wav").readBytes()).paths,
            "arena" to ImpulseResponse.levelled(ImpulseResponse.trimmed(StudioLibrary.rooms.first { it.key == "arena" }.design.render())),
        )
        for ((key, paths) in rooms) for (mix in floatArrayOf(0.25f, 0.5f, 0.75f, 1f)) {
            val centre = level(paths, mix, false)
            val wide = level(paths, mix, true)
            assertTrue("$key at $mix: centre $centre dB", kotlin.math.abs(centre) < 1.0)
            assertTrue("$key at $mix: wide $wide dB", kotlin.math.abs(wide) < 1.0)
            assertTrue("$key at $mix: average", kotlin.math.abs((centre + wide) / 2) < 0.5)
        }
    }

    /**
     * Studio coming on mid-song. Fed at full from its first sample, the room answered the sudden start with a click
     * about 20 dB over anything two low tones should leave up there (user report).
     */
    @Test
    fun studioComesOnWithoutAClick() {
        val n = 48000
        val x = FloatArray(n + 64) { (0.35 * kotlin.math.cos(2 * Math.PI * 60 * it / 48000) + 0.2 * kotlin.math.cos(2 * Math.PI * 230 * it / 48000)).toFloat() }
        for (room in listOf("real_atrium", "real_basement", "real_big_living_room", "real_swimming_pool", "speakers_near")) {
            val s = StudioStream(ImpulseResponse.prepare(java.io.File("src/main/assets/studio/$room.wav").readBytes()).paths, threaded = false)
            s.mix = 1f
            s.prime(x.copyOfRange(0, 64), x.copyOfRange(0, 64))
            val buf = FloatArray(n * 2) { x[64 + it / 2] }
            s.process(buf, buf.size)
            s.close()
            // Three high-passes at about 2 kHz leave only a click of two low tones.
            var y = DoubleArray(n) { buf[it * 2].toDouble() }
            repeat(3) {
                val o = DoubleArray(n)
                for (j in 1 until n) o[j] = 0.79 * (o[j - 1] + y[j] - y[j - 1])
                y = o
            }
            val loudest = 20 * log10((200 until n).maxOf { kotlin.math.abs(y[it]) })
            assertTrue("$room: $loudest dBFS", loudest < -62)
        }
    }
}
