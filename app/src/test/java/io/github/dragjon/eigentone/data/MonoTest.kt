package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.data.Mono.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonoTest {
    private val monoPreset = Preset("user:podcasts", "Podcasts", tone = Tone(mono = 1.0))
    private val halfPreset = Preset("user:half", "Half", tone = Tone(mono = 0.5))
    private val plain = Preset("user:music", "Music")
    private val on = AppState(enabled = true, current = monoPreset, presets = listOf(monoPreset, halfPreset, plain))

    @Test
    fun wantedOnlyWhileThePresetHasItAndTheSoundIsOn() {
        assertEquals(1.0, Mono.amount(on, suspended = false), 0.0)
        assertEquals(0.0, Mono.amount(on.copy(current = plain), suspended = false), 0.0)
        assertEquals(0.0, Mono.amount(on.copy(enabled = false), suspended = false), 0.0)
        assertEquals(0.0, Mono.amount(on.copy(bypass = true), suspended = false), 0.0)
        // The hearing check plays each ear alone.
        assertEquals(0.0, Mono.amount(on, suspended = true), 0.0)
    }

    @Test
    fun aLayeredAppPresetCanAddItAndTheLargerWins() {
        val layered = on.copy(current = plain, stackAppPresets = true, appLayerId = halfPreset.id)
        assertEquals(0.5, Mono.amount(layered, suspended = false), 0.0)
        assertEquals(0.0, Mono.amount(layered.copy(stackAppPresets = false), suspended = false), 0.0)
        assertEquals(1.0, Mono.amount(on.copy(stackAppPresets = true, appLayerId = halfPreset.id), suspended = false), 0.0)
    }

    @Test
    fun fullMonoUsesMonoAudioAndAnythingLessBlends() {
        assertTrue(Mono.full(1.0))
        assertFalse(Mono.full(0.5))
        assertEquals(0.0, Mono.blend(1.0), 0.0)
        assertEquals(0.5, Mono.blend(0.5), 0.0)
        assertEquals(0.0, Mono.blend(0.0), 0.0)
    }

    @Test
    fun turnsOnOnlyWhenOffAndOffOnlyWhatItTurnedOn() {
        assertEquals(Step.TURN_ON, Mono.step(want = true, owned = false, isOn = false))
        assertEquals(Step.TURN_OFF, Mono.step(want = false, owned = true, isOn = true))
    }

    @Test
    fun leavesSomeoneElsesMonoAlone() {
        // Already on in Android's settings: not Eigentone's to turn off later.
        assertEquals(Step.NONE, Mono.step(want = true, owned = false, isOn = true))
        assertEquals(Step.NONE, Mono.step(want = false, owned = false, isOn = true))
        // Turned off in Android's settings while wanted: stays off.
        assertEquals(Step.NONE, Mono.step(want = true, owned = true, isOn = false))
        // Turned off there, then no longer wanted: only the note is dropped.
        assertEquals(Step.FORGET, Mono.step(want = false, owned = true, isOn = false))
    }

    @Test
    fun saysWhenItWasLeftOn() {
        assertTrue(Mono.leftOn(want = false, owned = true, isOn = true))
        assertFalse(Mono.leftOn(want = true, owned = true, isOn = true))
        assertFalse(Mono.leftOn(want = false, owned = false, isOn = true))
    }

    @Test
    fun changingItCountsAsAnEdit() {
        assertEquals(listOf(PresetChanges.Part.MONO to 0), PresetChanges.of(plain, plain.copy(tone = Tone(mono = 0.4))))
    }
}

class MonoSavedFormatTest {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    @Test
    fun readsTheOnOrOffOfAnEarlierBuild() {
        assertEquals(0.0, json.decodeFromString(Tone.serializer(), """{"mono":false}""").mono, 0.0)
        assertEquals(1.0, json.decodeFromString(Tone.serializer(), """{"mono":true}""").mono, 0.0)
        assertEquals(0.4, json.decodeFromString(Tone.serializer(), """{"mono":0.4}""").mono, 0.0)
    }

    @Test
    fun savesAndReadsTheAmount() {
        val text = json.encodeToString(Tone.serializer(), Tone(mono = 0.25))
        assertEquals(0.25, json.decodeFromString(Tone.serializer(), text).mono, 0.0)
    }
}
