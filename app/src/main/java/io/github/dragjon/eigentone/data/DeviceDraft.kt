package io.github.dragjon.eigentone.data

/**
 * The settings the device tab changes that live outside presets: the earbuds' noise mode, switching automatically, each ear's correction and quiet listening. They take
 * effect at once, so they can be heard, but wait to be saved or discarded as a preset's edits do.
 *
 * Which preset each output loads isn't one of them. It's a choice about presets rather than a setting of the
 * device, so it applies and is kept at once, with Undo, as filing a preset in a folder is. In a draft it showed as
 * unsaved device settings beside the preset's own unsaved bar, and a later Discard undid it (tester feedback).
 */
data class DeviceSettings(
    val listeningMode: ListeningMode,
    val autoSwitch: Boolean,
    val earCorrections: Map<String, EarCorrection>,
    val loudness: Boolean,
    val loudnessUsual: Map<String, Double>,
    val loudnessStrengths: Map<String, Double>,
) {
    /** [state] with these settings in place of its own. */
    fun applyTo(state: AppState): AppState = state.copy(
        listeningMode = listeningMode,
        autoSwitch = autoSwitch,
        earCorrections = earCorrections,
        loudness = loudness,
        loudnessUsual = loudnessUsual,
        loudnessStrengths = loudnessStrengths,
    )

    /** What differs from [other], for saying what Discard would drop. */
    fun changedParts(other: DeviceSettings): List<Part> = buildList {
        if (listeningMode != other.listeningMode) add(Part.MODE)
        if (autoSwitch != other.autoSwitch) add(Part.AUTO_SWITCH)
        if (earCorrections != other.earCorrections) add(Part.EARS)
        if (loudness != other.loudness || loudnessUsual != other.loudnessUsual || loudnessStrengths != other.loudnessStrengths) add(Part.QUIET)
    }

    enum class Part { MODE, AUTO_SWITCH, EARS, QUIET }

    companion object {
        fun of(state: AppState) = DeviceSettings(
            listeningMode = state.listeningMode,
            autoSwitch = state.autoSwitch,
            earCorrections = state.earCorrections,
            loudness = state.loudness,
            loudnessUsual = state.loudnessUsual,
            loudnessStrengths = state.loudnessStrengths,
        )
    }
}
