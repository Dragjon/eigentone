package io.github.dragjon.eigentone.data

/**
 * The outputs connected, and which of Android's reports about them are real changes. After one, the effect is made
 * afresh, as some phones lose part of it, thought to be when an output's format changes (issue #5). So anything that
 * could mean the output was opened again counts, and only a change in what it's called or where it is doesn't.
 */
class KnownOutputs {
    /** An output as its number, kind and formats. [name] never includes its address, for the reason below. */
    data class Output(
        val number: Int,
        val type: Int,
        val name: String,
        val rates: List<Int>,
        val encodings: List<Int>,
        val channels: List<Int>,
    )

    private val known = HashSet<Output>()

    /** Whether any of [outputs] is new. */
    @Synchronized
    fun added(outputs: List<Output>): Boolean = known.addAll(outputs)

    /**
     * Whether any of [outputs] has gone or changed, with [now] connected. A Bluetooth address is hidden until shell
     * access lends the permission to see it. Android then reports the same earbuds as removed and added, and making
     * the effect afresh for that broke up the song just after a start (user report).
     *
     * Gone by number, as an output can change format while connected, without Android saying so, and then leaves with
     * other formats than it came with.
     */
    @Synchronized
    fun removed(outputs: List<Output>, now: List<Output>): Boolean {
        val gone = (outputs - now.toSet()).map { it.number }.toSet()
        return known.removeAll { it.number in gone && it !in now }
    }
}
