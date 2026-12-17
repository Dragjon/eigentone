package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.HeadphoneData
import io.github.dragjon.eigentone.data.HeadphoneLevels
import io.github.dragjon.eigentone.data.Profiles
import io.github.dragjon.eigentone.data.Processing
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.SafeVolume
import kotlin.math.roundToInt

/**
 * How loud the headphones are likely playing, in dBA, and how long a week that's safe, with a warning once it's loud
 * (user request). Laid out to be understood, not only read: the level and what it means, then how it's worked out
 * as a sum, then which ranges it comes from, so it's plain why a treble boost counts for more than a bass one.
 * Only for headphones and earbuds, where the sound goes straight into the ears.
 */
@Composable
fun SafeVolumeSection(state: AppState) {
    val attenuation by Repo.attenuationDb.collectAsStateWithLifecycle()
    val night by Repo.scheduledNight.collectAsStateWithLifecycle()
    val output by Repo.output.collectAsStateWithLifecycle()
    // The sound as the engine plays it, without the fine volume step, which the phone's volume already includes.
    val bands = remember(state, attenuation, night, output.key) {
        if (!state.enabled) {
            SafeVolume.bands()
        } else {
            val target = Processing.target(state, attenuation, night, output.key)
            val heard = if (target.effectEnabled) target.inputDb - state.volumeTrimDb.coerceAtMost(0.0) else 0.0
            SafeVolume.bands(if (target.effectEnabled) target.filters else emptyList(), heard, target.dynamics)
        }
    }
    val flat = remember { SafeVolume.bands() }
    val soundDb = (if (state.enabled) SafeVolume.soundDb(bands) + SafeVolume.postGainDb(state) else 0.0)
    // How loud these headphones get at full volume: per model for wired ones where open data has it (user request).
    val context = androidx.compose.ui.platform.LocalContext.current
    val models = remember { HeadphoneData.models(context) }
    val autoVolts = remember { HeadphoneLevels.defaultVolts(HeadphoneData.country(context)) }
    val wired = output.key.startsWith("Wired:") || output.key.startsWith("USB:")
    val volts = if (state.phoneOutputVolts > 0) state.phoneOutputVolts else autoVolts
    val names = listOfNotNull(Profiles.presetIdFor(state, output.key)?.let(Repo::findPreset)?.name, state.current.name, output.label)
    val choice = state.headphoneProfiles[output.key]
    val reference = remember(wired, choice, names, models, volts) { HeadphoneLevels.reference(wired, choice, names, models, volts) }
    val trim = state.headphoneTrims[output.key] ?: 0.0
    val level = SafeVolume.levelDb(reference.fullDba + trim, attenuation, soundDb)
    val zone = SafeVolume.zone(level)
    val loud = zone == SafeVolume.Zone.LOUD
    val readout = stringResource(R.string.ui_safe_level, level.roundToInt())

    SettingsSection(stringResource(R.string.ui_safe_volume)) {
        // The level, and what it means for listening time.
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingLabel(stringResource(R.string.ui_safe_listening_level), Help.safeVolume, Modifier.weight(1f))
                Text(readout, style = Readout, color = if (loud) Palette.Danger else Palette.Text)
            }
            LevelGauge(level, loud, readout)
            Text(
                when (zone) {
                    SafeVolume.Zone.SAFE -> stringResource(R.string.ui_safe_zone_safe)
                    SafeVolume.Zone.CAREFUL -> stringResource(R.string.ui_safe_zone_careful, weekly(SafeVolume.weeklyHours(level)))
                    SafeVolume.Zone.LOUD -> stringResource(R.string.ui_safe_zone_loud, weekly(SafeVolume.weeklyHours(level)))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (loud) Palette.Danger else Palette.Text,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        RowDivider()
        HeadphoneRows(state, output.key, wired, reference, models, names, volts, autoVolts, trim)
        RowDivider()
        // How it's worked out, as a sum, so the estimate isn't a mystery number.
        SettingBlock(stringResource(R.string.ui_safe_how)) {
            // Where the figure comes from is behind its ⓘ, so the sum stays a sum (tester feedback).
            SumRow(
                stringResource(R.string.ui_safe_full),
                stringResource(R.string.ui_safe_dba, reference.fullDba.roundToInt()),
                tip = Tip(R.string.ui_safe_full_title, 0, sourceText(reference)),
            )
            if (trim != 0.0) SumRow(stringResource(R.string.ui_safe_adjust_row), signedDb(trim, decimals = 0))
            SumRow(stringResource(R.string.ui_safe_phone_volume), signedDb(-attenuation.coerceAtLeast(0.0), decimals = 0))
            SumRow(stringResource(R.string.ui_safe_eigentone), signedDb(soundDb, decimals = 1))
            androidx.compose.material3.HorizontalDivider(color = Palette.Line, modifier = Modifier.padding(vertical = 4.dp))
            SumRow(stringResource(R.string.ui_safe_total), readout, strong = true, danger = loud)
        }
        RowDivider()
        // Which ranges it comes from: why a treble or vocal boost counts for more than a bass one.
        SettingBlock(stringResource(R.string.ui_safe_where), Help.safeVolumeRanges) {
            ExposureBars(flat, bands, loud)
            Legend()
            Text(
                stringResource(R.string.ui_safe_where_caption),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextDim,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        RowDivider()
        SettingBlock {
            Text(stringResource(R.string.ui_safe_estimate), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
    }
}

@Composable
private fun SumRow(label: String, value: String, strong: Boolean = false, danger: Boolean = false, tip: Tip? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = if (strong) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = if (strong) Palette.Text else Palette.TextDim,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = tip == null),
        )
        // A small ⓘ that keeps the row as tall as the others; the tap area reaches a little past it.
        if (tip != null) {
            TipOnTap(tip, Modifier.padding(start = 2.dp).size(28.dp)) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.ui_about_setting, stringResource(tip.title)),
                    tint = Palette.TextDim,
                    modifier = Modifier.size(16.dp),
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        }
        Text(value, style = Readout, color = if (danger) Palette.Danger else if (strong) Palette.Text else Palette.TextDim)
    }
}

/** A bar from quiet to very loud, filled to the level, marked where listening time is limited (80) and loud (85). */
@Composable
private fun LevelGauge(level: Double, loud: Boolean, description: String) {
    val fill = if (loud) Palette.Danger else Palette.Lit
    val track = Palette.Line
    val mark = Palette.TextDim
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Palette.TextDim, fontSize = TextUnit(11f, TextUnitType.Sp), fontFamily = ReadoutFamily)
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height(GAUGE_HEIGHT_DP.dp)
            .semantics { contentDescription = description },
    ) {
        val barHeight = GAUGE_BAR_DP.dp.toPx()
        fun x(db: Double) = (((db - GAUGE_FROM_DBA) / (GAUGE_TO_DBA - GAUGE_FROM_DBA)).coerceIn(0.0, 1.0) * size.width).toFloat()
        val radius = CornerRadius(barHeight / 2, barHeight / 2)
        drawRoundRect(track, size = Size(size.width, barHeight), cornerRadius = radius)
        drawRoundRect(fill, size = Size(x(level).coerceAtLeast(barHeight), barHeight), cornerRadius = radius)
        for (db in listOf(SafeVolume.SAFE_DBA, SafeVolume.LOUD_DBA)) {
            val at = x(db)
            drawLine(mark, Offset(at, -2.dp.toPx()), Offset(at, barHeight + 2.dp.toPx()), strokeWidth = 1.5.dp.toPx())
            val text = measurer.measure(db.roundToInt().toString(), labelStyle)
            drawText(text, topLeft = Offset(at - text.size.width / 2f, barHeight + 4.dp.toPx()))
        }
    }
}

/**
 * One bar per octave: outlined, music at this volume without Eigentone; filled, with it. Both A-weighted, so they're
 * what counts for the ears. The ranges the ear is most easily damaged by are shaded behind.
 */
@Composable
private fun ExposureBars(flat: DoubleArray, bands: DoubleArray, loud: Boolean) {
    val fill = if (loud) Palette.Danger else Palette.Lit
    val outline = Palette.TextDim
    // Plain enough to see at a glance (tester feedback): a clear tint with an edge, and its name inside it.
    val shade = Palette.Danger.copy(alpha = HARMFUL_TINT)
    val edge = Palette.Danger.copy(alpha = HARMFUL_EDGE)
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Palette.TextDim, fontSize = TextUnit(11f, TextUnitType.Sp), fontFamily = ReadoutFamily)
    val harmfulStyle = labelStyle.copy(color = Palette.Danger)
    val harmfulName = stringResource(R.string.ui_safe_most_harmful)
    val description = stringResource(R.string.ui_safe_where_description)
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height(BARS_HEIGHT_DP.dp)
            .semantics { contentDescription = description },
    ) {
        val labelSpace = FREQ_LABEL_SPACE_DP.dp.toPx()
        val count = SafeVolume.OCTAVES.size
        val slot = size.width / count
        val barWidth = slot * BAR_FILL
        val top = maxOf(flat.max(), bands.max(), 1e-9)
        val inset = HARMFUL_INSET_DP.dp.toPx()
        // Wraps within the shaded range on a narrow phone, but only between words: a word never breaks (tester
        // feedback: the "l" of "harmful" fell to a line of its own). If one word is wider still, the range widens to fit.
        val widestWord = harmfulName.split(' ').filter { it.isNotEmpty() }.maxOfOrNull { measurer.measure(it, harmfulStyle).size.width } ?: 0
        val nameWidth = maxOf((slot * 2 - inset * 2).toInt(), widestWord).coerceAtLeast(1)
        val name = measurer.measure(
            harmfulName,
            harmfulStyle.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = nameWidth),
        )
        val boxWidth = maxOf(slot * 2, name.size.width + inset * 2)
        // The bars start below the shaded range's name, so it never sits on them, and end above the frequencies.
        val barsTop = inset + name.size.height + inset
        val baseline = size.height - labelSpace
        val chartHeight = baseline - barsTop
        // The ear is most easily damaged at about 2 to 4 kHz, where its canal resonates. The shading reaches past the
        // bars above and below, so it reads as a range with room in it rather than a box clipped to them.
        val firstHarmful = SafeVolume.OCTAVES.indexOf(2000.0)
        val boxTop = Offset(slot * (firstHarmful + 1) - boxWidth / 2, 0f)
        val boxSize = Size(boxWidth, baseline + inset)
        val corner = CornerRadius(6.dp.toPx())
        drawRoundRect(shade, topLeft = boxTop, size = boxSize, cornerRadius = corner)
        drawRoundRect(edge, topLeft = boxTop, size = boxSize, cornerRadius = corner, style = Stroke(width = 1.dp.toPx()))
        drawText(name, topLeft = Offset(boxTop.x + (boxSize.width - name.size.width) / 2, inset))
        for (i in 0 until count) {
            val left = slot * i + (slot - barWidth) / 2
            fun heightOf(v: Double) = ((v / top) * chartHeight).toFloat().coerceAtLeast(1.dp.toPx())
            val h = heightOf(bands[i])
            drawRoundRect(fill, topLeft = Offset(left, baseline - h), size = Size(barWidth, h), cornerRadius = CornerRadius(3.dp.toPx()))
            val g = heightOf(flat[i])
            drawRoundRect(
                outline,
                topLeft = Offset(left, baseline - g),
                size = Size(barWidth, g),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            if (i % 2 == 1 || i == 0) {
                val text = measurer.measure(octaveLabel(SafeVolume.OCTAVES[i]), labelStyle)
                drawText(text, topLeft = Offset(slot * i + (slot - text.size.width) / 2, baseline + inset + 2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun Legend() {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Swatch(filled = true)
        Text(stringResource(R.string.ui_safe_with), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, modifier = Modifier.padding(start = 6.dp, end = 16.dp))
        Swatch(filled = false)
        Text(stringResource(R.string.ui_safe_without), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, modifier = Modifier.padding(start = 6.dp, end = 16.dp))
    }
}

/** A small square in a legend: filled, or outlined as the bars without Eigentone are. */
@Composable
private fun Swatch(filled: Boolean, colour: Color = Palette.Lit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(2.dp)
    androidx.compose.foundation.layout.Box(
        Modifier
            .size(10.dp)
            .then(if (filled) Modifier.background(colour, shape) else Modifier.border(1.dp, Palette.TextDim, shape)),
    )
}

private fun octaveLabel(hz: Double): String = when {
    hz >= 1000 -> "${(hz / 1000).roundToInt()}k"
    hz < 40 -> "31"
    else -> hz.roundToInt().toString()
}

/** "about 4 hours" or "about 40 minutes", for how long a week a level is safe. */
@Composable
private fun weekly(hours: Double): String = if (hours >= 1.0) {
    stringResource(R.string.ui_safe_hours, hours.roundToInt())
} else {
    stringResource(R.string.ui_safe_minutes, (hours * 60).roundToInt().coerceAtLeast(1))
}

private const val GAUGE_HEIGHT_DP = 28
private const val GAUGE_BAR_DP = 6
private const val GAUGE_FROM_DBA = 60.0
private const val GAUGE_TO_DBA = 105.0
private const val BARS_HEIGHT_DP = 140
private const val BAR_FILL = 0.6f
private const val HARMFUL_TINT = 0.16f
private const val HARMFUL_EDGE = 0.55f
private const val HARMFUL_INSET_DP = 6
/** Room under the bars for the frequencies, below the shaded range's bottom edge. */
private const val FREQ_LABEL_SPACE_DP = 26
