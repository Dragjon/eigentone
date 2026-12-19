package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Designed rooms' cached files, which once showed among the user's own (user report). */
class StudioCacheTest {
    private val booth = StudioLibrary.rooms.first { it.key == "vocal_booth" }

    @Test fun theReportedFileIsTheVocalBooth() = assertEquals("room_cc971fb8", Studio.legacyCacheName(booth.id))

    @Test fun cachedFilesArentTheUsers() {
        assertTrue(Studio.isCacheName("room_cc971fb8"))
        assertTrue(Studio.isCacheName("design_cc971fb8_74r2"))
        assertTrue(Studio.isCacheName("builtin_speakers_room_74r2"))
        assertFalse(Studio.isCacheName("Eigentone test room"))
        assertFalse(Studio.isCacheName("room_tone_church"))
    }

    @Test fun aPresetOnACachedFileGetsItsRoom() {
        val designs = StudioLibrary.rooms.map { it.id }
        assertEquals(booth.id, Studio.fromCache("file:room_cc971fb8", designs))
        // Anything else is left as it was, including a cache no known room matches.
        assertEquals("file:room_00000001", Studio.fromCache("file:room_00000001", designs))
        assertEquals("file:My hall", Studio.fromCache("file:My hall", designs))
        assertEquals(Studio.BUILT_IN + "speakers_room", Studio.fromCache(Studio.BUILT_IN + "speakers_room", designs))
    }

    @Test fun loadingMovesSavedPresetsToTheRoom() {
        val base = AppState(enabled = true)
        val onCache = base.current.copy(tone = base.current.tone.copy(studio = "file:room_cc971fb8", studioMix = 1.0))
        val loaded = base.copy(current = onCache, presets = listOf(onCache.copy(id = "mine"))).migrated()
        assertEquals(booth.id, loaded.current.tone.studio)
        assertEquals(booth.id, loaded.presets.first { it.id == "mine" }.tone.studio)
        assertEquals(1.0, loaded.current.tone.studioMix, 0.0)
    }
}
