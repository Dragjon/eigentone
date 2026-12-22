package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.BtCodec
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.engine.MonoSwitch

/**
 * The Bluetooth codec, read and chosen through shell access, as only Android's developer options otherwise allow.
 * Chosen for each pair of headphones and asked for again whenever they connect. Shown while Bluetooth headphones play
 * with shell access running, or once a codec has been chosen for these, so the choice can still be undone.
 */
@Composable
fun BluetoothCodecSection(state: AppState, outputKey: String) {
    val codec by MonoSwitch.codec.collectAsStateWithLifecycle()
    val error by MonoSwitch.codecError.collectAsStateWithLifecycle()
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val choice = state.codecChoices[outputKey]?.let(BtCodec.Choice::parse)
    val ready = shell.codecReady
    if (codec == null && choice == null) return
    val openEffect = LocalOpenEffect.current
    val breakups by MonoSwitch.breakups.collectAsStateWithLifecycle()
    // Read while on screen only. The screen stays composed while Eigentone is in the background, so this follows
    // whether it's visible: running on regardless read every 10 seconds and kept the notification away (tested).
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.LaunchedEffect(ready, lifecycle) {
        if (ready) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { MonoSwitch.watchBreakups() }
    }
    fun choose(next: BtCodec.Choice?) = Repo.update { s ->
        s.copy(codecChoices = if (next == null) s.codecChoices - outputKey else s.codecChoices + (outputKey to next.text()))
    }

    SettingsSection(stringResource(R.string.ui_bluetooth)) {
        val now = codec
        val offered = now?.selectable.orEmpty()
        val detail = when {
            !ready -> stringResource(R.string.ui_codec_needs_shell)
            error == MonoSwitch.CODEC_KEPT && choice != null && now != null ->
                stringResource(R.string.ui_codec_kept, BtCodec.typeName(now.type), BtCodec.typeName(choice.type))
            error != null -> stringResource(R.string.ui_codec_failed, error.orEmpty())
            now == null -> stringResource(R.string.ui_uses_shell)
            choice != null && choice.type != now.type && choice.type !in offered ->
                stringResource(R.string.ui_codec_not_offered, BtCodec.typeName(choice.type))
            else -> describe(now)
        }
        CodecRow(
            chosen = choice?.type,
            options = (offered + listOfNotNull(choice?.type, now?.type)).distinct(),
            detail = shellDetail(detail),
            onOpen = { openEffect("Shell") },
        ) { type ->
            // Balanced, as Best breaks up on many earbuds (tested on soundcore Liberty 5), and a choice of LDAC
            // should be one that holds.
            choose(type?.let { BtCodec.Choice(it, if (it == BtCodec.LDAC) BtCodec.LdacQuality.BALANCED else null) })
        }
        // Breaking up often enough to hear, with a steadier quality to step to when there is one.
        val broke = breakups
        if (broke != null && broke >= BtCodec.BREAKUPS_TO_WARN && now != null) {
            RowDivider()
            val steadier = if (now.type == BtCodec.LDAC) BtCodec.steadier(now.ldac) else null
            val title = stringResource(R.string.ui_codec_breaking_up, broke)
            if (steadier != null) {
                ActionRow(
                    title,
                    Help.btBreakups,
                    detail = stringResource(R.string.ui_codec_breaking_up_step, qualityName(steadier)),
                    opens = false,
                    danger = true,
                ) { choose(BtCodec.Choice(BtCodec.LDAC, steadier)) }
            } else {
                SettingBlock(title, Help.btBreakups, spacing = 4.dp) {
                    Text(stringResource(R.string.ui_codec_breaking_up_closer), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
                }
            }
        }
        // LDAC's bitrate, while LDAC plays or is chosen.
        if (now?.type == BtCodec.LDAC || choice?.type == BtCodec.LDAC) {
            RowDivider()
            val quality = choice?.ldac ?: now?.ldac ?: BtCodec.LdacQuality.ADAPTIVE
            SettingBlock(stringResource(R.string.ui_ldac_quality), Help.ldacQuality, spacing = 8.dp) {
                val qualities = BtCodec.LdacQuality.entries
                WordSegments(
                    labels = listOf(
                        stringResource(R.string.ui_ldac_best),
                        stringResource(R.string.ui_ldac_balanced),
                        stringResource(R.string.ui_ldac_stable),
                        stringResource(R.string.ui_ldac_adaptive),
                    ),
                    selected = qualities.indexOf(quality),
                    onSelect = { i -> choose(BtCodec.Choice(BtCodec.LDAC, qualities[i])) },
                )
                Text(
                    stringResource(
                        when (quality) {
                            BtCodec.LdacQuality.BEST -> R.string.ui_ldac_best_detail
                            BtCodec.LdacQuality.BALANCED -> R.string.ui_ldac_balanced_detail
                            BtCodec.LdacQuality.CONNECTION -> R.string.ui_ldac_stable_detail
                            BtCodec.LdacQuality.ADAPTIVE -> R.string.ui_ldac_adaptive_detail
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                )
            }
        }
    }
}

@Composable
private fun qualityName(quality: BtCodec.LdacQuality): String = stringResource(
    when (quality) {
        BtCodec.LdacQuality.BEST -> R.string.ui_ldac_best
        BtCodec.LdacQuality.BALANCED -> R.string.ui_ldac_balanced
        BtCodec.LdacQuality.CONNECTION -> R.string.ui_ldac_stable
        BtCodec.LdacQuality.ADAPTIVE -> R.string.ui_ldac_adaptive
    },
)

/** "AAC · 44.1 kHz · 16-bit", and LDAC's bitrate. */
@Composable
private fun describe(status: BtCodec.Status): String = listOfNotNull(
    BtCodec.typeName(status.type),
    BtCodec.rateHz(status.rate)?.let { stringResource(R.string.ui_codec_khz, formatKhz(it)) },
    BtCodec.bits(status.bits)?.let { stringResource(R.string.ui_codec_bits, it) },
    (status.kbps ?: status.ldac?.kbps)?.let { stringResource(R.string.ui_codec_kbps, it) },
).joinToString(" · ")

private fun formatKhz(hz: Int): String = if (hz % 1000 == 0) (hz / 1000).toString() else String.format(java.util.Locale.getDefault(), "%.1f", hz / 1000.0)

/** The codec's name and what's playing, with a dropdown of what these headphones offer, and Automatic. */
@Composable
private fun CodecRow(chosen: Int?, options: List<Int>, detail: String?, onOpen: (() -> Unit)?, onPick: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 12.dp + ROW_PRESS_INSET_DP.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            SettingLabel(stringResource(R.string.ui_codec), Help.btCodec)
            if (detail != null) {
                if (onOpen != null) {
                    DetailWithOpen(detail, onOpen, stringResource(R.string.ui_open_shell_access))
                } else {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
                }
            }
        }
        Box(Modifier.padding(start = 8.dp)) {
            Row(
                Modifier
                    .clip(KeyShape)
                    .border(1.dp, Palette.KeyBorder, KeyShape)
                    .clickable(role = Role.DropdownList) { open = true }
                    .heightIn(min = 40.dp)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    chosen?.let(BtCodec::typeName) ?: stringResource(R.string.ui_codec_automatic),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Text,
                    maxLines = 1,
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = Palette.TextDim)
            }
            MotionMenu(expanded = open, onDismissRequest = { open = false }) {
                (listOf<Int?>(null) + options).forEach { option ->
                    DropdownMenuItem(
                        modifier = Modifier.menuPress(),
                        contentPadding = MenuItemPadding,
                        text = {
                            Text(
                                option?.let(BtCodec::typeName) ?: stringResource(R.string.ui_codec_automatic),
                                color = if (option == chosen) Palette.LitBright else Palette.Text,
                            )
                        },
                        onClick = {
                            open = false
                            onPick(option)
                        },
                    )
                }
            }
        }
    }
}
