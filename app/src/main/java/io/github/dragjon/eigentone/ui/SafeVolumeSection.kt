package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.flow.first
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
    val followed by Repo.attenuationDb.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    // Only the service follows the volume, so with Eigentone off this stayed at whatever it last was, or at full. It's
    // read here then.
    val read by androidx.compose.runtime.produceState<Double?>(null, state.enabled) {
        value = null
        while (!state.enabled) {
            value = io.github.dragjon.eigentone.engine.AudioService.plainAttenuationDb(context)
            kotlinx.coroutines.delay(1000)
        }
    }
    val attenuation = if (state.enabled) followed else read ?: followed
    val night by Repo.scheduledNight.collectAsStateWithLifecycle()
    val output by Repo.output.collectAsStateWithLifecycle()
    // The sound as the engine plays it, without the fine volume step, which the phone's volume already includes.
    fun bandsAt(attenuation: Double) =
        if (!state.enabled) {
            SafeVolume.bands()
        } else {
            val target = Processing.target(state, attenuation, night, output.key)
            val heard = if (target.effectEnabled) target.inputDb - state.volumeTrimDb.coerceAtMost(0.0) else 0.0
            SafeVolume.bands(if (target.effectEnabled) target.filters else emptyList(), heard, target.dynamics)
        }
    val bands = remember(state, attenuation, night, output.key) { bandsAt(attenuation) }
    val flat = remember { SafeVolume.bands() }
    fun soundDbOf(bands: DoubleArray) = if (state.enabled) SafeVolume.soundDb(bands) + SafeVolume.postGainDb(state) else 0.0
    val soundDb = soundDbOf(bands)
    // How loud these headphones get at full volume: per model for wired ones where open data has it (user request).
    val models = remember { HeadphoneData.models(context) }
    val autoVolts = remember { HeadphoneLevels.defaultVolts(HeadphoneData.country(context)) }
    val wired = output.key.startsWith("Wired:") || output.key.startsWith("USB:")
    val volts = if (state.phoneOutputVolts > 0) state.phoneOutputVolts else autoVolts
    val names = listOfNotNull(Profiles.presetIdFor(state, output.key)?.let(Repo::findPreset)?.name, state.current.name, output.label)
    val choice = state.headphoneProfiles[output.key]
    val reference = remember(wired, choice, names, models, volts) { HeadphoneLevels.reference(wired, choice, names, models, volts) }
    val trim = state.headphoneTrims[output.key] ?: 0.0
    val level = SafeVolume.levelDb(reference.fullDba + trim, attenuation, soundDb)
    // The estimate at each volume the graph's half minute was heard at, as Quiet listening's sound follows the volume too.
    // With Eigentone off the readings all carry the volume it last saw, so they go by the level now.
    val levels = remember(state, night, output.key, reference, trim, if (state.enabled) 0.0 else attenuation) { HashMap<Double, Double>() }
    val levelAt = { at: Double ->
        levels.getOrPut(at) { if (state.enabled) SafeVolume.levelDb(reference.fullDba + trim, at, soundDbOf(bandsAt(at))) else level }
    }
    // A child's ears are allowed less (WHO-ITU H.870's mode for children).
    val safeDba = if (reference.source == HeadphoneLevels.Source.KIDS) SafeVolume.KIDS_SAFE_DBA else SafeVolume.SAFE_DBA
    val zone = SafeVolume.zone(level, safeDba)
    val loud = zone == SafeVolume.Zone.LOUD
    val readout = stringResource(R.string.ui_safe_level, level.roundToInt())

    SettingsSection(stringResource(R.string.ui_safe_volume)) {
        var details by rememberInnerFold()
        // The level, and what it means for listening time, with the music's level over the last half minute.
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingLabel(stringResource(R.string.ui_safe_listening_level), Help.safeVolume, Modifier.weight(1f))
                Text(readout, style = Readout, color = if (loud) Palette.Danger else Palette.Text)
            }
            LiveSafeGraph(level, levelAt, safeDba, state.measureLevel, readout) {
            Text(
                when (zone) {
                    SafeVolume.Zone.SAFE -> stringResource(R.string.ui_safe_zone_safe)
                    SafeVolume.Zone.CAREFUL -> stringResource(R.string.ui_safe_zone_careful, weekly(SafeVolume.weeklyHours(level, safeDba)))
                    SafeVolume.Zone.LOUD -> stringResource(R.string.ui_safe_zone_loud, weekly(SafeVolume.weeklyHours(level, safeDba)))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (loud) Palette.Danger else Palette.Text,
                modifier = Modifier.padding(top = 8.dp),
            )
            }
        }
        RowDivider()
        // The one way to show the music on the graph. The analyser no longer turns it on as well, and the graph has no
        // second Turn on of its own (user decision).
        val measure = rememberMeasureSwitch()
        SwitchSetting(
            stringResource(R.string.ui_safe_measure),
            Help.safeMeasure,
            checked = state.measureLevel,
            detail = stringResource(R.string.ui_safe_measure_detail),
        ) { on -> measure(on) }
        RowDivider()
        // How it's worked out stays with the level it explains, folded away so the level and the graph lead the tab
        // (user decision). It folds on the sections' own time and curve, and its rows slide under the edge as it
        // shuts rather than fading first, which left an empty space closing (user report).
        FoldRow(details) { details = !details }
        androidx.compose.animation.AnimatedVisibility(
            visible = details,
            enter = androidx.compose.animation.expandVertically(
                androidx.compose.animation.core.tween(FOLD_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                expandFrom = Alignment.Top,
            ) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(FOLD_MS)),
            exit = androidx.compose.animation.shrinkVertically(
                androidx.compose.animation.core.tween(FOLD_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
            ),
        ) {
        // Three kinds of thing, each outlined as a group as Space's are, so the headphone rows, the sum and the bars
        // don't read as one run of the same rows (user feedback). Groups need no dividers beside them.
        Column {
        RowGroup { HeadphoneRows(state, output.key, wired, reference, models, names, volts, autoVolts, trim) }
        // How it's worked out, as a sum, so the estimate isn't a mystery number.
        RowGroup {
        SettingBlock(stringResource(R.string.ui_safe_sum)) {
            // Where the figure comes from is behind its ⓘ, so the sum stays a sum (tester feedback).
            SumRow(
                stringResource(R.string.ui_safe_full),
                stringResource(R.string.ui_safe_dba, reference.fullDba.roundToInt()),
                tip = Tip(R.string.ui_safe_full_title, 0, sourceText(reference)),
            )
            if (trim != 0.0) SumRow(stringResource(R.string.ui_safe_adjust_row), signedDb(trim, decimals = 0))
            SumRow(
                stringResource(R.string.ui_safe_phone_volume),
                signedDb(-attenuation.coerceAtLeast(0.0), decimals = 0),
                tip = Tip(R.string.ui_safe_phone_volume, 0, volumeSource()),
            )
            SumRow(stringResource(R.string.ui_safe_eigentone), signedDb(soundDb, decimals = 1))
            androidx.compose.material3.HorizontalDivider(color = Palette.Line, modifier = Modifier.padding(vertical = 4.dp))
            SumRow(stringResource(R.string.ui_safe_total), readout, strong = true, danger = loud)
        }
        }
        // Which ranges it comes from: why a treble or vocal boost counts for more than a bass one.
        RowGroup {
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
        }
        SettingBlock {
            Text(stringResource(R.string.ui_safe_estimate), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
        }
        }
    }
}

/** Opens and closes how the level is worked out, with a chevron that turns as the sections' do. */
@Composable
private fun FoldRow(open: Boolean, onClick: () -> Unit) {
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val turn by androidx.compose.animation.core.animateFloatAsState(
        if (open) 180f else 0f,
        androidx.compose.animation.core.tween(FOLD_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "safeFold",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(press, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .insetPress(press)
            .padding(horizontal = (16 - ROW_PRESS_INSET_DP).dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ui_safe_show_details), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
            Text(stringResource(R.string.ui_fold_safe_details), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = Palette.TextDim,
            modifier = Modifier.graphicsLayer { rotationZ = turn },
        )
    }
}

/**
 * The likely level at the ear over the last half minute, drawn as loudness meters draw their history (iZotope Insight,
 * Vienna Loudness Pro): a filled momentary trace (0.4 s), a bold short-term line (3 s) and faint peaks, against the
 * 80 and 85 marks, turning to the warning colour above 85. The dashed line is the estimate for typical music, which
 * the weekly time is worked from. Every trace is the analyser's own reading, moved onto the estimate (see LiveLevel),
 * so nothing here is made up (the True Reading Rule). Each stays at the level it was heard at when the volume changes. It's recorded app-wide, so it carries on behind other tabs.
 */
@Composable
private fun LiveSafeGraph(estimate: Double, estimateAt: (attenuationDb: Double) -> Double, safeDba: Double, measuring: Boolean, readout: String, verdict: @Composable () -> Unit) {
    val loudDba = safeDba + SafeVolume.WARN_ABOVE_DB
    val shown = LocalPageShown.current
    val history = Repo.liveLevel
    var nowMs by remember { androidx.compose.runtime.mutableLongStateOf(android.os.SystemClock.uptimeMillis()) }
    val readings = Repo.liveLevelAt.collectAsStateWithLifecycle()
    // Held at the last one seen while the page is out of view. Each new reading otherwise rebuilt the graph and set its
    // springs going behind another tab, which kept the whole screen drawing (measured on a phone).
    val seenAt = remember { longArrayOf(0L) }
    val readAt = if (shown()) readings.value.also { seenAt[0] = it } else seenAt[0]
    // The analyser reads the level too, but only the switch puts it on this graph (user decision).
    val newest = remember(readAt, measuring) { if (measuring) history.shown.lastOrNull() else null }
    val recent = newest != null && android.os.SystemClock.uptimeMillis() - newest.atMs <= io.github.dragjon.eigentone.data.LiveLevel.WINDOW_MS
    val playing = newest?.rmsDb != null && android.os.SystemClock.uptimeMillis() - newest.atMs <= io.github.dragjon.eigentone.data.LiveLevel.MAX_GAP_MS
    // Scrolls every frame while anything is still on the graph and the page is in view, so the line glides rather than
    // stepping with each reading, and a pause slides away to the left rather than freezing.
    androidx.compose.runtime.LaunchedEffect(recent) {
        while (recent) {
            // Out of view it sleeps until the page is back, as asking for a frame draws one.
            if (!shown()) androidx.compose.runtime.snapshotFlow { shown() }.first { it }
            androidx.compose.runtime.withFrameMillis { }
            nowMs = android.os.SystemClock.uptimeMillis()
            val last = history.shown.lastOrNull() ?: break
            if (nowMs - last.atMs > io.github.dragjon.eigentone.data.LiveLevel.WINDOW_MS) break
        }
    }
    // Worked out once a reading, not once a frame: between readings only where it's drawn changes.
    val heard = remember(readAt, measuring, estimateAt) { if (measuring) history.atEar(estimateAt) else null }
    val bands = heard?.bands.orEmpty()
    val steady by androidx.compose.animation.core.animateFloatAsState(
        estimate.toFloat(), androidx.compose.animation.core.tween(600, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "estimate",
    )
    // A change of sound or headphones moves the whole line, and eases with the dashed one. The volume doesn't move it.
    val fixed = estimateAt(0.0).toFloat()
    val eased by androidx.compose.animation.core.animateFloatAsState(
        fixed, androidx.compose.animation.core.tween(600, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "line",
    )
    // The zones fade in as the graph first shows.
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(700)) }
    val lit = Palette.Lit
    val danger = Palette.Danger
    // The dot's own colour a shade towards the page, lighter on a light theme and darker on a dark one: white on
    // dark and the text colour on light read as stark rings round it, and the dot's exact colour merged the two into
    // one mark (user reports). The hue stays, as mixing in the page's colour turned it a dull tan.
    val ringColour = remember(lit, Palette.dark) { shadeTowardsPage(lit, Palette.dark) }
    val loudRing = remember(danger, Palette.dark) { shadeTowardsPage(danger, Palette.dark) }
    val dim = Palette.TextDim
    val line = Palette.Line
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Palette.TextDim, fontSize = TextUnit(10f, TextUnitType.Sp), fontFamily = ReadoutFamily)
    fun ear(db: Float) = (db + eased - fixed).toDouble()
    val nowPoint = if (playing) bands.lastOrNull()?.lastOrNull() else null
    val shortNow = nowPoint?.let { ear(it.middleDb) }
    // The scale follows the music, about 20 dB round what's on the graph and the dashed estimate, so its spread can be
    // seen (user decision). The marks at 80 and 85 slide in and out of view with it. It glides on a soft spring, so
    // it moves as the music does rather than snapping with every reading.
    val span = io.github.dragjon.eigentone.data.LiveLevel.WINDOW_MS.toFloat()
    var lowest = steady.toDouble()
    var highest = steady.toDouble()
    for (stretch in bands) for (b in stretch) {
        if (nowMs - b.atMs > span) continue
        lowest = minOf(lowest, ear(b.lowDb))
        highest = maxOf(highest, ear(b.highDb))
    }
    val range = maxOf(GRAPH_MIN_SPAN_DB, highest - lowest + GRAPH_MARGIN_DB)
    val middle = (lowest + highest) / 2
    val soft = androidx.compose.animation.core.spring<Float>(stiffness = androidx.compose.animation.core.Spring.StiffnessVeryLow)
    val fromDb by androidx.compose.animation.core.animateFloatAsState((middle - range / 2).toFloat(), soft, label = "graphFrom")
    val toDb by androidx.compose.animation.core.animateFloatAsState((middle + range / 2).toFloat(), soft, label = "graphTo")
    // The dot glides between readings rather than stepping with each quarter second's figure (user report), and the
    // line's end goes with it.
    val dotDb by androidx.compose.animation.core.animateFloatAsState(
        (shortNow ?: steady.toDouble()).toFloat(),
        androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessLow),
        label = "dot",
    )
    // The ring opens as the sound right now rises well above the line, so it beats with the music's real hits: the
    // newest reading, not a figure made up for show (user suggestion). Quick to open and slower to close, as peak
    // meters move. Springs, as they carry their speed into the next reading, ten times a second, where a timed
    // animation set off from still each time.
    val newestDb = heard?.newestDb
    val lift = if (playing && newestDb != null && shortNow != null) {
        io.github.dragjon.eigentone.data.LiveLevel.ringShare(ear(newestDb.toFloat()) - shortNow)
    } else {
        0f
    }
    val ring = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(lift) {
        ring.animateTo(lift, androidx.compose.animation.core.spring(stiffness = if (lift > ring.value) androidx.compose.animation.core.Spring.StiffnessMedium else androidx.compose.animation.core.Spring.StiffnessVeryLow))
    }
    val description = if (shortNow != null) stringResource(R.string.ui_safe_graph_live, readout, shortNow.roundToInt()) else readout
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .height(GRAPH_HEIGHT_DP.dp)
            // The line starts just off the left edge, so it slides out rather than being cut.
            .clipToBounds()
            .semantics { contentDescription = description },
    ) {
        val labels = 24.dp.toPx()
        val w = size.width - labels
        val h = size.height
        fun y(db: Double) = ((1 - ((db - fromDb) / (toDb - fromDb)).coerceIn(0.0, 1.0)) * h).toFloat()
        val loudY = y(loudDba)
        val safeY = y(safeDba)
        val a = appear.value
        // Loud: the warning colour, strongest at the top. Careful: a quiet neutral band, as lit means on.
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(danger.copy(alpha = 0.22f * a), danger.copy(alpha = 0.06f * a)), 0f, loudY),
            Offset.Zero, Size(w, loudY),
        )
        drawRect(dim.copy(alpha = 0.08f * a), Offset(0f, loudY), Size(w, safeY - loudY))
        // A line every 5 dB, or every 10 on a wider scale, with 80 and 85 marked; each fades as it nears an edge, so
        // lines slide in and out as the scale moves rather than popping.
        val every = if (toDb - fromDb > 30f) 10 else 5
        val edge = 10.dp.toPx()
        var db = (kotlin.math.ceil(fromDb / every) * every).toInt()
        while (db <= toDb) {
            val at = y(db.toDouble())
            val fade = (minOf(at, h - at) / edge).coerceIn(0f, 1f) * a
            val mark = db.toDouble() == safeDba || db.toDouble() == loudDba
            drawLine(if (mark) dim.copy(alpha = 0.55f * fade) else line.copy(alpha = fade), Offset(0f, at), Offset(w, at), strokeWidth = 1.dp.toPx())
            val text = measurer.measure(db.toString(), labelStyle)
            drawText(text, topLeft = Offset(w + 5.dp.toPx(), at - text.size.height / 2f), alpha = fade)
            db += every
        }
        // 80 and 85 between the 5s on a 10 dB scale still get their lines, as they're what the zones are about.
        if (every == 10) for (mark in listOf(loudDba)) {
            val at = y(mark)
            if (at <= 0f || at >= h) continue
            val fade = (minOf(at, h - at) / edge).coerceIn(0f, 1f) * a
            drawLine(dim.copy(alpha = 0.55f * fade), Offset(0f, at), Offset(w, at), strokeWidth = 1.dp.toPx())
            val text = measurer.measure(mark.roundToInt().toString(), labelStyle)
            drawText(text, topLeft = Offset(w + 5.dp.toPx(), at - text.size.height / 2f), alpha = fade)
        }
        // Typical music, dashed: the level the weekly time is worked from.
        val ey = y(steady.toDouble())
        drawLine(
            dim.copy(alpha = 0.9f), Offset(0f, ey), Offset(w, ey), strokeWidth = 1.5.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
        )
        if (bands.isEmpty()) return@Canvas
        // Lit below 85 and the warning colour above, split exactly at the line, as a meter's trace turns red past
        // its target.
        val split = (loudY / h).coerceIn(0f, 1f)
        fun zoned(top: Float, bottom: Float) = androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to danger.copy(alpha = top), split to danger.copy(alpha = top), split to lit.copy(alpha = top), 1f to lit.copy(alpha = bottom),
        )
        val stroke = { width: Float -> androidx.compose.ui.graphics.drawscope.Stroke(width, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round) }
        // A Catmull-Rom spline through every point, so the curve bends evenly with no corners where pieces meet,
        // which the quadratic pieces through midpoints left.
        fun androidx.compose.ui.graphics.Path.through(points: List<Offset>, start: Boolean) {
            if (start) moveTo(points[0].x, points[0].y) else lineTo(points[0].x, points[0].y)
            for (i in 0 until points.size - 1) {
                val p0 = points[maxOf(0, i - 1)]
                val p1 = points[i]
                val p2 = points[i + 1]
                val p3 = points[minOf(points.size - 1, i + 2)]
                cubicTo(
                    p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6,
                    p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6,
                    p2.x, p2.y,
                )
            }
        }
        // The line ends short of the scale's numbers, by as much as the ring can grow, so the ring never runs over them.
        val plotW = w - (RING_MIN_DP + RING_GROWS_DP + 2f).dp.toPx()
        fun x(atMs: Long) = plotW * (1f - (nowMs - atMs) / span)
        // A fan chart, as statistics draws a spread over time: nearly all of the level (10 to 90%) lightest, the
        // middle half (25 to 75%) deeper, and the middle as the line, each over the 3 seconds before it (user
        // suggestion). The bands sit round the line, so nothing hides behind anything.
        for (stretch in bands) {
            val seen = stretch.filter { x(it.atMs) >= -w * BAND_STEP_FRACTION }
            if (seen.size < 2) continue
            fun at(b: io.github.dragjon.eigentone.data.LiveLevel.Band, db: Float) = Offset(x(b.atMs), y(ear(db)))
            fun area(top: (io.github.dragjon.eigentone.data.LiveLevel.Band) -> Float, bottom: (io.github.dragjon.eigentone.data.LiveLevel.Band) -> Float) =
                androidx.compose.ui.graphics.Path().apply {
                    through(seen.map { at(it, top(it)) }, start = true)
                    through(seen.reversed().map { at(it, bottom(it)) }, start = false)
                    close()
                }
            // One band, quiet to loud, fading out from the line to its edges, as the level is most often near the
            // middle and less often out at the quiet and loud ends (user suggestion). Thin layers, each reaching a
            // little further, build up the colour near the line. A second, darker band for the middle half was
            // jargon to name and crowded the graph (user feedback).
            for (layer in 1..FAN_LAYERS) {
                val reach = layer.toFloat() / FAN_LAYERS
                drawPath(
                    area({ it.middleDb + (it.highDb - it.middleDb) * reach }, { it.middleDb - (it.middleDb - it.lowDb) * reach }),
                    zoned(FAN_LAYER_ALPHA, FAN_LAYER_ALPHA),
                )
            }
            val line = seen.map { at(it, it.middleDb) }.toMutableList()
            if (stretch === bands.last() && nowPoint != null) line[line.size - 1] = Offset(line.last().x, y(dotDb.toDouble()))
            val middle = androidx.compose.ui.graphics.Path().apply { through(line, start = true) }
            drawPath(middle, zoned(1f, 1f), style = stroke(2.5.dp.toPx()))
        }
        // Now, at the end of the line: a solid dot ringed in the panel's colour, as a map marks where you are, so it
        // stands clear of the band behind it. A blue glow round it merged into the band (user feedback).
        nowPoint?.let { p ->
            val c = Offset(x(p.atMs), y(dotDb.toDouble()))
            val colour = if (dotDb >= loudDba) danger else lit
            // A ring, not a filled glow, so it doesn't merge into the band (user decision), with no outline round the
            // dot itself. Faint at rest and clearer as it opens. It never fades right out, as a mark that comes and goes
            // draws the eye more than one that's always there.
            val open = ring.value.coerceIn(0f, 1f)
            drawCircle(
                if (dotDb >= loudDba) loudRing else ringColour,
                (RING_MIN_DP + open * RING_GROWS_DP).dp.toPx(), c,
                alpha = RING_REST_ALPHA + (1f - RING_REST_ALPHA) * open,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),
            )
            drawCircle(colour, 4.5.dp.toPx(), c)
        }
    }
    GraphKey()
    // What the level means first, then how to read the graph.
    verdict()
    val note = when {
        !measuring -> R.string.ui_safe_graph_off
        !playing -> R.string.ui_safe_graph_quiet
        else -> null
    }
    if (note != null) {
        Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

/** Turns Safe volume's level meter on or off, asking for the permission Android puts the measurement behind. */
@Composable
private fun rememberMeasureSwitch(): (Boolean) -> Unit {
    val ask = rememberMicRequest { granted -> if (granted) Repo.update { it.copy(measureLevel = true) } }
    return { on -> if (on) ask() else Repo.update { it.copy(measureLevel = false) } }
}

/** What each trace is, drawn as it is in the graph. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GraphKey() {
    val lit = Palette.Lit
    val dim = Palette.TextDim
    @Composable
    fun Key(label: Int, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(width = 16.dp, height = 10.dp), onDraw = draw)
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextDim,
                modifier = Modifier.padding(start = 5.dp),
            )
        }
    }
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        Key(R.string.ui_safe_key_middle) { drawLine(lit, Offset(0f, center.y), Offset(size.width, center.y), 2.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round) }
        Key(R.string.ui_safe_key_range) {
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(lit.copy(alpha = 0.05f), lit.copy(alpha = 0.4f), lit.copy(alpha = 0.05f))))
        }
        Key(R.string.ui_safe_key_typical) {
            drawLine(
                dim, Offset(0f, center.y), Offset(size.width, center.y), 1.5.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
        }
    }
}

@Composable
private fun SumRow(label: String, value: String, strong: Boolean = false, danger: Boolean = false, tip: Tip? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        // The label and its ⓘ take all the room the figure leaves, so every figure ends at the same edge. Split
        // between the label and a spacer, a short label left its unused half behind, ending those rows early (user
        // feedback).
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = if (strong) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = if (strong) Palette.Text else Palette.TextDim,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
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
            }
        }
        Text(value, style = Readout, color = if (danger) Palette.Danger else if (strong) Palette.Text else Palette.TextDim)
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

private const val GRAPH_HEIGHT_DP = 150

/** How far off the left edge the bands start, as a share of the width, so they slide out rather than being cut. */
private const val BAND_STEP_FRACTION = 0.02f
/** The fan's layers, and how much each adds, so it's about 0.4 strong at the line and faint at its edges. */
private const val FAN_LAYERS = 7
private const val FAN_LAYER_ALPHA = 0.06f

/** How far the ring's lightness moves from the dot's towards the page, and how much of its strength of colour it keeps. */
private const val RING_TOWARDS_PAGE = 0.16f
private const val RING_STRENGTH = 0.85f

/**
 * The same hue, lighter on a light page or darker on a dark one, and a little less vivid, so it backs up the dot rather
 * than competing with it (user report). Worked out in Oklab, where equal steps look equal. Moving only HSL's lightness
 * made the ring up to twice as vivid as the dot, most of all blue and purple on a dark page, and pushed amber to orange.
 */
internal fun shadeTowardsPage(colour: Color, dark: Boolean): Color {
    val lab = colour.convert(androidx.compose.ui.graphics.colorspace.ColorSpaces.Oklab)
    return Color(
        (lab.red + if (dark) -RING_TOWARDS_PAGE else RING_TOWARDS_PAGE).coerceIn(0f, 1f),
        lab.green * RING_STRENGTH, lab.blue * RING_STRENGTH, 1f,
        androidx.compose.ui.graphics.colorspace.ColorSpaces.Oklab,
    ).convert(androidx.compose.ui.graphics.colorspace.ColorSpaces.Srgb)
}

/** The ring at rest, how much it grows at its largest, and how strong it is at rest. */
private const val RING_MIN_DP = 8f
private const val RING_GROWS_DP = 14f
private const val RING_REST_ALPHA = 0.5f

/** The narrowest the scale gets, and the room kept above and below what's drawn. */
private const val GRAPH_MIN_SPAN_DB = 20.0
private const val GRAPH_MARGIN_DB = 6.0
private const val BARS_HEIGHT_DP = 140
private const val BAR_FILL = 0.6f
private const val HARMFUL_TINT = 0.16f
private const val HARMFUL_EDGE = 0.55f
private const val HARMFUL_INSET_DP = 6
/** Room under the bars for the frequencies, below the shaded range's bottom edge. */
private const val FREQ_LABEL_SPACE_DP = 26

/** Where the phone's volume comes from: the finer step through shell access, or Android's whole steps. */
@Composable
private fun volumeSource(): String {
    val context = androidx.compose.ui.platform.LocalContext.current
    val audio = remember { context.getSystemService(android.media.AudioManager::class.java) }
    val reading by io.github.dragjon.eigentone.engine.MonoSwitch.volume.collectAsStateWithLifecycle()
    val index = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
    val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
    val fresh = reading?.takeIf { it.index == index && it.max == max }
    val step = if (fresh?.fine != null) {
        stringResource(R.string.ui_safe_volume_fine, String.format(java.util.Locale.getDefault(), "%.1f", fresh.position), max)
    } else {
        stringResource(R.string.ui_safe_volume_coarse, index, max)
    }
    return if (fresh?.absolute == true) step + "\n\n" + stringResource(R.string.ui_safe_volume_absolute) else step
}
