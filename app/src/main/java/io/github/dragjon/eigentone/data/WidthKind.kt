package io.github.dragjon.eigentone.data

/** The kinds of width the Space slider can set, chosen for each preset. */
enum class WidthKind {
    /** Ranges lean left and right through the EQ: gentle, with no delay, and it works everywhere. */
    GENTLE,

    /** Mid and side through shell access: real width, adding the capture's delay. Gentle stands in without it. */
    REAL,

    /** The phone's own virtual surround. */
    PHONE;

    companion object {
        fun of(name: String): WidthKind? = entries.firstOrNull { it.name == name }
    }
}

/** The kind the current preset uses: its own choice, or for one from before the choice, the phone-wide switch. */
val AppState.widthKind: WidthKind
    get() = WidthKind.of(current.tone.width) ?: unchosenWidth

/** What a preset that hasn't chosen uses: the phone-wide switch from before, which can no longer change. */
private val AppState.unchosenWidth: WidthKind get() = if (useSystemSurround) WidthKind.PHONE else WidthKind.GENTLE

/**
 * What to store for choosing [kind]: nothing when it's what an unchosen preset uses anyway, so choosing a kind and
 * then the one before leaves the preset as saved, rather than counting as an unsaved change (user feedback).
 */
fun AppState.widthChoice(kind: WidthKind): String = if (kind == unchosenWidth) "" else kind.name

/** Whether the phone's virtual surround carries the Space slider. */
val AppState.phoneSurround: Boolean get() = widthKind == WidthKind.PHONE

/**
 * Whether the current preset or any saved one uses the phone's surround. Each is asked for its own kind of width: going
 * by the current preset's, none seemed to while Flat was on.
 */
val AppState.anyPhoneSurround: Boolean
    get() = (listOf(current) + presets).any { it.tone.surround > 0.0 && copy(current = it).phoneSurround }

/** The same sound with the EQ's width in place of the phone's surround, for a phone that refuses it. */
fun AppState.withoutPhoneSurround(): AppState =
    copy(useSystemSurround = false, current = current.copy(tone = current.tone.copy(width = WidthKind.GENTLE.name)))
