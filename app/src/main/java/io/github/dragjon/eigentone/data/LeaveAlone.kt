package io.github.dragjon.eigentone.data

/**
 * Apps Eigentone leaves alone: while one plays, the EQ and everything with it step aside. Android gives an EQ every
 * app's sound already mixed, so one app can't be taken out of it. In per-app mode each app has an EQ of its own, and
 * there only that app's steps aside.
 */
object LeaveAlone {
    /**
     * How long an app is still left alone after it stops, so a pause or a gap between two videos doesn't bring the EQ
     * back for a moment. After that it returns while nothing plays, ready for whatever does next.
     */
    const val HOLD_MS = 10_000L

    /** What to leave alone now, and whether that's only for [HOLD_MS] more. */
    data class Answer(val app: String?, val holding: Boolean = false)

    /** With [playing] now, or nothing, and [before] left alone until now. */
    fun next(playing: String?, before: String?, listed: Set<String>): Answer = when {
        playing != null -> Answer(playing.takeIf { it in listed })
        before != null && before in listed -> Answer(before, holding = true)
        else -> Answer(null)
    }

    /**
     * [state] as it's heard while [app] is left alone: Bypass, without turning the app down to match the EQ, as that's
     * for comparing. Only for working out the sound and showing it, never saved.
     */
    fun heard(state: AppState, app: String?): AppState = if (app == null) state else state.copy(bypass = true, matchBypass = false)

    /** Adds or removes [app], and what's layered now with it when it's the one [playing]. */
    fun set(state: AppState, app: String, on: Boolean, playing: String?): AppState {
        val listed = if (on) state.leaveAlone + app else state.leaveAlone - app
        val layer = when {
            app != playing || !state.stackAppPresets -> state.appLayerId
            on -> null
            else -> state.appProfiles[app]
        }
        return state.copy(leaveAlone = listed, appLayerId = layer)
    }
}
