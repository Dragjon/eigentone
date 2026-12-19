package io.github.dragjon.eigentone.data

/**
 * Bluetooth codecs, read and chosen through shell access, as only Android's own settings may otherwise. The numbers
 * are Android's own, from BluetoothCodecConfig. Pure, so it can be unit tested.
 */
object BtCodec {
    const val SBC = 0
    const val AAC = 1
    const val APTX = 2
    const val APTX_HD = 3
    const val LDAC = 4

    /** Android's "let the system choose", which hands the choice back. */
    const val SYSTEM = 1_000_000

    /** The codec playing now, and the ones these headphones offer on this connection. */
    data class Status(
        val type: Int,
        val rate: Int,
        val bits: Int,
        val specific1: Long,
        val selectable: List<Int>,
        /** The LDAC mode the encoder really runs, from Bluetooth's own state, as HIGH, MID, LOW or ABR, when known. */
        val ldacMode: String? = null,
        /** The bitrate LDAC really sends now, when known. */
        val kbps: Int? = null,
        /** How many times the sound has broken up since Bluetooth started sending, when known. */
        val dropouts: Long? = null,
    ) {
        /**
         * LDAC's quality, when it's LDAC: the one really running when known, as some phones, Samsung's among them,
         * report the one asked for even while they keep another.
         */
        val ldac: LdacQuality? get() = if (type == LDAC) (ldacMode?.let(LdacQuality::ofMode) ?: LdacQuality.of(specific1)) else null
    }

    /** LDAC's bitrate, which Android leaves adaptive, often dropping to the lowest, unless it's fixed. */
    enum class LdacQuality(val code: Long, val kbps: Int?) {
        BEST(1000, 990),
        BALANCED(1001, 660),
        CONNECTION(1002, 330),
        ADAPTIVE(1003, null);

        companion object {
            fun of(code: Long): LdacQuality? = entries.firstOrNull { it.code == code }

            /** From the mode names Bluetooth's own state uses. */
            fun ofMode(mode: String): LdacQuality? = when (mode.uppercase()) {
                "HIGH" -> BEST
                "MID" -> BALANCED
                "LOW" -> CONNECTION
                "ABR" -> ADAPTIVE
                else -> null
            }
        }
    }

    /** A codec chosen for one pair of headphones, kept as text such as `LDAC:BEST`, so a new kind can't stop a file loading. */
    data class Choice(val type: Int, val ldac: LdacQuality? = null) {
        fun text(): String = typeName(type) + (ldac?.let { ":${it.name}" } ?: "")

        companion object {
            fun parse(text: String): Choice? {
                val parts = text.split(':')
                val type = typeOf(parts[0]) ?: return null
                val ldac = parts.getOrNull(1)?.let { q -> LdacQuality.entries.firstOrNull { it.name == q } }
                return Choice(type, if (type == LDAC) ldac else null)
            }
        }
    }

    private val NAMES = mapOf(SBC to "SBC", AAC to "AAC", APTX to "aptX", APTX_HD to "aptX HD", LDAC to "LDAC", 5 to "LC3", 6 to "Opus")

    fun typeName(type: Int): String = NAMES[type] ?: "Codec $type"

    fun typeOf(name: String): Int? = NAMES.entries.firstOrNull { it.value == name }?.key

    /** Android's sample rates, as flags. */
    fun rateHz(flags: Int): Int? = listOf(0x1 to 44100, 0x2 to 48000, 0x4 to 88200, 0x8 to 96000, 0x10 to 176400, 0x20 to 192000)
        .lastOrNull { flags and it.first != 0 }?.second

    fun bits(flags: Int): Int? = listOf(0x1 to 16, 0x2 to 24, 0x4 to 32).lastOrNull { flags and it.first != 0 }?.second

    /** Whether the codec playing differs from the choice, so it should be asked for again. */
    fun needsChange(status: Status, choice: Choice): Boolean {
        if (choice.type !in status.selectable && choice.type != status.type) return false
        if (status.type != choice.type) return true
        return choice.type == LDAC && choice.ldac != null && status.ldac != choice.ldac
    }

    /** One line, for the helper's answer. */
    fun encode(s: Status): String = "type=${s.type} rate=${s.rate} bits=${s.bits} s1=${s.specific1} sel=${s.selectable.joinToString(",")}" +
        (s.ldacMode?.let { " mode=$it" } ?: "") + (s.kbps?.let { " kbps=$it" } ?: "") + (s.dropouts?.let { " drops=$it" } ?: "")

    /** How many times the sound has broken up, from `dumpsys bluetooth_manager`'s count of dropouts. */
    fun dropouts(dump: String): Long? =
        Regex("""Counts \(flushed/dropped/dropouts\)\s*:\s*\d+\s*/\s*\d+\s*/\s*(\d+)""").find(dump)?.groupValues?.get(1)?.toLongOrNull()

    /** Breakups this often in a minute are heard as a problem, rather than one passing glitch. */
    const val BREAKUPS_TO_WARN = 3
    const val BREAKUP_WINDOW_MS = 60_000L

    /**
     * How many times it broke up within the last [BREAKUP_WINDOW_MS], from readings of the count as `time to count`,
     * oldest first. Null until the readings cover most of a minute, so a fresh reading doesn't warn.
     */
    fun breakupsLastMinute(readings: List<Pair<Long, Long>>, now: Long): Int? {
        val recent = readings.filter { now - it.first <= BREAKUP_WINDOW_MS }
        val first = recent.firstOrNull() ?: return null
        val last = recent.last()
        if (last.first - first.first < BREAKUP_WINDOW_MS / 2) return null
        return (last.second - first.second).coerceAtLeast(0).toInt()
    }

    /** One step steadier than [quality], or null at the steadiest. Adaptive already steps itself. */
    fun steadier(quality: LdacQuality?): LdacQuality? = when (quality) {
        LdacQuality.BEST -> LdacQuality.BALANCED
        LdacQuality.BALANCED -> LdacQuality.CONNECTION
        else -> null
    }

    /** The LDAC mode and bitrate from `dumpsys bluetooth_manager`, or nulls where it doesn't say. */
    fun ldacState(dump: String): Pair<String?, Int?> {
        val section = dump.substringAfter("A2DP LDAC State:", "")
        val mode = Regex("""LDAC quality mode\s*:\s*(\w+)""").find(section)?.groupValues?.get(1)
        val kbps = Regex("""LDAC transmission bitrate \(Kbps\)\s*:\s*(\d+)""").find(section)?.groupValues?.get(1)?.toIntOrNull()
        return mode to kbps
    }

    fun decode(line: String): Status? {
        val f = line.trim().split(' ').mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        return Status(
            type = f["type"]?.toIntOrNull() ?: return null,
            rate = f["rate"]?.toIntOrNull() ?: 0,
            bits = f["bits"]?.toIntOrNull() ?: 0,
            specific1 = f["s1"]?.toLongOrNull() ?: 0,
            selectable = f["sel"].orEmpty().split(',').mapNotNull { it.toIntOrNull() },
            ldacMode = f["mode"],
            kbps = f["kbps"]?.toIntOrNull(),
            dropouts = f["drops"]?.toLongOrNull(),
        )
    }
}
