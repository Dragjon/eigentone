package io.github.dragjon.eigentone.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Measures a speaker in its room or car with a microphone, and works out a gentle correction towards a target
 * listeners prefer there. A sequence of tones plays through the speaker while the microphone records.
 *
 * Each tone warbles across its own third of an octave, and is read through a third-octave filter, so each step is
 * the level of the whole band, as a real-time analyser shows it. A single steady sine per step, as before, sampled
 * one frequency in each band, and in a car or small room that one frequency often lands on a peak or a null that
 * its neighbours don't share, which the correction then chased (tester feedback: "very aggressive and kinda wrong").
 *
 * Pure, so it can be tested with made-up recordings. The playing and recording are in RoomMeasurer.
 */
object RoomMeasurement {
    const val SAMPLE_RATE = 48000

    /** Third-octave steps from 25 Hz to 16 kHz, enough detail for a room without taking long. */
    val FREQS: List<Double> = (0..27).map { 25.0 * 2.0.pow(it / 3.0) }

    /** How loud each tone is, below full scale, so it's clear of noise without straining the speaker. */
    const val TONE_DB = -14.0

    // The sequence: quiet to hear the room, a marker tone to find the speaker's delay, then the tones.
    const val QUIET_MS = 700
    const val MARKER_HZ = 1000.0
    const val MARKER_MS = 400
    const val AFTER_MARKER_MS = 300
    const val TONE_MS = 420
    const val GAP_MS = 80

    /** Room for a Bluetooth speaker's delay, which can be a few hundred milliseconds. */
    const val TAIL_MS = 900

    /** The part of each tone that's read, after it has settled in the room and before it stops. */
    private const val READ_FROM_MS = 120
    private const val READ_MS = 240

    /** A tone has to stand this far above the room's own noise at its frequency to be trusted. */
    const val MIN_SNR_DB = 10.0

    // How far the correction may go. Cuts fix peaks, which rooms are full of. Boosts are kept small,
    // since filling a dip in a room usually just costs headroom without being heard.
    const val MAX_CUT_DB = -12.0
    const val MAX_BOOST_DB = 4.0

    /** Below this level, relative to the middle, the speaker isn't really playing, so it isn't boosted. */
    private const val RANGE_EDGE_DB = -12.0

    /** How each tone glides: a fifth of a second up and back, a sixth of an octave either side of its step. */
    private const val WARBLE_HZ = 5.0
    private const val WARBLE_OCTAVES = 1.0 / 6

    /** A third-octave band-pass. */
    private const val BAND_Q = 4.32

    /** How long the band filter runs before it's read, a few of its time constants at 25 Hz. */
    private const val SETTLE_MS = 100

    // The targets, see targetDb.
    private const val CAR_BASS_DB = 8.0
    private const val CAR_BASS_HZ = 80.0
    private const val ROOM_BASS_DB = 4.0
    private const val ROOM_BASS_HZ = 100.0
    private const val TREBLE_TILT_DB = -2.0
    private const val TILT_FROM_HZ = 1000.0
    private const val TILT_TO_HZ = 10000.0

    /** What a phone's own microphone hears reliably, see correction. */
    const val PHONE_MIC_LOWEST_HZ = 100.0
    const val PHONE_MIC_HIGHEST_HZ = 6400.0

    fun msToFrames(ms: Int) = SAMPLE_RATE * ms / 1000

    /** Where each tone starts in the sequence, in frames. */
    fun toneStart(index: Int): Int =
        msToFrames(QUIET_MS + MARKER_MS + AFTER_MARKER_MS) + index * msToFrames(TONE_MS + GAP_MS)

    val totalFrames: Int get() = toneStart(FREQS.size) + msToFrames(TAIL_MS)

    /** The test signal, mono, from -1 to 1. Each tone fades in and out so it doesn't click. */
    fun signal(): FloatArray {
        val out = FloatArray(totalFrames)
        val amplitude = 10.0.pow(TONE_DB / 20)
        // The marker is a steady sine, since it's only there to be found in time.
        writeTone(out, msToFrames(QUIET_MS), msToFrames(MARKER_MS), MARKER_HZ, amplitude, warble = false)
        FREQS.forEachIndexed { i, hz -> writeTone(out, toneStart(i), msToFrames(TONE_MS), hz, amplitude, warble = true) }
        return out
    }

    /**
     * Adds one tone to [out]. A warbling one glides up and down across the third of an octave around [hz], several
     * times while it's read, so it sounds the whole band rather than one spot in it.
     */
    fun writeTone(out: FloatArray, start: Int, frames: Int, hz: Double, amplitude: Double, warble: Boolean) {
        val fade = msToFrames(10)
        var phase = 0.0
        for (i in 0 until frames) {
            if (start + i !in out.indices) break
            val envelope = minOf(1.0, minOf(i, frames - i).toDouble() / fade)
            val glide = if (warble) kotlin.math.sin(2 * PI * WARBLE_HZ * i / SAMPLE_RATE) * WARBLE_OCTAVES else 0.0
            phase += 2 * PI * hz * 2.0.pow(glide) / SAMPLE_RATE
            out[start + i] += (amplitude * envelope * kotlin.math.sin(phase)).toFloat()
        }
    }

    /**
     * The level of the third of an octave around [hz] in a stretch of recording, in dB of full scale, so a full-scale
     * sine at [hz] reads 0 dB. The filter runs from a little before the stretch, so it has settled when reading starts.
     */
    fun bandLevelDb(samples: FloatArray, from: Int, frames: Int, hz: Double): Double {
        val start = from.coerceIn(0, samples.size)
        val end = (start + frames).coerceAtMost(samples.size)
        if (end <= start) return -200.0
        // A band-pass with 0 dB at its centre, as wide as a third of an octave (RBJ's cookbook).
        val w = 2 * PI * hz / SAMPLE_RATE
        val alpha = kotlin.math.sin(w) / (2 * BAND_Q)
        val a0 = 1 + alpha
        val b0 = alpha / a0
        val b2 = -alpha / a0
        val a1 = -2 * cos(w) / a0
        val a2 = (1 - alpha) / a0
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        var sum = 0.0
        for (i in (start - msToFrames(SETTLE_MS)).coerceAtLeast(0) until end) {
            val x = samples[i].toDouble()
            val y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            if (i >= start) sum += y * y
        }
        val rms = sqrt(sum / (end - start))
        return 20 * log10(max(rms * sqrt(2.0), 1e-10))
    }

    /** The level of one frequency in a stretch of recording, in dB of full scale. */
    fun levelDb(samples: FloatArray, from: Int, frames: Int, hz: Double): Double {
        val start = from.coerceIn(0, samples.size)
        val end = (start + frames).coerceAtMost(samples.size)
        val n = end - start
        if (n <= 0) return -200.0
        val w = 2 * PI * hz / SAMPLE_RATE
        val coefficient = 2 * cos(w)
        var s1 = 0.0
        var s2 = 0.0
        for (i in start until end) {
            // A Hann window keeps a strong neighbouring frequency from leaking in.
            val window = 0.5 - 0.5 * cos(2 * PI * (i - start) / (n - 1).coerceAtLeast(1))
            val s0 = samples[i] * window + coefficient * s1 - s2
            s2 = s1
            s1 = s0
        }
        val power = s1 * s1 + s2 * s2 - coefficient * s1 * s2
        // Scaled so a full-scale sine reads 0 dB. The Hann window passes half the amplitude.
        val amplitude = 2 * sqrt(max(power, 0.0)) / (n * 0.5)
        return 20 * log10(max(amplitude, 1e-10))
    }

    /**
     * How late the speaker played, in frames, found from when the marker tone first appears in the
     * recording. Null when it never clearly does, such as with the volume all the way down.
     */
    fun delayFrames(recording: FloatArray): Int? {
        val hop = msToFrames(10)
        val window = msToFrames(20)
        val expected = msToFrames(QUIET_MS)
        val levels = (0 until (recording.size - window) / hop).map { levelDb(recording, it * hop, window, MARKER_HZ) }
        // The noise is read the same way as the marker, in short windows, or it would look quieter than it is.
        val noise = levels.take(msToFrames(QUIET_MS - 100) / hop).maxOrNull() ?: return null
        val peak = levels.maxOrNull() ?: return null
        if (peak - noise < MIN_SNR_DB) return null
        val threshold = noise + (peak - noise) / 2
        val onset = levels.indexOfFirst { it >= threshold }.takeIf { it >= 0 } ?: return null
        return (onset * hop + window / 2 - expected).coerceAtLeast(0)
    }

    /** One measurement: each frequency's level and the room's noise there, in dB. */
    data class Reading(val levels: List<Double>, val noise: List<Double>)

    /**
     * What the test signal itself reads in each band, against a steady tone of its level. A warble spends part of its
     * time off the middle of the band, more so higher up, which read as up to 3 dB of missing treble.
     */
    private val ownLevels: List<Double> by lazy {
        val signal = signal()
        FREQS.mapIndexed { i, hz -> bandLevelDb(signal, toneStart(i) + msToFrames(READ_FROM_MS), msToFrames(READ_MS), hz) - TONE_DB }
    }

    /** Reads every tone, allowing for the speaker's delay, and the room's noise at the same frequency. */
    fun read(recording: FloatArray, delay: Int): Reading {
        val read = msToFrames(READ_MS)
        val levels = FREQS.mapIndexed { i, hz ->
            bandLevelDb(recording, toneStart(i) + delay + msToFrames(READ_FROM_MS), read, hz) - ownLevels[i]
        }
        // Read over the same length as the tones, at a few places in the quiet, keeping the loudest.
        val quietStarts = (msToFrames(SETTLE_MS)..(msToFrames(QUIET_MS - 100) - read) step (read / 2)).toList()
        val noise = FREQS.mapIndexed { i, hz -> quietStarts.maxOf { bandLevelDb(recording, it, read, hz) } - ownLevels[i] }
        return Reading(levels, noise)
    }

    /**
     * Combines readings from a few spots around the listening position, which evens out the dips one exact
     * spot has. Levels are averaged as power, so a deep dip at one spot doesn't drag the result down.
     */
    fun combine(readings: List<Reading>): Reading = Reading(
        FREQS.indices.map { i -> 10 * log10(readings.map { 10.0.pow(it.levels[i] / 10) }.average()) },
        FREQS.indices.map { i -> readings.maxOf { it.noise[i] } },
    )

    /** Which frequencies were heard clearly enough to use. */
    fun trusted(reading: Reading): List<Boolean> =
        FREQS.indices.map { reading.levels[it] - reading.noise[it] >= MIN_SNR_DB }

    /**
     * The measured response, smoothed and set so the middle of the range reads 0 dB. Frequencies that
     * weren't heard clearly are null.
     */
    fun response(reading: Reading): List<Double?> {
        val ok = trusted(reading)
        val raw = FREQS.indices.map { if (ok[it]) reading.levels[it] else null }
        // A light, centre-weighted smoothing: enough to steady the reading without flattening real peaks.
        val smoothed = raw.indices.map { i ->
            val here = raw[i] ?: return@map null
            val sides = listOfNotNull(raw.getOrNull(i - 1), raw.getOrNull(i + 1))
            (here * 2 + sides.sum()) / (2 + sides.size)
        }
        val middle = FREQS.indices.filter { FREQS[it] in 200.0..4000.0 }.mapNotNull { smoothed[it] }
        if (middle.isEmpty()) return smoothed.map { null }
        val reference = middle.sorted()[middle.size / 2]
        return smoothed.map { it?.minus(reference) }
    }

    /** True when too little was heard to correct anything, so the result shouldn't be offered. */
    fun tooQuiet(reading: Reading): Boolean = trusted(reading).count { it } < FREQS.size / 2

    /** Where the speaker is, which decides what it's aimed at. */
    enum class Place { ROOM, CAR }

    /**
     * The response listeners prefer at the seat, in dB, against which the measurement is corrected. Not flat:
     *
     * - In a car, listeners chose about 10 dB more bass than flat and 2 dB less treble (Dennis, "In-Vehicle Audio System
     *   Sound Quality Preference Study", AES 139, 2015), and a closed cabin already lifts the deep bass by itself. A
     *   flat aim cut that lift away, by up to 12 dB, which is what made the old correction thin and aggressive. 8 dB is
     *   used rather than 10, since the bass felt through the seat while driving lowers the preferred amount by up to
     *   3 dB (Harman's whole-body vibration study), and a measured cabin that has more is still left a little extra.
     * - In a room, listeners prefer a gentler rise in the bass and a slight fall in the treble (Olive, Welti and
     *   McMullin, AES 135, 2013), as a good speaker measures from the seat.
     */
    fun targetDb(hz: Double, place: Place): Double {
        val (bassDb, bassHz) = if (place == Place.CAR) CAR_BASS_DB to CAR_BASS_HZ else ROOM_BASS_DB to ROOM_BASS_HZ
        // A gentle shelf: the whole lift well below its corner, half of it at the corner.
        val bass = bassDb / (1 + (hz / bassHz).pow(2))
        val tilt = TREBLE_TILT_DB * (log10(hz / TILT_FROM_HZ) / log10(TILT_TO_HZ / TILT_FROM_HZ)).coerceIn(0.0, 1.0)
        return bass + tilt
    }

    /**
     * A gentle correction towards [place]'s target. Peaks are cut, dips are lifted only a little, and nothing is
     * boosted where the speaker can't really play, such as deep bass from a small speaker. With the phone's own
     * microphone ([phoneMic]), only what it hears reliably is corrected: Android asks phones to keep the recording
     * this uses flat within 3 dB from 100 Hz to 4 kHz, and most stay usable a little above that, but below 100 Hz
     * they roll off steeply, which read as missing bass and asked for boosts the speaker didn't need.
     */
    fun correction(reading: Reading, place: Place = Place.ROOM, phoneMic: Boolean = false): List<ShapePoint> {
        val response = response(reading)
        val inRange = response.map { it != null && it >= RANGE_EDGE_DB }
        val lowest = inRange.indexOfFirst { it }
        val highest = inRange.indexOfLast { it }
        // How far each band is from the target, levelled so the middle reads 0 dB, as the measurement is.
        val off = FREQS.indices.map { i -> response[i]?.minus(targetDb(FREQS[i], place)) }
        val middle = FREQS.indices.filter { FREQS[it] in 200.0..4000.0 }.mapNotNull { off[it] }
        val level = if (middle.isEmpty()) 0.0 else middle.sorted()[middle.size / 2]
        return FREQS.indices.map { i ->
            val o = off[i]
            val trusted = !phoneMic || FREQS[i] in PHONE_MIC_LOWEST_HZ..PHONE_MIC_HIGHEST_HZ
            val db = when {
                o == null || lowest < 0 || i < lowest || i > highest || !trusted -> 0.0
                else -> (level - o).coerceIn(MAX_CUT_DB, MAX_BOOST_DB)
            }
            ShapePoint(FREQS[i], kotlin.math.round(db * 10) / 10)
        }
    }
}
