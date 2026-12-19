package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import io.github.dragjon.eigentone.ui.drawerHeightPx
import io.github.dragjon.eigentone.ui.signedDb
import io.github.dragjon.eigentone.ui.snapDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Release045Test {
    private fun preset(id: String, gainDb: Double, preampDb: Double = 0.0) =
        Preset(id, id, preampDb, listOf(Filter(1, FilterType.LOW_SHELF, 100.0, gainDb, 0.71)))

    private val device = preset("user:device", 4.0)
    private val app = preset("user:app", 4.0)

    private fun stacked(method: StackMethod, on: Boolean = true) = AppState(
        current = device,
        presets = listOf(device, app),
        stackAppPresets = on,
        stackMethod = method,
        appLayerId = app.id,
    )

    private fun bassAt(state: AppState) = Eq.curveDb(Processing.effectiveFilters(state, 0.0), 30.0)

    @Test
    fun `each stacking method treats an overlap its own way`() {
        assertEquals(8.0, StackMethod.ADD.combine(4.0, 4.0), 1e-9)
        assertEquals(6.0, StackMethod.SOFTENED.combine(4.0, 4.0), 1e-9)
        assertEquals(4.0, StackMethod.LARGER.combine(4.0, 4.0), 1e-9)
        // Opposite pushes always add, so they partly cancel.
        for (method in StackMethod.entries) assertEquals(1.0, method.combine(4.0, -3.0), 1e-9)
        assertEquals(-6.0, StackMethod.SOFTENED.combine(-4.0, -4.0), 1e-9)
    }

    @Test
    fun `an app preset layers over the device's by the chosen method`() {
        assertEquals(8.0, bassAt(stacked(StackMethod.ADD)), 0.3)
        assertEquals(6.0, bassAt(stacked(StackMethod.SOFTENED)), 0.3)
        assertEquals(4.0, bassAt(stacked(StackMethod.LARGER)), 0.3)
        // Off, only the current preset plays, as before.
        assertEquals(4.0, bassAt(stacked(StackMethod.ADD, on = false)), 0.3)
    }

    @Test
    fun `the app's preset isn't layered over itself`() {
        val state = stacked(StackMethod.ADD).copy(current = app)
        assertNull(state.appLayer())
        assertEquals(4.0, bassAt(state), 0.3)
    }

    @Test
    fun `an app preset's level is combined like its curve`() {
        val state = stacked(StackMethod.ADD).copy(
            current = device.copy(preampDb = -3.0),
            presets = listOf(device, app.copy(preampDb = -2.0)),
        )
        assertEquals(-2.0, Processing.layerLevelDb(state), 1e-9)
        assertEquals(-1.0, Processing.layerLevelDb(state.copy(stackMethod = StackMethod.SOFTENED)), 1e-9)
    }

    @Test
    fun `balance is kept per output and an old one moves to the first output seen`() {
        val old = AppState(balance = 0.3)
        val moved = old.withLegacyBalanceMovedTo(OutputInfo("Wired", "Wired headphones"))
        assertEquals(0.3, moved.balanceFor("Wired"), 1e-9)
        assertEquals(0.0, moved.balanceFor("speaker"), 1e-9)
        // Moving again changes nothing.
        assertEquals(moved, moved.withLegacyBalanceMovedTo(OutputInfo("speaker", "Phone speaker")))
    }

    @Test
    fun `levels near zero read as zero without a sign`() {
        assertEquals("0.0 dB", signedDb(-0.04))
        assertEquals("0.0 dB", signedDb(0.04))
        assertEquals("0 dB", signedDb(-0.3, decimals = 0))
        assertEquals("-0.1 dB", signedDb(-0.06))
        assertEquals("+2.5 dB", signedDb(2.5))
        assertEquals(0.0, snapDb(-0.04f), 0.0)
        assertEquals(1.2, snapDb(1.2371f), 1e-9)
    }

    @Test
    fun `starred presets come first and keep their order`() {
        val list = listOf("a", "b", "c", "d").map { Preset(it, it) }
        assertEquals(listOf("c", "a", "b", "d"), PresetOrganiser.starredFirst(list, setOf("c")).map { it.id })
        assertEquals(listOf("b", "d", "a", "c"), PresetOrganiser.starredFirst(list, setOf("d", "b")).map { it.id })
    }

    @Test
    fun `the strip's drawer covers a control rather than ending across it`() {
        val toggle = androidx.compose.ui.geometry.Rect(0f, 900f, 1000f, 1040f)
        // Ending partway down the toggle, it grows past its foot.
        assertEquals(1050 - 100, drawerHeightPx(100f, 920, toggle, 10f))
        // Ending well clear above it, or below it, it's left alone.
        assertEquals(700, drawerHeightPx(100f, 700, toggle, 10f))
        assertEquals(1000, drawerHeightPx(100f, 1000, toggle, 10f))
        assertEquals(780, drawerHeightPx(100f, 780, toggle, 10f))
        // Ending above its middle, or just short of its top, it keeps its own height rather than leaving an empty band.
        assertEquals(795, drawerHeightPx(100f, 795, toggle, 10f))
        assertEquals(820, drawerHeightPx(100f, 820, toggle, 10f))
        // From its middle down, it covers the rest.
        assertEquals(1050 - 100, drawerHeightPx(100f, 870, toggle, 10f))
        assertEquals(500, drawerHeightPx(100f, 500, null, 10f))
    }
}
