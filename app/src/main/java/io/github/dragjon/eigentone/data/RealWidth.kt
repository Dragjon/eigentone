package io.github.dragjon.eigentone.data

/**
 * Real stereo width, through shell access: the sound is split into what both channels share (mid) and what differs
 * between them (side), and the side is raised above [CENTRED_BELOW_HZ], so bass stays centred. Unlike
 * [StereoWidth], which can only lean ranges left and right with an EQ, this mixes the channels, so it widens
 * everything that's already in stereo. Pure, so it can be unit tested.
 */
object RealWidth {
    /** How much the side is raised at full width: twice as loud, about 6 dB. */
    const val MAX_SIDE = 2.0

    /** Below this, the side isn't raised, so bass stays in the centre. */
    const val CENTRED_BELOW_HZ = 200.0

    /** From here, samples are eased rather than allowed past full scale, which widening can push them to. */
    const val SOFT_LIMIT = 0.9f

    /**
     * The width wanted now, from 0 to 1: the Space slider, while Eigentone's own width is chosen over the phone's
     * surround, and nothing has stepped the sound aside. Full mono leaves no side to widen.
     */
    fun amount(state: AppState, suspended: Boolean, monoAmount: Double): Double {
        if (!state.enabled || state.bypass || suspended || state.widthKind != WidthKind.REAL) return 0.0
        if (Mono.full(monoAmount)) return 0.0
        return state.current.tone.surround.coerceIn(0.0, 1.0).takeIf { it >= OFF } ?: 0.0
    }

    /** Below this, it's off. */
    const val OFF = 0.02

    /** How loud the side is above [CENTRED_BELOW_HZ], for a width from 0 to 1. */
    fun sideGain(amount: Double): Double = 1.0 + amount.coerceIn(0.0, 1.0) * (MAX_SIDE - 1.0)

    /** [softLimit], brought in by [amount] from 0 to 1, so it comes and goes with the effect that needs it. */
    fun softLimit(x: Float, amount: Float): Float = if (amount <= 0f) x else x + (softLimit(x) - x) * minOf(amount, 1f)

    /** An effect at a tenth of its range or more has the whole of [softLimit]. */
    const val LIMIT_FULL_AT = 0.1f

    /** Keeps a sample within full scale, easing it over the last tenth rather than clipping it. */
    fun softLimit(x: Float): Float {
        val size = kotlin.math.abs(x)
        if (size <= SOFT_LIMIT) return x
        val room = 1f - SOFT_LIMIT
        val eased = SOFT_LIMIT + room * kotlin.math.tanh((size - SOFT_LIMIT) / room)
        return if (x < 0) -eased else eased
    }
}
