package io.github.dragjon.eigentone.data

/**
 * Each app's own volume, as a share of what it plays, set through shell access. Below full, Android scales the app's
 * players, as it does to quieten one for a notification. Above, a loudness effect on the app's own audio raises it,
 * with its own limiter. Neither adds delay.
 */
object AppVolumes {
    /** Steps of 5%, fine enough to set by finger and coarse enough to read. */
    const val STEP = 0.05

    /** Twice as loud, +6 dB, as far as a boost goes before the limiter holds most of the sound. */
    const val MAX = 2.0

    fun clamp(gain: Double): Double = (kotlin.math.round(gain.coerceIn(0.0, MAX) / STEP) * STEP).coerceIn(0.0, MAX)

    /** Close enough to full to leave the app as it plays anyway. */
    private fun isFull(gain: Double) = kotlin.math.abs(gain - 1.0) < STEP / 2

    /** The boost for [gain] above full, in millibels, as Android's loudness effect takes it. */
    fun boostMillibels(gain: Double): Int = if (gain <= 1.0) 0 else kotlin.math.round(2000 * kotlin.math.log10(gain.coerceAtMost(MAX))).toInt()

    /**
     * What the helper is sent: `package=gain` pairs, in a steady order so an unchanged set isn't sent again. Empty while
     * Eigentone is off, so every app is handed back its full volume.
     */
    fun spec(state: AppState, evened: Map<String, Double> = emptyMap()): String {
        if (!state.enabled) return ""
        // Evened-out apps, by their change in dB, under any set by hand, which win.
        val auto = if (state.evenOutApps) evened.mapValues { LoudnessMatch.gainOf(it.value).coerceIn(0.0, MAX) } else emptyMap()
        return (auto + state.appVolumes).toSortedMap()
            .filterValues { !isFull(it) }
            .map { (pkg, gain) -> "$pkg=${"%.2f".format(java.util.Locale.ROOT, clamp(gain))}" }
            .joinToString(",")
    }
}
