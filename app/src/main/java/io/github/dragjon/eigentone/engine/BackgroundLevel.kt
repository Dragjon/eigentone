package io.github.dragjon.eigentone.engine

import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.util.Log
import io.github.dragjon.eigentone.data.Repo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext

/**
 * Keeps Safe volume's line going while Eigentone isn't on screen, so there's no gap when it's seen again (user
 * report). The analyser stops with the screen, as its spectrum is costly, so this reads only the level, the same
 * measurement the analyser takes, while music plays.
 *
 * Android gives every Visualizer on the output one shared effect, which only the first to open it controls, so this
 * lets go before the analyser starts and picks up the moment it stops (user report: the spectrum didn't show while
 * this held the effect).
 */
object BackgroundLevel {
    private const val TAG = "EigentoneLevel"

    /** Half the analyser's rate, still well inside the history's 1 s gap and 250 ms steps. */
    private const val READ_MS = 100L

    /**
     * How often with the phone's screen off, when nobody can see the line: just enough that it has no gap once the
     * screen is back. Reading at the full rate all through an album kept waking the phone.
     */
    private const val READ_DARK_MS = 500L

    /** How often it looks again while nothing plays. */
    private const val IDLE_MS = 1_000L
    private const val IDLE_DARK_MS = 5_000L

    private var meter: Visualizer? = null

    /** Lets the effect go at once, before the analyser opens it. Called on the main thread as the screen starts. */
    @Synchronized
    fun release() {
        meter?.let { runCatching { it.enabled = false; it.release() } }
        meter = null
    }

    @Synchronized
    private fun read(into: Visualizer.MeasurementPeakRms): Boolean {
        if (Repo.analyserOnScreen.value) return false
        val m = meter ?: runCatching {
            Visualizer(0).apply {
                measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS
                enabled = true
            }
        }.onFailure { Log.i(TAG, "No background level: ${it.message}") }.getOrNull()?.also { meter = it } ?: return false
        return runCatching { m.getMeasurementPeakRms(into) }.getOrDefault(Visualizer.ERROR) == Visualizer.SUCCESS
    }

    /** Runs until cancelled, reading the level while [wanted] says so, the analyser is off screen and music plays. */
    suspend fun run(audio: AudioManager, screenOn: () -> Boolean, wanted: () -> Boolean) {
        val reading = Visualizer.MeasurementPeakRms()
        try {
            while (coroutineContext.isActive) {
                if (Repo.analyserOnScreen.value) {
                    release()
                    // Back the moment the analyser stops, as starting late would break the line where the two meet.
                    withTimeoutOrNull(IDLE_MS) { Repo.analyserOnScreen.first { !it } }
                    continue
                }
                if (!wanted() || !audio.isMusicActive) {
                    release()
                    delay(if (screenOn()) IDLE_MS else IDLE_DARK_MS)
                    continue
                }
                if (read(reading)) {
                    Repo.addLiveLevel(android.os.SystemClock.uptimeMillis(), reading.mRms / 100f, reading.mPeak / 100f)
                }
                delay(if (screenOn()) READ_MS else READ_DARK_MS)
            }
        } finally {
            release()
        }
    }
}
