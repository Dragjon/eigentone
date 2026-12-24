package io.github.dragjon.eigentone.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import io.github.dragjon.eigentone.dsp.ParsedEq
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Single source of truth shared by the UI, the service and the Quick Settings tile. */
object Repo {
    private const val TAG = "EigentoneRepo"
    private const val MAX_UNDO = 50

    // A value this version doesn't know, such as a filter type from a newer one, falls back to its default
    // instead of making the whole file unreadable. Non-finite numbers are written rather than stopping every save.
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
        allowSpecialFloatingPointValues = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    val status = MutableStateFlow(EngineStatus())
    val output = MutableStateFlow(OutputInfo("speaker", "Phone speaker"))

    /** How far the music volume is below full, in dB. Drives loudness compensation. */
    val attenuationDb = MutableStateFlow(0.0)
    val spectrum = MutableStateFlow<FloatArray?>(null)

    /** What's playing, measured while the analyser runs. Null when it isn't. */
    val level = MutableStateFlow<OutputLevel?>(null)
    private var peakHeldSince = 0L

    /**
     * The last half minute of readings, kept whichever tab is shown, so Safe volume's line carries on behind the page
     * rather than jumping when it's seen again (user report).
     */
    val liveLevel = LiveLevel()

    /** When [liveLevel] last took a reading, from the analyser or the background meter, so its graph can follow. */
    val liveLevelAt = MutableStateFlow(0L)

    /** Adds a reading to Safe volume's history, from either meter. */
    fun addLiveLevel(atMs: Long, rmsDb: Float, peakDb: Float) {
        liveLevel.add(atMs, rmsDb, peakDb, attenuationDb.value)
        liveLevelAt.value = atMs
    }

    /** Whether the analyser runs on screen, so the background level meter knows to step aside. */
    val analyserOnScreen = MutableStateFlow(false)

    private var estimate: OutputEstimate? = null
    private var estimateFor: List<Any?> = emptyList()

    /** What Eigentone does to the level now, worked out again only when something it depends on changes. */
    private fun outputEstimate(): OutputEstimate? {
        val state = _state.value
        val left = leftAlone.value.takeUnless { comparing.value }
        val key = listOf(state, left, attenuationDb.value, output.value.key, scheduledNight.value, hearingCheckRunning.value)
        if (key != estimateFor) {
            estimateFor = key
            estimate = if (hearingCheckRunning.value) null else OutputEstimate.from(LeaveAlone.heard(state, left), attenuationDb.value, output.value.key, scheduledNight.value)
        }
        return estimate
    }

    /** Takes a new reading of the music from the analyser, for the output meter, holding the highest recent peak. */
    fun updateLevel(musicPeakDb: Float, musicRmsDb: Float) {
        val now = android.os.SystemClock.uptimeMillis()
        // Safe volume adds what the EQ does itself.
        addLiveLevel(now, musicRmsDb, musicPeakDb)
        val (peakDb, rmsDb) = outputEstimate()?.of(musicPeakDb, musicRmsDb, spectrum.value) ?: (musicPeakDb to musicRmsDb)
        val before = level.value
        if (before == null) {
            level.value = OutputLevel(peakDb, rmsDb)
            peakHeldSince = now
            return
        }
        val (next, renewed) = before.next(peakDb, rmsDb, now - peakHeldSince)
        if (renewed) peakHeldSince = now
        level.value = next
    }

    /** The hearing check is running, so the EQ steps aside. Never saved, so it can't get stuck on. */
    val hearingCheckRunning = MutableStateFlow(false)

    /** Two sounds are being compared, so switching between them skips the morph. Never saved. */
    val comparing = MutableStateFlow(false)

    /**
     * A tool is using the live sound and will put it back, so nothing automatic should change it meanwhile.
     * An A/B would otherwise switch to a third sound without saying so.
     */
    val toolBusy: Boolean get() = comparing.value || hearingCheckRunning.value

    /** Whether the time of day is inside the night mode schedule. Set by the service. */
    val scheduledNight = MutableStateFlow(false)

    /** The app playing audio, when notification access has been given. Set by the service. */
    val playingApp = MutableStateFlow<String?>(null)

    /** Apps heard playing since Eigentone started, newest first, offered first when adding an app's preset. */
    val recentApps = MutableStateFlow<List<String>>(emptyList())

    /**
     * The preset an app brought in, in place of the device's, and what was in use before it, so the sound goes back
     * once an app without a preset plays. Otherwise YouTube's preset stayed on for Spotify (user report).
     */
    private var appBrought: String? = null
    private var beforeApp: String? = null

    /** The app playing right now, or none while nothing plays, shown under the output in the strip. */
    val nowPlaying = MutableStateFlow<String?>(null)

    /** The app being left alone now, or null. Set by the service, and never saved. See [LeaveAlone]. */
    val leftAlone = MutableStateFlow<String?>(null)

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val undoStack = ArrayDeque<Preset>()
    private val redoStack = ArrayDeque<Preset>()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()
    private var committed: Preset = BuiltIns.flat

    /**
     * Edits to presets that were switched away from without saving, by preset id, so switching back brings
     * them back. Kept until the app is closed, or until they're saved or discarded.
     */
    private val unsaved = HashMap<String, Preset>()
    private val _editedIds = MutableStateFlow<Set<String>>(emptySet())

    /** Presets with edits waiting from earlier, for marking them in the list. */
    val editedIds: StateFlow<Set<String>> = _editedIds.asStateFlow()

    private fun keepEditsOf(current: Preset) {
        val saved = findPreset(current.id) ?: return
        if (PresetSame.same(saved, current)) unsaved.remove(current.id) else unsaved[current.id] = current.copy(tone = current.tone.copy(trimDb = 0.0))
        _editedIds.value = unsaved.keys.toSet()
    }

    private fun forgetEdits(id: String) {
        unsaved.remove(id)
        _editedIds.value = unsaved.keys.toSet()
    }
    private var file: AtomicFile? = null

    @OptIn(FlowPreview::class)
    fun init(context: Context) {
        if (file != null) return
        val atomic = AtomicFile(File(context.filesDir, "state.json"))
        file = atomic
        val saved = load(atomic)
        _state.value = saved?.migrated() ?: AppState(stateVersion = AppState.CURRENT_STATE_VERSION)
        committed = _state.value.current
        // What's saved depends on all three, so a change to any is written, by this one writer.
        val first = Triple(_state.value, _deviceSaved.value, comparing.value)
        combine(_state, _deviceSaved, comparing, ::Triple).dropWhile { it == first }
            .debounce(400).onEach { save() }.launchIn(scope)
    }

    /** Writes anything still waiting now, as the app goes out of sight, where Android may close it without a word. */
    fun flush() {
        scope.launch { save() }
    }

    /**
     * The sound as it was before a tool that plays previews opened, while one is open. The file keeps this, so a test
     * cut short, by Android closing the app or the phone restarting, comes back as the person's own sound rather than
     * as one side of a comparison, with their unsaved edits lost.
     */
    @Volatile private var beforePreview: AppState? = null

    /** Called by a tool as it opens, with the state before it changed anything, and with null as it closes. */
    fun holdSaved(before: AppState?) {
        beforePreview = before
    }

    private fun load(atomic: AtomicFile): AppState? = try {
        if (atomic.baseFile.exists()) {
            StateReader.read(atomic.readFully().decodeToString(), json)?.also { (_, lost) ->
                // Kept aside, as what couldn't be read is about to be saved over.
                if (lost.isNotEmpty()) {
                    Log.w(TAG, "Parts of the saved state were unreadable: $lost")
                    keepAside(atomic)
                }
            }?.state ?: throw IllegalStateException("not a saved state")
        } else {
            null
        }
    } catch (e: Exception) {
        // Kept aside before anything saves over it, so the presets can still be recovered.
        Log.w(TAG, "Saved state unreadable, using defaults", e)
        keepAside(atomic)
        null
    }

    private fun keepAside(atomic: AtomicFile) {
        runCatching { atomic.baseFile.copyTo(File(atomic.baseFile.parentFile, "state.json.bad"), overwrite = true) }
    }

    /**
     * The device settings as last saved, while the device tab has changes waiting. Null when there are none.
     * Until they're saved, the file keeps these, so closing the app drops the changes as it would a preset's.
     */
    private val _deviceSaved = MutableStateFlow<DeviceSettings?>(null)
    val deviceSaved: StateFlow<DeviceSettings?> = _deviceSaved.asStateFlow()

    /** Changes a device setting, live, keeping what was saved so the change can be discarded. */
    @Synchronized
    fun editDevice(transform: (AppState) -> AppState) {
        if (_deviceSaved.value == null) _deviceSaved.value = DeviceSettings.of(_state.value)
        _state.update(transform)
        // Changed back by hand to what was saved, there's nothing left to save.
        if (_deviceSaved.value == DeviceSettings.of(_state.value)) _deviceSaved.value = null
    }

    /** Keeps the device tab's changes. Returns what was saved before them, for [unsaveDevice], or null with none. */
    @Synchronized
    fun saveDevice(): DeviceSettings? = _deviceSaved.value.also { _deviceSaved.value = null }

    /** Takes a save back: the changes stay, waiting to be saved again over [saved]. */
    @Synchronized
    fun unsaveDevice(saved: DeviceSettings) {
        if (_deviceSaved.value == null && DeviceSettings.of(_state.value) != saved) _deviceSaved.value = saved
    }

    /**
     * Changes a device setting for good, from somewhere other than the device tab, such as a hearing check. Made to the
     * waiting changes' saved side too: written to the live state alone, the file kept the old value, so it was lost
     * once the app closed.
     */
    @Synchronized
    fun updateDevice(transform: (AppState) -> AppState) {
        _deviceSaved.value = _deviceSaved.value?.let { DeviceSettings.of(transform(it.applyTo(_state.value))) }
        _state.update(transform)
        if (_deviceSaved.value == DeviceSettings.of(_state.value)) _deviceSaved.value = null
    }

    /** Puts the device settings back as they were saved, returning the changes dropped so they can be restored. */
    @Synchronized
    fun discardDevice(): DeviceSettings? {
        val saved = _deviceSaved.value ?: return null
        val dropped = DeviceSettings.of(_state.value)
        _deviceSaved.value = null
        _state.update { saved.applyTo(it) }
        // The noise mode decides which preset plays, so going back to the old one loads that again.
        if (dropped.listeningMode != saved.listeningMode) setListeningMode(saved.listeningMode)
        return dropped
    }

    /** Brings back device changes that were just discarded, as changes waiting to be saved again. */
    fun restoreDevice(dropped: DeviceSettings) = editDevice { dropped.applyTo(it) }

    private val saveLock = Any()
    private var lastSaved: AppState? = null

    /** What the file should hold now: device changes waiting to be saved, and a tool's preview, aren't written. */
    @Synchronized
    internal fun toSave(): AppState {
        val now = _state.value
        val settled = _deviceSaved.value?.applyTo(now) ?: now
        val before = beforePreview?.takeIf { comparing.value } ?: return settled
        return settled.copy(current = before.current, bypass = before.bypass)
    }

    private fun save(): Unit = synchronized(saveLock) {
        val atomic = file ?: return
        val value = toSave()
        if (value == lastSaved) return
        val stream = try {
            atomic.startWrite()
        } catch (e: Exception) {
            Log.w(TAG, "Could not open state file", e)
            return
        }
        try {
            stream.write(json.encodeToString(AppState.serializer(), value).encodeToByteArray())
            atomic.finishWrite(stream)
            lastSaved = value
        } catch (e: Exception) {
            Log.w(TAG, "Could not save state", e)
            atomic.failWrite(stream)
        }
    }

    fun update(transform: (AppState) -> AppState) = _state.update(transform)

    /** Live edit of the working preset, e.g. during a drag. Call [commit] when the gesture ends. */
    fun edit(transform: (Preset) -> Preset) = _state.update { it.copy(current = transform(it.current)) }

    /** Live edit of the tone adjustments saved with the current preset. */
    fun editTone(transform: (Tone) -> Tone) = edit { it.copy(tone = transform(it.tone)) }

    /** Records one undo step for everything edited since the previous commit. */
    @Synchronized
    fun commit() {
        val now = _state.value.current
        if (now == committed) return
        undoStack.addLast(committed)
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        committed = now
        _canUndo.value = true
        // A new change starts a new history, so what was undone can no longer be brought back.
        redoStack.clear()
        _canRedo.value = false
    }

    @Synchronized
    fun undo() {
        commit()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(committed)
        committed = previous
        _state.update { it.copy(current = previous) }
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = true
    }

    @Synchronized
    fun redo() {
        // Anything edited since the undo starts a new history, which clears what could be redone.
        commit()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(committed)
        committed = next
        _state.update { it.copy(current = next) }
        _canUndo.value = true
        _canRedo.value = redoStack.isNotEmpty()
    }

    /** Switches preset. Unsaved edits to the one being left are kept, and the new one's are brought back. */
    @Synchronized
    fun loadPreset(preset: Preset) {
        val leaving = _state.value.current
        // Loading the preset already in use would throw its edits away; Discard is the way to do that.
        if (leaving.id == preset.id) return
        commit()
        keepEditsOf(leaving)
        _state.update { it.copy(current = unsaved[preset.id] ?: preset) }
        commit()
    }

    /** Puts the current preset back as it was saved, dropping its edits. */
    @Synchronized
    fun discardEdits() {
        val current = _state.value.current
        val saved = findPreset(current.id) ?: return
        forgetEdits(current.id)
        commit()
        _state.update { it.copy(current = saved) }
        commit()
    }

    fun allPresets(state: AppState = _state.value): List<Preset> = BuiltIns.all + state.presets

    fun findPreset(id: String): Preset? = allPresets().firstOrNull { it.id == id }

    @Synchronized
    fun saveCurrentAs(name: String) {
        // A preview's level trim is never part of what's saved.
        val current = _state.value.current
        val preset = current.copy(id = "user:${UUID.randomUUID()}", name = name, tone = current.tone.copy(trimDb = 0.0))
        _state.update { it.copy(current = preset, presets = it.presets + preset) }
        commit()
    }

    /**
     * Saves the sound in use as [name] and uses it wherever [before] was used on [outputKey], so it's still there when
     * the headphones next connect. [before] stays as it was, with any edits it had waiting, to compare with later.
     */
    @Synchronized
    fun saveBeside(before: Preset, name: String, outputKey: String) {
        keepEditsOf(before)
        saveCurrentAs(name)
        _state.update { Profiles.moved(it, outputKey, before.id, it.current.id) }
    }

    /** Overwrites the user preset the working copy came from. Built-ins cannot be overwritten. */
    @Synchronized
    fun overwriteCurrent() {
        _state.update { s ->
            val saved = s.current.copy(tone = s.current.tone.copy(trimDb = 0.0))
            s.copy(presets = s.presets.map { if (it.id == s.current.id) saved else it })
        }
        forgetEdits(_state.value.current.id)
    }

    /** Renames a user preset, including the working copy if it's the one in use. */
    fun renamePreset(id: String, name: String) {
        _state.update { s -> s.renamedPreset(id, name) }
        rewriteHistory(id) { it.copy(name = name) }
    }

    /** Undo steps hold whole presets, so details filed outside the sound have to follow them. */
    @Synchronized
    private fun rewriteHistory(id: String, change: (Preset) -> Preset) {
        for (stack in listOf(undoStack, redoStack)) {
            for (i in stack.indices) if (stack[i].id == id) stack[i] = change(stack[i])
        }
        if (committed.id == id) committed = change(committed)
        unsaved[id]?.let { unsaved[id] = change(it) }
    }

    /** Files a user preset in a folder, including the working copy if it's the one in use. */
    fun moveToFolder(id: String, folder: String?) {
        val cleaned = PresetOrganiser.cleanFolder(folder)
        _state.update { s ->
            s.copy(
                presets = s.presets.map { if (it.id == id) it.copy(folder = cleaned) else it },
                current = if (s.current.id == id) s.current.copy(folder = cleaned) else s.current,
            )
        }
        rewriteHistory(id) { it.copy(folder = cleaned) }
    }

    /** Returns the sound to a clean start. Presets and output choices are kept. */
    @Synchronized
    fun resetSound() {
        unsaved.clear()
        _editedIds.value = emptySet()
        // Device changes waiting to be saved are reset too, so they mustn't come back from what was saved.
        _deviceSaved.value = null
        commit()
        _state.update { it.resetSound() }
        commit()
    }

    /**
     * Copies a saved preset, just below the original and in the same folder, as it was saved rather than
     * with any edits waiting on it. Returns the copy, or null if there's no such preset.
     */
    @Synchronized
    fun duplicatePreset(id: String, name: String): Preset? {
        val original = findPreset(id) ?: return null
        val copy = original.copy(id = "user:${UUID.randomUUID()}", name = name, tone = original.tone.copy(trimDb = 0.0))
        _state.update { s ->
            val at = s.presets.indexOfFirst { it.id == id }
            val presets = if (at < 0) s.presets + copy else s.presets.toMutableList().apply { add(at + 1, copy) }
            s.copy(presets = presets)
        }
        return copy
    }

    /** Deletes a preset, returning a way to bring back it alone, whatever else has changed since. */
    @Synchronized
    fun deletePreset(id: String): () -> Unit {
        val before = _state.value
        val edits = unsaved[id]
        forgetEdits(id)
        _state.update { s ->
            s.copy(
                presets = s.presets.filterNot { it.id == id },
                outputProfiles = s.outputProfiles.filterValues { it != id },
                appProfiles = s.appProfiles.filterValues { it != id },
                favorites = s.favorites - id,
            )
        }
        return {
            synchronized(this) {
                _state.update { it.withPresetBack(id, before) }
                if (edits != null) {
                    unsaved[id] = edits
                    _editedIds.value = unsaved.keys.toSet()
                }
            }
        }
    }

    fun importPreset(name: String, parsed: ParsedEq, info: CorrectionInfo? = null) {
        val preset = Preset("user:${UUID.randomUUID()}", name, parsed.preampDb, parsed.filters, tone = Tone(correctionInfo = info))
        _state.update { it.copy(presets = it.presets + preset) }
        loadPreset(preset)
    }

    /** Adds a preset from a full-detail curve, such as an imported GraphicEQ file. */
    fun importCurve(name: String, points: List<ShapePoint>) {
        val preset = Preset("user:${UUID.randomUUID()}", name, 0.0, emptyList(), tone = Tone(importedCurve = points))
        _state.update { it.copy(presets = it.presets + preset) }
        loadPreset(preset)
    }

    /**
     * Assigns a preset to an output, or clears the assignment when [presetId] is null. Kept at once, never part of
     * the device tab's draft (see [DeviceSettings]). Returns what [outputKey] held before, for Undo.
     */
    fun assignToOutput(outputKey: String, presetId: String?): String? {
        var before: String? = null
        _state.update { s ->
            before = s.outputProfiles[outputKey]
            s.copy(outputProfiles = if (presetId == null) s.outputProfiles - outputKey else s.outputProfiles + (outputKey to presetId))
        }
        return before
    }

    fun toggleFavorite(id: String) {
        _state.update { s ->
            s.copy(favorites = if (id in s.favorites) s.favorites - id else s.favorites + id)
        }
    }

    fun toggleFavoriteShape(id: String) {
        _state.update { s ->
            s.copy(favoriteShapes = if (id in s.favoriteShapes) s.favoriteShapes - id else s.favoriteShapes + id)
        }
    }

    fun saveShape(shape: CustomShape) {
        _state.update { s ->
            val replaced = s.customShapes.any { it.id == shape.id }
            s.copy(customShapes = if (replaced) s.customShapes.map { if (it.id == shape.id) shape else it } else s.customShapes + shape)
        }
    }

    fun deleteShape(id: String) {
        _state.update { s ->
            s.copy(customShapes = s.customShapes.filterNot { it.id == id }, favoriteShapes = s.favoriteShapes - id)
        }
    }

    fun dismissPrompt(key: String) {
        _state.update { it.copy(dismissedPrompts = it.dismissedPrompts + key) }
    }

    /** Assigns a preset to an app, or clears it when [presetId] is null. */
    fun assignToApp(packageName: String, presetId: String?) {
        _state.update { s ->
            val profiles = if (presetId == null) s.appProfiles - packageName else s.appProfiles + (packageName to presetId)
            // The app playing now takes its new layer at once, rather than at its next start.
            val layer = if (s.stackAppPresets && packageName == playingApp.value) presetId else s.appLayerId
            s.copy(appProfiles = profiles, appLayerId = layer)
        }
        // In place of the device's, the app playing now takes it at once too, as it would at its next start.
        val state = _state.value
        if (!state.stackAppPresets && packageName == playingApp.value && presetId != null && state.current.id != presetId) {
            findPreset(presetId)?.let { bringForApp(it) }
        }
    }

    /** Has Eigentone step aside for an app, or stop doing so, at once if it's the one playing. */
    fun setLeftAlone(packageName: String, on: Boolean) {
        val playing = playingApp.value
        _state.update { LeaveAlone.set(it, packageName, on, playing) }
        val state = _state.value
        if (packageName != playing || state.stackAppPresets) return
        // In place of the device's, the app's own preset goes or comes back with it.
        if (on) backFromApp() else state.appProfiles[packageName]?.let(::findPreset)?.let { if (state.current.id != it.id) bringForApp(it) }
    }

    /** Loads an app's preset in place of the device's, noting what to go back to. */
    private fun bringForApp(preset: Preset) {
        // A preset picked by hand since the last app brought one is what's in use now, and what to go back to.
        val current = _state.value.current.id
        if (appBrought == null || current != appBrought) beforeApp = current
        loadPreset(preset)
        appBrought = preset.id
    }

    /** Adds a preset from a share code and starts using it. Returns false if the code isn't valid. */
    fun importShareCode(code: String): Boolean {
        val preset = ShareCode.decode(code) ?: return false
        _state.update { it.copy(presets = it.presets + preset) }
        loadPreset(preset)
        return true
    }

    /**
     * A different app started playing, so use its preset if it has one: layered over the device's when presets
     * stack, or in place of it when they don't.
     */
    fun onPlayingAppChanged(packageName: String?) {
        // Not noted while a tool is open, so the next report after it closes still loads the app's preset.
        if (toolBusy) return
        if (playingApp.value == packageName) return
        playingApp.value = packageName
        if (packageName != null) recentApps.value = (listOf(packageName) + recentApps.value.filter { it != packageName }).take(RECENT_APPS)
        val state = _state.value
        // One left alone has no use for a preset, which would only change the sound behind it.
        val preset = packageName?.takeIf { it !in state.leaveAlone }?.let { state.appProfiles[it] }?.let(::findPreset)
        if (state.stackAppPresets) {
            // An app without a preset of its own plays with the device's alone.
            _state.update { it.copy(appLayerId = preset?.id) }
            return
        }
        if (preset != null) {
            if (state.current.id != preset.id) bringForApp(preset)
            return
        }
        // An app without a preset of its own: the sound an app brought in goes back to the device's, or to what was in
        // use before, unless it's been changed since.
        backFromApp()
    }

    /** Puts back what an app's preset took the place of, unless the sound has been changed since. */
    private fun backFromApp() {
        val state = _state.value
        val brought = appBrought ?: return
        appBrought = null
        if (state.current.id != brought) return
        val back = Profiles.presetIdFor(state, output.value.key) ?: beforeApp
        back?.let(::findPreset)?.let(::loadPreset)
    }

    /** Turns layering app presets over the device's on or off, taking effect for the app playing now. */
    fun setStacking(on: Boolean) {
        val app = playingApp.value
        // Layered over the device's preset, which an app's may have taken the place of.
        if (on) backFromApp()
        _state.update { s -> s.copy(stackAppPresets = on, appLayerId = if (on) app?.let { s.appProfiles[it] } else null) }
    }

    /** Moves through favourites, or every preset when there are none. */
    fun nextPreset() {
        if (toolBusy) return
        val state = _state.value
        val all = BuiltIns.all + state.presets
        val cycle = all.filter { it.id in state.favorites }.ifEmpty { all }
        val index = cycle.indexOfFirst { it.id == state.current.id }
        loadPreset(cycle[(index + 1) % cycle.size])
    }

    /** Changes the noise control mode and loads that mode's preset, if this output has one. */
    fun setListeningMode(mode: ListeningMode) {
        editDevice { it.copy(listeningMode = mode) }
        val state = _state.value
        val preset = Profiles.presetIdFor(state, output.value.key)?.let(::findPreset) ?: return
        if (state.current.id != preset.id) loadPreset(preset)
    }

    /** Returns false if the text was not a valid backup. Settings outside presets aren't included. */
    fun restoreBackup(text: String): Boolean {
        val backup = BackupCodec.decode(text)?.takeIf { BackupCodec.isOurs(text, it) } ?: return false
        // Edits waiting on a preset the backup replaces belong to the old version.
        synchronized(this) {
            backup.presets.forEach { forgetEdits(it.id) }
            val current = _state.value.current
            val untouched = PresetSame.same(findPreset(current.id), current)
            commit()
            updateDevice { BackupCodec.merge(it, backup) }
            // The preset in use plays as restored. Left as it was, it showed as edited, and Save put the old one back.
            if (untouched) findPreset(current.id)?.let { restored -> _state.update { it.copy(current = restored) } }
            commit()
        }
        return true
    }

    /** Takes back a restore, from [before] it and just [after], keeping presets made since. */
    @Synchronized
    fun undoRestore(before: AppState, after: AppState) {
        updateDevice { BackupCodec.unmerge(it, before, after) }
        commit()
    }

    /** How many recently played apps are offered first. */
    private const val RECENT_APPS = 8
}
