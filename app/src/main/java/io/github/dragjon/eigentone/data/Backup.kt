package io.github.dragjon.eigentone.data

import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.GraphicEq
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Backup(
    val version: Int = 1,
    val presets: List<Preset> = emptyList(),
    val outputProfiles: Map<String, String> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val customShapes: List<CustomShape> = emptyList(),
    val favoriteShapes: Set<String> = emptySet(),
    val appProfiles: Map<String, String> = emptyMap(),
    val codecChoices: Map<String, String> = emptyMap(),
    val appVolumes: Map<String, Double> = emptyMap(),
    // Null in a backup from before it existed, which leaves it as it is.
    val evenOutApps: Boolean? = null,
    val evenOutLeftOut: Set<String> = emptySet(),
    val leaveAlone: Set<String> = emptySet(),
    val studioRooms: List<StudioRoom> = emptyList(),
    val videoInSync: Boolean? = null,
    val gamesInSync: Boolean? = null,
    val earCorrections: Map<String, EarCorrection> = emptyMap(),
    val hearings: Map<String, HearingRecord> = emptyMap(),
    val earCorrection: EarCorrection? = null,
    val hearing: HearingRecord? = null,
    val compressor: Compressor? = null,
)

/** Reads and writes preset backups. Restored files are sanitised, since they could be edited. */
object BackupCodec {
    private const val MAX_FILTERS = 20
    private const val MAX_NAME = 80
    private const val MAX_IMPORT_GAIN = 30.0
    private const val MAX_PREAMP = 30.0
    private const val MAX_EAR_DB = 6.0
    private const val MAX_HEARING_DB = 120.0

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true; prettyPrint = true }

    fun encode(state: AppState): String = json.encodeToString(
        Backup.serializer(),
        Backup(
            presets = state.presets,
            outputProfiles = state.outputProfiles,
            favorites = state.favorites,
            customShapes = state.customShapes,
            favoriteShapes = state.favoriteShapes,
            appProfiles = state.appProfiles,
            codecChoices = state.codecChoices,
            appVolumes = state.appVolumes,
            evenOutApps = state.evenOutApps,
            evenOutLeftOut = state.evenOutLeftOut,
            leaveAlone = state.leaveAlone,
            studioRooms = state.studioRooms,
            videoInSync = state.videoInSync,
            gamesInSync = state.gamesInSync,
            earCorrections = state.earCorrections,
            hearings = state.hearings,
            earCorrection = state.earCorrection,
            hearing = state.hearing,
        ),
    )

    /** Returns null if the text is not a valid backup. A value that won't read costs only itself. */
    fun decode(text: String): Backup? = try {
        val backup = StateReader.read(text, json, Backup.serializer())?.state ?: throw IllegalArgumentException("not a backup")
        backup.copy(
            presets = backup.presets
                // Only user presets can be restored, so a backup can't replace a built-in.
                .filter { it.id.startsWith("user:") && it.name.isNotBlank() }
                .map(::sanitise),
            customShapes = backup.customShapes.mapNotNull(::sanitise),
            hearing = backup.hearing?.let(::sanitise),
            compressor = backup.compressor?.clamped(),
            earCorrections = backup.earCorrections.mapValues { sanitise(it.value) },
            hearings = backup.hearings.mapValues { sanitise(it.value) },
            earCorrection = backup.earCorrection?.let(::sanitise),
        )
    } catch (e: Exception) {
        null
    }

    /**
     * Whether [backup], read from [text], is one Eigentone made. Every part of a backup may be missing, so any other
     * app's file reads as one with nothing in it.
     */
    fun isOurs(text: String, backup: Backup): Boolean =
        backup.copy(version = 1) != Backup() || ("\"presets\"" in text && "\"outputProfiles\"" in text)

    /** Backed-up presets and shapes replace ones with the same id, and everything else is kept. */
    fun merge(state: AppState, backup: Backup): AppState {
        val incoming = backup.presets.associateBy { it.id }
        val kept = state.presets.filterNot { it.id in incoming }
        // Retired built-ins count as known, so an older backup's choices reach the step below that keeps them.
        val known = (BuiltIns.all + BuiltIns.retired + kept + backup.presets).map { it.id }.toSet()
        val incomingShapes = backup.customShapes.map { it.id }.toSet()
        return state.copy(
            presets = kept + backup.presets,
            outputProfiles = state.outputProfiles + backup.outputProfiles.filterValues { it in known },
            favorites = state.favorites + backup.favorites.filter { it in known },
            customShapes = state.customShapes.filterNot { it.id in incomingShapes } + backup.customShapes,
            favoriteShapes = state.favoriteShapes + backup.favoriteShapes,
            appProfiles = state.appProfiles + backup.appProfiles.filterValues { it in known },
            codecChoices = state.codecChoices + backup.codecChoices.filterValues { BtCodec.Choice.parse(it) != null },
            appVolumes = state.appVolumes + backup.appVolumes.filterValues { it.isFinite() }.mapValues { AppVolumes.clamp(it.value) },
            evenOutApps = backup.evenOutApps ?: state.evenOutApps,
            evenOutLeftOut = state.evenOutLeftOut + backup.evenOutLeftOut,
            leaveAlone = state.leaveAlone + backup.leaveAlone,
            videoInSync = backup.videoInSync ?: state.videoInSync,
            gamesInSync = backup.gamesInSync ?: state.gamesInSync,
            // Added to what's here, without repeats, and only rooms whose design reads.
            studioRooms = (state.studioRooms + backup.studioRooms.filter { Studio.valid(it.design) && it.design.startsWith(Studio.DESIGN) }
                .map { it.copy(name = it.name.take(60)) }).distinctBy { it.id }.take(200),
            earCorrections = state.earCorrections + backup.earCorrections,
            hearings = state.hearings + backup.hearings,
            earCorrection = backup.earCorrection ?: state.earCorrection,
            hearing = backup.hearing ?: state.hearing,
            compressor = backup.compressor ?: state.compressor,
        ).withLegacyCompressorMoved().withRetiredBuiltInsKept()
    }

    /** [now] without what restoring changed between [before] and [after], keeping presets and shapes made since. */
    fun unmerge(now: AppState, before: AppState, after: AppState): AppState {
        val presetsThen = after.presets.map { it.id }.toSet()
        val shapesThen = after.customShapes.map { it.id }.toSet()
        return now.copy(
            presets = before.presets + now.presets.filter { it.id !in presetsThen },
            current = if (now.current == after.current) before.current else now.current,
            customShapes = before.customShapes + now.customShapes.filter { it.id !in shapesThen },
            outputProfiles = before.outputProfiles,
            favorites = before.favorites,
            favoriteShapes = before.favoriteShapes,
            appProfiles = before.appProfiles,
            codecChoices = before.codecChoices,
            appVolumes = before.appVolumes,
            evenOutApps = before.evenOutApps,
            evenOutLeftOut = before.evenOutLeftOut,
            leaveAlone = before.leaveAlone,
            videoInSync = before.videoInSync,
            gamesInSync = before.gamesInSync,
            studioRooms = before.studioRooms,
            earCorrections = before.earCorrections,
            hearings = before.hearings,
            earCorrection = before.earCorrection,
            hearing = before.hearing,
            compressor = before.compressor,
        )
    }

    private fun sanitise(ears: EarCorrection) =
        ears.copy(left = ShapeText.cleanCurve(ears.left, MAX_EAR_DB), right = ShapeText.cleanCurve(ears.right, MAX_EAR_DB))

    private fun sanitise(record: HearingRecord) = record.copy(
        left = ShapeText.cleanCurve(record.left, MAX_HEARING_DB),
        right = ShapeText.cleanCurve(record.right, MAX_HEARING_DB),
        headphones = record.headphones.take(MAX_NAME),
    )

    /** Returns null if nothing usable is left, as a shape with no points can't be shown or applied. */
    private fun sanitise(shape: CustomShape): CustomShape? {
        val points = ShapeText.cleanCurve(shape.points, GraphicEq.MAX_DB).take(ShapeText.MAX_POINTS)
        if (!shape.id.startsWith("custom:") || shape.name.isBlank() || points.isEmpty()) return null
        return shape.copy(name = shape.name.take(MAX_NAME), points = points)
    }

    fun sanitise(preset: Preset) = preset.copy(
        name = preset.name.take(MAX_NAME),
        preampDb = safe(preset.preampDb, 0.0).coerceIn(-MAX_PREAMP, MAX_PREAMP),
        filters = preset.filters.take(MAX_FILTERS).map(::sanitise),
        tone = sanitise(preset.tone),
        folder = PresetOrganiser.cleanFolder(preset.folder),
    )

    private fun sanitise(tone: Tone): Tone {
        val toneLimit = Processing.MAX_TONE_DB
        val bands = tone.graphicBands.takeIf { it in GraphicEq.BAND_OPTIONS } ?: GraphicEq.DEFAULT_BANDS
        return Tone(
            bassDb = safe(tone.bassDb, 0.0).coerceIn(-toneLimit, toneLimit),
            bassHz = safe(tone.bassHz, Tone.DEFAULT_BASS_HZ).coerceIn(30.0, 250.0),
            trebleDb = safe(tone.trebleDb, 0.0).coerceIn(-toneLimit, toneLimit),
            vocalsDb = safe(tone.vocalsDb, 0.0).coerceIn(-toneLimit, toneLimit),
            bassTunerDb = safe(tone.bassTunerDb, 0.0).coerceIn(-toneLimit, toneLimit),
            bassTunerHz = safe(tone.bassTunerHz, 80.0).coerceIn(30.0, 250.0),
            graphicDb = tone.graphicDb.take(bands).map { GraphicEq.snapChange(safe(it, 0.0)) },
            graphicBands = bands,
            surround = safe(tone.surround, 0.0).coerceIn(0.0, 1.0),
            width = tone.width.takeIf { WidthKind.of(it) != null }.orEmpty(),
            crossfeed = safe(tone.crossfeed, 0.0).coerceIn(0.0, 1.0),
            studio = tone.studio.takeIf(Studio::valid).orEmpty(),
            studioMix = safe(tone.studioMix, 0.0).coerceIn(0.0, 1.0),
            mono = safe(tone.mono, 0.0).coerceIn(0.0, 1.0),
            strength = safe(tone.strength, 1.0).coerceIn(0.0, 1.5),
            correction = safe(tone.correction, 1.0).coerceIn(0.0, 1.0),
            importedCurve = ShapeText.cleanCurve(tone.importedCurve),
            compressor = tone.compressor.clamped(),
            harshTamer = safe(tone.harshTamer, 0.0).coerceIn(0.0, 1.0),
            boomTamer = safe(tone.boomTamer, 0.0).coerceIn(0.0, 1.0),
            bassCharacter = tone.bassCharacter,
            reverb = tone.reverb,
            reverbAmount = safe(tone.reverbAmount, 0.6).coerceIn(0.0, 1.0),
            targetId = HeadphoneTarget.of(tone.targetId)?.id,
            correctionInfo = tone.correctionInfo?.let { info ->
                info.copy(aim = ShapeText.cleanCurve(info.aim)).takeIf { it.aim.isNotEmpty() }
            },
            graphicDetail = tone.graphicDetail?.takeIf { it.bands in GraphicEq.BAND_OPTIONS && it.bands > bands && it.gains.size == it.bands }
                ?.let { FaderDetail(it.bands, it.gains.map { db -> GraphicEq.snapChange(safe(db, 0.0)) }) },
            shape = tone.shape?.takeIf { it.name.isNotBlank() }?.let { shape ->
                AppliedShape(shape.name.take(Tone.MAX_SHAPE_LABEL), shape.faders.take(bands).map { GraphicEq.snapChange(safe(it, 0.0)) })
            },
        ).withMergedBass()
    }

    private fun sanitise(f: Filter) = f.copy(
        freq = safe(f.freq, 1000.0).coerceIn(Eq.MIN_FREQ, Eq.MAX_FREQ),
        gainDb = safe(f.gainDb, 0.0).coerceIn(-MAX_IMPORT_GAIN, MAX_IMPORT_GAIN),
        q = safe(f.q, 1.0).coerceIn(Eq.MIN_Q, Eq.MAX_Q),
    )

    private fun safe(value: Double, fallback: Double) = if (value.isFinite()) value else fallback
}
