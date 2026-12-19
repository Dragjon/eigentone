package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BtCodecTest {
    private val aac = BtCodec.Status(BtCodec.AAC, 0x1, 0x1, 133, listOf(BtCodec.AAC, BtCodec.SBC, BtCodec.LDAC))

    @Test fun readsRatesAndBits() {
        assertEquals(44100, BtCodec.rateHz(0x1))
        assertEquals(96000, BtCodec.rateHz(0x8))
        assertEquals(24, BtCodec.bits(0x2))
        assertNull(BtCodec.rateHz(0))
    }

    @Test fun choicesSurviveAsText() {
        val choice = BtCodec.Choice(BtCodec.LDAC, BtCodec.LdacQuality.BEST)
        assertEquals("LDAC:BEST", choice.text())
        assertEquals(choice, BtCodec.Choice.parse("LDAC:BEST"))
        assertEquals(BtCodec.Choice(BtCodec.AAC), BtCodec.Choice.parse("AAC"))
        assertNull(BtCodec.Choice.parse("Wavelet"))
    }

    @Test fun asksAgainOnlyWhenItDiffers() {
        assertTrue(BtCodec.needsChange(aac, BtCodec.Choice(BtCodec.LDAC, BtCodec.LdacQuality.BEST)))
        assertFalse(BtCodec.needsChange(aac, BtCodec.Choice(BtCodec.AAC)))
        val ldac = aac.copy(type = BtCodec.LDAC, specific1 = 1003)
        assertTrue(BtCodec.needsChange(ldac, BtCodec.Choice(BtCodec.LDAC, BtCodec.LdacQuality.BEST)))
        assertFalse(BtCodec.needsChange(ldac.copy(specific1 = 1000), BtCodec.Choice(BtCodec.LDAC, BtCodec.LdacQuality.BEST)))
    }

    @Test fun aCodecTheHeadphonesDontOfferIsntForced() {
        // LDAC turned off in the headphones' own app: nothing to ask for until it's back.
        val noLdac = aac.copy(selectable = listOf(BtCodec.AAC, BtCodec.SBC))
        assertFalse(BtCodec.needsChange(noLdac, BtCodec.Choice(BtCodec.LDAC, BtCodec.LdacQuality.BEST)))
    }

    @Test fun survivesTheHelpersLine() = assertEquals(aac, BtCodec.decode(BtCodec.encode(aac)))

    // Samsung reports the quality asked for while it keeps running another, so the running one counts.
    @Test fun theRunningLdacModeCounts() {
        val asked = BtCodec.Status(BtCodec.LDAC, 8, 4, 1001, listOf(BtCodec.LDAC), ldacMode = "HIGH", kbps = 990)
        assertEquals(BtCodec.LdacQuality.BEST, asked.ldac)
        assertTrue(BtCodec.needsChange(asked, BtCodec.Choice(BtCodec.LDAC, BtCodec.LdacQuality.BALANCED)))
        assertEquals(asked, BtCodec.decode(BtCodec.encode(asked)))
    }

    @Test fun readsLdacStateFromTheDump() {
        val dump = "A2DP State:\n  LDAC quality mode : X\nA2DP LDAC State:\n  LDAC quality mode                                       : MID\n" +
            "  LDAC transmission bitrate (Kbps)                        : 660\n"
        assertEquals("MID" to 660, BtCodec.ldacState(dump))
        assertEquals(null to null, BtCodec.ldacState("nothing"))
    }

    @Test fun readsTheDropoutCount() {
        assertEquals(65L, BtCodec.dropouts("  Counts (flushed/dropped/dropouts)                        : 19 / 1235 / 65\n"))
        assertNull(BtCodec.dropouts("nothing"))
    }

    @Test fun countsBreakupsOverTheLastMinute() {
        val readings = listOf(0L to 65L, 10_000L to 68L, 20_000L to 70L, 30_000L to 71L, 40_000L to 72L)
        assertNull(BtCodec.breakupsLastMinute(readings.take(2), 10_000L))
        assertEquals(7, BtCodec.breakupsLastMinute(readings, 40_000L))
        assertEquals(5, BtCodec.breakupsLastMinute(readings + (70_000L to 73L), 70_000L))
        assertEquals(3, BtCodec.breakupsLastMinute(readings + (80_000L to 73L), 80_000L))
    }

    @Test fun stepsToASteadierQuality() {
        assertEquals(BtCodec.LdacQuality.BALANCED, BtCodec.steadier(BtCodec.LdacQuality.BEST))
        assertEquals(BtCodec.LdacQuality.CONNECTION, BtCodec.steadier(BtCodec.LdacQuality.BALANCED))
        assertNull(BtCodec.steadier(BtCodec.LdacQuality.CONNECTION))
        assertNull(BtCodec.steadier(BtCodec.LdacQuality.ADAPTIVE))
    }
}
