package io.github.dragjon.eigentone.data

/**
 * The music volume as Android itself holds it, read through shell access from `dumpsys audio`. Apps only see whole
 * steps, about 15 of them, while some phones, such as Samsung's, keep a finer step within each. It also tells whether
 * Bluetooth headphones set their own volume (absolute volume), when Android reports no change in level at any step.
 * Pure, so it can be unit tested.
 */
object ShellVolume {
    data class Reading(
        /** The output's device type, as Android's audio system numbers it. */
        val device: Int,
        /** The whole step, as apps see it. */
        val index: Int,
        /** The finer step in tenths of a step, where the phone keeps one. */
        val fine: Int?,
        val max: Int,
        /** Whether the headphones set their own volume, so Android plays at full and the steps reach them. */
        val absolute: Boolean,
    ) {
        /** Where the volume is, in steps with tenths. */
        val position: Double get() = fine?.let { it / 10.0 } ?: index.toDouble()
    }

    /** Bluetooth's music outputs in Android's audio system: A2DP, its headphones and its speaker. */
    private val A2DP = setOf(0x80, 0x100, 0x200)

    fun parse(dump: String): Reading? {
        val start = dump.indexOf("- STREAM_MUSIC:")
        if (start < 0) return null
        val block = dump.substring(start).let { b -> b.indexOf("\n- ", 1).let { if (it > 0) b.substring(0, it) else b } }
        val max = Regex("""Max:\s*(\d+)""").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val device = Regex("""Devices:\s*[\w-]+\(([0-9a-fA-F]+)\)""").find(block)?.groupValues?.get(1)?.toIntOrNull(16) ?: return null
        val hex = device.toString(16)
        val current = Regex("""(?<![0-9a-fA-F])$hex \([^)]*\):\s*(\d+)(?:\\(\d+))?""").find(block) ?: return null
        val index = current.groupValues[1].toIntOrNull() ?: return null
        // Only a finer step that belongs to this step: anything else is a format this doesn't know.
        val fine = current.groupValues[2].toIntOrNull()?.takeIf { kotlin.math.abs(it / 10.0 - index) < 1.0 }
        val absolute = device in A2DP && Regex("""mAvrcpAbsVolSupported[=:]\s*true""").containsMatchIn(dump)
        return Reading(device, index, fine, max, absolute)
    }

    /** One line, for the helper's answer. */
    fun encode(r: Reading): String = "device=${r.device} index=${r.index} fine=${r.fine ?: -1} max=${r.max} abs=${if (r.absolute) 1 else 0}"

    fun decode(line: String): Reading? {
        val f = line.trim().split(' ').mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        return Reading(
            device = f["device"]?.toIntOrNull() ?: return null,
            index = f["index"]?.toIntOrNull() ?: return null,
            fine = f["fine"]?.toIntOrNull()?.takeIf { it >= 0 },
            max = f["max"]?.toIntOrNull() ?: return null,
            absolute = f["abs"] == "1",
        )
    }

    /**
     * How far below full the volume is at [position], in steps with tenths. [stepDb] gives Android's level at a whole
     * step, or null where it doesn't say, as with absolute volume, when [fallbackRangeDb] spread evenly stands in.
     * Between steps, the level is taken as moving evenly in dB, as Android's own curves do within a step.
     */
    fun attenuationDb(position: Double, max: Int, fallbackRangeDb: Double, stepDb: (Int) -> Double?): Double {
        if (max <= 0) return 0.0
        val p = position.coerceIn(0.0, max.toDouble())
        fun at(step: Int): Double = if (step >= max) 0.0 else stepDb(step)?.let { -it } ?: (fallbackRangeDb * (1.0 - step.toDouble() / max))
        val low = kotlin.math.floor(p).toInt()
        if (low >= max) return 0.0
        val t = p - low
        return at(low) * (1 - t) + at(low + 1) * t
    }
}
