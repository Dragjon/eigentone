package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import io.github.dragjon.eigentone.dsp.Spectrum
import io.github.dragjon.eigentone.dsp.StereoStage
import io.github.dragjon.eigentone.dsp.StudioStream
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** What the full review of the app found, so none of it comes back. */
class ReviewFixesTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val mine = Preset("user:mine", "Mine", filters = listOf(Filter(1, FilterType.BELL, 1000.0, 3.0, 1.0)))

    @After
    fun putBack() {
        Repo.comparing.value = false
        Repo.holdSaved(null)
        Repo.update { AppState() }
        Repo.saveDevice()
    }

    // Saving

    @Test
    fun oneUnreadableSettingCostsOnlyItself() {
        val text = json.encodeToString(AppState.serializer(), AppState(presets = listOf(mine), enabled = true))
        val broken = text.replaceFirst("{", "{\"nightMode\":{\"not\":\"a number\"},")
        val read = StateReader.read(broken, json)!!
        assertEquals(listOf(mine), read.state.presets)
        assertTrue("nightMode" in read.lost)
        assertNull(StateReader.read("not a state", json))
    }

    @Test
    fun onePresetThatWontReadLeavesTheOthers() {
        val text = json.encodeToString(AppState.serializer(), AppState(presets = listOf(mine)))
        val broken = text.replaceFirst("\"presets\":[", "\"presets\":[{\"id\":5,\"name\":[]},")
        assertEquals(listOf(mine), StateReader.read(broken, json)!!.state.presets)
    }

    @Test
    fun aPreviewIsntWhatsSaved() {
        Repo.update { AppState(presets = listOf(mine), current = mine) }
        Repo.holdSaved(Repo.state.value)
        Repo.comparing.value = true
        Repo.edit { it.copy(preampDb = -9.0) }
        assertEquals(mine, Repo.toSave().current)
        Repo.comparing.value = false
        assertEquals(-9.0, Repo.toSave().current.preampDb, 0.0)
    }

    @Test
    fun aDeletedPresetComesBackWithWhereItWasUsed() {
        Repo.update { AppState(presets = listOf(mine), current = mine, outputProfiles = mapOf("Bluetooth:Buds" to mine.id)) }
        val bringBack = Repo.deletePreset(mine.id)
        assertNull(Repo.findPreset(mine.id))
        bringBack()
        assertEquals(mine, Repo.findPreset(mine.id))
        assertEquals(mine.id, Repo.state.value.outputProfiles["Bluetooth:Buds"])
    }

    @Test
    fun takingASaveBackLeavesTheDeviceChangesWaiting() {
        Repo.update { AppState() }
        Repo.editDevice { it.copy(loudness = true) }
        val before = Repo.saveDevice()
        assertNotNull(before)
        Repo.unsaveDevice(before!!)
        assertNotNull(Repo.saveDevice())
        assertNull(Repo.saveDevice())
    }

    // Hearing check

    @Test
    fun aNormalEarNeedsNoCorrection() {
        val ear = HearingTest.DEFAULT_FREQUENCIES.associateWith { EqualLoudness.thresholdDb(it) - 60 }
        val result = HearingResult(Ear.entries.associateWith { ear })
        assertTrue(result.shapePoints().toString(), result.shapePoints().all { it.db == 0.0 })
        assertTrue(result.earLevels().left.all { it.db == 0.0 })
    }

    @Test
    fun luckyGuessesHardlyMoveTheHearingCheck() {
        // Someone who hears down to -60 dB and says yes to one silent tone in ten.
        val random = Random(7)
        val errors = (1..300).flatMap {
            val test = HearingTest()
            while (!test.isDone) test.answer(test.levelDb >= -60.0 || random.nextInt(10) == 0)
            test.result().thresholds.values.flatMap { it.values }.map { it + 60.0 }
        }
        val rms = kotlin.math.sqrt(errors.map { it * it }.average())
        assertTrue("$rms dB", rms < 3.5)
    }

    // Tone tools and safe volume

    @Test
    fun theSweepKeepsToItsLimitThroughABoost() {
        val boosted = AppState(current = mine.copy(filters = listOf(Filter(1, FilterType.BELL, 1000.0, 10.0, 1.0))), autoHeadroom = false)
        assertEquals(10.0, Sweep.liftDb(Processing.target(boosted, 0.0), 1000.0), 0.6)
        // A cut isn't made up for: the tone is never turned up.
        val cut = AppState(current = mine.copy(filters = listOf(Filter(1, FilterType.BELL, 1000.0, -10.0, 1.0))), autoHeadroom = false)
        assertEquals(0.0, Sweep.liftDb(Processing.target(cut, 0.0), 1000.0), 0.0)
    }

    @Test
    fun aFlatSpeakerMeasuresFlat() {
        val reading = RoomMeasurement.read(RoomMeasurement.signal(), 0)
        val spread = reading.levels.max() - reading.levels.min()
        assertTrue("$spread dB", spread < 0.01)
    }

    @Test
    fun aModelIsntFoundInsideAnothersName() {
        fun model(name: String) = HeadphoneModel("Sennheiser", name, "x", 100.0)
        val hd6 = model("HD 6")
        val hd650 = model("HD 650")
        assertEquals(hd650, HeadphoneLevels.match("Sennheiser HD650", listOf(hd6, hd650)))
        assertEquals(hd650, HeadphoneLevels.match("Sennheiser HD 650", listOf(hd6, hd650)))
        assertNull(HeadphoneLevels.match("Sennheiser HD650", listOf(hd6)))
    }

    @Test
    fun childrenAreAllowedLess() {
        assertEquals(40.0, SafeVolume.weeklyHours(75.0, SafeVolume.KIDS_SAFE_DBA), 1e-9)
        assertEquals(SafeVolume.Zone.SAFE, SafeVolume.zone(79.0))
        assertEquals(SafeVolume.Zone.CAREFUL, SafeVolume.zone(79.0, SafeVolume.KIDS_SAFE_DBA))
        assertEquals(SafeVolume.Zone.LOUD, SafeVolume.zone(80.0, SafeVolume.KIDS_SAFE_DBA))
    }

    // Find my sound and Refine

    @Test
    fun findMySoundCanSettleBetweenNothingAndTheFullGap() {
        fun bass(vararg picks: Choice): Double {
            val finder = SoundFinder(Tone())
            picks.forEach(finder::choose)
            return finder.answer(Trait.BASS)
        }
        assertEquals(3.5, bass(Choice.B, Choice.B), 0.0)
        assertEquals(1.0, bass(Choice.B, Choice.A), 0.0)
        assertEquals(1.0, bass(Choice.B, Choice.NO_PREFERENCE), 0.0)
        assertEquals(-3.5, bass(Choice.A, Choice.A), 0.0)
        assertEquals(-1.0, bass(Choice.A, Choice.B), 0.0)
        assertEquals(0.0, bass(Choice.NO_PREFERENCE), 0.0)
    }

    @Test
    fun strengthBuiltInSoundsTheSame() {
        val tone = Tone(strength = 0.5, bassDb = 6.0, trebleDb = -4.0, graphicDb = List(10) { it - 4.0 })
        val half = mine.copy(tone = tone)
        val full = half.copy(tone = SoundFinder.atFullStrength(tone))
        assertEquals(1.0, full.tone.strength, 0.0)
        for (i in 0..50) {
            val hz = io.github.dragjon.eigentone.dsp.Eq.logFreq(i / 50.0)
            assertEquals(
                io.github.dragjon.eigentone.dsp.Eq.curveDb(Processing.presetFilters(half), hz),
                io.github.dragjon.eigentone.dsp.Eq.curveDb(Processing.presetFilters(full), hz), 0.15,
            )
        }
    }

    @Test
    fun noSideOfFindMySoundGoesPastFullScale() {
        val flat = BuiltIns.flat
        val below = SoundFinder.roomFor(flat, SoundFinder.widest(flat.tone), true)
        assertTrue("$below", below in 1.0..6.0)
        for (tone in SoundFinder.widest(flat.tone)) {
            val p = SoundFinder.levelMatched(flat, tone, flat, true, below)
            val filters = Processing.presetFilters(p)
            val peak = (0..60).maxOf { io.github.dragjon.eigentone.dsp.Eq.curveDb(filters, io.github.dragjon.eigentone.dsp.Eq.logFreq(it / 60.0)) }
            assertTrue(peak + Processing.inputOf(p, filters, true) <= 0.05)
        }
    }

    @Test
    fun refineNeverAsksTheSamePairTwiceRunning() {
        for (seed in 1L..6L) {
            val random = Random(seed)
            val refiner = Refiner(seed)
            var last: RefinePair? = null
            while (!refiner.isDone) {
                val pair = refiner.current!!
                last?.let { assertTrue("seed $seed", pair != it && pair != RefinePair(it.b, it.a)) }
                last = pair
                refiner.choose(Choice.entries[random.nextInt(3)])
            }
            assertTrue(refiner.result().all { kotlin.math.abs(it) <= 6.0 })
        }
    }

    // Sound

    @Test
    fun crossfeedNeverGoesPastFullScale() {
        val stage = StereoStage(48000)
        val buffer = FloatArray(48000 * 2) { i -> if (i % 2 == 0) (if ((i / 2 / 60) % 2 == 0) 1f else -1f) else 0f }
        stage.process(buffer, buffer.size, 0f, 0f, 1f)
        assertTrue("${buffer.max()}", buffer.all { kotlin.math.abs(it) <= 1f })
    }

    @Test
    fun aBassCharacterKeepsItsMakeupBesideNightMode() {
        val tamers = Tamers(bass = BassCharacter.SUSTAIN, bassAmount = 8.0)
        val night = Dynamics.resolve(1.0, 0.0, Compressor(), 0.0)
        val with = Dynamics.plan(night, tamers).first()
        val without = Dynamics.plan(night, Tamers()).first()
        assertTrue(with.band.makeupDb > without.band.makeupDb + 1)
    }

    @Test
    fun aStudioThatNeverPlayedLeavesNoThread() {
        fun threads() = Thread.getAllStackTraces().keys.count { it.name == "studio" && it.isAlive }
        val before = threads()
        val long = FloatArray(48000) { if (it == 0) 1f else 0.0001f }
        repeat(5) { StudioStream(arrayOf(long, long, long, long)) }
        assertEquals(before, threads())
    }

    @Test
    fun theSpectrumFallsToNothing() {
        var bars = FloatArray(4) { 1f }
        repeat(60) { bars = Spectrum.smooth(bars, FloatArray(4)) }
        assertTrue(bars.all { it == 0f })
    }

    @Test
    fun aPeakBesideADipKeepsBoth() {
        val spots = PeakFinder.spots()
        val peak = spots[8]
        val dip = spots[9]
        fun marks(peakSide: SidePick, dipSide: SidePick): List<SweepMark> {
            val finder = PeakFinder()
            while (!finder.isDone) {
                when (val q = finder.question!!) {
                    is PeakFinder.Question.Spot -> finder.answer(if (q.hz == peak) SpotAnswer.STANDS_OUT else if (q.hz == dip) SpotAnswer.WEAKER else SpotAnswer.SAME)
                    is PeakFinder.Question.Narrow -> finder.pick(if (q.hz == peak) peakSide else dipSide)
                }
            }
            return finder.marks()
        }
        // An eighth of an octave apart is two marks. Both answers on one note are none.
        assertEquals(setOf(Sweep.TOO_LOUD_DB, Sweep.TOO_QUIET_DB), marks(SidePick.SECOND, SidePick.SAME).map { it.gainDb }.toSet())
        assertTrue(marks(SidePick.SECOND, SidePick.FIRST).isEmpty())
    }

    /** A helper outlives an update, so commands it doesn't know must come with a new version, which replaces it. */
    @Test
    fun newHelperCommandsComeWithANewVersion() {
        val source = java.io.File("src/main/java/io/github/dragjon/eigentone/shell/ShellMain.kt").readText()
        val commands = Regex("(?m)^ {16}\"([a-z]+)\" ->").findAll(source).map { it.groupValues[1] }.toSortedSet()
        org.junit.Assert.assertEquals(
            "The helper's commands changed: raise ShellMain.PROTOCOL, then update this test",
            "48: appvolume balance blend codec crossfeed hold host latency levels mono ping players quit reverb setup skip stopstage studio volume width",
            "${io.github.dragjon.eigentone.shell.ShellMain.PROTOCOL}: ${commands.joinToString(" ")}",
        )
    }
}
