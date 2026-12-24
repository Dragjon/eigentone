package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.Repo
import kotlinx.coroutines.flow.conflate
import java.util.Locale

/**
 * A slim level meter for everything playing, standing at the graph's right edge like an EQ's output
 * meter. The fill is the average (RMS) level and the tick the peak, held for a moment. It stays quiet
 * until peaks go past full scale, where it turns red, since that's when sound can clip. A song that only reaches it
 * is just loud, and the warning came on for most of them. Empty while the
 * analyser is off, so the space doesn't jump when it turns on.
 */
@Composable
fun OutputMeterBar(modifier: Modifier = Modifier) {
    val level = Repo.level.collectAsStateWithLifecycle()
    // Out of view it isn't read, so a page kept ready off screen doesn't redraw with every reading. In view it's read
    // while drawing, so a reading only redraws the meter.
    val shown = LocalPageShown.current
    // What a screen reader says, at most once a second, as each change is sent to every accessibility service.
    val spoken by androidx.compose.runtime.produceState<io.github.dragjon.eigentone.data.OutputLevel?>(null, level, shown) {
        androidx.compose.runtime.snapshotFlow { if (shown()) level.value else null }.conflate().collect {
            value = it
            kotlinx.coroutines.delay(SPOKEN_EVERY_MS)
        }
    }
    val track = Palette.Track2
    Canvas(
        modifier
            .width(METER_WIDTH_DP.dp)
            .fillMaxHeight()
            // On a layer of its own, so a reading redraws the meter and not what's round it.
            .graphicsLayer {}
            .semantics {
                contentDescription = spoken?.let { appText(R.string.ui_output_meter_description, formatLevelDb(it.rmsDb), formatLevelDb(it.heldPeakDb)) + if (it.goesOver) " " + appText(R.string.ui_output_meter_over) else "" }.orEmpty()
            },
    ) {
        val now = (if (shown()) level.value else null) ?: return@Canvas
        val radius = CornerRadius(size.width / 2)
        fun yOf(db: Float) = (1f - ((db - MIN_DB) / -MIN_DB).coerceIn(0f, 1f)) * size.height
        val hot = now.goesOver
        // The same track as every slider and fader, and a solid fill, so it reads as part of the set rather than
        // a washed-out grey with a faint fill (user decision).
        drawRoundRect(track, size = size, cornerRadius = radius)
        val top = yOf(now.rmsDb)
        drawRoundRect(
            if (hot) Palette.Danger else Palette.LitFill,
            topLeft = Offset(0f, top),
            size = Size(size.width, size.height - top),
            cornerRadius = radius,
        )
        val peak = yOf(now.heldPeakDb)
        drawRect(if (hot) Palette.Danger else Palette.LitBright, topLeft = Offset(0f, peak - 1.dp.toPx()), size = Size(size.width, 2.dp.toPx()))
    }
}

private fun formatLevelDb(db: Float): String =
    if (db <= MIN_DB) "−∞ dB" else String.format(Locale.US, "%.1f dB", db).replace("-", "−")

private const val MIN_DB = -60f
private const val SPOKEN_EVERY_MS = 1000L
const val METER_WIDTH_DP = 6
