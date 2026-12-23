package io.github.dragjon.eigentone.data

/**
 * The blind comparisons at the end of Refine my sound: the best of three. One comparison turned away more than half of
 * the good results on simulated listeners, and best of three keeps more of them without letting more bad ones through.
 * Two that must agree keeps fewer still (docs/research/listening-tests.md).
 */
data class FinalVote(val votes: List<Vote> = emptyList()) {
    enum class Vote { REFINED, ORIGINAL, UNSURE }

    val round: Int get() = votes.size + 1

    /** Whether the refined sound wins, or null while the rest could still change it. It has to be picked more often. */
    val refinedWins: Boolean? get() {
        val lead = votes.count { it == Vote.REFINED } - votes.count { it == Vote.ORIGINAL }
        val left = ROUNDS - votes.size
        return when {
            lead > left -> true
            lead + left <= 0 -> false
            else -> null
        }
    }

    fun plus(vote: Vote) = copy(votes = votes + vote)

    fun undo() = copy(votes = votes.dropLast(1))

    companion object {
        const val ROUNDS = 3
    }
}
