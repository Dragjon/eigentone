package io.github.dragjon.eigentone.ui

import androidx.compose.material.icons.filled.PlayArrow
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.adb.PairingService
import io.github.dragjon.eigentone.adb.ShellHelper
import kotlinx.coroutines.launch

/**
 * Eigentone's own shell access, in Settings: what it's for, whether it's running, and pairing, starting and
 * forgetting it. Mono and blending need it, and offer to set it up where they're used.
 */
@Composable
fun ShellAccessSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shell by ShellHelper.status.collectAsStateWithLifecycle()
    var confirmForget by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(0) }
    var setUpError by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        scope.launch { ShellHelper.refresh() }
        missing = io.github.dragjon.eigentone.engine.MonoSwitch.missingSetup(context)
        onPauseOrDispose { }
    }
    SettingsSection(stringResource(R.string.ui_shell_access), contents = stringResource(R.string.ui_fold_shell)) {
        // Whether Eigentone holds the stage's permission, which outlasts the helper off Wi-Fi.
        val stageStatus by io.github.dragjon.eigentone.engine.MonoSwitch.status.collectAsStateWithLifecycle()
        val stageHeld = remember(stageStatus, shell) { io.github.dragjon.eigentone.shell.StageHost.held(context) }
        val detail = when (shell.state) {
            ShellHelper.State.NOT_PAIRED -> stringResource(R.string.ui_shell_not_paired)
            ShellHelper.State.STOPPED -> when {
                stageHeld -> stringResource(R.string.ui_shell_stopped_stage)
                else -> shell.error?.let { stringResource(R.string.ui_shell_stopped_because, it) }
                    ?: stringResource(R.string.ui_shell_stopped)
            }
            ShellHelper.State.STARTING -> stringResource(R.string.ui_shell_starting)
            ShellHelper.State.RUNNING -> stringResource(if (stageHeld) R.string.ui_shell_running_stage else R.string.ui_shell_running)
        }
        when (shell.state) {
            ShellHelper.State.NOT_PAIRED ->
                ActionRow(stringResource(R.string.ui_shell_set_up), Help.shellAccess, detail = detail) { beginShellPairing(context) }
            ShellHelper.State.STOPPED ->
                ActionRow(stringResource(R.string.ui_shell_start), Help.shellAccess, detail = detail, opens = false, actionIcon = androidx.compose.ui.graphics.vector.rememberVectorPainter(androidx.compose.material.icons.Icons.Filled.PlayArrow)) {
                    scope.launch { if (!ShellHelper.start()) openWirelessDebugging(context) }
                }
            ShellHelper.State.STARTING ->
                ActionRow(stringResource(R.string.ui_shell_start), Help.shellAccess, detail = detail, enabled = false, opens = false, actionIcon = androidx.compose.ui.graphics.vector.rememberVectorPainter(androidx.compose.material.icons.Icons.Filled.PlayArrow)) {}
            ShellHelper.State.RUNNING ->
                StatusRow(stringResource(R.string.ui_shell_access), Help.shellAccess, detail = detail)
        }
        // What Eigentone otherwise asks for screen by screen, in one tap while shell access runs.
        if (shell.state == ShellHelper.State.RUNNING && missing > 0) {
            RowDivider()
            ActionRow(
                stringResource(R.string.ui_shell_allow_all),
                Help.shellAccess,
                detail = setUpError?.let { stringResource(R.string.ui_shell_allow_all_failed, it) }
                    ?: androidx.compose.ui.res.pluralStringResource(R.plurals.ui_shell_allow_all_detail, missing, missing),
                opens = false,
            ) {
                scope.launch {
                    setUpError = io.github.dragjon.eigentone.engine.MonoSwitch.setUp()
                    missing = io.github.dragjon.eigentone.engine.MonoSwitch.missingSetup(context)
                }
            }
        }
        if (shell.state != ShellHelper.State.NOT_PAIRED) {
            RowDivider()
            ActionRow(stringResource(R.string.ui_shell_forget), Help.shellAccess, opens = false, danger = true) { confirmForget = true }
        }
    }
    if (confirmForget) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { androidx.compose.material3.Text(stringResource(R.string.ui_shell_forget_title)) },
            text = { androidx.compose.material3.Text(stringResource(R.string.ui_shell_forget_body)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmForget = false
                    scope.launch { ShellHelper.forget() }
                }) { androidx.compose.material3.Text(stringResource(R.string.ui_shell_forget)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmForget = false }) {
                    androidx.compose.material3.Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }
}

/**
 * [detail], ending in [note] when it doesn't already name shell access. A row's open icon goes to Shell access, and
 * with a line such as the codec playing above it, nothing said why (user report). The icon opens where the detail
 * says, so the detail always says.
 */
@Composable
fun shellDetail(detail: String, note: Int = R.string.ui_uses_shell): String {
    if (detail.contains(stringResource(R.string.ui_shell_access), ignoreCase = true)) return detail
    val end = detail.trimEnd()
    val stop = if (end.isEmpty() || end.last() in ".!?)") "" else "."
    return "$end$stop ${stringResource(note)}".trim()
}

/** Starts waiting for a pairing code, then opens wireless debugging, where the user picks "Pair with code". */
fun beginShellPairing(context: Context) {
    // The code is typed into a notification, so without them pairing had nowhere to go and never said why.
    if (context.getSystemService(android.app.NotificationManager::class.java)?.areNotificationsEnabled() == false) {
        android.widget.Toast.makeText(context, R.string.ui_shell_needs_notifications, android.widget.Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return
    }
    PairingService.start(context)
    openWirelessDebugging(context)
}

/**
 * Opens wireless debugging in Developer options, or the phone's software information if Developer options are
 * off, which is where they're turned on.
 */
fun openWirelessDebugging(context: Context) {
    val developer = Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
    val intent = if (developer) {
        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            // Scrolls to and highlights wireless debugging, where the phone's Settings support it.
            .putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
    } else {
        Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}
