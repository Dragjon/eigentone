package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A saved file with something in it that won't read must cost that alone. */
class StateReaderTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true; allowSpecialFloatingPointValues = true }

    private fun preset(n: Int) = Preset(
        "user:$n", "Mine $n", preampDb = -n.toDouble(),
        filters = listOf(Filter(1, FilterType.BELL, 1000.0, 3.0, 1.0), Filter(2, FilterType.BELL, 4000.0 + n, -2.0, 2.0)),
        tone = Tone(bassDb = n.toDouble(), mono = 0.5, crossfeed = 0.3, importedCurve = listOf()),
        folder = "Folder",
    )

    private val state = AppState(
        enabled = true, current = preset(1), presets = listOf(preset(1), preset(2), preset(3)),
        outputProfiles = mapOf("bt:one" to "user:1", "speaker" to "user:2"), appProfiles = mapOf("a.b" to "user:3"),
        favorites = setOf("user:2"), appVolumes = mapOf("a.b" to 0.5, "c.d" to 0.7), leaveAlone = setOf("e.f"),
        earCorrections = mapOf("bt:one" to EarCorrection()),
    )

    private sealed interface Step
    private data class Key(val name: String) : Step
    private data class At(val index: Int) : Step

    private fun paths(value: JsonElement, here: List<Step> = emptyList()): List<List<Step>> = when (value) {
        is JsonObject -> value.flatMap { (k, v) -> listOf(here + Key(k)) + paths(v, here + Key(k)) }
        is JsonArray -> value.flatMapIndexed { i, v -> listOf(here + At(i)) + paths(v, here + At(i)) }
        else -> emptyList()
    }

    private fun put(value: JsonElement, path: List<Step>, bad: JsonElement): JsonElement {
        val step = path.firstOrNull() ?: return bad
        return when (step) {
            is Key -> JsonObject((value as JsonObject) + (step.name to put(value.getValue(step.name), path.drop(1), bad)))
            is At -> JsonArray((value as JsonArray).mapIndexed { i, v -> if (i == step.index) put(v, path.drop(1), bad) else v })
        }
    }

    private val root = json.encodeToJsonElement(AppState.serializer(), state) as JsonObject
    private val bads = listOf(JsonObject(mapOf("x" to JsonPrimitive(1))), JsonArray(listOf(JsonPrimitive(1))), JsonPrimitive("nonsense"))

    /** What a preset can't be read without. */
    private val needed = setOf("id", "name")

    @Test fun anyOneBadValueCostsOnlyItself() {
        val all = paths(root)
        assertTrue("${all.size} places", all.size > 200)
        for (path in all) for (bad in bads) {
            val read = StateReader.read(put(root, path, bad).toString(), json)
            assertNotNull("$path", read)
            val got = read!!.state
            val inPreset = path.getOrNull(0) == Key("presets") && path.getOrNull(1) is At
            val hit = if (inPreset) (path[1] as At).index else -1
            for (i in 0..2) {
                val mine = state.presets[i]
                when {
                    path == listOf(Key("presets")) -> Unit
                    i != hit -> assertEquals("$path $bad", mine, got.presets.single { it.id == mine.id })
                    // The whole preset gone bad, or what it can't do without.
                    path.size == 2 || (path[2] as Key).name in needed -> Unit
                    else -> {
                        val left = got.presets.singleOrNull { it.id == mine.id }
                        assertNotNull("$path $bad lost all of ${mine.name}", left)
                        assertEquals(mine.name, left!!.name)
                        if ((path[2] as Key).name != "filters") assertEquals("$path $bad", mine.filters, left.filters)
                        if ((path[2] as Key).name != "tone") assertEquals("$path $bad", mine.tone, left.tone)
                    }
                }
            }
            if (path[0] != Key("enabled")) assertTrue("$path", got.enabled)
            if (path[0] != Key("outputProfiles")) assertEquals("$path", state.outputProfiles, got.outputProfiles)
            if (path[0] != Key("appVolumes")) assertEquals("$path", state.appVolumes, got.appVolumes)
        }
    }

    /** As after an update changed what kind of value something is, in every preset at once. */
    @Test fun aFieldThatChangedInEveryPresetLosesNoPreset() {
        val bad = JsonObject(mapOf("x" to JsonPrimitive(1)))
        var text: JsonElement = root
        for (i in 0..2) {
            text = put(text, listOf(Key("presets"), At(i), Key("tone"), Key("bassDb")), bad)
            text = put(text, listOf(Key("presets"), At(i), Key("tone"), Key("crossfeed")), bad)
        }
        text = put(text, listOf(Key("current"), Key("tone"), Key("bassDb")), bad)
        val read = StateReader.read(text.toString(), json)!!
        assertEquals(state.presets.map { it.copy(tone = it.tone.copy(bassDb = 0.0, crossfeed = 0.0)) }, read.state.presets)
        assertEquals("Mine 1", read.state.current.name)
        assertEquals(0.5, read.state.current.tone.mono, 0.0)
        assertTrue("${read.lost}", "presets[2].tone.bassDb" in read.lost && "current.tone.bassDb" in read.lost)
        assertEquals(7, read.lost.size)
    }

    /** Without the one that won't read, the faders after it would each move to the wrong frequency. */
    @Test fun oneBadFaderNeverMovesTheOthers() {
        val faders = List(10) { it.toDouble() }
        val faded = state.copy(presets = listOf(preset(1).copy(tone = preset(1).tone.copy(graphicDb = faders))))
        val text = put(json.encodeToJsonElement(AppState.serializer(), faded), listOf(Key("presets"), At(0), Key("tone"), Key("graphicDb"), At(3)), JsonPrimitive("x"))
        val read = StateReader.read(text.toString(), json)!!
        assertEquals(emptyList<Double>(), read.state.presets.single().tone.graphicDb)
        assertEquals(1.0, read.state.presets.single().tone.bassDb, 0.0)
        assertEquals(listOf("presets[0].tone.graphicDb"), read.lost)
    }

    @Test fun aBackupWithABadValueStillRestoresTheRest() {
        val text = BackupCodec.encode(state)
        val backup = json.parseToJsonElement(text)
        val broken = put(backup, listOf(Key("presets"), At(1), Key("tone"), Key("mono")), JsonObject(emptyMap()))
        assertEquals(3, BackupCodec.decode(broken.toString())!!.presets.size)
        val worse = put(put(backup, listOf(Key("hearings")), JsonPrimitive(4)), listOf(Key("presets"), At(0), Key("name")), JsonArray(emptyList()))
        assertEquals(listOf("user:2", "user:3"), BackupCodec.decode(worse.toString())!!.presets.map { it.id })
    }

    @Test fun anotherAppsFileIsntABackup() {
        fun ours(text: String) = BackupCodec.decode(text)?.let { BackupCodec.isOurs(text, it) } == true
        for (other in listOf("{}", "{\"name\":\"x\",\"items\":[1,2]}", "{\"presets\":\"loud\"}", "[]", "hello", "")) assertFalse(other, ours(other))
        assertTrue("one with nothing in it yet", ours(BackupCodec.encode(AppState())))
        assertTrue(ours(BackupCodec.encode(state)))
    }

    @Test fun aCurveCopiedFromTheScreenReadsWithItsMinusSigns() {
        val wanted = ShapeText.Parsed.Points(listOf(ShapePoint(100.0, -4.0), ShapePoint(1600.0, 2.5)))
        for (sign in listOf("-", "\u2212", "\u2013")) assertEquals(sign, wanted, ShapeText.parse("100 ${sign}4\n1.6\u00A0kHz: +2.5\u00A0dB"))
        assertEquals(listOf(ShapePoint(20.0, -3.0), ShapePoint(25.0, 1.5)), ShapeText.parseGraphicEq("GraphicEQ: 20 \u22123; 25 1.5"))
    }
}
