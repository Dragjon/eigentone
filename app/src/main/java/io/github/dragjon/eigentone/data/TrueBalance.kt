package io.github.dragjon.eigentone.data

import kotlin.math.abs

/**
 * Android's own balance setting, which shell access can write. Eigentone used to set it, as it reaches every sound,
 * calls included, but that needed wireless debugging and couldn't follow a change off Wi-Fi, so now Eigentone's own
 * balance does the job and this only centres a balance an earlier version set (user decision). A balance chosen in
 * Android's accessibility settings is left alone.
 */
object TrueBalance {
    /** How close two balances count as the same, as Android stores it as text. */
    const val SAME = 0.01

    enum class Step { NONE, WRITE, RELEASE, FORGET }

    /** The balance wanted now: the output's own, and none while bypassed, off or checking hearing. */
    fun wanted(state: AppState, outputKey: String, suspended: Boolean): Double {
        if (!state.enabled || state.bypass || suspended) return 0.0
        val balance = state.balanceFor(outputKey)
        return if (abs(balance) < 0.005) 0.0 else balance
    }

    /**
     * What to do with Android's balance. [written] is what Eigentone last set, which tells a change made in Android's
     * settings from its own. A balance that isn't Eigentone's is only taken over after a change on Eigentone's side.
     */
    fun step(want: Double, owned: Boolean, current: Double, written: Double, changed: Boolean): Step {
        if (owned && abs(current - written) > SAME) return Step.FORGET
        if (want != 0.0) {
            if (!owned && (abs(current) > SAME || !changed)) return Step.NONE
            return if (!owned || abs(current - want) > SAME) Step.WRITE else Step.NONE
        }
        return if (owned) Step.RELEASE else Step.NONE
    }

    /** Whether Android's balance is doing the job, so Eigentone's own should stay centred. */
    fun active(want: Double, owned: Boolean, current: Double): Boolean = want != 0.0 && owned && abs(current - want) <= SAME

    /**
     * Whether a balance Eigentone set in Android is still on and isn't the one wanted, as when shell access stopped
     * before it could be centred. Eigentone's own balance then adds to it until it is.
     */
    fun leftOn(want: Double, owned: Boolean, current: Double): Boolean = owned && abs(current) > SAME && abs(current - want) > SAME
}
