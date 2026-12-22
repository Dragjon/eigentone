package io.github.dragjon.eigentone.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.Studio
import io.github.dragjon.eigentone.data.Tone
import io.github.dragjon.eigentone.engine.MonoSwitch

/**
 * Studio: the mix, and which impulse response, chosen in the Studio library. Runs on the shell stage, which every
 * app's media passes through.
 */
@Composable
internal fun StudioRows(state: AppState, saved: Tone?) {
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val openEffect = LocalOpenEffect.current
    val tone = state.current.tone
    val chosen = tone.studio
    val mix = tone.studioMix
    val on = mix >= Studio.OFF
    val ready = shell.stageReady
    val detail = when {
        chosen.isEmpty() -> stringResource(R.string.ui_studio_choose)
        !on -> stringResource(R.string.ui_studio_off_detail)
        !ready -> stringResource(R.string.ui_crossfeed_needs_shell)
        shell.studioWanted <= 0.0 -> stringResource(R.string.ui_mono_paused)
        shell.studioMix > 0.0 -> stringResource(R.string.ui_studio_on)
        shell.studioError != null -> stringResource(R.string.ui_studio_failed, shell.studioError.orEmpty())
        else -> stringResource(R.string.ui_uses_shell)
    }
    SliderSetting(
        title = stringResource(R.string.ui_studio),
        tip = Help.studio,
        readout = if (!on) stringResource(R.string.ui_mode_off) else formatPercent(mix),
        value = mix.toFloat(),
        range = 0f..1f,
        default = 0f,
        detail = shellDetail(detail),
        onChange = { v -> Repo.editTone { it.copy(studioMix = if (v < 0.02f) 0.0 else v.toDouble()) } },
        onFinished = Repo::commit,
        resetTo = (saved?.studioMix ?: 0.0).toFloat(),
        onOpen = { openEffect("Shell") },
        openLabel = stringResource(R.string.ui_open_shell_access),
    )
    // The library, where impulse responses are heard, designed, loaded and chosen.
    ActionRow(
        stringResource(R.string.ui_studio_response),
        Help.studioResponse,
        detail = studioName(chosen, state.studioRooms),
        onClick = LocalOpenStudio.current,
    )
}
