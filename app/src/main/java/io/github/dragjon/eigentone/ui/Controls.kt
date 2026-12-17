package io.github.dragjon.eigentone.ui

import androidx.compose.ui.layout.positionInRoot

import androidx.compose.ui.layout.onGloballyPositioned

import kotlinx.coroutines.flow.first

import androidx.compose.ui.layout.onSizeChanged

import kotlin.math.pow

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.relocation.bringIntoViewRequester
import io.github.dragjon.eigentone.R
import androidx.compose.ui.res.stringResource
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val DOUBLE_TAP_MS = 300L
private const val MUSIC_CHECK_MS = 1000L
private const val TRACK_TICKS = 20

/**
 * A heading above a group of settings on one surface. With a [summary], the group folds away under its
 * heading, and the summary says what's on while it's closed, so nothing changed is ever hidden from view.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SettingsSection(
    title: String?,
    trailing: @Composable (() -> Unit)? = null,
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val folds = summary != null && title != null
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val shown = !folds || open
    // The chevron turns rather than swapping, so it's plain which way the section is going.
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(FOLD_MS, easing = FastOutSlowInEasing), label = "chevron")
    // Asked for from elsewhere, such as a row in the strip's drawer: it opens and scrolls into view.
    val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    // Every tab stays built, so only a section on the page in view answers, not one of the same name elsewhere.
    val pageShown = LocalPageShown.current
    // The section's size, and how much of the page's top lies under the floating strip, so a section brought into
    // view stops with its heading just below the strip rather than under it.
    var sectionWidth by remember { mutableStateOf(0f) }
    // The heading's height, and the panel's full height, which it has from the first frame of unfolding even
    // while it's still shown only in part.
    var headingHeight by remember { mutableStateOf(0f) }
    var panelHeight by remember { mutableStateOf(0f) }
    val topCover = with(androidx.compose.ui.platform.LocalDensity.current) { LocalTopCover.current.toPx() }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    fun wholeSection() = androidx.compose.ui.geometry.Rect(0f, -topCover, sectionWidth, headingHeight + panelHeight)
    val followScope = rememberCoroutineScope()
    var following by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // Where the section is, for working out how far the page has to move to show all of it.
    val sectionPlace = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val page = LocalPageScroll.current
    /**
     * Opening, the page scrolls once, alongside the unfolding, to where the whole section will be in view, so the
     * heading moves up to make room rather than the new rows unfolding off the bottom of the screen (user decision).
     * One scroll to the end place, rather than chasing the growing panel, which scrolled twice.
     */
    fun followOpening() {
        following?.cancel()
        following = followScope.launch {
            // Waits for the panel to be built and measured at its full height, which it is from the first frame
            // of unfolding, then scrolls once to where the whole section will show.
            panelHeight = 0f
            kotlinx.coroutines.withTimeoutOrNull(FOLD_MS.toLong()) {
                androidx.compose.runtime.snapshotFlow { panelHeight }.first { it > 0f }
            }
            val place = sectionPlace[0]
            if (page == null || place == null || !place.isAttached) {
                requester.bringIntoView(wholeSection())
                return@launch
            }
            // The page's own scroll, moved on the same curve and time as the unfolding, so the heading rises as the
            // panel grows. Up to just below the strip each time: scrolling only as far as the panel needed left a
            // short section low, with empty page above it (tester feedback).
            val view = page.viewport()
            val top = place.positionInRoot().y - view.top
            val wanted = top - topCover + FOCUS_TUCK_DP * density
            if (wanted <= 0f) return@launch
            val from = page.state.value
            val start = android.os.SystemClock.uptimeMillis()
            while (true) {
                val t = ((android.os.SystemClock.uptimeMillis() - start).toFloat() / FOLD_MS).coerceIn(0f, 1f)
                // The page can only go as far as its content has grown so far; it catches up as the panel opens.
                page.state.scrollTo((from + wanted * FastOutSlowInEasing.transform(t)).toInt())
                if (t >= 1f && page.state.value >= (from + wanted).toInt() - 1) break
                if (android.os.SystemClock.uptimeMillis() - start > FOLD_MS * 3) break
                androidx.compose.runtime.withFrameNanos { }
            }
        }
    }
    LaunchedEffect(title) {
        if (title == null) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { pageShown() && SectionFocus.request == title }.collect { wanted ->
            if (!wanted) return@collect
            open = true
            // Waits for the tab to slide in and the section to unfold, then scrolls its heading to just below the strip.
            // Bringing it into view only scrolled as little as would show it, which left a section further down the
            // page low on the screen with empty page above it (tester feedback).
            delay(FOLD_MS + 120L)
            val place = sectionPlace[0]
            if (page != null && place != null && place.isAttached) {
                val view = page.viewport()
                val by = place.positionInRoot().y - view.top - topCover + FOCUS_TUCK_DP * density
                page.state.animateScrollTo((page.state.value + by).toInt().coerceIn(0, page.state.maxValue))
            } else {
                requester.bringIntoView(wholeSection())
            }
            SectionFocus.request = null
        }
    }
    // Pressing a folding heading lights a soft circle behind its chevron, as an icon button answers a tap.
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val held by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 60 else 220), label = "foldPress")
    // Every tap flashes the circle, even one too quick for the press to show.
    val flash = remember { androidx.compose.animation.core.Animatable(0f) }
    val flashScope = rememberCoroutineScope()
    val glow = maxOf(held, flash.value)
    Column(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .onSizeChanged { sectionWidth = it.width.toFloat() }
            .onGloballyPositioned { sectionPlace[0] = it },
    ) {
        if (title != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headingHeight = it.height.toFloat() }
                    // A folding heading is a big, easy target: the legend, its summary and the space around them.
                    .heightIn(min = if (folds) 64.dp else 40.dp)
                    .then(
                        if (folds) {
                            // No flash across the whole heading (user decision), which drew a second rounded box
                            // over the panel's own: a circle flashes behind the chevron instead, and no haptic, which
                            // the app keeps for values passing their default and for switches (user decision).
                            Modifier.clickable(
                                interactionSource = press,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = stringResource(if (open) R.string.ui_fold_close else R.string.ui_fold_open),
                            ) {
                                flashScope.launch {
                                    flash.snapTo(1f)
                                    flash.animateTo(0f, tween(320))
                                }
                                open = !open
                                if (open) followOpening() else following?.cancel()
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title.uppercase(), style = PanelLegend, color = Palette.TextDim)
                    // Folds away under the heading as the section opens, and back out as it closes, so the
                    // heading glides into place rather than jumping.
                    AnimatedVisibility(
                        visible = folds && !open,
                        enter = expandVertically(tween(FOLD_MS, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                            fadeIn(tween(FOLD_MS)),
                        exit = shrinkVertically(tween(FOLD_MS, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
                            fadeOut(tween(FOLD_MS / 2)),
                    ) {
                        Text(
                            summary.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (summary == stringResource(R.string.ui_all_off)) Palette.TextDim else Palette.Lit,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                trailing?.invoke()
                if (folds) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Palette.TextDim,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .drawBehind {
                                if (glow > 0f) drawCircle(Palette.Text.copy(alpha = 0.12f * glow), radius = size.minDimension * 0.9f)
                            }
                            .graphicsLayer { rotationZ = turn },
                    )
                }
            }
        }
        // Opens downwards and closes back up the same way.
        AnimatedVisibility(
            visible = shown,
            enter = expandVertically(tween(FOLD_MS, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) + fadeIn(tween(FOLD_MS)),
            exit = shrinkVertically(tween(FOLD_MS, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) + fadeOut(tween(FOLD_MS / 2)),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { panelHeight = it.height.toFloat() }
                    .clip(PanelShape)
                    .background(Palette.Surface)
                    // Rows appearing or going inside a panel, such as a setting that only shows when it applies,
                    // grow and shrink it smoothly.
                    .animateContentSize(tween(FOLD_MS, easing = FastOutSlowInEasing)),
                content = content,
            )
        }
    }
}

/** How long a section takes to fold open or closed. */
internal const val FOLD_MS = 260

/** How much of the top of a page lies under something floating over it, such as the status strip. */
val LocalTopCover = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** How much of the bottom of a page lies under the tabs, which the page now runs beneath. */
val LocalBottomCover = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** How much a slider's value grows while its handle is held, and how quickly it grows and settles back. */
private const val READOUT_HELD_SCALE = 1.18f
private const val READOUT_GROW_MS = 120
private const val READOUT_SHRINK_MS = 260
/**
 * How far a section brought into view tucks up into the room kept below the strip. Its heading is tall, with the
 * legend centred, so this keeps the space above the legend about the same as below the strip elsewhere.
 */
private const val FOCUS_TUCK_DP = 8

/** The scroll of the page a section is on, and where that page shows on screen. */
class PageScroll(val state: androidx.compose.foundation.ScrollState, val viewport: () -> androidx.compose.ui.geometry.Rect)

val LocalPageScroll = androidx.compose.runtime.compositionLocalOf<PageScroll?> { null }

/** A section another part of the app wants shown, by its title. The section clears it once it has opened. */
object SectionFocus {
    var request by mutableStateOf<String?>(null)
}

/**
 * Whether the page this is on is the tab in view. Pages out of view stay built but shouldn't act. It's asked
 * rather than handed over as a value, so a tab switch only reaches the few places that ask, at the moment they
 * ask, instead of rebuilding the page.
 */
val LocalPageShown = androidx.compose.runtime.staticCompositionLocalOf<() -> Boolean> { { true } }

/** Joins what's on into one short line for a folded section, or says that nothing is. */
@Composable
fun foldSummary(parts: List<String>): String = parts.joinToString(" · ").ifEmpty { stringResource(R.string.ui_all_off) }

@Composable
fun RowDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Palette.Line)
}

/** Past this many characters a tip opens as a dialog that scrolls, since a tooltip would run off the screen. */
private const val LONG_TIP_CHARS = 300

/**
 * Shows [tip] beside what [anchor] draws: a tooltip for a short explanation, a dialog for a long one.
 * [anchor] gets the function that opens it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TipHost(tip: Tip, anchor: @Composable (open: () -> Unit) -> Unit) {
    val body = tip.text ?: stringResource(tip.body)
    if (body.length > LONG_TIP_CHARS) {
        var open by remember { mutableStateOf(false) }
        anchor { open = true }
        if (open) {
            MotionDialog(
                onDismissRequest = { open = false },
                containerColor = Palette.Tooltip,
                titleContentColor = Palette.Text,
                textContentColor = Palette.Text,
                title = { Text(stringResource(tip.title), style = MaterialTheme.typography.titleMedium) },
                text = {
                    Text(body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.verticalScroll(rememberScrollState()))
                },
                confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.ui_done)) } },
            )
        }
        return
    }
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        tooltip = {
            RichTooltip(
                title = { Text(stringResource(tip.title), style = MaterialTheme.typography.titleSmall) },
                colors = TooltipDefaults.richTooltipColors(
                    containerColor = Palette.Tooltip,
                    contentColor = Palette.Text,
                    titleContentColor = Palette.Text,
                ),
            ) { Text(body, style = MaterialTheme.typography.bodyMedium) }
        },
        state = state,
        enableUserInput = false,
    ) { anchor { scope.launch { state.show() } } }
}

/** Opens an explanation next to the setting. Tapping anywhere else closes it. */
@Composable
fun InfoButton(tip: Tip) {
    TipHost(tip) { open ->
        IconButton(onClick = open) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = stringResource(R.string.ui_about_setting, stringResource(tip.title)),
                tint = Palette.TextDim,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Something too small or too plain for an info button beside it, such as a meter, which explains itself
 * when tapped instead. The touch area is [modifier]'s, so it can be wider than what it draws.
 */
@Composable
fun TipOnTap(tip: Tip, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val about = stringResource(R.string.ui_about_setting, stringResource(tip.title))
    TipHost(tip) { open ->
        androidx.compose.foundation.layout.Box(
            modifier.clickable(onClickLabel = about, role = Role.Button, onClick = open),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** Label, info button and an optional current value. Shared by every setting. */
@Composable
internal fun SettingLabel(title: String, tip: Tip?, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    // As tall as its ⓘ whether or not it has one, so a title without one doesn't sit closer to what follows.
    Row(modifier.heightIn(min = LABEL_HEIGHT_DP.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = color,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (tip != null) InfoButton(tip)
    }
}

@Composable
fun SwitchSetting(title: String, tip: Tip, checked: Boolean, detail: String? = null, onChange: (Boolean) -> Unit) {
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, interactionSource = press, indication = null, role = Role.Switch, onValueChange = onChange)
            .insetPress(press)
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SettingLabel(title, tip)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        // The whole row toggles and announces itself, so the switch only draws the state.
        Switch(checked = checked, onCheckedChange = null, colors = switchColors(), modifier = Modifier.padding(start = 12.dp))
    }
}

/**
 * A row that opens something or runs an action. [opens] draws the chevron, so a row that acts at once,
 * such as copying or deleting, doesn't look like it leads somewhere. [danger] is for removing things.
 */
@Composable
fun ActionRow(
    title: String,
    tip: Tip,
    detail: String? = null,
    enabled: Boolean = true,
    opens: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, interactionSource = press, indication = null, role = Role.Button, onClick = onClick)
            .insetPress(press)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            // A row that can't be used now looks it, rather than only ignoring taps.
            val color = when {
                !enabled -> Palette.TextDim.copy(alpha = 0.6f)
                danger -> Palette.Danger
                else -> Palette.Text
            }
            SettingLabel(title, tip, color = color)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        if (opens) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (enabled) Palette.TextDim else Palette.TextDim.copy(alpha = 0.4f),
            )
        }
    }
}

/** Opens more settings inside a section. Looks and works like a folding section's header, at row size. */
@Composable
fun DisclosureRow(label: String, open: Boolean, onToggle: () -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(FOLD_MS, easing = FastOutSlowInEasing), label = "disclosure")
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(if (open) R.string.ui_fold_close else R.string.ui_fold_open),
            ) { onToggle() }
            .insetPress(press)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Plain text with a chevron, like every other row; amber stays for what's lit or active.
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Text, modifier = Modifier.weight(1f))
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = Palette.TextDim,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .graphicsLayer { rotationZ = turn },
        )
    }
}

/** Reads a value out. Lit means it differs from the default, so changes are easy to spot. */
@Composable
fun SliderSetting(
    title: String,
    tip: Tip,
    readout: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    origin: Float = range.start,
    detail: String? = null,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit = {},
    /** Where a double tap returns it, such as the value saved in the preset. */
    resetTo: Float = default,
    /** A quiet button at the end of the detail line, for a shortcut that sets this value, such as from the volume now. */
    action: String? = null,
    actionEnabled: Boolean = true,
    onAction: () -> Unit = {},
) {
    val changed = abs(value - default) > (range.endInclusive - range.start) * 0.005f
    // While the handle's held, the number grows a little, as Poweramp's do, so the value being set stands out
    // (tester feedback). Kept small, and read only while drawing, so dragging doesn't rebuild the row.
    var held by remember { mutableStateOf(false) }
    val grow = animateFloatAsState(
        if (held) READOUT_HELD_SCALE else 1f,
        tween(if (held) READOUT_GROW_MS else READOUT_SHRINK_MS, easing = FastOutSlowInEasing),
        label = "readout",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SettingLabel(title, tip, Modifier.weight(1f))
            Text(
                readout,
                style = Readout,
                color = if (changed) Palette.Lit else Palette.TextDim,
                modifier = Modifier
                    .padding(start = 8.dp)
                    // Grows from its right edge, where it lines up with the other values, so it doesn't shift sideways.
                    .graphicsLayer {
                        scaleX = grow.value
                        scaleY = grow.value
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                    },
            )
        }
        ValueTrack(
            label = title,
            readout = readout,
            value = value,
            range = range,
            origin = origin,
            default = default,
            onChange = onChange,
            onFinished = onFinished,
            resetTo = resetTo,
            onHeld = { held = it },
        )
        if (action != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(detail.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, modifier = Modifier.weight(1f))
                TextButton(onClick = onAction, enabled = actionEnabled) { Text(action) }
            }
        } else if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
    }
}

/**
 * Replaces Material's Slider, which jumps to wherever it's touched and fills from the left only.
 *
 * - Only a sideways drag changes the value, so a vertical scroll that starts here can't alter a
 *   setting, and a stray tap does nothing.
 * - The value moves relative to the finger rather than jumping to it.
 * - It fills from [origin], so a centred control at 0 dB looks untouched.
 * - A double tap returns to [resetTo], which is [default] unless given.
 *
 * It stays a real slider for screen readers through its progress semantics.
 */
@Composable
fun ValueTrack(
    label: String,
    readout: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    origin: Float,
    default: Float,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    resetTo: Float = default,
    /** Draws the whole track in these colours, left to right, instead of filled and unfilled, as for a hue. */
    trackColours: List<androidx.compose.ui.graphics.Color>? = null,
    /** Told when the handle is taken hold of and let go, such as to grow the value shown beside it. */
    onHeld: (Boolean) -> Unit = {},
) {
    val current by rememberUpdatedState(value)
    val heldNow by rememberUpdatedState(onHeld)
    val change by rememberUpdatedState(onChange)
    val finished by rememberUpdatedState(onFinished)
    val resetValue by rememberUpdatedState(resetTo)
    val span = range.endInclusive - range.start
    val clamped = value.coerceIn(range)
    val view = LocalView.current
    val defaultNow by rememberUpdatedState(default)
    // Material's own colour for the unfilled track, a touch deeper so it still shows on a light panel.
    val unfilled = Palette.Track2
    // Whether the handle's held, which fills its ring.
    var holding by remember { mutableStateOf(false) }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = readout
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, range)
                setProgress { target ->
                    change(target.coerceIn(range))
                    finished()
                    true
                }
            }
            .pointerInput(span) {
                var lastTapAt = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Only a drag that starts on the handle moves it, so a finger landing elsewhere on the track
                    // and sliding can't change the setting by accident (tester feedback). The reach is a
                    // finger's width either side of the narrow handle.
                    val handleX = TRACK_HANDLE_DP.dp.toPx() / 2 +
                        (current.coerceIn(range) - range.start) / span * (size.width - TRACK_HANDLE_DP.dp.toPx())
                    val onHandle = kotlin.math.abs(down.position.x - handleX) <= HANDLE_GRAB_DP.dp.toPx()
                    val drag = if (onHandle) {
                        awaitHorizontalTouchSlopOrCancellation(down.id) { event, _ -> event.consume() }
                    } else {
                        // Off the handle, only a tap counts, which a double tap uses to reset.
                        waitForUpOrCancellation()
                        null
                    }
                    if (drag == null) {
                        // Released without dragging sideways, or a vertical scroll took over.
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        val isTap = up != null && !up.pressed && !up.isConsumed
                        if (isTap) {
                            val now = up!!.uptimeMillis
                            if (now - lastTapAt < DOUBLE_TAP_MS) {
                                Haptics.tick(view)
                                change(resetValue)
                                finished()
                                lastTapAt = 0L
                            } else {
                                lastTapAt = now
                            }
                        }
                        return@awaitEachGesture
                    }
                    // The handle travels the width less its own, so the value keeps pace with the finger.
                    val width = (size.width - TRACK_HANDLE_DP.dp.toPx()).coerceAtLeast(1f)
                    var running = current
                    holding = true
                    heldNow(true)
                    try {
                    horizontalDrag(drag.id) { event ->
                        val moved = event.positionChange().x
                        val before = running
                        running = (running + moved / width * span).coerceIn(range)
                        // A tick passing the default, and a firmer one reaching either end, felt without looking.
                        Haptics.crossing(view, before, running, defaultNow, range)
                        change(running)
                        event.consume()
                    }
                    } finally {
                        // Even when the drag is cut short, so the value always settles back, and what it was dragged
                        // to is kept. Skipped on a cut-short drag, a colour slider's preview stayed on the whole app,
                        // never kept or cleared.
                        holding = false
                        heldNow(false)
                        finished()
                    }
                }
            },
    ) {
        // As quiet as the graph (user decision): a thin track lit from the origin, and a hollow ring for a handle,
        // as the parametric EQ's nodes are, filled while it's held.
        val handleWidth = TRACK_HANDLE_DP.dp.toPx()
        val knob = handleWidth / 2
        val ring = KNOB_RING_DP.dp.toPx()
        fun drawKnob(colour: androidx.compose.ui.graphics.Color, x: Float) {
            if (holding) {
                drawCircle(colour, knob, Offset(x, size.height / 2))
            } else {
                drawCircle(Palette.Surface, knob, Offset(x, size.height / 2))
                drawCircle(colour, knob - ring / 2, Offset(x, size.height / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(ring))
            }
        }
        val trackHeight = TRACK_HEIGHT_DP.dp.toPx()
        val gap = TRACK_GAP_DP.dp.toPx()
        val usable = size.width - handleWidth
        val xOf = { v: Float -> handleWidth / 2 + (v - range.start) / span * usable }
        val centre = size.height / 2
        val top = centre - trackHeight / 2
        val outer = CornerRadius(trackHeight / 2)
        val inner = CornerRadius(2.dp.toPx())
        // Filled from the start, as every Material slider is (user decision); the default is marked with a dot.
        val from = 0f
        val to = xOf(clamped)

        // A piece of track between two points, fully rounded at the track's own ends and nearly square beside
        // the handle, as Material draws it.
        fun piece(start: Float, end: Float, colour: androidx.compose.ui.graphics.Color, roundStart: Boolean, roundEnd: Boolean) {
            if (end - start <= 0f) return
            val path = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = start, top = top, right = end, bottom = top + trackHeight,
                        topLeftCornerRadius = if (roundStart) outer else inner,
                        bottomLeftCornerRadius = if (roundStart) outer else inner,
                        topRightCornerRadius = if (roundEnd) outer else inner,
                        bottomRightCornerRadius = if (roundEnd) outer else inner,
                    ),
                )
            }
            drawPath(path, colour)
        }

        val low = minOf(from, to)
        val high = maxOf(from, to)
        val beforeHandle = to - handleWidth / 2 - gap
        val afterHandle = to + handleWidth / 2 + gap
        if (trackColours != null) {
            // One continuous band of colour, with the handle in the page colour's ring so it reads on any hue.
            drawRoundRect(
                androidx.compose.ui.graphics.Brush.horizontalGradient(trackColours, startX = handleWidth / 2, endX = size.width - handleWidth / 2),
                topLeft = Offset(0f, top),
                size = Size(size.width, trackHeight),
                cornerRadius = outer,
            )
            drawKnob(Palette.Text, to)
            return@Canvas
        }
        // Unfilled track either side of the filled part, then the filled part, each kept clear of the handle.
        piece(0f, minOf(low, beforeHandle), unfilled, roundStart = true, roundEnd = low > to)
        piece(maxOf(high, afterHandle), size.width, unfilled, roundStart = high < to, roundEnd = true)
        piece(from, beforeHandle, Palette.LitFill, roundStart = true, roundEnd = false)
        // Notches at even steps along the track, as Material marks a stepped slider's stops, so a setting
        // can be read and matched by eye. Small and quiet, so the default's stop still stands out.
        val notch = 1.25.dp.toPx()
        val step = notchStep(range)
        var k = kotlin.math.ceil(range.start / step - 1e-4f).toInt()
        while (k * step < range.endInclusive - step * 1e-3f) {
            val mark = k * step
            k++
            if (mark <= range.start + step * 1e-3f) continue
            val x = xOf(mark)
            if (kotlin.math.abs(x - to) < handleWidth / 2 + gap + notch) continue
            val onFill = x in low..high
            drawCircle(if (onFill) Palette.OnLit.copy(alpha = 0.5f) else Palette.TextDim.copy(alpha = 0.45f), notch, Offset(x, centre))
        }
        // Small stops mark the default, and the zero point on centred controls, where the handle isn't.
        val dot = 2.dp.toPx()
        listOf(default.coerceIn(range), origin.coerceIn(range)).distinct().filter { it > range.start && it < range.endInclusive }.forEach { mark ->
            val x = xOf(mark)
            if (kotlin.math.abs(x - to) < handleWidth / 2 + gap + dot) return@forEach
            val onFill = x in low..high
            drawCircle(if (onFill) Palette.OnLit else Palette.TextDim, dot, Offset(x, centre))
        }
        drawKnob(Palette.LitFill, to)
    }
}

/**
 * The step between a slider's notches: a round figure that splits the range into about five, such as
 * 5 dB on a ±12 dB control, matching the equaliser's faders, or 0.2 on one from 0 to 1.
 */
internal fun notchStep(range: ClosedFloatingPointRange<Float>): Float {
    val span = (range.endInclusive - range.start).coerceAtLeast(1e-6f)
    val magnitude = 10.0.pow(kotlin.math.floor(kotlin.math.log10(span / 8.0))).toFloat()
    return listOf(1f, 2f, 2.5f, 5f, 10f, 20f, 25f)
        .map { it * magnitude }
        .filter { span / it in 3f..10f }
        .minByOrNull { kotlin.math.abs(span / it - 5f) }
        ?: (span / 5f)
}

/** A slider handle's diameter: a ring, as the graph's nodes are. */
private const val TRACK_HANDLE_DP = 20
/** The width of the handle's ring while it isn't held. */
private const val KNOB_RING_DP = 2
/** How far either side of a slider's handle a touch still grabs it: a 48 dp target. */
private const val HANDLE_GRAB_DP = 24
/** A thin track, as the graph's lines are (user decision). */
private const val TRACK_HEIGHT_DP = 4
/** The track's clearance either side of the handle. */
private const val TRACK_GAP_DP = 2

/**
 * Whether Android's own spatial audio is on. It can only be read, because only system apps can change it,
 * and it follows changes made in Quick Settings while the screen is open.
 */
@Composable
fun rememberSystemSpatialAudio(): Boolean {
    // Android's spatial audio arrived in Android 12L.
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S_V2) return false
    val context = LocalContext.current
    val spatializer = remember { context.getSystemService(AudioManager::class.java).spatializer }
    fun read() = spatializer.isAvailable && spatializer.isEnabled
    var on by remember { mutableStateOf(read()) }
    DisposableEffect(spatializer) {
        val listener = object : android.media.Spatializer.OnSpatializerStateChangedListener {
            override fun onSpatializerEnabledChanged(s: android.media.Spatializer, enabled: Boolean) {
                on = read()
            }

            override fun onSpatializerAvailableChanged(s: android.media.Spatializer, available: Boolean) {
                on = read()
            }
        }
        spatializer.addOnSpatializerStateChangedListener(context.mainExecutor, listener)
        onDispose { spatializer.removeOnSpatializerStateChangedListener(listener) }
    }
    return on
}

/** Names of the connected audio outputs, kept current as devices come and go, even while Eigentone is off. */
@Composable
fun rememberConnectedOutputNames(): List<String> {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    fun read() = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.productName?.toString().orEmpty() }
    var names by remember { mutableStateOf(read()) }
    DisposableEffect(audio) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) {
                names = read()
            }

            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) {
                names = read()
            }
        }
        audio.registerAudioDeviceCallback(callback, null)
        onDispose { audio.unregisterAudioDeviceCallback(callback) }
    }
    return names
}

/** Whether any app is playing music right now, checked once a second while Eigentone is on screen. */
@Composable
fun rememberMusicActive(): Boolean {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var active by remember { mutableStateOf(true) }
    LaunchedEffect(lifecycle) {
        val audio = context.getSystemService(AudioManager::class.java)
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                active = audio.isMusicActive
                delay(MUSIC_CHECK_MS)
            }
        }
    }
    return active
}

/** Eigentone changes another app's sound and plays nothing itself, which isn't obvious in a listening test. */
@Composable
fun NothingPlayingHint(modifier: Modifier = Modifier) {
    if (rememberMusicActive()) return
    Text(
        stringResource(R.string.ui_nothing_is_playing_start_your_music_app),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Text,
        modifier = modifier,
    )
}

/** A switch that's on has a light knob in a light theme (user decision), rather than a dark one. */
@Composable
fun switchColors(
    /** In the second accent, for the one switch that matters most. */
    accent: Boolean = false,
) = androidx.compose.material3.SwitchDefaults.colors(
    // From the palette rather than Material's scheme, so a switch follows a colour slider while it's dragged.
    checkedThumbColor = if (Palette.dark) (if (accent) Palette.OnAccent else Palette.OnLit) else androidx.compose.ui.graphics.Color.White,
    checkedTrackColor = if (accent) Palette.Accent else Palette.LitFill,
    checkedIconColor = if (accent) Palette.Accent else Palette.LitFill,
)

/** Text fields take the lit text colour when focused, since their label and cursor have to be read. */
@Composable
fun fieldColors(
    unfocusedBorder: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = unfocusedBorder,
    focusedBorderColor = Palette.Lit,
    focusedLabelColor = Palette.Lit,
    cursorColor = Palette.Lit,
    selectionColors = androidx.compose.foundation.text.selection.TextSelectionColors(
        handleColor = Palette.Lit,
        backgroundColor = Palette.LitFill.copy(alpha = 0.4f),
    ),
)

/** The gaps between sections, kept in one place. */
// A little more than before, as the quieter panels leave more of the grouping to space (user decision).
val SectionSpacing = Arrangement.spacedBy(16.dp)

/**
 * Touch feedback for the moments that matter: passing a default, reaching an end, switching something
 * on or off, and confirming. Everyday taps stay silent, so these mean something.
 */
object Haptics {
    /** Off when touch feedback is turned off under Accessibility. */
    @Volatile var enabled = true

    fun tick(view: android.view.View) {
        if (!enabled) return
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
    }

    fun limit(view: android.view.View) {
        if (!enabled) return
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun toggle(view: android.view.View, on: Boolean) {
        if (!enabled) return
        view.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                if (on) android.view.HapticFeedbackConstants.TOGGLE_ON else android.view.HapticFeedbackConstants.TOGGLE_OFF
            } else {
                android.view.HapticFeedbackConstants.CONTEXT_CLICK
            },
        )
    }

    fun confirm(view: android.view.View) {
        if (!enabled) return
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
    }

    /** Feedback for a value moving from [before] to [after]: past [default], or arriving at an end of [range]. */
    fun crossing(view: android.view.View, before: Float, after: Float, default: Float, range: ClosedFloatingPointRange<Float>) {
        if (before == after) return
        val reachedEnd = (after == range.start || after == range.endInclusive) && before != after
        val passedDefault = (before < default && after >= default) || (before > default && after <= default)
        when {
            reachedEnd -> limit(view)
            passedDefault -> tick(view)
        }
    }
}

/** A title's height: the ⓘ button's, so every title takes the same room. */
private const val LABEL_HEIGHT_DP = 48

/**
 * The one way to lay out a block of its own in a section, such as a choice, a chart or a sum, so the spacing is the
 * same everywhere (tester feedback, more than once): 16 dp at the sides and 12 below. With a [title], or a 48 dp title
 * row of its own ([header]), 4 above, since the title row's height already holds the rest; without one, 12 above.
 * Hand-padded blocks fail a test (SpacingRuleTest), so they can't drift apart again.
 */
@Composable
fun SettingBlock(
    title: String? = null,
    tip: Tip? = null,
    header: Boolean = title != null,
    spacing: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = BLOCK_SIDE_DP.dp, end = BLOCK_SIDE_DP.dp, top = if (header) BLOCK_TITLED_TOP_DP.dp else BLOCK_GAP_DP.dp, bottom = BLOCK_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        if (title != null) SettingLabel(title, tip)
        content()
    }
}

/** A picture straight under the switch it belongs to, such as a curve, with 8 dp above and below (see [SettingBlock]). */
@Composable
fun VisualBlock(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = BLOCK_SIDE_DP.dp, vertical = VISUAL_GAP_DP.dp), content = content)
}

private const val BLOCK_SIDE_DP = 16
private const val BLOCK_TITLED_TOP_DP = 4
private const val BLOCK_GAP_DP = 12
private const val VISUAL_GAP_DP = 8
