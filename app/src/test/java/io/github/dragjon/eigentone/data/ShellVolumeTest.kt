package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellVolumeTest {
    /** As a Galaxy A54 on Android 16 shows it, with Bluetooth earbuds playing. */
    private val dump = """
        - STREAM_VOICE_CALL:
           Max: 5
           Current: 2 (speaker): 3
           Devices: speaker(2)
        - STREAM_MUSIC:
           Muted: false
           Muted Internally: false
           Min: 0
           Max: 15
           streamVolume:9
           Current: 1 (earpiece): 6\60, 2 (speaker): 6\60, 4 (headset): 8\80, 8 (headphone): 8\80, 80 (bt_a2dp): 9\93, 8000 (remote_submix): 15\150, 4000000 (usb_headset): 3\30
           Devices: bt_a2dp(80)
           Volume Group: AUDIO_STREAM_MUSIC

        - STREAM_ALARM:
           Max: 15
          mAvrcpAbsVolSupported=true
    """.trimIndent()

    @Test fun readsTheFineStepOfThePlayingOutput() {
        val r = ShellVolume.parse(dump)!!
        assertEquals(0x80, r.device)
        assertEquals(9, r.index)
        assertEquals(93, r.fine)
        assertEquals(15, r.max)
        assertTrue(r.absolute)
        assertEquals(9.3, r.position, 1e-9)
    }

    @Test fun theSpeakerIsNeverAbsolute() {
        val speaker = dump.replace("Devices: bt_a2dp(80)", "Devices: speaker(2)")
        val r = ShellVolume.parse(speaker)!!
        assertEquals(6, r.index)
        assertFalse(r.absolute)
    }

    @Test fun phonesWithoutFineStepsStillRead() {
        val plain = dump.replace("80 (bt_a2dp): 9\\93", "80 (bt_a2dp): 9")
        val r = ShellVolume.parse(plain)!!
        assertNull(r.fine)
        assertEquals(9.0, r.position, 0.0)
    }

    @Test fun anUnknownFormatReadsAsNothing() {
        assertNull(ShellVolume.parse("nothing here"))
    }

    @Test fun survivesTheHelpersLine() {
        val r = ShellVolume.parse(dump)!!
        assertEquals(r, ShellVolume.decode(ShellVolume.encode(r)))
    }

    @Test fun betweenStepsMovesEvenlyInDb() {
        val db = mapOf(9 to -12.0, 10 to -10.0)
        assertEquals(11.4, ShellVolume.attenuationDb(9.3, 15, 45.0) { db[it] }, 1e-9)
    }

    @Test fun absoluteVolumeUsesTheTypicalCurve() {
        // Android says nothing at any step, so the even spread stands in, now with tenths of a step.
        assertEquals(45.0 * (1 - 9.3 / 15), ShellVolume.attenuationDb(9.3, 15, 45.0) { null }, 1e-9)
        assertEquals(0.0, ShellVolume.attenuationDb(15.0, 15, 45.0) { null }, 0.0)
    }
}
