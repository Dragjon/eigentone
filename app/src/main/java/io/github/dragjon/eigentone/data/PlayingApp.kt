package io.github.dragjon.eigentone.data

/**
 * Which app is playing, from the players shell access lists, for apps that have no media session to say so, such as
 * games and some video apps. Media sessions are still asked first, as they say exactly which app is playing.
 */
object PlayingApp {
    /** Media, games and sound that doesn't say, which are what app presets are for. Not alarms, calls or alerts. */
    private val usageRank = mapOf(USAGE_MEDIA to 0, USAGE_GAME to 1, USAGE_UNKNOWN to 2)

    /**
     * Picks one of [players], given as package and audio usage. [previous] stays while it's still playing, so two
     * apps playing at once don't swap back and forth. Eigentone's own sound, [own], never counts.
     */
    fun pick(players: List<Pair<String, Int>>, own: String, previous: String?): String? {
        val candidates = players.filter { (pkg, usage) -> pkg != own && usage in usageRank }
        if (previous != null && candidates.any { it.first == previous }) return previous
        return candidates.minByOrNull { usageRank.getValue(it.second) }?.first
    }

    private const val USAGE_UNKNOWN = 0
    private const val USAGE_MEDIA = 1
    private const val USAGE_GAME = 14
}
