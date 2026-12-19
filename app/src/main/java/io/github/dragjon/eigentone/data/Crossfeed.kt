package io.github.dragjon.eigentone.data

/**
 * Crossfeed, through shell access: on headphones each ear hears only its own channel, so sound panned hard to one
 * side feels unnatural and tiring over time. Speakers don't do this, as each ear hears both. Crossfeed sends some of
 * each channel's lower frequencies to the other ear, a fraction of a millisecond later, as a speaker would.
 *
 * Done as `left − g·lowpass(left − right)`: what both channels share, such as a centred voice or bass, is untouched,
 * so the tone stays as it was, and only what's panned is softened. The low-pass's own delay, about a quarter of a
 * millisecond, is close to the time sound takes to reach the far ear. Pure, so it can be unit tested.
 */
object Crossfeed {
    /**
     * How far below the near ear the far ear hears the lows at full, as bs2b's strongest setting, the crossfeed most
     * players use (700 Hz, 4.5 dB). The old full, 0.45 of the difference, was about 10.7 dB below, milder than even
     * bs2b's mildest, 9.5 dB, so it was hard to hear (user report). Its milder settings sit lower on the slider: 6 dB
     * at about 89% and 9.5 dB at about 67%.
     */
    const val FULL_FAR_EAR_DB = -4.5

    /**
     * How much of the low difference is fed across at full, for [FULL_FAR_EAR_DB]. With a side kept at s of itself,
     * the ears get (1 + s) / 2 and (1 − s) / 2 of a sound panned to one, so s comes from their ratio.
     */
    val MAX_FEED: Double = run {
        val ratio = Math.pow(10.0, FULL_FAR_EAR_DB / 20.0)
        1.0 - (1.0 - ratio) / (1.0 + ratio)
    }

    /** Above this, ears tell left from right well even through a head, so the highs are left alone. */
    const val CUTOFF_HZ = 700.0

    /** Below this, it's off. */
    const val OFF = 0.02

    /** The crossfeed wanted now, from 0 to 1, while nothing has stepped the sound aside. Mono has nothing to feed. */
    fun amount(state: AppState, suspended: Boolean, monoAmount: Double): Double {
        if (!state.enabled || state.bypass || suspended) return 0.0
        if (Mono.full(monoAmount)) return 0.0
        return state.current.tone.crossfeed.coerceIn(0.0, 1.0).takeIf { it >= OFF } ?: 0.0
    }

    /** How much of the low difference each ear loses to the other, for an amount from 0 to 1. */
    fun feed(amount: Double): Double = amount.coerceIn(0.0, 1.0) * MAX_FEED
}
