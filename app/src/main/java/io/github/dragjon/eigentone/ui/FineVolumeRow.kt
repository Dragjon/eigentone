package io.github.dragjon.eigentone.ui

import android.media.AudioManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.FineVolume
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.engine.AudioService
import io.github.dragjon.eigentone.engine.OutputDetector
import kotlin.math.roundToInt

/**
 * The music volume in 1% steps, at the top of the strip's drawer so it's at hand from every tab (tester feedback:
 * Android's own steps are about 7% apart). It sets Android's step just above the level chosen, and Eigentone turns
 * the sound down by the rest, see [FineVolume]. With Eigentone off there's nothing to turn it down with, so it moves
 * by Android's steps alone and says so. The phone's buttons still move by Android's steps.
 */
@Composable
fun FineVolumeRow(state: AppState) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val stream = AudioManager.STREAM_MUSIC
    val output by Repo.output.collectAsStateWithLifecycle()
    val min = remember { audio.getStreamMinVolume(stream) }
    val max = remember { audio.getStreamMaxVolume(stream) }
    // Each output has its own levels per step, so they're read again when it changes.
    val levels = remember(output.key) {
        val type = OutputDetector.current(context).deviceType
        FineVolume.levels(min, max, AudioService.FALLBACK_RANGE_DB) { i ->
            runCatching { audio.getStreamVolumeDb(stream, i, type).toDouble() }.getOrNull()
        }
    }
    var index by remember { mutableIntStateOf(audio.getStreamVolume(stream)) }
    // Follows the phone's buttons while it's showing, and only then: it went on checking with the app closed and the
    // screen off, waking the phone 4 times a second (measured on a Galaxy A54).
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                index = audio.getStreamVolume(stream)
                kotlinx.coroutines.delay(FOLLOW_MS)
            }
        }
    }
    val fine = state.enabled
    val trim = if (fine && state.volumeTrimIndex == index) state.volumeTrimDb else 0.0
    // What the finger has set, shown at once while dragging rather than after the round trip through Android.
    var dragged by remember { mutableStateOf<Int?>(null) }
    val percent = dragged ?: FineVolume.percentOf(index, trim, min, max, levels)

    fun set(wanted: Int) {
        val setting = if (fine) {
            FineVolume.settingFor(wanted, min, max, levels)
        } else {
            FineVolume.Setting((min + wanted * (max - min) / FineVolume.PERCENT.toDouble()).roundToInt(), 0.0)
        }
        // Android's step first, then Eigentone's part, so the service never sees the new part on the old step.
        if (setting.index != index) {
            runCatching { audio.setStreamVolume(stream, setting.index, 0) }
            index = audio.getStreamVolume(stream)
        }
        // Android can refuse, as in Do Not Disturb, and then nothing is turned down on a step it didn't take.
        val trimDb = if (index == setting.index) setting.trimDb else 0.0
        Repo.update { it.copy(volumeTrimDb = trimDb, volumeTrimIndex = index) }
    }

    val title = stringResource(R.string.ui_fine_volume)
    val readout = "$percent%"
    // The number grows while the handle's held, as every other slider's does.
    var held by remember { mutableStateOf(false) }
    val grow = animateFloatAsState(
        if (held) HELD_SCALE else 1f,
        tween(if (held) GROW_MS else SHRINK_MS, easing = FastOutSlowInEasing),
        label = "volume readout",
    )
    // A control rather than a way to somewhere: one line of icon, track and number, as Android's own volume slider
    // is, in the drawer's plain text colours, so it doesn't read as one of the effect rows under it (tester feedback).
    // The track is the row's height, so the space above and below it is the same.
    // One column for the row and its line, so the line stays under the row even inside a Box, which stacked the two
    // and put the line above the slider.
    Column(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_volume),
                contentDescription = null,
                tint = Palette.DrawerDim,
                modifier = Modifier.size(18.dp),
            )
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                ValueTrack(
                    label = title,
                    readout = readout,
                    value = percent.toFloat(),
                    range = 0f..FineVolume.PERCENT.toFloat(),
                    origin = 0f,
                    // A double tap leaves the volume where it is, rather than jumping it somewhere loud.
                    default = percent.toFloat(),
                    onChange = { v ->
                        val wanted = v.roundToInt().coerceIn(0, FineVolume.PERCENT)
                        if (wanted != dragged) {
                            dragged = wanted
                            set(wanted)
                        }
                    },
                    onFinished = { dragged = null },
                    onHeld = { held = it },
                )
            }
            Text(
                readout,
                style = Readout,
                color = Palette.DrawerText,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier
                    .widthIn(min = READOUT_WIDTH_DP.dp)
                    .graphicsLayer {
                        scaleX = grow.value
                        scaleY = grow.value
                        transformOrigin = TransformOrigin(1f, 0.5f)
                    },
            )
        }
        if (!fine) {
            Text(
                stringResource(R.string.ui_fine_volume_off),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.DrawerDim,
                // Lined up with the track rather than the icon.
                modifier = Modifier.padding(start = 30.dp, bottom = 4.dp),
            )
        }
    }
    // Set apart from the effects under it, which each lead to a setting, by the same faint line as above, and as long.
    HorizontalDivider(color = Palette.DrawerText.copy(alpha = 0.18f), modifier = Modifier.padding(vertical = 4.dp))
    }
}

private const val HELD_SCALE = 1.18f
private const val GROW_MS = 120
private const val SHRINK_MS = 260

/** Room for "100%", so the track doesn't change length as the number does. */
private const val READOUT_WIDTH_DP = 40

/** How often the slider checks for the phone's buttons while it's showing. */
private const val FOLLOW_MS = 250L
