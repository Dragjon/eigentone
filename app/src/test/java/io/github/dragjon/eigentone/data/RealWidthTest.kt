package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RealWidthTest {
    private val wide = AppState(enabled = true).let { it.copy(current = it.current.copy(tone = it.current.tone.copy(surround = 0.5, width = "REAL"))) }

    @Test fun followsTheSlider() = assertEquals(0.5, RealWidth.amount(wide, false, 0.0), 1e-9)

    @Test fun offWhenSteppedAside() {
        assertEquals(0.0, RealWidth.amount(wide.copy(bypass = true), false, 0.0), 0.0)
        assertEquals(0.0, RealWidth.amount(wide, true, 0.0), 0.0)
        assertEquals(0.0, RealWidth.amount(wide.copy(useSystemSurround = true, current = wide.current.copy(tone = wide.current.tone.copy(width = "PHONE"))), false, 0.0), 0.0)
    }

    @Test fun fullMonoLeavesNothingToWiden() = assertEquals(0.0, RealWidth.amount(wide, false, 1.0), 0.0)

    @Test fun sideGainSpansAsRecordedToTwice() {
        assertEquals(1.0, RealWidth.sideGain(0.0), 1e-9)
        assertEquals(RealWidth.MAX_SIDE, RealWidth.sideGain(1.0), 1e-9)
    }

    @Test fun softLimitStaysWithinFullScale() {
        assertEquals(0.5f, RealWidth.softLimit(0.5f), 0f)
        for (x in listOf(0.95f, 1.2f, 3f, -1.5f)) assertTrue(kotlin.math.abs(RealWidth.softLimit(x)) <= 1f)
        assertTrue(RealWidth.softLimit(1.2f) > RealWidth.softLimit(0.95f))
    }

    @Test fun onlyWhenRealIsChosen() {
        val gentle = wide.copy(current = wide.current.copy(tone = wide.current.tone.copy(width = "GENTLE")))
        assertEquals(0.0, RealWidth.amount(gentle, false, 0.0), 0.0)
    }

    @Test fun presetsFromBeforeTheChoiceFollowTheOldSwitch() {
        val old = AppState(enabled = true)
        assertEquals(WidthKind.GENTLE, old.widthKind)
        assertEquals(WidthKind.PHONE, old.copy(useSystemSurround = true).widthKind)
        // A preset's own choice wins over the old switch.
        assertEquals(WidthKind.REAL, wide.copy(useSystemSurround = true).widthKind)
    }

    @Test fun anUnknownKindReadsAsUnchosen() {
        val later = AppState(enabled = true).let { it.copy(current = it.current.copy(tone = it.current.tone.copy(width = "FUTURE"))) }
        assertEquals(WidthKind.GENTLE, later.widthKind)
    }

    @Test fun refusedSurroundFallsBackToGentle() {
        val phone = AppState(enabled = true, useSystemSurround = true)
        assertEquals(WidthKind.GENTLE, phone.withoutPhoneSurround().widthKind)
    }

    @Test fun choosingAKindAndBackIsNotAnEdit() {
        val saved = AppState(enabled = true)
        fun choose(state: AppState, kind: WidthKind) =
            state.copy(current = state.current.copy(tone = state.current.tone.copy(width = state.widthChoice(kind))))
        val real = choose(saved, WidthKind.REAL)
        assertTrue(PresetSame.edited(saved.current, real.current))
        val back = choose(real, WidthKind.GENTLE)
        assertTrue(!PresetSame.edited(saved.current, back.current))
        // The same for a preset that used the phone's surround before the choice.
        val phone = saved.copy(useSystemSurround = true)
        val phoneBack = choose(choose(phone, WidthKind.GENTLE), WidthKind.PHONE)
        assertTrue(!PresetSame.edited(phone.current, phoneBack.current))
    }
}
