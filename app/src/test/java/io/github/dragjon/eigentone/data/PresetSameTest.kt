package io.github.dragjon.eigentone.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetSameTest {
    private val fresh = Preset("p", "New")

    @Test fun bandsThereAndBackIsNotAnEdit() {
        val there = fresh.copy(tone = BandSwitch.switch(fresh.tone, 15))
        val back = there.copy(tone = BandSwitch.switch(there.tone, 10))
        assertTrue(PresetSame.same(fresh, back))
    }

    @Test fun shapedBandsThereAndBackIsNotAnEdit() {
        val shaped = fresh.copy(tone = fresh.tone.withShape("Bass", listOf(4.0, 3.0, 2.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.5, 1.0), 10))
        val there = shaped.copy(tone = BandSwitch.switch(shaped.tone, 15))
        val back = there.copy(tone = BandSwitch.switch(there.tone, 10))
        assertTrue(PresetSame.same(shaped, back))
    }

    @Test fun reverbOnAmountBackAndOffIsNotAnEdit() {
        val on = fresh.copy(tone = fresh.tone.copy(reverb = ReverbRoom.entries.last(), reverbAmount = 0.8))
        val back = on.copy(tone = on.tone.copy(reverb = ReverbRoom.OFF, reverbAmount = 0.6f.toDouble()))
        assertTrue(PresetSame.same(fresh, back))
    }

    @Test fun realChangesStillCount() {
        assertFalse(PresetSame.same(fresh, fresh.copy(tone = fresh.tone.copy(reverbAmount = 0.61))))
        assertFalse(PresetSame.same(fresh, fresh.copy(tone = fresh.tone.copy(graphicDb = List(10) { if (it == 3) 0.1 else 0.0 }))))
        assertFalse(PresetSame.same(fresh, fresh.copy(tone = fresh.tone.copy(bassDb = 2.0))))
    }
}
