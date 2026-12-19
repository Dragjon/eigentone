package io.github.dragjon.eigentone.data

/**
 * Studio: media convolved with an impulse response through shell access, for a room, speakers heard on headphones,
 * or an exact correction filter. Pure, so it can be unit tested. Files are handled by the engine's StudioFiles.
 */
object Studio {
    const val FILE = "file:"
    const val BUILT_IN = "builtin:"

    /** A room made from settings, written out in the id itself. See [RoomDesign]. */
    const val DESIGN = "design:"

    /**
     * The impulse responses that come with Eigentone, by name, each in the app's assets as studio/<name>.wav. Both are
     * from the SADIE II database (Apache 2.0): a KU100 dummy head hearing two studio speakers 45 degrees either side.
     */
    const val SPEAKERS_ROOM = "speakers_room"
    const val SPEAKERS_NEAR = "speakers_near"
    val BUILT_INS: List<String> = listOf(SPEAKERS_ROOM, SPEAKERS_NEAR)

    /** Below this, it's off. */
    const val OFF = 0.02

    /** The mix wanted now, from 0 to 1, while nothing has stepped the sound aside and a response is chosen. */
    fun amount(state: AppState, suspended: Boolean): Double {
        if (!state.enabled || state.bypass || suspended) return 0.0
        val tone = state.current.tone
        if (tone.studio.isEmpty()) return 0.0
        return tone.studioMix.coerceIn(0.0, 1.0).takeIf { it >= OFF } ?: 0.0
    }

    /**
     * The name a designed room's render was cached under before 0.46, from a hash of its id. Those files showed among
     * the user's own, so a preset could be pointed at one and lose its room once the cache was cleared (user report).
     */
    fun legacyCacheName(designId: String): String = "room_" + Integer.toHexString(designId.hashCode())

    /** Whether [name] is one of Eigentone's own cached files rather than one the user loaded. */
    fun isCacheName(name: String): Boolean =
        name.startsWith("builtin_") || name.startsWith("design_") || LEGACY_CACHE.matches(name)

    private val LEGACY_CACHE = Regex("room_[0-9a-f]{1,8}")

    /**
     * [id] with a cached room's file swapped for the room itself, found among [designs] (each a design id), or as
     * it was. Anything else is left alone.
     */
    fun fromCache(id: String, designs: List<String>): String {
        if (!id.startsWith(FILE)) return id
        val name = id.removePrefix(FILE)
        if (!LEGACY_CACHE.matches(name)) return id
        return designs.firstOrNull { legacyCacheName(it) == name } ?: id
    }

    /** A file name made safe to keep: letters, digits, spaces, dots, dashes and underscores, at most 60. */
    fun cleanName(name: String): String =
        name.substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").trim().take(60).ifEmpty { "Impulse response" }

    /** Whether [id] is one Eigentone could have made, so a backup can't name a path. */
    fun valid(id: String): Boolean = id.isEmpty() ||
        (id.startsWith(FILE) && id.removePrefix(FILE).let { it.isNotEmpty() && it == cleanName("$it.x") }) ||
        (id.startsWith(BUILT_IN) && id.removePrefix(BUILT_IN).matches(Regex("[a-z0-9_]+"))) ||
        (id.startsWith(DESIGN) && id.length < 80 && RoomDesign.parse(id) != null)
}
