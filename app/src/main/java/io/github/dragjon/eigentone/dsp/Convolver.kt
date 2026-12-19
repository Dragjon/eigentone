package io.github.dragjon.eigentone.dsp

/**
 * Convolves stereo sound with four impulse responses, one for each way from a channel to an ear: left to left, left
 * to right, right to left and right to right. That covers a mono or stereo reverb as well as speakers heard by both
 * ears. A path left null is silent and costs nothing.
 *
 * Uniformly partitioned overlap-save: the responses are cut into [block]-long pieces, each transformed once, and each
 * block of sound is transformed once and kept, so a long response costs a multiply-add per piece rather than a
 * transform. Both channels share one transform, the left as its real part and the right as its imaginary part, and
 * both outputs come back through one inverse transform the same way. Adds [block] frames of delay.
 */
class Convolver(paths: Array<FloatArray?>, val block: Int) {
    private val size = block * 2
    private val bins = block + 1
    private val fft = Fft(size)
    private val parts = maxOf(1, paths.maxOf { p -> p?.let { (it.size + block - 1) / block } ?: 0 })

    // Each path's pieces as half spectra, piece after piece, real and imaginary parts apart.
    private val hRe = arrayOfNulls<FloatArray>(4)
    private val hIm = arrayOfNulls<FloatArray>(4)

    // The last [parts] blocks of each channel, as half spectra, in a ring.
    private val xlRe = FloatArray(parts * bins)
    private val xlIm = FloatArray(parts * bins)
    private val xrRe = FloatArray(parts * bins)
    private val xrIm = FloatArray(parts * bins)
    private var newest = 0

    private val lastL = FloatArray(block)
    private val lastR = FloatArray(block)
    private val re = FloatArray(size)
    private val im = FloatArray(size)
    private val accLRe = FloatArray(bins)
    private val accLIm = FloatArray(bins)
    private val accRRe = FloatArray(bins)
    private val accRIm = FloatArray(bins)

    init {
        require(paths.size == 4)
        for (path in 0 until 4) {
            val h = paths[path] ?: continue
            if (h.all { it == 0f }) continue
            val pr = FloatArray(parts * bins)
            val pi = FloatArray(parts * bins)
            for (p in 0 until parts) {
                re.fill(0f)
                im.fill(0f)
                val from = p * block
                for (i in 0 until block) if (from + i < h.size) re[i] = h[from + i]
                fft.transform(re, im)
                System.arraycopy(re, 0, pr, p * bins, bins)
                System.arraycopy(im, 0, pi, p * bins, bins)
            }
            hRe[path] = pr
            hIm[path] = pi
        }
    }

    /** Convolves one block of each channel, from [inL] and [inR] into [outL] and [outR], each [block] long. */
    fun process(inL: FloatArray, inR: FloatArray, outL: FloatArray, outR: FloatArray) {
        // The last block and this one, both channels in one transform.
        System.arraycopy(lastL, 0, re, 0, block)
        System.arraycopy(inL, 0, re, block, block)
        System.arraycopy(lastR, 0, im, 0, block)
        System.arraycopy(inR, 0, im, block, block)
        System.arraycopy(inL, 0, lastL, 0, block)
        System.arraycopy(inR, 0, lastR, 0, block)
        fft.transform(re, im)

        // Each channel's own spectrum, from the shared one: L[k] = (X[k] + X*[N-k]) / 2, R[k] = (X[k] - X*[N-k]) / 2i.
        newest = (newest + 1) % parts
        val at = newest * bins
        for (k in 0 until bins) {
            val n = (size - k) % size
            val ar = re[k]; val ai = im[k]; val br = re[n]; val bi = -im[n]
            xlRe[at + k] = (ar + br) * 0.5f
            xlIm[at + k] = (ai + bi) * 0.5f
            xrRe[at + k] = (ai - bi) * 0.5f
            xrIm[at + k] = (br - ar) * 0.5f
        }

        accLRe.fill(0f); accLIm.fill(0f); accRRe.fill(0f); accRIm.fill(0f)
        for (p in 0 until parts) {
            val x = ((newest - p + parts) % parts) * bins
            val h = p * bins
            hRe[LL]?.let { mac(xlRe, xlIm, x, it, hIm[LL]!!, h, accLRe, accLIm) }
            hRe[RL]?.let { mac(xrRe, xrIm, x, it, hIm[RL]!!, h, accLRe, accLIm) }
            hRe[LR]?.let { mac(xlRe, xlIm, x, it, hIm[LR]!!, h, accRRe, accRIm) }
            hRe[RR]?.let { mac(xrRe, xrIm, x, it, hIm[RR]!!, h, accRRe, accRIm) }
        }

        // Both outputs back in one transform: the left as the real part, the right as the imaginary.
        for (k in 0 until bins) {
            re[k] = accLRe[k] - accRIm[k]
            im[k] = accLIm[k] + accRRe[k]
        }
        for (k in bins until size) {
            val m = size - k
            // Each output is real, so its upper half mirrors its lower half.
            re[k] = accLRe[m] + accRIm[m]
            im[k] = -accLIm[m] + accRRe[m]
        }
        fft.transform(re, im, inverse = true)
        System.arraycopy(re, block, outL, 0, block)
        System.arraycopy(im, block, outR, 0, block)
    }

    private fun mac(xr: FloatArray, xi: FloatArray, x: Int, hr: FloatArray, hi: FloatArray, h: Int, ar: FloatArray, ai: FloatArray) {
        for (k in 0 until bins) {
            val a = xr[x + k]; val b = xi[x + k]; val c = hr[h + k]; val d = hi[h + k]
            ar[k] += a * c - b * d
            ai[k] += a * d + b * c
        }
    }

    companion object {
        const val LL = 0
        const val LR = 1
        const val RL = 2
        const val RR = 3
    }
}
