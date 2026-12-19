package io.github.dragjon.eigentone.dsp

/**
 * A complex, in-place, radix-2 FFT of one fixed size, with its twiddles worked out once. Plain float arrays, so it
 * runs as fast as Kotlin allows in the shell helper, which has no native code of its own.
 */
class Fft(val size: Int) {
    init {
        require(size >= 2 && size and (size - 1) == 0) { "size must be a power of two" }
    }

    private val cos = FloatArray(size / 2) { kotlin.math.cos(-2.0 * Math.PI * it / size).toFloat() }
    private val sin = FloatArray(size / 2) { kotlin.math.sin(-2.0 * Math.PI * it / size).toFloat() }
    private val reversed = IntArray(size).also { r ->
        val bits = Integer.numberOfTrailingZeros(size)
        for (i in 0 until size) r[i] = Integer.reverse(i) ushr (32 - bits)
    }

    /** Transforms [re] and [im] in place: forward, or, with [inverse], back, scaled by 1/size. */
    fun transform(re: FloatArray, im: FloatArray, inverse: Boolean = false) {
        for (i in 0 until size) {
            val j = reversed[i]
            if (j > i) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }
        val sign = if (inverse) -1f else 1f
        var half = 1
        while (half < size) {
            val step = size / (half * 2)
            var start = 0
            while (start < size) {
                var k = 0
                for (j in start until start + half) {
                    val wr = cos[k]
                    val wi = sign * sin[k]
                    val l = j + half
                    val xr = re[l] * wr - im[l] * wi
                    val xi = re[l] * wi + im[l] * wr
                    re[l] = re[j] - xr
                    im[l] = im[j] - xi
                    re[j] += xr
                    im[j] += xi
                    k += step
                }
                start += half * 2
            }
            half *= 2
        }
        if (inverse) {
            val scale = 1f / size
            for (i in 0 until size) {
                re[i] *= scale
                im[i] *= scale
            }
        }
    }
}
