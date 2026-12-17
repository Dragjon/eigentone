package io.github.dragjon.eigentone.ui

import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

/**
 * A level or a change in it, for reading: "+2.5 dB", "-0.3 dB", or "0.0 dB". A value that rounds to zero at the
 * [decimals] shown reads as zero with no sign, so there's never a "-0 dB", and never a "+0.0" that's really 0.04 beside
 * a "+0.0" that's really 0 (tester feedback).
 */
fun signedDb(db: Double, decimals: Int = 1, unit: Boolean = true): String {
    val shown = roundTo(db, decimals)
    val number = if (shown == 0.0) String.format(Locale.US, "%.${decimals}f", 0.0) else String.format(Locale.US, "%+.${decimals}f", shown)
    return if (unit) "$number dB" else number
}

/** [db] at the [decimals] its readout shows, with a negative zero made plain zero. */
fun roundTo(db: Double, decimals: Int = 1): Double {
    val scale = 10.0.pow(decimals)
    // Adding 0.0 turns -0.0 into 0.0.
    return round(db * scale) / scale + 0.0
}

/**
 * A dragged level on the step its readout shows, 0.1 dB, so what's set is what's read. Sliders used to keep every
 * value a finger passed through, such as 0.0371 dB, which read as "+0.0" yet still counted as a change.
 */
fun snapDb(db: Float): Double = roundTo(db.toDouble(), 1)
