package io.github.dragjon.eigentone.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.engine.MediaWatcher
import io.github.dragjon.eigentone.engine.MonoSwitch

/** The app being left alone now, or null. None during a comparison, which is heard whichever app plays. */
@Composable
fun leftAloneNow(): String? {
    val app by Repo.leftAlone.collectAsStateWithLifecycle()
    val comparing by Repo.comparing.collectAsStateWithLifecycle()
    return app.takeUnless { comparing }
}

/**
 * Apps Eigentone steps aside for. In Settings rather than with the presets, as it's for whichever preset is in use
 * (user decision). Needs to know which app is playing, through notification access or shell access.
 */
@Composable
fun LeaveAloneSection(state: AppState) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(MediaWatcher.isAllowed(context)) }
    var restricted by remember { mutableStateOf(MediaWatcher.restricted(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = MediaWatcher.isAllowed(context)
        restricted = MediaWatcher.restricted(context)
        onPauseOrDispose { }
    }
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val left = leftAloneNow()
    val snackScope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current
    var adding by remember { mutableStateOf(false) }
    val known = allowed || shell.stageReady

    SettingsSection(stringResource(R.string.ui_leave_alone), contents = stringResource(R.string.ui_fold_leave_alone)) {
        if (!known) {
            if (restricted) {
                SettingBlock { RestrictedAccessSteps() }
            } else {
                ActionRow(
                    stringResource(R.string.ui_leave_alone_allow),
                    Help.perAppAccess,
                    detail = stringResource(R.string.ui_android_lists_this_under_notification_ac),
                ) { context.startActivity(MediaWatcher.accessIntent()) }
            }
            RowDivider()
        }
        // Listed without access too, so they can still be removed.
        state.leaveAlone.sortedBy { appLabel(context, it).lowercase() }.forEach { pkg ->
            val label = appLabel(context, pkg)
            val removed = stringResource(R.string.ui_leave_alone_removed, label)
            AppRow(
                label,
                if (pkg == left && state.enabled) stringResource(R.string.ui_leave_alone_now) else "",
                buttonIcon = painterResource(R.drawable.ic_delete),
                buttonLabel = stringResource(R.string.ui_leave_alone_remove, label),
            ) {
                Repo.setLeftAlone(pkg, false)
                snackScope.offerUndo(
                    snackbar,
                    removed,
                    undo = { Repo.setLeftAlone(pkg, true) },
                    redo = { Repo.setLeftAlone(pkg, false) },
                )
            }
            RowDivider()
        }
        ActionRow(
            stringResource(R.string.ui_leave_alone_add),
            Help.leaveAlone,
            detail = stringResource(
                when {
                    !known -> R.string.ui_leave_alone_needs_access
                    !shell.stageReady -> R.string.ui_leave_alone_detail_no_shell
                    else -> R.string.ui_leave_alone_detail
                },
            ),
            enabled = known,
        ) { adding = true }
    }
    if (adding) {
        AppPicker(stringResource(R.string.ui_leave_alone_choose), state.leaveAlone + context.packageName, onDismiss = { adding = false }) { pkg ->
            adding = false
            Repo.setLeftAlone(pkg, true)
        }
    }
}
