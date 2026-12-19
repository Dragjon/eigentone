package io.github.dragjon.eigentone.data

/**
 * Mono and blending. Android's effects work on each channel alone, so Eigentone can't mix them as an effect. Full
 * mono switches Android's own Mono audio, which only the shell may change, and anything between blends media
 * through a helper running as the shell. Pure, so it can be unit tested.
 *
 * Eigentone only ever turns off Mono audio it turned on itself: someone who uses Mono audio anyway keeps it.
 */
object Mono {
    /** From here up, Android's Mono audio does it, with no delay, rather than blending. */
    const val FULL = 0.995

    /** Below this, it's off. */
    const val OFF = 0.005

    /** What to do with Android's Mono audio. */
    enum class Step {
        NONE,

        /** Turn it on, and remember that Eigentone did. */
        TURN_ON,

        /** Turn off what Eigentone turned on. */
        TURN_OFF,

        /** Something else already turned it off, so there's only the note that Eigentone turned it on to drop. */
        FORGET,
    }

    /**
     * How much the sound wants now: the preset's, or the app preset layered over it if more, while nothing has
     * stepped the sound aside. Bypass and the hearing check do, because both ears have to be heard as they are.
     */
    fun amount(state: AppState, suspended: Boolean): Double {
        if (!state.enabled || state.bypass || suspended) return 0.0
        val own = state.current.tone.mono
        val layer = state.appLayer()?.tone?.mono ?: 0.0
        return maxOf(own, layer).coerceIn(0.0, 1.0).takeIf { it >= OFF } ?: 0.0
    }

    /** Whether [amount] is full mono, done by Android's Mono audio. */
    fun full(amount: Double): Boolean = amount >= FULL

    /** The blend for the helper: only between off and full, as full mono needs none. */
    fun blend(amount: Double): Double = if (amount >= OFF && amount < FULL) amount else 0.0

    /**
     * The step for when what's wanted changes. [owned] is whether Eigentone turned Mono audio on, and [isOn]
     * whether it's on now. It never fights a change made in Android's settings: Mono audio already on is left to
     * whoever turned it on, and Mono audio turned off there while wanted stays off.
     */
    fun step(want: Boolean, owned: Boolean, isOn: Boolean): Step = when {
        want -> if (!owned && !isOn) Step.TURN_ON else Step.NONE
        owned -> if (isOn) Step.TURN_OFF else Step.FORGET
        else -> Step.NONE
    }

    /** Mono audio left on after Eigentone stopped wanting it, because it couldn't be turned off. */
    fun leftOn(want: Boolean, owned: Boolean, isOn: Boolean): Boolean = !want && owned && isOn
}

/**
 * Reads the mono amount, and also the on or off a test build saved before it became an amount, so a file with
 * either still loads. A file that doesn't load starts Eigentone afresh, which would hide every preset.
 */
object MonoAmountSerializer : kotlinx.serialization.KSerializer<Double> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "io.github.dragjon.eigentone.MonoAmount",
        kotlinx.serialization.descriptors.PrimitiveKind.DOUBLE,
    )

    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: Double) = encoder.encodeDouble(value)

    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): Double {
        if (decoder !is kotlinx.serialization.json.JsonDecoder) return decoder.decodeDouble()
        val element = decoder.decodeJsonElement() as? kotlinx.serialization.json.JsonPrimitive ?: return 0.0
        if (element.isString) return element.content.toDoubleOrNull() ?: 0.0
        return when (element.content) {
            "true" -> 1.0
            "false" -> 0.0
            else -> element.content.toDoubleOrNull() ?: 0.0
        }
    }
}
