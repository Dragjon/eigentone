package io.github.dragjon.eigentone.engine

import android.media.audiofx.Visualizer
import android.util.Log
import io.github.dragjon.eigentone.dsp.Spectrum

/**
 * Reads the output mix through Android's Visualizer. It only runs while the app is on screen, so it
 * costs nothing in the background. Android requires the record permission for this, even though
 * only frequency levels are read and nothing is stored.
 */
class SpectrumAnalyser(
    private val onBands: (FloatArray) -> Unit,
    /** What's playing's peak and average (RMS) level in dB below full scale before the EQ, when the phone reports them. */
    private val onLevel: (peakDb: Float, rmsDb: Float) -> Unit = { _, _ -> },
) {
    private val measured = Visualizer.MeasurementPeakRms()
    private var measuring = false
    private var visualizer: Visualizer? = null
    private var last = FloatArray(BAND_COUNT)

    /** Returns false if this phone refused to provide the analyser. */
    fun start(): Boolean {
        // A second start, or one that fails partway, must not leave a Visualizer that nothing can release.
        stop()
        published = false
        var created: Visualizer? = null
        return try {
        val v = Visualizer(0).also { created = it }
        v.enabled = false
        v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(MAX_CAPTURE)
        v.scalingMode = Visualizer.SCALING_MODE_NORMALIZED
        // Levels come from a separate measurement, which the spectrum's normalised scaling doesn't touch.
        measuring = runCatching { v.measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS }.isSuccess
        v.setDataCaptureListener(
            object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vis: Visualizer, data: ByteArray, rate: Int) = Unit

                override fun onFftDataCapture(vis: Visualizer, fft: ByteArray, rateMilliHz: Int) {
                    val next = Spectrum.smooth(last, Spectrum.bands(fft, rateMilliHz / 1000.0, BAND_COUNT))
                    // The same bars again, as in silence, would only draw the screen again.
                    val changed = !published || !next.contentEquals(last)
                    last = next
                    // A frame can still arrive while the analyser is shutting down, when Android refuses the
                    // reading with an exception, so a refused reading is skipped rather than allowed to crash.
                    val read = if (measuring && visualizer === vis) {
                        runCatching { vis.getMeasurementPeakRms(measured) }.getOrDefault(Visualizer.ERROR)
                    } else {
                        Visualizer.ERROR
                    }
                    // Both together, once the level is in. Reading it takes a call into the audio system, and with the
                    // bands handed over before that, every reading drew the whole screen twice (measured on a phone).
                    if (changed) {
                        published = true
                        onBands(next)
                    }
                    if (read == Visualizer.SUCCESS) onLevel(measured.mPeak / 100f, measured.mRms / 100f)
                }
            },
            Visualizer.getMaxCaptureRate().coerceAtMost(MAX_RATE_MILLIHZ),
            false,
            true,
        )
        v.enabled = true
        visualizer = v
        true
    } catch (e: Exception) {
        Log.w(TAG, "Analyser unavailable", e)
        if (visualizer == null) runCatching { created?.release() }
        stop()
        false
    }
    }

    /** Something has been handed over since it started. */
    @Volatile private var published = false

    fun stop() {
        visualizer?.let { v ->
            runCatching {
                v.enabled = false
                v.release()
            }
        }
        visualizer = null
    }

    private companion object {
        const val TAG = "EigentoneAnalyser"
        const val BAND_COUNT = io.github.dragjon.eigentone.data.OutputEstimate.BANDS
        const val MAX_CAPTURE = 1024
        const val MAX_RATE_MILLIHZ = 20_000
    }
}
