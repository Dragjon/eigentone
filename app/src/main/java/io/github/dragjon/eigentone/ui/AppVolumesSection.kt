package io.github.dragjon.eigentone.ui

import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.adb.ShellHelper
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.AppVolumes
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.engine.MonoSwitch

/**
 * Each app's own volume, through shell access: a slider for each app added, to turn a loud one down against the rest.
 * Shown while shell access runs, or once an app has been added, so it can still be removed.
 */
@Composable
fun AppVolumesSection(state: AppState) {
    val shell by ShellHelper.status.collectAsStateWithLifecycle()
    val mono by MonoSwitch.status.collectAsStateWithLifecycle()
    val error by MonoSwitch.appVolumesError.collectAsStateWithLifecycle()
    val ready = mono.stageReady || shell.state == ShellHelper.State.RUNNING
    if (!ready && state.appVolumes.isEmpty()) return
    val context = LocalContext.current
    var adding by remember { mutableStateOf(false) }
    var forgetting by remember { mutableStateOf<String?>(null) }
    val snackScope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current
    LaunchedEffect(Unit) { InstalledApps.load(context) }

    fun set(pkg: String, gain: Double) = Repo.update { it.copy(appVolumes = it.appVolumes + (pkg to AppVolumes.clamp(gain))) }

    val evened by io.github.dragjon.eigentone.engine.LoudnessWatcher.changes.collectAsStateWithLifecycle()
    val learnedShown by io.github.dragjon.eigentone.engine.LoudnessWatcher.learnedShown.collectAsStateWithLifecycle()

    val openEffect = LocalOpenEffect.current
    SettingsSection(stringResource(R.string.ui_app_volume), contents = stringResource(R.string.ui_fold_app_volume)) {
        SwitchSetting(
            title = stringResource(R.string.ui_even_out_apps),
            tip = Help.evenOutApps,
            checked = state.evenOutApps,
            detail = if (state.evenOutApps) stringResource(R.string.ui_uses_shell) else shellDetail(stringResource(R.string.ui_even_out_apps_detail)),
            onOpen = { openEffect("Shell") },
            openLabel = stringResource(R.string.ui_open_shell_access),
        ) { on -> Repo.update { it.copy(evenOutApps = on) } }
        if (state.evenOutApps) {
            // What it's learned of each app, and the change it gives, so it can be seen doing something, each with
            // its own delete button (user decision).
            val learned = learnedShown
                .filterKeys { it !in state.appVolumes && it !in state.evenOutLeftOut && it !in state.leaveAlone && it != context.packageName }
                .entries.sortedBy { appLabel(context, it.key).lowercase() }
            learned.forEach { (pkg, l) ->
                RowDivider()
                val change = evened[pkg]
                AppRow(
                    appLabel(context, pkg),
                    when {
                        l.heardS < io.github.dragjon.eigentone.data.LoudnessMatch.MIN_HEARD_S -> stringResource(R.string.ui_even_out_learning)
                        change == null || kotlin.math.abs(change) < 0.5 -> stringResource(R.string.ui_even_out_as_is)
                        else -> stringResource(R.string.ui_even_out_change, (if (change > 0) "+" else "−") + "%.1f".format(kotlin.math.abs(change)))
                    },
                    buttonIcon = androidx.compose.ui.res.painterResource(R.drawable.ic_delete),
                    buttonLabel = stringResource(R.string.ui_delete, appLabel(context, pkg)),
                ) { forgetting = pkg }
            }
            // Left out, so they can be brought back.
            state.evenOutLeftOut.filter { it !in state.appVolumes }.sortedBy { appLabel(context, it).lowercase() }.forEach { pkg ->
                RowDivider()
                AppRow(
                    appLabel(context, pkg),
                    stringResource(R.string.ui_even_out_left_out),
                    buttonIcon = androidx.compose.ui.graphics.vector.rememberVectorPainter(androidx.compose.material.icons.Icons.Filled.Add),
                    buttonLabel = stringResource(R.string.ui_even_out_bring_back, appLabel(context, pkg)),
                ) { io.github.dragjon.eigentone.engine.LoudnessWatcher.restore(pkg, null) }
            }
        }
        RowDivider()
        val apps = state.appVolumes.entries.sortedBy { appLabel(context, it.key).lowercase() }
        apps.forEach { (pkg, gain) ->
            val label = appLabel(context, pkg)
            SliderSetting(
                title = label,
                tip = Help.appVolume,
                readout = if (gain <= 0.0) stringResource(R.string.ui_app_volume_muted) else formatPercent(gain),
                value = gain.toFloat(),
                range = 0f..AppVolumes.MAX.toFloat(),
                default = 1f,
                // Filled from 100%, so a boost and a cut read as going each way from the app's own volume.
                origin = 1f,
                onChange = { set(pkg, it.toDouble()) },
                // Removing hands the app back its own full volume.
                action = stringResource(R.string.ui_app_volume_remove),
                onAction = { Repo.update { it.copy(appVolumes = it.appVolumes - pkg) } },
            )
            RowDivider()
        }
        ActionRow(
            stringResource(R.string.ui_app_volume_add),
            Help.appVolume,
            detail = shellDetail(when {
                !ready -> stringResource(R.string.ui_app_volume_needs_shell)
                error != null -> stringResource(R.string.ui_app_volume_failed, error.orEmpty())
                apps.isEmpty() -> stringResource(R.string.ui_app_volume_detail)
                else -> stringResource(R.string.ui_uses_shell)
            }),
            enabled = ready,
            onOpen = { openEffect("Shell") },
            openLabel = stringResource(R.string.ui_open_shell_access),
        ) { adding = true }
    }
    forgetting?.let { pkg ->
        val label = appLabel(context, pkg)
        val forgotten = stringResource(R.string.ui_even_out_forgotten_one, label)
        val leftOut = stringResource(R.string.ui_even_out_left_out_one, label)
        fun act(leaveOut: Boolean) {
            forgetting = null
            val before = io.github.dragjon.eigentone.engine.LoudnessWatcher.forget(pkg, leaveOut)
            snackScope.offerUndo(
                snackbar,
                if (leaveOut) leftOut else forgotten,
                undo = { io.github.dragjon.eigentone.engine.LoudnessWatcher.restore(pkg, before) },
                redo = { io.github.dragjon.eigentone.engine.LoudnessWatcher.forget(pkg, leaveOut) },
            )
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { forgetting = null },
            title = { androidx.compose.material3.Text(stringResource(R.string.ui_even_out_forget_title, label)) },
            text = { androidx.compose.material3.Text(stringResource(R.string.ui_even_out_forget_body)) },
            // Leaving it out is the stronger choice, so it's the one beside Cancel's opposite end.
            confirmButton = {
                androidx.compose.foundation.layout.Row {
                    androidx.compose.material3.TextButton(onClick = { act(leaveOut = true) }) { androidx.compose.material3.Text(stringResource(R.string.ui_even_out_leave_out)) }
                    androidx.compose.material3.TextButton(onClick = { act(leaveOut = false) }) { androidx.compose.material3.Text(stringResource(R.string.ui_even_out_forget_short)) }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { forgetting = null }) { androidx.compose.material3.Text(stringResource(R.string.ui_cancel)) }
            },
        )
    }
    if (adding) {
        AppPicker(stringResource(R.string.ui_app_volume_choose), state.appVolumes.keys + context.packageName, onDismiss = { adding = false }) { pkg ->
            adding = false
            // Starts at its own volume, from where the slider turns it up or down.
            set(pkg, 1.0)
        }
    }
}

/** An app and what's been done for it, with a button at its end. */
@Composable
internal fun AppRow(
    label: String,
    value: String,
    buttonIcon: androidx.compose.ui.graphics.painter.Painter,
    buttonLabel: String,
    onButton: () -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        androidx.compose.ui.Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Text(
            label,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = Palette.Text,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = androidx.compose.ui.Modifier.weight(1f),
        )
        androidx.compose.material3.Text(value, style = Readout, color = Palette.TextDim)
        androidx.compose.material3.IconButton(onClick = onButton) {
            androidx.compose.material3.Icon(buttonIcon, contentDescription = buttonLabel, tint = Palette.TextDim)
        }
    }
}
