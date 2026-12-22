package io.github.dragjon.eigentone.ui

import io.github.dragjon.eigentone.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.BuiltIns
import io.github.dragjon.eigentone.data.Choice
import io.github.dragjon.eigentone.data.Preset
import io.github.dragjon.eigentone.data.Profiles
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.SoundFinder
import io.github.dragjon.eigentone.data.Trait
import java.util.Locale

private enum class FinderStep { INTRO, COMPARE, FINAL, RESULT }

/**
 * Guided listening test. It changes the live sound while it runs, and puts everything back exactly
 * as it was unless the result is saved.
 */
@Composable
fun FinderScreen(onSetEnabled: (Boolean) -> Unit, onClose: () -> Unit) {
    val state by Repo.state.collectAsStateWithLifecycle()
    val output by Repo.output.collectAsStateWithLifecycle()
    // Captured once, so leaving the test can restore precisely what was there before.
    val before = remember { Repo.state.value }
    var step by remember { mutableStateOf(FinderStep.INTRO) }
    var finder by remember { mutableStateOf<SoundFinder?>(null) }
    var start by remember { mutableStateOf(before.current) }
    // The whole test plays this far down, so no side is held back by the limiter.
    var belowDb by remember { mutableStateOf(0.0) }
    var finding by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    KeepSavedSound(before)
    DisposableEffect(step) {
        Repo.comparing.value = step != FinderStep.INTRO
        onDispose { Repo.comparing.value = false }
    }
    // Puts the sound back however this closes, because previews are level matched and aren't real sounds.
    DisposableEffect(Unit) {
        onDispose { if (!finished) Repo.update { it.copy(current = before.current, bypass = before.bypass) } }
    }

    fun cancel() {
        Repo.update { it.copy(current = before.current, bypass = before.bypass) }
        if (!before.enabled) onSetEnabled(false)
        Repo.update { it.copy(guidedSetupSeen = true) }
        onClose()
    }

    fun begin(picked: Preset) {
        // With its Strength built in, so what each question changes plays at its full size.
        val from = picked.copy(tone = SoundFinder.atFullStrength(picked.tone))
        belowDb = SoundFinder.roomFor(from, SoundFinder.widest(from.tone), state.autoHeadroom)
        if (!state.enabled) onSetEnabled(true)
        Repo.update { it.copy(bypass = false, guidedSetupSeen = true, current = from) }
        start = from
        finder = SoundFinder(from.tone)
        progress = 0
        step = FinderStep.COMPARE
    }

    // Answers take minutes to give, so stopping partway asks first.
    var confirming by remember { mutableStateOf(false) }
    fun back() {
        if (step == FinderStep.COMPARE && progress > 0 || step == FinderStep.FINAL) confirming = true else cancel()
    }
    BackHandler { back() }
    if (confirming) StopTestDialog(onStop = ::cancel, onKeepGoing = { confirming = false })

    val roundProgress = finder?.takeIf { step == FinderStep.COMPARE }?.let { progress.toFloat() / it.totalRounds }
    ToolScreen(title = stringResource(R.string.ui_find_my_sound), onBack = ::back, spacing = 16.dp, progress = roundProgress) {
        // Each step slides in as the last one leaves.
        ToolSteps(step) { shown ->
        when (shown) {
            FinderStep.INTRO -> Intro(
                outputLabel = output.label,
                // Read directly, because the service's output isn't known while Eigentone is off.
                current = before.current,
                onStart = ::begin,
                onFind = { finding = true },
            )
            FinderStep.COMPARE -> finder?.let { active ->
                Compare(
                    finder = active,
                    progress = progress,
                    start = start,
                    autoHeadroom = state.autoHeadroom,
                    belowDb = belowDb,
                    onAnswered = {
                        progress++
                        if (active.isDone) step = FinderStep.FINAL
                    },
                    onUndo = {
                        active.undo()
                        progress--
                    },
                    onCancel = ::back,
                )
            }
            FinderStep.FINAL -> finder?.let { active ->
                FinalChoice(
                    previous = before.current,
                    result = start.copy(tone = active.result()),
                    autoHeadroom = state.autoHeadroom,
                    belowDb = belowDb,
                    onUndo = {
                        active.undo()
                        progress--
                        step = FinderStep.COMPARE
                    },
                    onStop = ::back,
                    onKeepPrevious = ::cancel,
                    onUseNew = {
                        Repo.edit { start.copy(tone = active.result()) }
                        step = FinderStep.RESULT
                    },
                )
            }
            FinderStep.RESULT -> finder?.let { active ->
                Result(
                    finder = active,
                    state = state,
                    start = start,
                    outputKey = output.key,
                    onDone = {
                        finished = true
                        Repo.commit()
                        onClose()
                    },
                    onDiscard = ::cancel,
                )
            }
        }
        }
    }

    if (finding) {
        AutoEqDialog(onDismiss = { finding = false }) {
            finding = false
            begin(Repo.state.value.current)
        }
    }
}

@Composable
private fun Intro(
    outputLabel: String,
    current: Preset,
    onStart: (Preset) -> Unit,
    onFind: () -> Unit,
) {
    Text(
        stringResource(R.string.ui_you_ll_compare_two_versions_of_your_musi),
        style = MaterialTheme.typography.bodyLarge,
        color = Palette.TextDim,
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(Palette.Surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.ui_before_you_start), style = MaterialTheme.typography.titleSmall, color = Palette.Text)
        Text(stringResource(R.string.ui_play_a_song_you_know_well_and_keep_it_pl), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
        Text(stringResource(R.string.ui_set_a_comfortable_volume_and_leave_it_th), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
        Text(stringResource(R.string.ui_listening_on, outputLabel), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
    }
    Text(stringResource(R.string.ui_start_from), style = MaterialTheme.typography.titleSmall, color = Palette.TextDim)
    // A sound the listener has already shaped is a better base than a fresh correction it may replace.
    val hasOwnSound = current.filters.any { it.gainDb != 0.0 } || current.tone != io.github.dragjon.eigentone.data.Tone()
    if (hasOwnSound) {
        Button(onClick = { onStart(current) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.ui_my_current_sound_recommended, current.name))
        }
    }
    if (hasOwnSound) {
        FilledTonalButton(onClick = onFind, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_find_my_headphones_first)) }
    } else {
        Button(onClick = onFind, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_find_my_headphones_first_recommended)) }
    }
    if (!hasOwnSound) {
        FilledTonalButton(onClick = { onStart(current) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.ui_my_current_sound_2, current.name))
        }
    }
    Text(
        stringResource(R.string.ui_a_headphone_correction_evens_out_your_mo),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextDim,
    )
}

@Composable
private fun Compare(
    finder: SoundFinder,
    progress: Int,
    start: Preset,
    autoHeadroom: Boolean,
    belowDb: Double,
    onAnswered: () -> Unit,
    onUndo: () -> Unit,
    onCancel: () -> Unit,
) {
    var side by remember(progress) { mutableStateOf<Choice?>(null) }
    var heardB by remember(progress) { mutableStateOf(false) }
    // Which card holds the smaller amount is random, or A always meant less and stopped being a blind choice.
    val swapped = remember(progress) { kotlin.random.Random.nextBoolean() }
    fun real(card: Choice) = if (!swapped) card else if (card == Choice.A) Choice.B else Choice.A
    val round = finder.current ?: return

    fun play(choice: Choice) {
        side = choice
        if (choice == Choice.B) heardB = true
        // Level matched, so the choice is about tone rather than which one is louder.
        val matched = SoundFinder.levelMatched(start, finder.preview(real(choice)), start, autoHeadroom, belowDb)
        Repo.edit { matched }
    }

    // Each new question starts by playing A, so what's heard always matches what's highlighted.
    LaunchedEffect(progress) { play(Choice.A) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(round.trait.title, style = MaterialTheme.typography.titleLarge, color = Palette.Text, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.ui_question_of, finder.roundNumber, finder.totalRounds), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
    }
    Text(round.trait.question, style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
    Text(
        stringResource(R.string.ui_switch_between_them_as_often_as_you_like),
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.TextDim,
    )
    NothingPlayingHint()
    val musicActive = rememberMusicActive()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SideCard("A", side == Choice.A, musicActive, Modifier.weight(1f)) { play(Choice.A) }
        SideCard("B", side == Choice.B, musicActive, Modifier.weight(1f)) { play(Choice.B) }
    }
    val pick = side
    Button(
        // Once both have played, as there's nothing to compare before that.
        enabled = pick != null && heardB,
        onClick = {
            finder.choose(real(pick ?: Choice.A))
            onAnswered()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) { Text(stringResource(if (pick == Choice.B) R.string.ui_i_prefer_b else R.string.ui_i_prefer_a)) }
    FilledTonalButton(
        enabled = heardB,
        onClick = {
            finder.choose(Choice.NO_PREFERENCE)
            onAnswered()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) { Text(stringResource(R.string.ui_i_can_t_hear_a_difference)) }
    UndoOrStop(canUndo = progress > 0, onUndo = onUndo, onStop = onCancel)
}

@Composable
fun SideCard(label: String, selected: Boolean, musicActive: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 140.dp)
            .clip(PanelShape)
            // The one playing in the quiet style the app uses for a choice: a faint tint and a lit edge and words,
            // rather than a solid block (user decision).
            .background(if (selected) Palette.LitFill.copy(alpha = QUIET_TINT) else Palette.Surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) Palette.LitFill else Palette.KeyBorder, PanelShape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClickLabel = stringResource(R.string.ui_play_version, label), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                style = MaterialTheme.typography.headlineMedium,
                color = if (selected) Palette.LitBright else Palette.Text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    !selected -> stringResource(R.string.ui_tap_to_hear)
                    musicActive -> stringResource(R.string.ui_playing)
                    else -> stringResource(R.string.ui_selected)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) Palette.LitBright else Palette.TextDim,
            )
        }
    }
}

/**
 * The test's result has to beat what the listener already had, or there's no reason to change. Both
 * play at the same estimated loudness, and neither is presented as the expected answer.
 */
@Composable
private fun FinalChoice(
    previous: Preset,
    result: Preset,
    autoHeadroom: Boolean,
    belowDb: Double,
    onUndo: () -> Unit,
    onStop: () -> Unit,
    onKeepPrevious: () -> Unit,
    onUseNew: () -> Unit,
) {
    // Blind, as in Refine my sound: told which was new, people judged the name as much as the sound.
    val newIsA = remember { kotlin.random.Random.nextBoolean() }
    var side by remember { mutableStateOf(Choice.A) }
    var heardB by remember { mutableStateOf(false) }
    val hearingNew = (side == Choice.A) == newIsA
    fun play(choice: Choice) {
        side = choice
        if (choice == Choice.B) heardB = true
        val preset = if ((choice == Choice.A) == newIsA) result else previous
        Repo.edit { SoundFinder.levelMatched(preset, preset.tone, previous, autoHeadroom, belowDb) }
    }
    LaunchedEffect(Unit) { play(Choice.A) }

    Text(stringResource(R.string.ui_one_last_comparison), style = MaterialTheme.typography.headlineSmall, color = Palette.Text)
    Text(
        stringResource(R.string.ui_is_the_new_sound_actually_better_than_wh),
        style = MaterialTheme.typography.bodyLarge,
        color = Palette.TextDim,
    )
    NothingPlayingHint()
    val musicActive = rememberMusicActive()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SideCard("A", side == Choice.A, musicActive, Modifier.weight(1f)) { play(Choice.A) }
        SideCard("B", side == Choice.B, musicActive, Modifier.weight(1f)) { play(Choice.B) }
    }
    // One answer, for the sound that's playing, as in the other comparisons.
    Button(
        enabled = heardB,
        onClick = if (hearingNew) onUseNew else onKeepPrevious,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) { Text(stringResource(if (side == Choice.B) R.string.ui_i_prefer_b else R.string.ui_i_prefer_a)) }
    // Hearing no difference keeps the sound that was there.
    FilledTonalButton(
        enabled = heardB,
        onClick = onKeepPrevious,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) { Text(stringResource(R.string.ui_i_can_t_hear_a_difference)) }
    UndoOrStop(canUndo = true, onUndo = onUndo, onStop = onStop)
}

private fun describe(trait: Trait, value: Double): String {
    if (trait == Trait.SPACE) return if (value <= 0.0) appText(R.string.ui_mode_off) else "${(value * 100).toInt()}%"
    return if (value == 0.0) appText(R.string.ui_unchanged) else signedDb(value)
}

@Composable
private fun Result(
    finder: SoundFinder,
    state: AppState,
    start: Preset,
    outputKey: String,
    onDone: () -> Unit,
    onDiscard: () -> Unit,
) {
    // A name that isn't taken yet, so the field doesn't open in error on a second run.
    var name by remember {
        val base = appText(R.string.ui_my_sound)
        val taken = state.presets.map { it.name }.toSet()
        mutableStateOf(generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base $it" }.first { it !in taken })
    }
    var comparingOriginal by remember { mutableStateOf(false) }
    val finished = start.copy(tone = finder.result())

    fun compare(original: Boolean) {
        comparingOriginal = original
        val tone = if (original) start.tone else finished.tone
        Repo.edit { SoundFinder.levelMatched(start, tone, finished, state.autoHeadroom) }
    }

    Text(stringResource(R.string.ui_your_sound), style = MaterialTheme.typography.headlineSmall, color = Palette.Text)
    Text(
        stringResource(R.string.ui_this_is_what_you_preferred_with_this_mus),
        style = MaterialTheme.typography.bodyLarge,
        color = Palette.TextDim,
    )
    // Repeat tests build on each other, so these must not read as absolute levels.
    Text(stringResource(R.string.ui_changes_from, start.name), style = MaterialTheme.typography.titleSmall, color = Palette.TextDim)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(Palette.Surface),
    ) {
        Trait.entries.forEachIndexed { i, trait ->
            if (i > 0) RowDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(trait.title, style = MaterialTheme.typography.bodyLarge, color = Palette.Text, modifier = Modifier.weight(1f))
                val value = finder.answer(trait)
                Text(describe(trait, value), style = Readout, color = if (value != 0.0) Palette.Lit else Palette.TextDim)
            }
        }
    }
    Text(stringResource(R.string.ui_compare), style = MaterialTheme.typography.titleSmall, color = Palette.TextDim)
    NothingPlayingHint()
    val musicActive = rememberMusicActive()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SideCard(stringResource(R.string.ui_before), comparingOriginal, musicActive, Modifier.weight(1f)) { compare(true) }
        SideCard(stringResource(R.string.ui_after), !comparingOriginal, musicActive, Modifier.weight(1f)) { compare(false) }
    }
    OutlinedTextField(colors = fieldColors(), 
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        label = { Text(stringResource(R.string.ui_preset_name)) },
        isError = io.github.dragjon.eigentone.data.PresetOrganiser.nameTaken(state, name),
        supportingText = if (io.github.dragjon.eigentone.data.PresetOrganiser.nameTaken(state, name)) ({ Text(stringResource(R.string.ui_name_taken, name.trim())) }) else null,
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        enabled = name.isNotBlank() && !io.github.dragjon.eigentone.data.PresetOrganiser.nameTaken(state, name),
        onClick = {
            Repo.edit { finished }
            Repo.saveCurrentAs(name.trim())
            // The same key the Presets tab uses, so an existing noise-mode choice can't override it.
            val key = if (Profiles.supportsModes(outputKey)) {
                Profiles.modeKey(outputKey, state.listeningMode)
            } else {
                outputKey
            }
            Repo.assignToOutput(key, Repo.state.value.current.id)
            onDone()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) { Text(stringResource(R.string.ui_save_and_use)) }
    TextButton(onClick = onDiscard, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_discard)) }
    if (state.bypass) Text(stringResource(R.string.ui_bypass_is_on_so_you_won_t_hear_the_chang), color = Palette.Danger)
}
