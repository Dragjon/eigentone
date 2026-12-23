package io.github.dragjon.eigentone.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.Choice
import io.github.dragjon.eigentone.data.FinalVote
import io.github.dragjon.eigentone.data.Preset
import io.github.dragjon.eigentone.data.PresetOrganiser
import io.github.dragjon.eigentone.data.Profiles
import io.github.dragjon.eigentone.data.Refiner
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.SoundFinder
import io.github.dragjon.eigentone.dsp.GraphicEq
import java.util.Locale
import kotlin.math.ln
import kotlin.random.Random

private enum class RefineStep { INTRO, COMPARE, FINAL, NOTHING, KEPT, APPLIED }

/**
 * Fine-tunes the current sound from many A or B answers, see [Refiner]. The live sound changes while it
 * runs, and goes back exactly as it was unless the refined sound wins the blind comparisons at the end, see [FinalVote].
 */
@Composable
fun RefineScreen(onSetEnabled: (Boolean) -> Unit, onClose: () -> Unit) {
    val state by Repo.state.collectAsStateWithLifecycle()
    val output by Repo.output.collectAsStateWithLifecycle()
    // Captured once, so leaving can restore precisely what was there before.
    // Taken again if a headphone correction is found first, as that's the sound being refined from then on.
    var before by remember { mutableStateOf(Repo.state.value) }
    // The same sound, with its Strength built in so the pairs play at their full size.
    val start = remember(before) { before.current.copy(tone = SoundFinder.atFullStrength(before.current.tone)) }
    // The whole test plays this far down, so no side is held back by the limiter.
    val belowDb = remember(before) {
        val shelves = listOf(List(10) { if (it < 4) 3.5 else 0.0 }, List(10) { if (it > 6) 3.5 else 0.0 }, List(10) { if (it in 4..6) 3.5 else 0.0 })
        SoundFinder.roomFor(start, shelves.map { Refiner.apply(start.tone, it) }, before.autoHeadroom)
    }
    val refiner = remember { Refiner(System.nanoTime()) }
    var step by remember { mutableStateOf(RefineStep.INTRO) }
    var progress by remember { mutableIntStateOf(0) }
    var finding by remember { mutableStateOf(false) }
    var kept by remember { mutableStateOf(false) }
    var vote by remember { mutableStateOf(FinalVote()) }

    KeepSavedSound(before)
    DisposableEffect(step) {
        Repo.comparing.value = step == RefineStep.COMPARE || step == RefineStep.FINAL
        onDispose { Repo.comparing.value = false }
    }
    DisposableEffect(Unit) {
        onDispose { if (!kept) Repo.update { it.copy(current = before.current, bypass = before.bypass) } }
    }

    fun restore() {
        Repo.update { it.copy(current = before.current, bypass = before.bypass) }
        if (!before.enabled) onSetEnabled(false)
    }

    fun cancel() {
        if (step == RefineStep.APPLIED) {
            onClose()
            return
        }
        restore()
        onClose()
    }

    /** Plays [change] on top of the starting sound, at the starting sound's loudness. */
    fun hear(change: List<Double>) {
        val tone = Refiner.apply(start.tone, change)
        Repo.edit { SoundFinder.levelMatched(start, tone, start, before.autoHeadroom, belowDb) }
    }

    fun finishComparing() {
        val result = Refiner.levelled(start, refiner.result())
        step = if (result.all { it == 0.0 }) {
            restore()
            RefineStep.NOTHING
        } else {
            vote = FinalVote()
            RefineStep.FINAL
        }
    }

    // A back swipe partway through would throw away every answer, so it asks first.
    var confirmingStop by remember { mutableStateOf(false) }
    fun back() {
        val answering = (step == RefineStep.COMPARE && progress > 0) || step == RefineStep.FINAL
        if (answering) confirmingStop = true else cancel()
    }
    BackHandler { back() }
    if (confirmingStop) {
        StopTestDialog(
            onStop = {
                confirmingStop = false
                cancel()
            },
            onKeepGoing = { confirmingStop = false },
        )
    }

    if (finding) {
        AutoEqDialog(onDismiss = { finding = false }) {
            finding = false
            // In place of the uncorrected sound wherever these headphones used it, or reconnecting would bring that back.
            Repo.update { Profiles.moved(it, output.key, before.current.id, it.current.id) }
            before = Repo.state.value
        }
    }

    // Most runs end soon after the minimum, so the bar is three quarters full by then and fills the rest only
    // if more comparisons are needed, rather than sitting at half and jumping to the end.
    val compareProgress = if (step == RefineStep.COMPARE) {
        if (progress <= Refiner.MIN_ROUNDS) 0.75f * progress / Refiner.MIN_ROUNDS
        else 0.75f + 0.25f * (progress - Refiner.MIN_ROUNDS) / (Refiner.MAX_ROUNDS - Refiner.MIN_ROUNDS)
    } else {
        null
    }
    ToolScreen(title = stringResource(R.string.ui_refine), onBack = ::back, progress = compareProgress) {
        // Each step slides in as the last one leaves.
        ToolSteps(step) { shown ->
        when (shown) {
            RefineStep.INTRO -> {
                Text(stringResource(R.string.ui_refine_intro, start.name), style = MaterialTheme.typography.bodyLarge, color = Palette.TextDim)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(PanelShape)
                        .background(Palette.Surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.ui_before_you_start), style = MaterialTheme.typography.titleSmall, color = Palette.Text)
                    Text(stringResource(R.string.ui_refine_playlist), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
                    Text(stringResource(R.string.ui_set_a_comfortable_volume_and_leave_it_th), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
                    Text(stringResource(R.string.ui_listening_on, output.label), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
                }
                val begin = {
                    if (!state.enabled) onSetEnabled(true)
                    Repo.update { it.copy(bypass = false) }
                    step = RefineStep.COMPARE
                }
                val tall = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                // Uncorrected headphones are further off than Refine's questions can put right, see docs/research.
                if (output.kind.isWorn && !before.current.hasCorrection) {
                    Text(stringResource(R.string.ui_refine_correct_first), style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
                    Button(onClick = { finding = true }, modifier = tall) { Text(stringResource(R.string.ui_find_my_headphones_first_recommended)) }
                    FilledTonalButton(onClick = begin, modifier = tall) { Text(stringResource(R.string.ui_refine_anyway)) }
                } else {
                    Button(onClick = begin, modifier = tall) { Text(stringResource(R.string.ui_refine_start)) }
                }
            }

            RefineStep.COMPARE -> refiner.current?.let { pair ->
                var side by remember(progress) { mutableStateOf<Choice?>(null) }
                var heardB by remember(progress) { mutableStateOf(false) }
                fun play(choice: Choice) {
                    side = choice
                    if (choice == Choice.B) heardB = true
                    hear(if (choice == Choice.B) pair.b else pair.a)
                }
                LaunchedEffect(progress) { play(Choice.A) }
                fun answer(choice: Choice) {
                    refiner.choose(choice)
                    progress++
                    if (refiner.isDone) finishComparing()
                }

                Text(
                    stringResource(R.string.ui_refine_round, refiner.answered + 1, Refiner.MAX_ROUNDS),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                )
                Text(stringResource(R.string.ui_refine_question), style = MaterialTheme.typography.titleLarge, color = Palette.Text)
                Text(stringResource(R.string.ui_refine_hint), style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
                // Ears need a moment on each version; quick flips blur the difference (user decision).
                Text(stringResource(R.string.ui_refine_listen_tip), style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
                NothingPlayingHint()
                val musicActive = rememberMusicActive()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SideCard("A", side == Choice.A, musicActive, Modifier.weight(1f)) { play(Choice.A) }
                    SideCard("B", side == Choice.B, musicActive, Modifier.weight(1f)) { play(Choice.B) }
                }
                // Once both have played: before that there's nothing to compare, and a second tap on a button answered
                // the next pair too.
                AnswerButtons(enabled = heardB, onAnswer = ::answer)
                FilledTonalButton(
                    enabled = heardB,
                    onClick = { answer(Choice.NO_PREFERENCE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.ui_i_can_t_hear_a_difference)) }
                UndoOrStop(
                    canUndo = progress > 0,
                    onUndo = {
                        refiner.undo()
                        progress--
                    },
                    onStop = ::back,
                )
            }

            RefineStep.FINAL -> {
                val result = remember { Refiner.levelled(start, refiner.result()) }
                // Which side is the refined one is decided at random for each comparison, and never shown.
                val refinedSides = remember { List(FinalVote.ROUNDS) { Random.nextBoolean() } }
                val round = vote.votes.size.coerceAtMost(FinalVote.ROUNDS - 1)
                val refinedIsA = refinedSides[round]
                var side by remember(round) { mutableStateOf(Choice.A) }
                var heardB by remember(round) { mutableStateOf(false) }
                fun play(choice: Choice) {
                    side = choice
                    if (choice == Choice.B) heardB = true
                    val refined = (choice == Choice.A) == refinedIsA
                    hear(if (refined) result else List(result.size) { 0.0 })
                }
                LaunchedEffect(round) { play(Choice.A) }
                fun pick(choice: Choice) {
                    val counted = vote.plus(
                        when (choice) {
                            Choice.NO_PREFERENCE -> FinalVote.Vote.UNSURE
                            else -> if ((choice == Choice.A) == refinedIsA) FinalVote.Vote.REFINED else FinalVote.Vote.ORIGINAL
                        },
                    )
                    val wins = counted.refinedWins
                    if (wins == null) {
                        vote = counted
                        return
                    }
                    if (wins) {
                        // An ordinary edit at the starting sound's level, so the bar can save it or throw it away.
                        Repo.update { it.copy(current = before.current, bypass = before.bypass) }
                        Repo.edit { start.copy(tone = Refiner.apply(start.tone, result)) }
                        Repo.commit()
                        kept = true
                        step = RefineStep.APPLIED
                    } else {
                        restore()
                        step = RefineStep.KEPT
                    }
                }

                Text(
                    stringResource(R.string.ui_refine_final_round, round + 1, FinalVote.ROUNDS),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                )
                Text(stringResource(R.string.ui_refine_final), style = MaterialTheme.typography.headlineSmall, color = Palette.Text)
                Text(stringResource(R.string.ui_refine_final_body), style = MaterialTheme.typography.bodyLarge, color = Palette.TextDim)
                Text(stringResource(R.string.ui_refine_listen_tip), style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
                NothingPlayingHint()
                val musicActive = rememberMusicActive()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SideCard("A", side == Choice.A, musicActive, Modifier.weight(1f)) { play(Choice.A) }
                    SideCard("B", side == Choice.B, musicActive, Modifier.weight(1f)) { play(Choice.B) }
                }
                AnswerButtons(enabled = heardB, onAnswer = ::pick)
                // An answer here too, which counts for neither.
                FilledTonalButton(
                    enabled = heardB,
                    onClick = { pick(Choice.NO_PREFERENCE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.ui_i_can_t_hear_a_difference)) }
                UndoOrStop(
                    canUndo = true,
                    onUndo = {
                        if (vote.votes.isNotEmpty()) {
                            vote = vote.undo()
                        } else {
                            refiner.undo()
                            progress--
                            step = RefineStep.COMPARE
                        }
                    },
                    onStop = ::back,
                )
            }

            RefineStep.NOTHING -> Outcome(
                title = stringResource(R.string.ui_refine_nothing),
                body = stringResource(R.string.ui_refine_nothing_body, start.name),
                refiner = refiner,
                change = null,
                onDone = onClose,
            )

            RefineStep.KEPT -> Outcome(
                title = stringResource(R.string.ui_refine_kept),
                body = stringResource(R.string.ui_refine_kept_body),
                refiner = refiner,
                change = null,
                onDone = onClose,
            )

            RefineStep.APPLIED -> Outcome(
                title = stringResource(R.string.ui_refine_applied),
                body = stringResource(R.string.ui_refine_applied_body, start.name),
                refiner = refiner,
                change = Refiner.levelled(start, refiner.result()),
                onDone = onClose,
            ) { UseForAWhile(before.current, output.key) }
        }
        }
    }
}

/**
 * An answer for each side, so both take one tap. A single button followed the card being heard, and as B is heard last,
 * B took one tap and A two (user question).
 */
@Composable
internal fun AnswerButtons(enabled: Boolean, onAnswer: (Choice) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for ((choice, label) in listOf(Choice.A to R.string.ui_i_prefer_a, Choice.B to R.string.ui_i_prefer_b)) {
            Button(
                enabled = enabled,
                onClick = { onAnswer(choice) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
            ) { Text(stringResource(label)) }
        }
    }
}

/**
 * Ears get used to a sound within minutes, so a check straight after the questions favours the refined one, while a
 * sound used for weeks favours the old one. Some days of use and a second look are fairer than either (user idea).
 */
@Composable
private fun UseForAWhile(before: Preset, outputKey: String) {
    var savedAs by remember { mutableStateOf<String?>(null) }
    val name = savedAs
    Text(
        if (name == null) stringResource(R.string.ui_refine_later) else stringResource(R.string.ui_refine_later_saved, name, before.name),
        style = MaterialTheme.typography.bodyLarge,
        color = Palette.TextDim,
    )
    if (name == null) {
        val suggested = stringResource(R.string.ui_refine_saved_name, before.name)
        FilledTonalButton(
            onClick = {
                val free = PresetOrganiser.freeName(Repo.state.value, suggested)
                Repo.saveBeside(before, free, outputKey)
                savedAs = free
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.ui_refine_save_new)) }
    }
}

@Composable
private fun Outcome(title: String, body: String, refiner: Refiner, change: List<Double>?, onDone: () -> Unit, more: @Composable () -> Unit = {}) {
    Text(title, style = MaterialTheme.typography.headlineSmall, color = Palette.Text)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = Palette.TextDim)
    if (change != null) {
        Text(stringResource(R.string.ui_refine_change), style = MaterialTheme.typography.titleSmall, color = Palette.TextDim)
        ChangeCurve(change)
    }
    val (same, repeated) = refiner.consistency
    if (repeated > 0) {
        Text(
            if (same == repeated) {
                stringResource(R.string.ui_refine_steady, same, repeated)
            } else {
                stringResource(R.string.ui_refine_unsteady, repeated - same, repeated)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextDim,
        )
    }
    more()
    Button(
        onClick = onDone,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) { Text(stringResource(R.string.ui_done)) }
}

/** The refinement as a curve over frequency, with its biggest changes labelled. */
@Composable
private fun ChangeCurve(change: List<Double>) {
    val measurer = rememberTextMeasurer()
    val labelStyle = ChartLabel.copy(color = Palette.TextDim)
    val freqs = Refiner.FREQS
    val description = freqs.indices.filter { change[it] != 0.0 }.joinToString {
        "${GraphicEq.formatFrequency(freqs[it])} ${signedDb(change[it])}"
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(PanelShape)
            .background(Palette.Surface)
            .semantics { contentDescription = description },
    ) {
        val pad = 12.dp.toPx()
        val bottomLabels = 16.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2 - bottomLabels
        val range = 6.0
        fun xOf(hz: Double) = (pad + ln(hz / 20.0) / ln(20000.0 / 20.0) * w).toFloat()
        fun yOf(db: Double) = (pad + (1 - (db.coerceIn(-range, range) + range) / (2 * range)) * h).toFloat()
        drawLine(Palette.Outline, Offset(pad, yOf(0.0)), Offset(size.width - pad, yOf(0.0)), strokeWidth = 1f)
        val points = (0..120).map { i ->
            val hz = 20.0 * Math.pow(1000.0, i / 120.0)
            val db = run {
                // Straight lines on a log axis between the ten points, held flat beyond them.
                val pts = freqs.zip(change)
                when {
                    hz <= pts.first().first -> pts.first().second
                    hz >= pts.last().first -> pts.last().second
                    else -> {
                        val upper = pts.indexOfFirst { p -> p.first >= hz }
                        val (f0, g0) = pts[upper - 1]
                        val (f1, g1) = pts[upper]
                        g0 + (g1 - g0) * ln(hz / f0) / ln(f1 / f0)
                    }
                }
            }
            Offset(xOf(hz), yOf(db))
        }
        val curve = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(curve, Palette.Lit, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        listOf(100.0 to "100", 1000.0 to "1k", 10000.0 to "10k").forEach { (hz, label) ->
            val measured = measurer.measure(label, labelStyle)
            drawText(measured, topLeft = Offset(xOf(hz) - measured.size.width / 2, size.height - pad - measured.size.height + 4.dp.toPx()))
        }
        // The largest boost and cut, so the size of the change can be read.
        listOfNotNull(
            change.indices.maxByOrNull { change[it] }?.takeIf { change[it] > 0 },
            change.indices.minByOrNull { change[it] }?.takeIf { change[it] < 0 },
        ).forEach { i ->
            val measured = measurer.measure(signedDb(change[i], unit = false), labelStyle.copy(color = Palette.Lit))
            val y = yOf(change[i]) + if (change[i] > 0) -measured.size.height - 2.dp.toPx() else 2.dp.toPx()
            drawText(measured, topLeft = Offset((xOf(freqs[i]) - measured.size.width / 2).coerceIn(0f, size.width - measured.size.width), y.coerceIn(0f, size.height - measured.size.height)))
        }
    }
}

/** Asks before a back swipe ends a listening test partway, since every answer so far would be lost. */
@Composable
internal fun StopTestDialog(onStop: () -> Unit, onKeepGoing: () -> Unit) {
    MotionDialog(
        onDismissRequest = onKeepGoing,
        containerColor = Palette.Tooltip,
        titleContentColor = Palette.Text,
        textContentColor = Palette.TextDim,
        title = { Text(stringResource(R.string.ui_stop_test_title)) },
        text = { Text(stringResource(R.string.ui_stop_test_body)) },
        confirmButton = { TextButton(onClick = onStop, danger = true) { Text(stringResource(R.string.ui_stop)) } },
        dismissButton = { TextButton(onClick = onKeepGoing) { Text(stringResource(R.string.ui_keep_going)) } },
    )
}

/** At the foot of each question: one step back to change the last answer, or out of the test (user request). */
@Composable
internal fun UndoOrStop(canUndo: Boolean, onUndo: () -> Unit, onStop: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_undo)) }
        TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_stop)) }
    }
}

/** Whether Eigentone is on screen, for tools that must let go of the sound when it isn't. */
@Composable
internal fun rememberOnScreen(): Boolean {
    val state by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle(
        minActiveState = androidx.lifecycle.Lifecycle.State.CREATED,
    )
    return state.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
}

/** Says so when the choices on screen can't be heard, as Eigentone is off or bypassed. */
@Composable
internal fun SilentNow() {
    val state by Repo.state.collectAsStateWithLifecycle()
    if (state.enabled && !state.bypass) return
    Text(
        stringResource(R.string.ui_you_won_t_hear_this_while_eigentone_is_o),
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.Danger,
    )
}

/** Keeps the sound from [before] in the saved file while a tool plays previews, see [Repo.holdSaved]. */
@Composable
internal fun KeepSavedSound(before: io.github.dragjon.eigentone.data.AppState) {
    DisposableEffect(before) {
        Repo.holdSaved(before)
        onDispose { Repo.holdSaved(null) }
    }
}
