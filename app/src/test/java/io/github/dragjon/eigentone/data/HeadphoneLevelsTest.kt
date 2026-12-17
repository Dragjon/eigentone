package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HeadphoneLevelsTest {
    private val aria = HeadphoneModel("Moondrop", "Aria", "iem", 122.0)
    private val hd6 = HeadphoneModel("Sennheiser", "HD 6", "over-ear", 100.0)
    private val hd650 = HeadphoneModel("Sennheiser", "HD 650", "over-ear", 104.0)
    private val models = listOf(aria, hd6, hd650)

    @Test fun bluetoothIsTypicalEvenWithAModelName() {
        val r = HeadphoneLevels.reference(wired = false, choice = null, names = listOf("Moondrop Aria"), models = models, volts = 1.0)
        assertEquals(HeadphoneLevels.Source.TYPICAL_BLUETOOTH, r.source)
        assertEquals(100.0, r.fullDba, 0.0)
    }

    @Test fun wiredMatchesFromTheCorrectionName() {
        val r = HeadphoneLevels.reference(true, null, listOf("Moondrop Aria (oratory1990)"), models, 0.5)
        assertEquals(aria, r.model)
        assertTrue(r.matched)
        // 122 dB/V, 0.5 V is −6 dB, music 10 dB below full scale.
        assertEquals(122.0 - 6.02 - 10.0, r.fullDba, 0.01)
    }

    @Test fun longestModelWins() {
        assertEquals(hd650, HeadphoneLevels.match("Sennheiser HD 650", models))
        assertEquals(hd650, HeadphoneLevels.match("Sennheiser HD650", models))
    }

    @Test fun noBrandNoMatch() {
        assertNull(HeadphoneLevels.match("Aria", listOf(HeadphoneModel("Other", "Aria", "iem", 110.0))))
        assertNull(HeadphoneLevels.match("Bass boost", models))
    }

    @Test fun choicesOverrideTheMatch() {
        assertEquals(85.0, HeadphoneLevels.reference(true, HeadphoneLevels.KIDS, listOf("Moondrop Aria"), models, 1.0).fullDba, 0.0)
        assertEquals(HeadphoneLevels.Source.TYPICAL_WIRED, HeadphoneLevels.reference(true, HeadphoneLevels.TYPICAL, listOf("Moondrop Aria"), models, 1.0).source)
        assertEquals(hd650, HeadphoneLevels.reference(true, hd650.id, emptyList(), models, 1.0).model)
    }

    @Test fun europeGetsHalfAVolt() {
        assertEquals(0.5, HeadphoneLevels.defaultVolts("DE"), 0.0)
        assertEquals(0.5, HeadphoneLevels.defaultVolts("gb"), 0.0)
        assertEquals(1.0, HeadphoneLevels.defaultVolts("us"), 0.0)
        assertEquals(1.0, HeadphoneLevels.defaultVolts(null), 0.0)
    }

    @Test fun bundledTableReadsAndIsPlausible() {
        val file = listOf("src/main/assets/headphone_sensitivity.csv", "app/src/main/assets/headphone_sensitivity.csv").map(::File).first { it.exists() }
        val all = file.useLines { HeadphoneLevels.parse(it) }
        assertTrue(all.size > 300)
        assertTrue(all.all { it.sensitivityDbV in 80.0..150.0 })
        assertTrue(HeadphoneLevels.search("hd 650", all).isNotEmpty())
    }
}
