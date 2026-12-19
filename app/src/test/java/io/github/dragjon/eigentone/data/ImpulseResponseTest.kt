package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Convolver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ImpulseResponseTest {
    private fun wav(rate: Int, channels: List<FloatArray>, bits: Int = 16, float: Boolean = false): ByteArray {
        val frames = channels[0].size
        val bytesPer = bits / 8
        val data = frames * channels.size * bytesPer
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(0x46464952).putInt(36 + data).putInt(0x45564157)
        b.putInt(0x20746d66).putInt(16).putShort((if (float) 3 else 1).toShort()).putShort(channels.size.toShort())
        b.putInt(rate).putInt(rate * channels.size * bytesPer).putShort((channels.size * bytesPer).toShort()).putShort(bits.toShort())
        b.putInt(0x61746164).putInt(data)
        for (f in 0 until frames) for (c in channels) {
            when {
                float -> b.putFloat(c[f])
                bits == 16 -> b.putShort((c[f] * 32767).toInt().toShort())
                bits == 24 -> { val v = (c[f] * 8388607).toInt(); b.put(v.toByte()).put((v shr 8).toByte()).put((v shr 16).toByte()) }
            }
        }
        return b.array()
    }

    @Test
    fun readsSixteenTwentyFourAndFloat() {
        val x = floatArrayOf(0f, 0.5f, -0.25f)
        for ((bits, float) in listOf(16 to false, 24 to false, 32 to true)) {
            val w = ImpulseResponse.parseWav(wav(44_100, listOf(x), bits, float))
            assertEquals(44_100, w.rate)
            assertArrayEquals(x, w.channels[0], 1e-3f)
        }
    }

    @Test
    fun mapsLayouts() {
        val ch = List(14) { i -> FloatArray(4) { i.toFloat() } }
        val hesuvi = ImpulseResponse.paths(ImpulseResponse.Wav(48_000, ch))
        assertEquals(0f, hesuvi[Convolver.LL]!![0])
        assertEquals(1f, hesuvi[Convolver.LR]!![0])
        assertEquals(8f, hesuvi[Convolver.RL]!![0])
        assertEquals(7f, hesuvi[Convolver.RR]!![0])
        val stereo = ImpulseResponse.paths(ImpulseResponse.Wav(48_000, ch.take(2)))
        assertNull(stereo[Convolver.LR])
        assertEquals(1f, stereo[Convolver.RR]!![0])
    }

    @Test
    fun trimsSilenceAndLevelsAnImpulseToUnity() {
        val x = FloatArray(4800).also { it[1000] = 0.25f }
        val p = ImpulseResponse.prepare(wav(48_000, listOf(x), float = true, bits = 32))
        // Starts just before the impulse, ends just after it.
        assertTrue(p.frames < 40)
        // A lone impulse passes everything evenly, so it's levelled to 1.
        assertEquals(1f, p.paths[0]!!.maxOf { kotlin.math.abs(it) }, 0.01f)
    }

    @Test
    fun resamplesKeepingATonesLevel() {
        val from = 44_100
        val tone = FloatArray(from) { kotlin.math.sin(2 * Math.PI * 1000 * it / from).toFloat() }
        val y = ImpulseResponse.resample(tone, from, 48_000)
        assertEquals(48_000, y.size)
        val peak = y.copyOfRange(1000, 47_000).maxOf { kotlin.math.abs(it) }
        assertEquals(1f, peak, 0.02f)
    }

    @Test
    fun capsTheLength() {
        val x = FloatArray(48_000 * 4) { if (it % 100 == 0) 0.5f else 0f }
        val p = ImpulseResponse.prepare(wav(48_000, listOf(x), float = true, bits = 32))
        assertTrue(p.seconds <= ImpulseResponse.MAX_S + 0.001)
    }

    @Test
    fun encodesAndDecodes() {
        val p = ImpulseResponse.Paths(arrayOf(floatArrayOf(1f, 2f), null, null, floatArrayOf(3f)))
        val back = ImpulseResponse.decode(ImpulseResponse.encode(p))
        assertArrayEquals(floatArrayOf(1f, 2f), back.paths[0], 0f)
        assertNull(back.paths[1])
        assertArrayEquals(floatArrayOf(3f, 0f), back.paths[3], 0f)
    }
}

class BuiltInStudioTest {
    @Test
    fun builtInsPrepareAsTrueStereoAndLevelled() {
        for (name in Studio.BUILT_INS) {
            val bytes = java.io.File("src/main/assets/studio/$name.wav").readBytes()
            val p = ImpulseResponse.prepare(bytes)
            // All four paths, the far ear quieter than the near one.
            assertTrue(p.paths.all { it != null })
            val near = p.paths[Convolver.LL]!!.maxOf { kotlin.math.abs(it) }
            val far = p.paths[Convolver.LR]!!.maxOf { kotlin.math.abs(it) }
            assertTrue("$name near $near far $far", near > far * 2)
            assertTrue(p.seconds < 0.31)
        }
    }
}

class RealPlacesTest {
    @Test
    fun everyRealPlaceHasItsFileAndLoads() {
        for (place in StudioLibrary.real) {
            val file = java.io.File("src/main/assets/studio/real_${place.key}.wav")
            assertTrue("${place.key} missing", file.isFile)
            val p = ImpulseResponse.prepare(file.readBytes())
            assertTrue(place.key, p.frames > 0 && p.seconds <= ImpulseResponse.MAX_S + 0.001)
        }
    }
}
