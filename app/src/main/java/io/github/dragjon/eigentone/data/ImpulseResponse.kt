package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Convolver
import io.github.dragjon.eigentone.dsp.Fft
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Impulse responses for Studio: a WAV read, its channels mapped to the four ways from a channel to an ear, brought to
 * the stage's rate, trimmed, and matched in level, then saved in a small file of Eigentone's own that the shell helper
 * reads. Pure, so it can be unit tested.
 */
object ImpulseResponse {
    const val RATE = 48_000

    /** Longer than this is cut, with a short fade: room for a stone chapel's tail, as long as the phone keeps up. */
    const val MAX_S = 4.0

    /** Kept before the first sound, so a response's own start isn't cut. */
    private const val LEAD_S = 0.0005
    private const val FADE_S = 0.01

    /** Quieter than this, below the loudest sample, counts as silence at either end. */
    private const val SILENT = 1e-4f

    private const val MAGIC = 0x45495231 // "EIR1"

    /** Ways the channels of a file are understood, by count. */
    enum class Layout { MONO, STEREO, TRUE_STEREO, HESUVI }

    class Wav(val rate: Int, val channels: List<FloatArray>)

    /** The four paths, in [Convolver]'s order, any of them null when silent, at [RATE]. */
    class Paths(val paths: Array<FloatArray?>) {
        val frames: Int get() = paths.maxOf { it?.size ?: 0 }
        val seconds: Double get() = frames.toDouble() / RATE
    }

    class Unreadable(message: String) : Exception(message)

    fun layoutOf(channels: Int): Layout? = when (channels) {
        1 -> Layout.MONO
        2 -> Layout.STEREO
        4 -> Layout.TRUE_STEREO
        14 -> Layout.HESUVI
        else -> null
    }

    /** Reads PCM or float WAV, including the extensible kind. */
    fun parseWav(bytes: ByteArray): Wav {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < 12 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) throw Unreadable("not a WAV file")
        var at = 12
        var format = 0; var channels = 0; var rate = 0; var bits = 0
        var dataAt = -1; var dataLen = 0
        while (at + 8 <= bytes.size) {
            val id = b.getInt(at)
            val len = b.getInt(at + 4)
            val body = at + 8
            if (len < 0) break
            when (id) {
                0x20746d66 -> { // "fmt "
                    format = b.getShort(body).toInt() and 0xffff
                    channels = b.getShort(body + 2).toInt()
                    rate = b.getInt(body + 4)
                    bits = b.getShort(body + 14).toInt()
                    if (format == 0xfffe && len >= 26) format = b.getShort(body + 24).toInt() and 0xffff
                }
                0x61746164 -> { // "data"
                    dataAt = body
                    dataLen = min(len, bytes.size - body)
                }
            }
            if (dataAt >= 0 && channels > 0) break
            at = body + len + (len and 1)
        }
        if (dataAt < 0 || channels <= 0 || rate <= 0) throw Unreadable("no sound found in the file")
        val bytesPer = bits / 8
        if (bytesPer <= 0) throw Unreadable("unknown sample size")
        val frames = dataLen / (bytesPer * channels)
        val out = List(channels) { FloatArray(frames) }
        for (f in 0 until frames) for (c in 0 until channels) {
            val p = dataAt + (f * channels + c) * bytesPer
            out[c][f] = when {
                format == 3 && bits == 32 -> b.getFloat(p)
                format == 3 && bits == 64 -> b.getDouble(p).toFloat()
                format == 1 && bits == 16 -> b.getShort(p) / 32768f
                format == 1 && bits == 24 -> ((bytes[p].toInt() and 0xff) or ((bytes[p + 1].toInt() and 0xff) shl 8) or (bytes[p + 2].toInt() shl 16)) / 8388608f
                format == 1 && bits == 32 -> b.getInt(p) / 2147483648f
                format == 1 && bits == 8 -> ((bytes[p].toInt() and 0xff) - 128) / 128f
                else -> throw Unreadable("unsupported WAV encoding ($format, $bits bit)")
            }
        }
        return Wav(rate, out)
    }

    /**
     * Maps the file's channels to the four paths. Mono and stereo files keep each channel to its own ear. Four
     * channels are true stereo, in the usual order. Fourteen are HeSuVi's layout, of which the front pair is used.
     */
    fun paths(wav: Wav): Array<FloatArray?> {
        val c = wav.channels
        return when (layoutOf(c.size)) {
            Layout.MONO -> arrayOf(c[0], null, null, c[0])
            Layout.STEREO -> arrayOf(c[0], null, null, c[1])
            Layout.TRUE_STEREO -> arrayOf(c[0], c[1], c[2], c[3])
            // HeSuVi: front left to the left ear, then to the right; front right to the right ear is 7, to the left 8.
            Layout.HESUVI -> arrayOf(c[0], c[1], c[8], c[7])
            null -> throw Unreadable("${c.size} channels isn't a layout Eigentone knows")
        }
    }

    /** Reads a WAV and makes it ready for the stage. */
    fun prepare(bytes: ByteArray): Paths {
        val wav = parseWav(bytes)
        val raw = paths(wav).map { p -> p?.let { resample(it, wav.rate, RATE) } }.toTypedArray()
        return Paths(levelled(trimmed(raw)))
    }

    /** Brings [x] from [from] Hz to [to] with a windowed sinc, low-passed below the lower rate's limit. */
    fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to) return x.copyOf()
        val ratio = to.toDouble() / from
        val cutoff = min(1.0, ratio) * 0.95
        val half = 32
        val n = ((x.size.toLong() * to + from - 1) / from).toInt()
        val out = FloatArray(n)
        val reach = half / min(1.0, ratio)
        for (i in 0 until n) {
            val t = i / ratio
            val lo = max(0, ceil(t - reach).toInt())
            val hi = min(x.size - 1, floor(t + reach).toInt())
            var s = 0.0
            for (j in lo..hi) {
                val d = (t - j) * cutoff
                val sinc = if (abs(d) < 1e-9) 1.0 else sin(PI * d) / (PI * d)
                val w = (t - j) / reach
                val window = if (abs(w) >= 1) 0.0 else 0.42 + 0.5 * cos(PI * w) + 0.08 * cos(2 * PI * w)
                s += x[j] * sinc * window
            }
            out[i] = (s * cutoff).toFloat()
        }
        return out
    }

    /** Cuts the silence before the first sound and after the last, the same on every path, and caps the length. */
    fun trimmed(paths: Array<FloatArray?>): Array<FloatArray?> {
        val peak = paths.maxOf { p -> p?.maxOfOrNull { abs(it) } ?: 0f }
        if (peak <= 0f) throw Unreadable("the file is silent")
        val floor = peak * SILENT
        var first = Int.MAX_VALUE
        var last = 0
        for (p in paths) if (p != null) {
            p.indexOfFirst { abs(it) > floor }.takeIf { it >= 0 }?.let { first = min(first, it) }
            p.indexOfLast { abs(it) > floor }.takeIf { it >= 0 }?.let { last = max(last, it) }
        }
        val start = max(0, first - (LEAD_S * RATE).toInt())
        val end = min(last + 1, start + (MAX_S * RATE).toInt())
        val fade = (FADE_S * RATE).toInt()
        val cut = last + 1 > end
        return paths.map { p ->
            p?.copyOfRange(start, min(end, p.size).coerceAtLeast(start))?.also { y ->
                if (cut) for (i in 0 until min(fade, y.size)) y[y.size - 1 - i] *= i.toFloat() / fade
            }?.takeIf { y -> y.any { abs(it) > 0f } }
        }.toTypedArray()
    }

    /**
     * Scales the paths so music comes out as loud as it went in, so turning Studio on doesn't jump in level: as heard
     * (loudness-weighted), with music's usual balance of lows and highs, and for centred and wide sound alike. Weighing
     * every frequency the same and only centred sound left rooms, which dull the treble, up to 2.7 dB quiet (measured).
     */
    fun levelled(paths: Array<FloatArray?>): Array<FloatArray?> {
        val gain = 1.0 / sqrt(loudness(paths).wet)
        return paths.map { p -> p?.let { y -> FloatArray(y.size) { (y[it] * gain).toFloat() } } }.toTypedArray()
    }

    /**
     * How a room's sound compares with the plain sound, as heard: [wet] is its power, and [cross] how much of it lines
     * up with the plain sound, both against the plain sound's own power, averaged over centred and wide music.
     */
    class Loudness(val wet: Double, val cross: Double)

    fun loudness(paths: Array<FloatArray?>): Loudness {
        val len = paths.maxOf { it?.size ?: 0 }
        if (len == 0) return Loudness(1.0, 1.0)
        var size = 2
        while (size < len) size *= 2
        val fft = Fft(size)
        val spectra = paths.map { p ->
            p?.let {
                val re = FloatArray(size)
                val im = FloatArray(size)
                it.copyInto(re)
                fft.transform(re, im)
                re to im
            }
        }
        fun re(path: Int, k: Int) = spectra[path]?.first?.get(k)?.toDouble() ?: 0.0
        fun im(path: Int, k: Int) = spectra[path]?.second?.get(k)?.toDouble() ?: 0.0
        var wet = 0.0
        var cross = 0.0
        var weights = 0.0
        for (k in 1..size / 2) {
            val hz = k.toDouble() * RATE / size
            if (hz < 20 || hz > 20_000) continue
            val w = kWeight(hz) / hz
            // Centred: each ear hears both of its paths together.
            val cLRe = re(Convolver.LL, k) + re(Convolver.RL, k)
            val cLIm = im(Convolver.LL, k) + im(Convolver.RL, k)
            val cRRe = re(Convolver.LR, k) + re(Convolver.RR, k)
            val cRIm = im(Convolver.LR, k) + im(Convolver.RR, k)
            val centreWet = (cLRe * cLRe + cLIm * cLIm + cRRe * cRRe + cRIm * cRIm) / 2
            val centreCross = (cLRe + cRRe) / 2
            // Wide: each ear's two paths carry unrelated sound, and only its own side's lines up with the plain sound.
            fun power(p: Int) = re(p, k) * re(p, k) + im(p, k) * im(p, k)
            val wideWet = (power(Convolver.LL) + power(Convolver.RL) + power(Convolver.LR) + power(Convolver.RR)) / 2
            val wideCross = (re(Convolver.LL, k) + re(Convolver.RR, k)) / 2
            wet += (centreWet + wideWet) / 2 * w
            cross += (centreCross + wideCross) / 2 * w
            weights += w
        }
        // Too short to reach the weighted range, such as a single click: taken as the plain sound.
        if (weights <= 0.0) return Loudness(1.0, 1.0)
        return Loudness(max(wet / weights, 1e-12), cross / weights)
    }

    /** The power of BS.1770's K weighting at [hz], for 48 kHz: its high shelf, then its high-pass. */
    private fun kWeight(hz: Double): Double {
        fun biquad(b0: Double, b1: Double, b2: Double, a1: Double, a2: Double): Double {
            val w = 2 * Math.PI * hz / RATE
            val c1 = kotlin.math.cos(w); val s1 = kotlin.math.sin(w); val c2 = kotlin.math.cos(2 * w); val s2 = kotlin.math.sin(2 * w)
            val nr = b0 + b1 * c1 + b2 * c2; val ni = -(b1 * s1 + b2 * s2)
            val dr = 1 + a1 * c1 + a2 * c2; val di = -(a1 * s1 + a2 * s2)
            return (nr * nr + ni * ni) / (dr * dr + di * di)
        }
        return biquad(1.53512485958697, -2.69169618940638, 1.19839281085285, -1.69065929318241, 0.73248077421585) *
            biquad(1.0, -2.0, 1.0, -1.99004745483398, 0.99007225036621)
    }

    fun encode(paths: Paths): ByteArray {
        val present = paths.paths.count { it != null }
        val frames = paths.frames
        val b = ByteBuffer.allocate(16 + present * frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        var mask = 0
        paths.paths.forEachIndexed { i, p -> if (p != null) mask = mask or (1 shl i) }
        b.putInt(MAGIC).putInt(RATE).putInt(frames).putInt(mask)
        for (p in paths.paths) if (p != null) for (i in 0 until frames) b.putFloat(if (i < p.size) p[i] else 0f)
        return b.array()
    }

    fun decode(bytes: ByteArray): Paths {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < 16 || b.getInt() != MAGIC) throw Unreadable("not an Eigentone impulse response")
        if (b.getInt() != RATE) throw Unreadable("wrong rate")
        val frames = b.getInt()
        val mask = b.getInt()
        if (frames <= 0 || frames > MAX_S * RATE + 1 || bytes.size < 16 + Integer.bitCount(mask) * frames * 4) throw Unreadable("damaged")
        return Paths(Array(4) { i -> if (mask and (1 shl i) == 0) null else FloatArray(frames) { b.getFloat() } })
    }
}
