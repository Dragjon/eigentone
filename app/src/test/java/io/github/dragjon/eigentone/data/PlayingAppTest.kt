package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayingAppTest {
    private val own = "io.github.dragjon.eigentone"

    @Test
    fun picksMediaOverGamesAndIgnoresAlerts() {
        assertEquals("com.spotify.music", PlayingApp.pick(listOf("com.chess" to 14, "com.spotify.music" to 1), own, null))
        assertEquals("com.chess", PlayingApp.pick(listOf("com.chess" to 14), own, null))
        // A notification sound (5) or an alarm (4) isn't what app presets are for.
        assertNull(PlayingApp.pick(listOf("com.whatsapp" to 5, "com.sec.android.app.clockpackage" to 4), own, null))
    }

    @Test
    fun neverItsOwnSound() {
        assertNull(PlayingApp.pick(listOf(own to 1), own, null))
    }

    @Test
    fun keepsTheAppAlreadyPlaying() {
        val both = listOf("com.google.android.youtube" to 1, "com.spotify.music" to 1)
        assertEquals("com.spotify.music", PlayingApp.pick(both, own, previous = "com.spotify.music"))
        assertEquals("com.google.android.youtube", PlayingApp.pick(both, own, previous = "com.chess"))
    }
}
