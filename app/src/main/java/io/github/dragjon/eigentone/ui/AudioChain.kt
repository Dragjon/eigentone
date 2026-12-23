package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.setValue
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.BassCharacter
import io.github.dragjon.eigentone.data.BtCodec
import io.github.dragjon.eigentone.data.Disclosure
import io.github.dragjon.eigentone.data.Dynamics
import io.github.dragjon.eigentone.data.Mono
import io.github.dragjon.eigentone.data.Processing
import io.github.dragjon.eigentone.data.ReverbRoom
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.WidthKind
import io.github.dragjon.eigentone.data.widthKind
import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.engine.MonoSwitch

/**
 * Where a feature stands: running on the sound now, set but not running (waiting for shell access, or stood aside
 * for another feature), or off. Each is drawn differently as well as coloured, by the Drawn State Rule.
 */
private enum class Lamp { ON, WAITING, OFF }

/** One feature along the chain, and the setting a tap opens, by the strip's effect names (see [LocalOpenEffect]). */
private class Tap(val label: String, val lamp: Lamp, val readout: String, val detail: String?, val opens: String)

/** A stop along the chain, in the order the sound reaches it. */
private class Stop(val legend: String, val note: String?, val taps: List<Tap>)

/**
 * The path the sound takes, drawn as one signal line from the apps down to the output, with every feature tapped off
 * it where it acts. What's running is lit, what's set but waiting is a lit ring, and what's off is a dim ring. Every
 * reading is real: a feature shows as running only when the engine or the shell helper says it is (the True Reading
 * Rule). A tap opens the feature's own setting.
 */
@Composable
fun AudioChainSection(state: AppState) {
    SettingsSection(stringResource(R.string.ui_chain), contents = stringResource(R.string.ui_fold_chain)) {
        AudioChain(state)
    }
}

@Composable
private fun AudioChain(state: AppState) {
    val output by Repo.output.collectAsStateWithLifecycle()
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val engine by Repo.status.collectAsStateWithLifecycle()
    val scheduledNight by Repo.scheduledNight.collectAsStateWithLifecycle()
    val attenuation by Repo.attenuationDb.collectAsStateWithLifecycle()
    val codec by MonoSwitch.codec.collectAsStateWithLifecycle()
    val open = LocalOpenEffect.current
    val left = leftAloneNow()
    val live = state.enabled && !state.bypass && left == null
    val tone = state.current.tone
    // The stage's features run while the stage can, through the helper or in Eigentone itself.
    val ready = shell.stageReady
    val off = stringResource(R.string.ui_mode_off)
    val on = stringResource(R.string.ui_state_on)
    val needsShell = stringResource(R.string.ui_chain_needs_shell)
    fun pct(v: Double) = formatPercent(v)

    /** Running when [running], waiting when only [wanted], else off. Nothing runs while the EQ is off or bypassed. */
    fun lamp(wanted: Boolean, running: Boolean = wanted) = when {
        !wanted -> Lamp.OFF
        running && live -> Lamp.ON
        else -> Lamp.WAITING
    }

    /** Why a shell feature that's wanted isn't running. */
    @Composable
    fun shellWhy(wanted: Boolean, running: Boolean, error: String?): String? = when {
        !wanted || running || !live -> null
        !ready -> needsShell
        error != null -> stringResource(R.string.ui_chain_failed, error)
        else -> null
    }

    val stops = buildList {
        // Per app: before anything else, each app's own level and where it goes.
        add(
            Stop(
                stringResource(R.string.ui_chain_per_app), null,
                buildList {
                    val volumes = state.appVolumes.size
                    add(
                        Tap(
                            stringResource(R.string.ui_app_volume),
                            lamp(volumes > 0 || state.evenOutApps),
                            when {
                                state.evenOutApps -> stringResource(R.string.ui_chain_evened)
                                volumes > 0 -> pluralApps(volumes)
                                else -> off
                            },
                            null, "AppVolume",
                        ),
                    )
                    // Shown as off with no apps chosen, as everything else here is (user report).
                    val leaving = left != null && state.enabled
                    add(
                        Tap(
                            stringResource(R.string.ui_leave_alone),
                            when {
                                state.leaveAlone.isEmpty() -> Lamp.OFF
                                // Lit while an app is being left alone, when nothing else here is.
                                leaving -> Lamp.ON
                                else -> Lamp.WAITING
                            },
                            if (state.leaveAlone.isEmpty()) off else pluralApps(state.leaveAlone.size),
                            left?.takeIf { leaving }?.let { stringResource(R.string.ui_chain_leaving, appLabel(androidx.compose.ui.platform.LocalContext.current, it)) },
                            "LeaveAlone",
                        ),
                    )
                    if (Disclosure.perApp(state)) {
                        val apps = state.appProfiles.size
                        val layer = state.appLayer()
                        add(
                            Tap(
                                stringResource(R.string.ui_per_app_presets),
                                lamp(apps > 0),
                                if (apps > 0) pluralApps(apps) else off,
                                layer?.let { stringResource(R.string.ui_chain_layering, it.name) },
                                "PerApp",
                            ),
                        )
                    }
                },
            ),
        )

        // Before mixing: the shell stage, then reverb, on each app's sound before Android mixes it.
        val stageTaps = buildList {
            val monoWanted = shell.wanted > 0.0
            val monoRunning = shell.blending > 0.0 || (Mono.full(shell.wanted) && shell.isOn)
            add(
                Tap(
                    stringResource(R.string.ui_chain_mono),
                    lamp(tone.mono >= Mono.OFF, monoRunning),
                    when {
                        tone.mono < Mono.OFF -> off
                        Mono.full(tone.mono) -> stringResource(R.string.ui_mono_full)
                        else -> pct(tone.mono)
                    },
                    shellWhy(monoWanted, monoRunning, shell.blendError), "Mono",
                ),
            )
            if (state.widthKind == WidthKind.REAL) {
                add(
                    Tap(
                        stringResource(R.string.ui_fx_width), lamp(tone.surround > 0.0, shell.widening > 0.0),
                        if (tone.surround > 0.0) pct(tone.surround) else off,
                        shellWhy(shell.widthWanted > 0.0, shell.widening > 0.0, shell.widthError), "Width",
                    ),
                )
            }
            add(
                Tap(
                    stringResource(R.string.ui_crossfeed), lamp(tone.crossfeed >= io.github.dragjon.eigentone.data.Crossfeed.OFF, shell.crossfeeding > 0.0),
                    if (tone.crossfeed >= io.github.dragjon.eigentone.data.Crossfeed.OFF) pct(tone.crossfeed) else off,
                    shellWhy(shell.crossfeedWanted > 0.0, shell.crossfeeding > 0.0, shell.crossfeedError), "Crossfeed",
                ),
            )
            val studioSet = tone.studio.isNotEmpty() && tone.studioMix >= io.github.dragjon.eigentone.data.Studio.OFF
            add(
                Tap(
                    stringResource(R.string.ui_studio), lamp(studioSet, shell.studioMix > 0.0),
                    if (studioSet) pct(tone.studioMix) else off,
                    shellWhy(shell.studioWanted > 0.0, shell.studioMix > 0.0, shell.studioError), "Studio",
                ),
            )
            val reverbSet = tone.reverb != ReverbRoom.OFF
            val reverbRunning = engine.reverbEveryApp || engine.reverbApps.isNotEmpty()
            add(
                Tap(
                    stringResource(R.string.ui_reverb), lamp(reverbSet, reverbRunning),
                    if (reverbSet) "${stringResource(reverbRoomName(tone.reverb))} ${pct(tone.reverbAmount)}" else off,
                    if (reverbSet && live && !reverbRunning) stringResource(R.string.ui_chain_reverb_waiting) else null,
                    "Reverb",
                ),
            )
        }
        val skipped = when {
            state.videoInSync && state.gamesInSync -> stringResource(R.string.ui_chain_video_games)
            state.videoInSync -> stringResource(R.string.ui_chain_video)
            state.gamesInSync -> stringResource(R.string.ui_chain_games)
            else -> null
        }
        val stageInUse = stageTaps.any { it.lamp != Lamp.OFF && it.opens != "Reverb" }
        add(
            Stop(
                stringResource(R.string.ui_chain_before_mix),
                if (stageInUse && skipped != null) stringResource(R.string.ui_chain_skipped, skipped) else null,
                stageTaps,
            ),
        )

        // Eigentone's own effect on the mixed sound: the level going in, the curve, then the dynamics.
        val effective = Processing.effectiveFilters(state, attenuation, output.key)
        val input = Processing.inputOf(state.current, effective, state.autoHeadroom) + if (live) Processing.layerLevelDb(state) else 0.0
        val balance = state.balanceFor(output.key)
        add(
            Stop(
                stringResource(R.string.ui_chain_level_in), null,
                listOf(
                    Tap(stringResource(R.string.ui_chain_input), lamp(true), signedDb(input), stringResource(if (state.autoHeadroom) R.string.ui_chain_headroom_auto else R.string.ui_chain_headroom_manual), "Input"),
                    Tap(
                        stringResource(R.string.ui_balance), lamp(kotlin.math.abs(balance) > 0.005),
                        if (kotlin.math.abs(balance) > 0.005) balanceReadout(balance) else stringResource(R.string.ui_chain_centred),
                        null, "Balance",
                    ),
                ),
            ),
        )

        val presetCurve = remember(state.current) {
            val filters = Processing.presetFilters(state.current)
            (0..48).any { kotlin.math.abs(Eq.curveDb(filters, Eq.logFreq(it / 48.0))) > 0.05 }
        }
        val toneParts = buildList {
            if (tone.bassDb != 0.0) add(stringResource(R.string.ui_chain_bass, signedDb(tone.bassDb)))
            if (tone.trebleDb != 0.0) add(stringResource(R.string.ui_chain_treble, signedDb(tone.trebleDb)))
            if (tone.vocalsDb != 0.0) add(stringResource(R.string.ui_chain_vocals, signedDb(tone.vocalsDb)))
            if (tone.bassTunerDb != 0.0) add(stringResource(R.string.ui_chain_tuner, signedDb(tone.bassTunerDb)))
        }
        val ears = state.earsFor(output.key)
        add(
            Stop(
                stringResource(R.string.ui_chain_curve), null,
                buildList {
                    add(Tap(stringResource(R.string.ui_tab_eq), lamp(presetCurve), if (presetCurve) on else stringResource(R.string.ui_chain_flat), state.current.name, "EQ"))
                    add(Tap(stringResource(R.string.ui_tone), lamp(toneParts.isNotEmpty()), if (toneParts.isNotEmpty()) on else off, toneParts.joinToString(" · ").ifEmpty { null }, "Tone"))
                    if (tone.correctionInfo != null) {
                        add(Tap(stringResource(R.string.ui_chain_correction), lamp(tone.correction > 0.0), if (tone.correction > 0.0) pct(tone.correction) else off, null, "Correction"))
                    }
                    add(
                        Tap(
                            stringResource(R.string.ui_fx_ears), lamp(ears?.enabled == true),
                            if (ears?.enabled == true) on else off,
                            if (ears != null && !ears.enabled) stringResource(R.string.ui_strip_ears_saved) else null, "Ears",
                        ),
                    )
                    add(Tap(stringResource(R.string.ui_quiet_listening), lamp(state.loudness), if (state.loudness) pct(state.loudnessStrengthFor(output.key)) else off, null, "Quiet"))
                    if (state.widthKind == WidthKind.GENTLE) {
                        add(Tap(stringResource(R.string.ui_fx_width), lamp(tone.surround > 0.0), if (tone.surround > 0.0) pct(tone.surround) else off, stringResource(R.string.ui_chain_width_gentle), "Width"))
                    }
                },
            ),
        )

        // One compressor, shared in this order of priority (Dynamics.resolve).
        val night = if (scheduledNight) maxOf(state.nightMode, state.nightSchedule.amount) else state.nightMode
        val nightSet = night > 0.001
        val compSet = tone.compressor.enabled
        val levelSet = state.leveller > 0.001
        val nightName = stringResource(R.string.ui_night_mode)
        val compName = stringResource(R.string.ui_compressor)
        val tamed = tone.harshTamer > 0.0 || tone.boomTamer > 0.0
        val character = tone.bassCharacter != BassCharacter.NATURAL
        add(
            Stop(
                stringResource(R.string.ui_chain_dynamics), null,
                listOf(
                    Tap(nightName, lamp(nightSet), if (nightSet) pct(night) else off, if (scheduledNight && state.nightMode < state.nightSchedule.amount) stringResource(R.string.ui_chain_scheduled) else null, "Night"),
                    Tap(
                        compName, lamp(compSet, !nightSet),
                        if (compSet) Dynamics.styles.firstOrNull { it.compressor == tone.compressor }?.name ?: stringResource(R.string.ui_strip_comp_custom) else off,
                        if (compSet && nightSet) stringResource(R.string.ui_chain_using_it, nightName) else null, "Comp",
                    ),
                    Tap(
                        stringResource(R.string.ui_volume_leveller), lamp(levelSet, !nightSet && !compSet),
                        if (levelSet) pct(state.leveller) else off,
                        if (levelSet && (nightSet || compSet)) stringResource(R.string.ui_chain_using_it, if (nightSet) nightName else compName) else null, "Level",
                    ),
                    Tap(
                        stringResource(R.string.ui_dynamic_eq), lamp(tamed), if (tamed) pct(maxOf(tone.harshTamer, tone.boomTamer)) else off,
                        if (tamed) stringResource(R.string.ui_strip_tame, if (tone.harshTamer > 0.0) pct(tone.harshTamer) else off.lowercase(), if (tone.boomTamer > 0.0) pct(tone.boomTamer) else off.lowercase()) else null,
                        "Tame",
                    ),
                    Tap(
                        stringResource(R.string.ui_bass_character), lamp(character),
                        stringResource(
                            when (tone.bassCharacter) {
                                BassCharacter.NATURAL -> R.string.ui_bass_natural
                                BassCharacter.PUNCH -> R.string.ui_bass_punch
                                BassCharacter.SUSTAIN -> R.string.ui_bass_sustain
                            },
                        ),
                        null, "Tone",
                    ),
                    Tap(
                        stringResource(R.string.ui_limiter), lamp(state.limiter),
                        if (state.limiter) signedDb(state.limiterSettings().ceilingDb) else off,
                        null, "Limiter",
                    ),
                ),
            ),
        )

        // The phone's own virtual surround comes after Eigentone's effect, on the mixed sound.
        if (state.widthKind == WidthKind.PHONE) {
            add(
                Stop(
                    stringResource(R.string.ui_chain_phone_effects), null,
                    listOf(Tap(stringResource(R.string.ui_fx_surround), lamp(tone.surround > 0.0), if (tone.surround > 0.0) pct(tone.surround) else off, null, "Surround")),
                ),
            )
        }
    }

    // Sound flowing, drawn as flow diagrams draw it (Home Assistant's energy card and those after it): small beads
    // gliding at one slow, even pace down the line and out along the leads of what's on, under the junctions and
    // lamps rather than over them. One pace, so it says "flowing", not how loud (the True Reading Rule), and only
    // while something plays through a working Eigentone. Long glowing streaks over everything looked like a loading
    // bar (user feedback).
    // Not behind another tab, where the page is kept ready but the beads would keep the screen drawing.
    val shown = LocalPageShown.current
    val flowing = live && rememberMusicActive() && shown()
    val flow = if (flowing) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "flow").animateFloat(
            0f, 1f,
            androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(FLOW_MS, easing = androidx.compose.animation.core.LinearEasing)),
            label = "flowPhase",
        )
    } else {
        null
    }
    var row = 0
    androidx.compose.runtime.CompositionLocalProvider(LocalFlow provides flow) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Terminal(
            icon = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Filled.PlayArrow),
            label = stringResource(R.string.ui_chain_apps),
            detail = when {
                !state.enabled -> stringResource(R.string.ui_chain_engine_off)
                state.bypass -> stringResource(R.string.ui_chain_bypassed)
                left != null -> stringResource(R.string.ui_chain_left_alone, appLabel(androidx.compose.ui.platform.LocalContext.current, left))
                else -> null
            },
            top = true,
            lit = live,
            modifier = Modifier.staggerIn(row++),
        )
        stops.forEach { stop ->
            StopHeading(stop.legend, stop.note, lit = live && stop.taps.any { it.lamp == Lamp.ON }, modifier = Modifier.staggerIn(row++))
            stop.taps.forEach { tap -> TapRow(tap, onOpen = { open(tap.opens) }, modifier = Modifier.staggerIn(row++)) }
        }
        val bluetooth = output.key.startsWith("Bluetooth")
        Terminal(
            icon = painterResource(output.kind.icon()),
            label = output.label,
            detail = codec?.takeIf { bluetooth }?.let { stringResource(R.string.ui_chain_codec, BtCodec.typeName(it.type)) },
            top = false,
            lit = live,
            onOpen = { open(if (bluetooth) "Codec" else "Device") },
            modifier = Modifier.staggerIn(row++),
        )
    }
    }
}

/** Where the flow has got to, from 0 to 1 over one bead's spacing, or null while nothing flows. */
private val LocalFlow = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.State<Float>?> { null }

/** A row's top within the chain, so its beads line up with the rows above and below as one line. */
@Composable
private fun rememberRowTop(): FloatArray = remember { FloatArray(1) }

private fun Modifier.rowTop(top: FloatArray): Modifier = onPlaced { top[0] = it.positionInParent().y }

/**
 * The beads on this row's piece of the line, between [from] and [to] down it. They're spaced through the whole chain
 * from its top, so they run on unbroken from row to row, and fade in and out near the ends of the line.
 */
private fun DrawScope.railBeads(phase: Float, rowTop: Float, colour: Color, from: Float = 0f, to: Float = size.height, fadeTop: Boolean = false, fadeBottom: Boolean = false) {
    val gap = BEAD_GAP_DP.dp.toPx()
    val x = RAIL_X_DP.dp.toPx()
    val r = BEAD_DP.dp.toPx() / 2
    val fade = BEAD_FADE_DP.dp.toPx()
    var y = ((phase - rowTop / gap) % 1f + 1f) % 1f * gap
    while (y <= size.height) {
        if (y in from..to) {
            var a = 1f
            if (fadeTop) a = minOf(a, ((y - from) / fade).coerceIn(0f, 1f))
            if (fadeBottom) a = minOf(a, ((to - y) / fade).coerceIn(0f, 1f))
            if (a > 0f) drawCircle(colour.copy(alpha = a * BEAD_ALPHA), r, Offset(x, y))
        }
        y += gap
    }
}

/**
 * Each row drops into place just after the one above as the chain opens, so the path is seen being laid out from the
 * apps down, as the strip's drawer rows do.
 */
@Composable
private fun Modifier.staggerIn(index: Int): Modifier {
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * STAGGER_MS.toLong())
        shown.animateTo(1f, androidx.compose.animation.core.tween(ROW_IN_MS, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
    }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * -8.dp.toPx()
    }
}

@Composable
private fun pluralApps(n: Int): String = androidx.compose.ui.res.pluralStringResource(R.plurals.ui_chain_apps_count, n, n)

@Composable
private fun balanceReadout(balance: Double): String =
    stringResource(if (balance < 0) R.string.ui_chain_left else R.string.ui_chain_right, formatPercent(kotlin.math.abs(balance)))

/** The rail's place: a fixed column on the left that every row draws its piece of the line in, so it runs unbroken. */
private const val RAIL_DP = 54
/**
 * Where the line runs: far enough in that the terminals' rings, 16 dp across from the line, have the same room at the
 * panel's side as above the first one (user report: more room at the top than the side).
 */
private const val RAIL_X_DP = 34
private const val LINE_DP = 2
private const val LAMP_DP = 10
private const val NODE_DP = 12
private const val TERMINAL_ROW_DP = 52
/** The beads: one every 28 dp, gliding one spacing a second, a little wider than the line, softened a touch. */
private const val FLOW_MS = 1_000
private const val BEAD_GAP_DP = 28
private const val BEAD_DP = 4
private const val BEAD_FADE_DP = 20
private const val BEAD_ALPHA = 0.9f
private const val STAGGER_MS = 22
private const val ROW_IN_MS = 260
private const val CHANGE_MS = 320

private fun DrawScope.rail(colour: Color, from: Float = 0f, to: Float = size.height) {
    val x = RAIL_X_DP.dp.toPx()
    val w = LINE_DP.dp.toPx()
    drawRect(colour, Offset(x - w / 2, from), Size(w, to - from))
}

/** A heading on the line: a square junction, with an arrowhead just above it showing the way the sound flows. */
@Composable
private fun StopHeading(legend: String, note: String?, lit: Boolean, modifier: Modifier = Modifier) {
    val line = Palette.Track
    val dimNode = Palette.Outline
    val litNode = Palette.Lit
    val page = Palette.Surface
    // Fades between lit and dim rather than flipping.
    val glow by androidx.compose.animation.core.animateFloatAsState(if (lit) 1f else 0f, androidx.compose.animation.core.tween(CHANGE_MS), label = "junction")
    val flow = LocalFlow.current
    val top = rememberRowTop()
    Row(
        modifier
            .rowTop(top)
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .drawBehind {
                rail(line)
                flow?.let { railBeads(it.value, top[0], litNode) }
                val x = RAIL_X_DP.dp.toPx()
                val cy = size.height / 2
                val s = NODE_DP.dp.toPx()
                // The arrowhead, on the line above the junction.
                val a = 5.dp.toPx()
                val tip = cy - s / 2 - 4.dp.toPx()
                drawPath(Path().apply { moveTo(x - a, tip - a); lineTo(x + a, tip - a); lineTo(x, tip); close() }, line)
                // The junction: lit and filled when something here is running, an outline otherwise.
                drawRoundRect(page, Offset(x - s / 2, cy - s / 2), Size(s, s), CornerRadius(2.dp.toPx()))
                val w = 1.5.dp.toPx()
                drawRoundRect(
                    androidx.compose.ui.graphics.lerp(dimNode, litNode, glow),
                    Offset(x - s / 2 + w / 2, cy - s / 2 + w / 2), Size(s - w, s - w), CornerRadius(2.dp.toPx()), style = Stroke(w),
                )
                if (glow > 0f) drawRoundRect(litNode.copy(alpha = glow), Offset(x - s / 2, cy - s / 2), Size(s, s), CornerRadius(2.dp.toPx()))
            }
            .padding(top = 12.dp, bottom = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(RAIL_DP.dp))
        Column {
            Text(legend.uppercase(), style = PanelLegend, color = androidx.compose.ui.graphics.lerp(Palette.TextDim, Palette.Text, glow))
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
    }
}

/** A feature tapped off the line: a short lead out to its lamp, then its name, reading and a way into its setting. */
@Composable
private fun TapRow(tap: Tap, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val line = Palette.Track
    val lit = Palette.Lit
    val dim = Palette.Outline
    val page = Palette.Surface
    val source = remember { MutableInteractionSource() }
    val stateWord = stringResource(
        when (tap.lamp) {
            Lamp.ON -> R.string.ui_chain_state_on
            Lamp.WAITING -> R.string.ui_chain_state_waiting
            Lamp.OFF -> R.string.ui_chain_state_off
        },
    )
    // Turning on, the lead fills out from the line to the lamp and then the lamp fills, like a cable being patched
    // in; turning off runs the other way. Waiting fades its ring in on its own.
    val on by androidx.compose.animation.core.animateFloatAsState(if (tap.lamp == Lamp.ON) 1f else 0f, androidx.compose.animation.core.tween(CHANGE_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "lamp")
    val waiting by androidx.compose.animation.core.animateFloatAsState(if (tap.lamp == Lamp.WAITING) 1f else 0f, androidx.compose.animation.core.tween(CHANGE_MS), label = "waiting")
    val flow = LocalFlow.current
    val top = rememberRowTop()
    Row(
        modifier
            .rowTop(top)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .drawBehind {
                rail(line)
                flow?.let { railBeads(it.value, top[0], lit) }
                val x = RAIL_X_DP.dp.toPx()
                val cy = size.height / 2
                val lampX = (RAIL_DP - 4).dp.toPx()
                val r = LAMP_DP.dp.toPx() / 2
                val w = LINE_DP.dp.toPx()
                val lead = lampX - r - x
                drawRect(line, Offset(x, cy - w / 2), Size(lead, w))
                // The lead's share of the change comes first, the lamp's after.
                val leadOn = (on / 0.6f).coerceIn(0f, 1f)
                val lampOn = ((on - 0.4f) / 0.6f).coerceIn(0f, 1f)
                if (leadOn > 0f) drawRect(lit, Offset(x, cy - w / 2), Size(lead * leadOn, w))
                // Out along the lead to a feature that's on: a bead leaves the line as one on the line passes, and
                // fades as it reaches the lamp, where the feature takes the sound.
                val phase = flow?.value
                if (phase != null && on >= 1f) {
                    val gap = BEAD_GAP_DP.dp.toPx()
                    val t = (((phase - (top[0] + cy) / gap) % 1f) + 1f) % 1f
                    val bx = x + t * lead
                    val a = (1f - t).coerceIn(0f, 1f).let { minOf(it * 2f, 1f) } * minOf(t * 4f, 1f)
                    drawCircle(lit.copy(alpha = a * BEAD_ALPHA), BEAD_DP.dp.toPx() / 2, Offset(bx, cy))
                }
                drawCircle(page, r, Offset(lampX, cy))
                drawCircle(dim.copy(alpha = 1f - maxOf(lampOn, waiting)), r - 0.75.dp.toPx(), Offset(lampX, cy), style = Stroke(1.5.dp.toPx()))
                if (waiting > 0f) drawCircle(lit.copy(alpha = waiting), r - 1.dp.toPx(), Offset(lampX, cy), style = Stroke(2.dp.toPx()))
                if (lampOn > 0f) drawCircle(lit, r * lampOn, Offset(lampX, cy))
            }
            .clickable(source, indication = null, role = Role.Button, onClickLabel = stringResource(R.string.ui_strip_open_setting), onClick = onOpen)
            .insetPress(source)
            .semantics { stateDescription = stateWord }
            .padding(start = (RAIL_DP + 12 - ROW_PRESS_INSET_DP).dp, end = (12 - ROW_PRESS_INSET_DP).dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                tap.label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (tap.lamp == Lamp.OFF) Palette.TextDim else Palette.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tap.detail != null) {
                Text(tap.detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        // A new reading rolls in from below as the old one leaves upwards, and its colour follows the lamp.
        val readoutColour = androidx.compose.ui.graphics.lerp(Palette.TextDim, Palette.Lit, on)
        androidx.compose.animation.AnimatedContent(
            targetState = tap.readout,
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(CHANGE_MS)) { it / 2 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(CHANGE_MS))) togetherWith
                    (androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(CHANGE_MS)) { -it / 2 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(CHANGE_MS / 2)))
            },
            label = "readout",
        ) { text ->
            Text(text, style = Readout, color = readoutColour, maxLines = 1)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Palette.TextDim,
            modifier = Modifier.padding(start = 4.dp).size(18.dp),
        )
    }
}

/** Where the line starts, at the apps, and ends, at the output: a round terminal holding an icon. */
@Composable
private fun Terminal(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    detail: String?,
    top: Boolean,
    lit: Boolean,
    onOpen: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val line = Palette.Track
    val ring = if (lit) Palette.Lit else Palette.Outline
    val page = Palette.Surface
    val source = remember { MutableInteractionSource() }
    val flow = LocalFlow.current
    val rowTop = rememberRowTop()
    Row(
        modifier
            .rowTop(rowTop)
            .fillMaxWidth()
            .heightIn(min = TERMINAL_ROW_DP.dp)
            .drawBehind {
                val cy = size.height / 2
                if (top) rail(line, from = cy) else rail(line, to = cy)
                // Beads start at the apps and end at the output, fading in and out there rather than popping.
                flow?.let {
                    if (top) railBeads(it.value, rowTop[0], Palette.Lit, from = cy, fadeTop = true)
                    else railBeads(it.value, rowTop[0], Palette.Lit, to = cy, fadeBottom = true)
                }
                val x = RAIL_X_DP.dp.toPx()
                val r = 16.dp.toPx()
                drawCircle(page, r, Offset(x, cy))
                drawCircle(ring, r - 1.dp.toPx(), Offset(x, cy), style = Stroke(2.dp.toPx()))
            }
            .then(
                if (onOpen != null) {
                    Modifier
                        .clickable(source, indication = null, role = Role.Button, onClickLabel = stringResource(R.string.ui_strip_open_setting), onClick = onOpen)
                        .insetPress(source)
                } else {
                    // The same room a pressable row's flash takes, so the icon stays centred on the line either way.
                    Modifier.padding(ROW_PRESS_INSET_DP.dp)
                },
            )
            .padding(end = (16 - ROW_PRESS_INSET_DP).dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The icon sits inside the terminal's ring, centred on the line.
        Spacer(Modifier.width((RAIL_X_DP - 9 - ROW_PRESS_INSET_DP).dp))
        Icon(icon, contentDescription = null, tint = if (lit) Palette.Lit else Palette.TextDim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width((RAIL_DP - RAIL_X_DP + 12 - 9).dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = Palette.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
        if (onOpen != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Palette.TextDim, modifier = Modifier.size(18.dp))
        }
    }
}
