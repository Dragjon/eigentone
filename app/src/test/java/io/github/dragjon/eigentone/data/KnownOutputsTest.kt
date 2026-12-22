package io.github.dragjon.eigentone.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnownOutputsTest {
    private val buds = KnownOutputs.Output(3400, 8, "Buds", listOf(48000), listOf(2), listOf(12))
    private val speaker = KnownOutputs.Output(2, 2, "Phone", listOf(48000), listOf(2), listOf(12))
    private fun connected(vararg outputs: KnownOutputs.Output) = KnownOutputs().apply { added(outputs.toList()) }

    @Test fun theSameOutputGivenStraightBackIsNoChange() {
        val known = connected(speaker, buds)
        assertFalse(known.removed(listOf(buds), now = listOf(speaker, buds)))
        assertFalse(known.added(listOf(buds)))
    }

    /** What issue #5's phone needs the effect made afresh for. */
    @Test fun goingAndComingBackAreBothChanges() {
        val known = connected(speaker, buds)
        assertTrue(known.removed(listOf(buds), now = listOf(speaker)))
        assertTrue(known.added(listOf(buds)))
    }

    @Test fun aNewFormatOrNumberIsAChangeEvenGivenStraightBack() {
        for (changed in listOf(
            buds.copy(rates = listOf(96000)), buds.copy(encodings = listOf(4)), buds.copy(channels = listOf(4)), buds.copy(number = 3500),
        )) {
            val known = connected(speaker, buds)
            assertTrue(known.removed(listOf(buds), now = listOf(speaker, changed)))
            assertTrue(known.added(listOf(changed)))
        }
    }

    /** Earbuds that changed format while connected leave with other formats than they came with. */
    @Test fun goingAfterAQuietChangeOfFormatIsAChange() {
        val known = connected(speaker, buds)
        assertTrue(known.removed(listOf(buds.copy(rates = listOf(96000))), now = listOf(speaker)))
        assertTrue(known.added(listOf(buds)))
        assertFalse("the speaker never left", known.added(listOf(speaker)))
    }

    @Test fun anotherPairInItsPlaceIsAChange() {
        val other = buds.copy(name = "Shokz")
        val known = connected(buds)
        assertTrue(known.removed(listOf(buds), now = listOf(other)))
        assertTrue(known.added(listOf(other)))
    }
}
