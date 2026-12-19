package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossfeedTest {
    private val fed = AppState(enabled = true).let { it.copy(current = it.current.copy(tone = it.current.tone.copy(crossfeed = 0.6))) }

    @Test fun followsTheSlider() = assertEquals(0.6, Crossfeed.amount(fed, false, 0.0), 1e-9)

    @Test fun offWhenSteppedAsideOrMono() {
        assertEquals(0.0, Crossfeed.amount(fed.copy(bypass = true), false, 0.0), 0.0)
        assertEquals(0.0, Crossfeed.amount(fed, true, 0.0), 0.0)
        assertEquals(0.0, Crossfeed.amount(fed, false, 1.0), 0.0)
    }

    @Test fun feedSpansOffToTheStrongest() {
        assertEquals(0.0, Crossfeed.feed(0.0), 0.0)
        assertEquals(Crossfeed.MAX_FEED, Crossfeed.feed(1.0), 1e-9)
    }

    @Test fun movingTheSliderAndBackIsNotAnEdit() {
        val off = AppState(enabled = true)
        val back = off.copy(current = off.current.copy(tone = off.current.tone.copy(crossfeed = 0.0)))
        assertTrue(!PresetSame.edited(off.current, back.current))
        assertTrue(PresetSame.edited(off.current, fed.current))
    }

    @Test fun oldSavesLoadWithItOff() {
        val tone = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(Tone.serializer(), "{\"surround\":0.4}")
        assertEquals(0.0, tone.crossfeed, 0.0)
    }
}
