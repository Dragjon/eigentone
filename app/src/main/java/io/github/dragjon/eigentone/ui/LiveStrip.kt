@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package io.github.dragjon.eigentone.ui

import io.github.dragjon.eigentone.data.widthKind
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.composed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.ClipRisk
import io.github.dragjon.eigentone.data.EffectState
import io.github.dragjon.eigentone.data.OutputInfo
import io.github.dragjon.eigentone.data.Processing
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.dsp.Eq

private const val MINI_POINTS = 48
/**
 * How faded an effect's icon is in the strip while the effect is off: still 3:1 against the strip in the light theme,
 * which half strength fell short of (about 2.5:1, MD3 audit).
 */
private const val OFF_ICON_ALPHA = 0.62f
/** The shut strip's least height, matching the tab bar's, which a second line for the playing app grows past. */
private const val STRIP_HEIGHT_DP = 48
private const val MINI_BARS = 24
private const val MINI_RANGE_DB = 18.0

private fun outputIcon(output: OutputInfo): Int = when {
    output.key.startsWith("Bluetooth") -> R.drawable.ic_output_bluetooth
    output.key.startsWith("USB") || output.key.startsWith("Wired") -> R.drawable.ic_output_headphones
    else -> R.drawable.ic_output_phone
}

/**
 * What's happening right now, at a glance. Everything here is real: Android doesn't report how much a
 * compressor is compressing, for example, so it's shown as on rather than with an invented meter.
 */
@Composable
fun LiveStrip(saved: AppState, showCurve: Boolean) {
    val left = leftAloneNow()
    // As it's heard, so an app left alone shows no effects.
    val state = remember(saved, left) { io.github.dragjon.eigentone.data.LeaveAlone.heard(saved, left) }
    val output by Repo.output.collectAsStateWithLifecycle()
    val scheduledNight by Repo.scheduledNight.collectAsStateWithLifecycle()
    val shell by io.github.dragjon.eigentone.engine.MonoSwitch.status.collectAsStateWithLifecycle()
    val running = Processing.ShellRunning(
        mono = shell.blending > 0.0 || (io.github.dragjon.eigentone.data.Mono.full(shell.wanted) && shell.isOn),
        width = shell.widening > 0.0,
        crossfeed = shell.crossfeeding > 0.0,
        studio = shell.studioMix > 0.0,
    )
    // Only what's on: with this many effects, a row of off icons said little (user decision). The drawer lists them
    // in full and leads to the rest.
    val effects = remember(state, output.key, scheduledNight, running) {
        Processing.stripEffects(state, output.key, scheduledNight, running).filter { it.on }
    }
    val offEffects = remember(state, output.key, scheduledNight, running) {
        Processing.stripEffects(state, output.key, scheduledNight, running).filterNot { it.on }
    }
    val shellWaiting = rememberShellWaiting(state, output.key)
    val working = state.enabled && !state.bypass
    val attenuationNow by Repo.attenuationDb.collectAsStateWithLifecycle()
    val clipping = remember(state, attenuationNow, output.key, scheduledNight) {
        state.enabled && Processing.peakEstimate(state, attenuationNow, output.key, scheduledNight).risk == ClipRisk.CLIPPING
    }

    val expanded = StripDrawer.open
    val openEffect = LocalOpenEffect.current
    // 0 closed, 1 open. The name grows into the room the drawer makes, while the small icons slide down
    // and out, since the drawer lists each of them in full.
    // Read only while laying out and drawing, never while composing, so the strip isn't rebuilt every frame
    // of the animation: the name and icon are scaled rather than given a new size each frame.
    val grow = animateFloatAsState(if (expanded) 1f else 0f, tween(STRIP_MS, easing = LinearOutSlowInEasing), label = "strip")
    val turn by animateFloatAsState(if (expanded) 180f else 0f, tween(STRIP_MS, easing = LinearOutSlowInEasing), label = "stripChevron")
    val nameScale = { STRIP_NAME_CLOSED + (1f - STRIP_NAME_CLOSED) * grow.value }
    // Each small effect icon in the bar travels down to its own row in the drawer as it opens, and back up
    // into the bar as it closes, so it's plain which row is which.
    // The open drawer lies over the page rather than pushing it down, so the page holds still and isn't
    // laid out and redrawn on every frame while the drawer moves. The strip only ever takes its closed height.
    val closedHeight = remember { intArrayOf(0) }
    val stripPress = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    SharedTransitionLayout(
        Modifier
            .fillMaxWidth()
            // A rounded card inset from the screen's edges (tester feedback), rather than a band across it.
            .padding(start = STRIP_INSET_DP.dp, end = STRIP_INSET_DP.dp, top = STRIP_INSET_TOP_DP.dp, bottom = STRIP_INSET_BOTTOM_DP.dp)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val taken = if (closedHeight[0] > 0) closedHeight[0].coerceAtMost(placeable.height) else placeable.height
                layout(placeable.width, taken) { placeable.place(0, 0) }
            }
            // Lifts off the page as it opens, so it reads as lying over it.
            .graphicsLayer {
                // A soft shadow even while shut, so it reads as floating over the page, and a deeper one open.
                shadowElevation = (STRIP_REST_SHADOW_DP + (STRIP_DRAWER_SHADOW_DP - STRIP_REST_SHADOW_DP) * grow.value).dp.toPx()
                shape = StripShape
                clip = false
            },
    ) {
    val shared = this
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StripShape)
            // Frosted, as the bars are (user decision).
            // Frosted with its own blur, the same glass as the tab bar's (user decision). The top's frosting beneath it
            // fades out towards its foot, so a plain tint there showed the page sharp through the strip.
            .glass(Palette.Strip)
            // The same faint outline as the tab bar, the strip's partner at the bottom.
            .border(1.dp, Palette.Line.copy(alpha = 0.6f), StripShape)
            // Where the strip and its drawer are, so a tap anywhere else can close the drawer.
            .onGloballyPositioned { StripDrawer.bounds = it.boundsInRoot() }
            // The open drawer lies over the page, and a touch on its gaps, padding or dividers, where nothing of its
            // own listens, went through to the control beneath (user report). Listening here, without consuming,
            // makes the whole card the one touched, so the page below never hears it while the rows still do.
            .holdsTouches(),
    ) {
    // Ripples and icons stay light on the green whichever theme the page uses.
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Palette.StripText) {
    Row(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val least = (STRIP_HEIGHT_DP + (STRIP_OPEN_HEIGHT_DP - STRIP_HEIGHT_DP) * grow.value).dp.roundToPx()
                val placeable = measurable.measure(constraints.copy(minHeight = least.coerceIn(constraints.minHeight, constraints.maxHeight)))
                // The height the strip keeps on the page, taken while shut, so a larger font still fits.
                if (grow.value == 0f) closedHeight[0] = placeable.height
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .clickable(
                interactionSource = stripPress,
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(if (expanded) R.string.ui_strip_hide else R.string.ui_strip_show),
            ) { StripDrawer.open = !expanded }
            // Rounded all round, open or shut, rather than taking the strip's corners on top and square ones where the
            // drawer begins (tester feedback). See the press rule in Keys.kt.
            .insetPress(stripPress, concentric(STRIP_RADIUS_DP, ROW_PRESS_INSET_DP))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painterResource(outputIcon(output)),
            contentDescription = null,
            tint = if (working) Palette.StripOn else Palette.StripDim,
            modifier = Modifier
                .grownBy(nameScale)
                .size(22.dp),
        )
        // Laid out once at full length and uncovered as room grows, so when the curve or the icons come and go the name
        // reveals smoothly rather than being re-cut a letter at a time (user decision). A short fade at its end shows
        // where it's cut off, and only when it is.
        var nameCut by remember { mutableStateOf(false) }
        val fadeEnd = with(androidx.compose.ui.platform.LocalDensity.current) { NAME_FADE_DP.dp.toPx() }
        // The app playing through Eigentone right now, after the output's name, as Wavelet shows it (user decision).
        // Kept while it fades away, so the name doesn't empty first.
        val nowPlaying by Repo.nowPlaying.collectAsStateWithLifecycle()
        val stripContext = androidx.compose.ui.platform.LocalContext.current
        val playingName = remember(nowPlaying) { nowPlaying?.let { appLabel(stripContext, it) } }
        var lastPlaying by remember { mutableStateOf("") }
        if (playingName != null) lastPlaying = if (nowPlaying == left) stringResource(R.string.ui_strip_left_alone, playingName) else playingName
        // The name, with the playing app small and quiet below it, so neither is squeezed (user decision).
        Column(Modifier.weight(1f)) {
        Text(
            output.label,
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.StripText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            onTextLayout = { nameCut = it.hasVisualOverflow },
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (nameCut) {
                        drawRect(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.Transparent),
                                startX = size.width - fadeEnd,
                                endX = size.width,
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(size.width - fadeEnd, 0f),
                            size = androidx.compose.ui.geometry.Size(fadeEnd, size.height),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    }
                }
                .grownBy(nameScale),
        )
        AnimatedVisibility(
            visible = playingName != null && (working || (left != null && state.enabled)),
            enter = fadeIn(tween(STRIP_MS)) + expandVertically(tween(STRIP_MS)),
            exit = fadeOut(tween(STRIP_MS / 2)) + androidx.compose.animation.shrinkVertically(tween(STRIP_MS)),
        ) {
            val described = stringResource(R.string.ui_strip_now_playing, lastPlaying)
            Text(
                lastPlaying,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.StripDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { contentDescription = described },
            )
        }
        }
        AnimatedVisibility(
            visible = !expanded,
            enter = fadeIn(tween(STRIP_MS)),
            exit = fadeOut(tween(STRIP_MS / 3)),
            // Opening, the icons give up their room at once and fade over the end of the name, so the name is laid out
            // in full from the first frame rather than cut short ("soundco…") until they've gone (tester feedback).
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val room = if (expanded) 0 else placeable.width
                layout(room, placeable.height) { placeable.place(room - placeable.width, 0) }
            },
        ) {
            val bar = this
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (clipping) EffectPill(stringResource(R.string.ui_clip_risk), Palette.StripDanger)
                if (shellWaiting.isNotEmpty()) EffectPill(stringResource(R.string.ui_strip_shell_stopped), Palette.StripDanger)
                // The first few in the order the sound meets them, and how many more there are.
                effects.take(STRIP_MAX_ICONS).forEach { effect ->
                    EffectTag(
                        effect,
                        iconModifier = with(shared) {
                            Modifier.sharedElement(rememberSharedContentState(effectKey(effect.name)), animatedVisibilityScope = bar, boundsTransform = stripBounds)
                        },
                    )
                }
                val more = effects.size - STRIP_MAX_ICONS
                if (more > 0) {
                    Text(
                        "+$more",
                        style = Readout.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = Palette.StripOn,
                        modifier = Modifier.semantics { contentDescription = appPlural(R.plurals.ui_strip_more, more, more) },
                    )
                }
                if (effects.isEmpty() && state.enabled) EffectPill(stringResource(R.string.ui_strip_no_effects), Palette.StripDim)
            }
        }
        // No playing dot: the strip names the app that's playing and the curve moves with it, so a pulsing dot said
        // nothing more (user decision). The gap before the curve is in the curve's own room, so it goes with it.
        Row(verticalAlignment = Alignment.CenterVertically) {
        // The small curve shows on every tab but the Equaliser, which has the full graph. It slides in from the strip's
        // end as the page changes, and back out the same way, making its room gradually so the name eases shorter or
        // longer rather than jumping (user decision).
        AnimatedVisibility(
            visible = showCurve,
            enter = androidx.compose.animation.expandHorizontally(tween(CURVE_SLIDE_MS, easing = LinearOutSlowInEasing), expandFrom = Alignment.Start) +
                androidx.compose.animation.slideInHorizontally(tween(CURVE_SLIDE_MS, easing = LinearOutSlowInEasing)) { it } +
                fadeIn(tween(CURVE_SLIDE_MS)),
            exit = androidx.compose.animation.shrinkHorizontally(tween(CURVE_SLIDE_MS, easing = LinearOutSlowInEasing), shrinkTowards = Alignment.Start) +
                androidx.compose.animation.slideOutHorizontally(tween(CURVE_SLIDE_MS, easing = LinearOutSlowInEasing)) { it } +
                fadeOut(tween(CURVE_SLIDE_MS / 2)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(CURVE_GAP_DP.dp))
                MiniCurve(state, output.key, working)
            }
        }
        }
        // Says the strip opens, and turns to say it closes again.
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = Palette.StripDim,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = turn },
        )
    }
    // A copy of the drawer is built and laid out once, out of sight, soon after launch, so the first real open
    // isn't also the first time its rows are ever made.
    var rehearse by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(STRIP_REHEARSE_DELAY_MS)
        rehearse = true
        repeat(3) { androidx.compose.runtime.withFrameNanos { } }
        rehearse = false
    }
    if (rehearse && !expanded) {
        Box(
            Modifier
                .clearAndSetSemantics { }
                // Takes no room and sits far off the screen.
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(0, 0) { placeable.place(-placeable.width * 3, 0) }
                },
        ) {
            SharedTransitionLayout {
                val copy = this
                androidx.compose.animation.AnimatedVisibility(visible = true) {
                    StripDetails(effects, offEffects, output, clipping, state, scheduledNight, copy) { }
                }
            }
        }
    }
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(tween(STRIP_MS, easing = LinearOutSlowInEasing), expandFrom = Alignment.Top) + fadeIn(tween(STRIP_MS)),
        exit = shrinkVertically(tween(STRIP_MS, easing = LinearOutSlowInEasing), shrinkTowards = Alignment.Top) + fadeOut(tween(STRIP_MS)),
    ) {
        StripDetails(effects, offEffects, output, clipping, state, scheduledNight, shared) { name ->
            StripDrawer.open = false
            openEffect(name)
        }
    }
    }
    }
    }
}

private fun effectKey(name: String) = "strip-effect-$name"

private const val STRIP_INSET_DP = 12
// Close under the top bar, so the strip reads as part of the top rather than floating apart from it (user decision).
private const val STRIP_INSET_TOP_DP = 0
private const val STRIP_INSET_BOTTOM_DP = 4
// No shadow while shut, which made it float apart from the bar; it lifts only as the drawer opens (user decision).
private const val STRIP_REST_SHADOW_DP = 0f
// The tab bar's shape, so the strip and the tab bar read as a pair (user decision).
private val StripShape = TabPillShape
private const val STRIP_RADIUS_DP = 24

/** The drawer's rows sit 8 dp in from the strip's edges, so their corners run parallel to its. */
private val DrawerRowShape = concentric(STRIP_RADIUS_DP, 8)

/** The icons travel on the same curve and timing as the drawer that carries them. */
@OptIn(ExperimentalSharedTransitionApi::class)
private val stripBounds = androidx.compose.animation.BoundsTransform { _, _ -> tween(STRIP_MS, easing = LinearOutSlowInEasing) }

/** Whether the strip's drawer is open, and where the strip sits, shared so the rest of the app can close it. */
object StripDrawer {
    var open by mutableStateOf(false)
    var bounds by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)

    /**
     * A control under the drawer that it shouldn't stop partway across, in root coordinates. The drawer's height
     * depends on how many rows it has, and stopping a little short of a control's foot left a sliver of its outline
     * showing below the drawer (tester feedback).
     */
    var cover by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
}

/** Marks a control the strip's open drawer shouldn't end just short of its foot. */
fun Modifier.stripCover(): Modifier = composed {
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { StripDrawer.cover = null } }
    onGloballyPositioned { StripDrawer.cover = it.boundsInRoot() }
}

/**
 * How tall the drawer should be when its top is at [topPx] and its rows need [naturalPx]: taller, to clear [cover]
 * by [marginPx], if it would otherwise end across the lower half of it. Pure, so it can be followed.
 */
internal fun drawerHeightPx(topPx: Float, naturalPx: Int, cover: androidx.compose.ui.geometry.Rect?, marginPx: Float): Int {
    if (cover == null || topPx.isNaN() || cover.top < topPx) return naturalPx
    val bottom = topPx + naturalPx
    // Only once it already covers most of the control, so a sliver of its foot doesn't peek out. Ending higher, it
    // keeps its own height: stretching from near the top left a tall empty band at the drawer's foot, as when one
    // effect is on, over the Equaliser tab (user report).
    val endsOnIt = bottom >= cover.center.y && bottom < cover.bottom + marginPx
    return if (endsOnIt) kotlin.math.ceil(cover.bottom + marginPx - topPx).toInt() else naturalPx
}

/** Opens the setting behind an effect, by its name, from the strip's drawer. */
val LocalOpenEffect = androidx.compose.runtime.compositionLocalOf<(String) -> Unit> { {} }

private const val STRIP_MS = 280
/** How long the small curve takes to slide in or out of the strip, in step with the pages sliding. */
private const val CURVE_SLIDE_MS = 300
/** The gap between the playing dot and the curve, the same as the strip's other gaps. */
private const val CURVE_GAP_DP = 6
/** The fade at the end of a device name that's cut off. */
private const val NAME_FADE_DP = 20

/** After the app has opened and its tabs have been built. */
private const val STRIP_REHEARSE_DELAY_MS = 1800L
private const val STRIP_OPEN_HEIGHT_DP = 52
private const val STRIP_DRAWER_SHADOW_DP = 8
/** How far past a control the drawer ends when it grows to cover it. */
private const val COVER_MARGIN_DP = 10

/** The name and its icon are drawn at their open size and shrunk by this while the drawer is shut (12 sp of 16). */
private const val STRIP_NAME_CLOSED = 0.75f

/**
 * Lays its content out at full size, then shrinks it by [scale] and takes only the room it then needs, so a
 * growing label costs a cheap re-layout each frame rather than a rebuild at a new font size. Text still
 * ellipsises at the width it ends up with.
 */
private fun Modifier.grownBy(scale: () -> Float): Modifier = layout { measurable, constraints ->
    val s = scale().coerceAtLeast(0.01f)
    val inner = constraints.copy(
        minWidth = 0,
        maxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth / s).toInt() else constraints.maxWidth,
        minHeight = 0,
        maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight / s).toInt() else constraints.maxHeight,
    )
    val placeable = measurable.measure(inner)
    val width = (placeable.width * s).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
    val height = (placeable.height * s).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(width, height) {
        placeable.placeWithLayer(0, 0) {
            scaleX = s
            scaleY = s
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
        }
    }
}

/** Every effect by its full name, opened by tapping the strip. Each row leads to its setting. */
@Composable
private fun androidx.compose.animation.AnimatedVisibilityScope.StripDetails(
    effects: List<EffectState>,
    /** Everything that's off, named on one row that leads to the audio chain, where each can be reached. */
    offEffects: List<EffectState>,
    output: OutputInfo,
    clipping: Boolean,
    state: AppState,
    scheduledNight: Boolean,
    shared: SharedTransitionScope,
    onOpen: (String) -> Unit,
) {
    val drawer = this
    val status by Repo.status.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Palette.DrawerText) {
    // Where the drawer starts on the screen, so it can grow past a control it would otherwise end across.
    var topPx by remember { androidx.compose.runtime.mutableFloatStateOf(Float.NaN) }
    val coverMargin = with(androidx.compose.ui.platform.LocalDensity.current) { COVER_MARGIN_DP.dp.toPx() }
    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { topPx = it.positionInRoot().y }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                // Only on the page itself: a control seen in the side by side page slide doesn't count.
                val cover = StripDrawer.cover?.takeIf { it.left < StripDrawer.bounds.right && it.right > StripDrawer.bounds.left }
                val height = drawerHeightPx(topPx, placeable.height, cover, coverMargin).coerceIn(constraints.minHeight, constraints.maxHeight)
                layout(placeable.width, height) { placeable.place(0, 0) }
            }
            // No colour of its own: the strip's frosted surface carries on behind it, so the drawer is the strip
            // opening (user decision).
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
    ) {
        // A faint line where the bar ends and its drawer begins.
        androidx.compose.material3.HorizontalDivider(color = Palette.DrawerText.copy(alpha = 0.18f), modifier = Modifier.padding(bottom = 4.dp))
        // Volume first, as the thing most often reached for, in 1% steps. It drops in and lifts out first, as the
        // effects' rows do after it; without it, it sat still while everything around it moved (tester feedback).
        Box(
            Modifier.animateEnterExit(
                enter = slideInVertically(tween(STRIP_MS, easing = LinearOutSlowInEasing)) { -it / 2 } + fadeIn(tween(STRIP_MS)),
                exit = slideOutVertically(tween(STRIP_MS, easing = LinearOutSlowInEasing)) { -it / 2 } + fadeOut(tween(STRIP_MS / 2)),
            ),
        ) { FineVolumeRow(state) }
        if (clipping) {
            Text(
                stringResource(R.string.ui_clip_risk),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.StripDanger,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        val shellWaiting = rememberShellWaiting(state, output.key)
        if (shellWaiting.isNotEmpty()) {
            Text(
                stringResource(R.string.ui_strip_shell_waiting, shellWaiting.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.StripDanger,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(DrawerRowShape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ui_strip_open_setting)) { onOpen("Shell") }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        effects.forEachIndexed { index, effect ->
            val colour = if (effect.on) Palette.DrawerOn else Palette.DrawerDim
            // Each row drops in just after the one above, and lifts out the same way when the drawer closes.
            val stagger = (index + 1) * ROW_STAGGER_MS
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .animateEnterExit(
                        enter = slideInVertically(tween(STRIP_MS, delayMillis = stagger, easing = LinearOutSlowInEasing)) { -it / 2 } +
                            fadeIn(tween(STRIP_MS, delayMillis = stagger)),
                        exit = slideOutVertically(tween(STRIP_MS, easing = LinearOutSlowInEasing)) { -it / 2 } + fadeOut(tween(STRIP_MS / 2)),
                    )
                    .clip(DrawerRowShape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ui_strip_open_setting)) { onOpen(effect.name) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(effectIcon(effect.name)),
                    contentDescription = null,
                    tint = colour,
                    modifier = with(shared) {
                        Modifier.sharedElement(rememberSharedContentState(effectKey(effect.name)), animatedVisibilityScope = drawer, boundsTransform = stripBounds)
                    }.size(18.dp),
                )
                Spacer(Modifier.width(12.dp))
                // Room before On or Off, as much as after the icon, so a long description doesn't run up to it (user report).
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(effectLabel(effect.name)), style = MaterialTheme.typography.bodyMedium, color = Palette.DrawerText)
                    val detail = effectDetail(effect, state, output, scheduledNight, if (status.reverbEveryApp) listOf(stringResource(R.string.ui_reverb_every_app_short)) else status.reverbApps.map { appLabel(context, it) })
                    if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.DrawerDim)
                }
                Icon(if (effect.on) Icons.Filled.Check else Icons.Filled.Close, contentDescription = null, tint = colour, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(if (effect.on) R.string.ui_state_on else R.string.ui_mode_off), style = Readout, color = colour)
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Palette.DrawerDim,
                    modifier = Modifier.padding(start = 4.dp).size(18.dp),
                )
            }
        }
        if (offEffects.isNotEmpty()) {
            val names = offEffects.map { stringResource(effectLabel(it.name)) }.joinToString(", ")
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .animateEnterExit(
                        enter = fadeIn(tween(STRIP_MS, delayMillis = (effects.size + 1) * ROW_STAGGER_MS)),
                        exit = fadeOut(tween(STRIP_MS / 2)),
                    )
                    .clip(DrawerRowShape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ui_strip_open_chain)) { onOpen("Chain") }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(30.dp))
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(if (effects.isEmpty()) R.string.ui_strip_all_off else R.string.ui_strip_rest_off), style = MaterialTheme.typography.bodyMedium, color = Palette.DrawerText)
                    Text(names, style = MaterialTheme.typography.bodySmall, color = Palette.DrawerDim)
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Palette.DrawerDim,
                    modifier = Modifier.padding(start = 4.dp).size(18.dp),
                )
            }
        }
        // Naming the app that's playing needs access Android lists under notifications, so the drawer offers it
        // where the name would show, until it's granted.
        var mediaAllowed by remember { mutableStateOf(io.github.dragjon.eigentone.engine.MediaWatcher.isAllowed(context)) }
        var restricted by remember { mutableStateOf(io.github.dragjon.eigentone.engine.MediaWatcher.restricted(context)) }
        androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
            mediaAllowed = io.github.dragjon.eigentone.engine.MediaWatcher.isAllowed(context)
            restricted = io.github.dragjon.eigentone.engine.MediaWatcher.restricted(context)
            onPauseOrDispose { }
        }
        if (!mediaAllowed) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .animateEnterExit(
                        enter = fadeIn(tween(STRIP_MS, delayMillis = effects.size * ROW_STAGGER_MS)),
                        exit = fadeOut(tween(STRIP_MS / 2)),
                    )
                    .clip(DrawerRowShape)
                    .clickable(role = Role.Button) {
                        // The strip has room for one line, so it starts at App info, which step 1 needs first.
                        val watcher = io.github.dragjon.eigentone.engine.MediaWatcher
                        context.startActivity(if (restricted) watcher.appInfoIntent(context) else watcher.accessIntent())
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Palette.DrawerDim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ui_strip_show_playing), style = MaterialTheme.typography.bodyMedium, color = Palette.DrawerText)
                    Text(
                        stringResource(if (restricted) R.string.ui_strip_media_restricted else R.string.ui_android_lists_this_under_notification_ac),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.DrawerDim,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Palette.DrawerDim,
                    modifier = Modifier.padding(start = 4.dp).size(18.dp),
                )
            }
        }
    }
}
}

private const val ROW_STAGGER_MS = 25

/** Icons the shut strip has room for beside a long device name, before the rest are counted (user decision). */
private const val STRIP_MAX_ICONS = 4

/**
 * What's set that only shell access can do, by name, while shell access isn't running, as after the phone restarts.
 * Shell access isn't an effect, so it isn't listed with them: the strip only warns while something waits on it (user
 * decision).
 */
@Composable
private fun rememberShellWaiting(state: AppState, outputKey: String): List<String> {
    val shell by io.github.dragjon.eigentone.engine.MonoSwitch.status.collectAsStateWithLifecycle()
    val helper = shell.access == io.github.dragjon.eigentone.engine.MonoSwitch.Access.READY
    if (helper) return emptyList()
    // The stage's features, app volumes and the codec keep running in Eigentone itself off Wi-Fi.
    val stage = shell.stageReady
    return listOfNotNull(
        R.string.ui_chain_mono.takeIf { shell.wanted > 0.0 && !stage },
        R.string.ui_fx_width.takeIf { shell.widthWanted > 0.0 && !stage },
        R.string.ui_crossfeed.takeIf { shell.crossfeedWanted > 0.0 && !stage },
        R.string.ui_studio.takeIf { shell.studioWanted > 0.0 && !stage },
        R.string.ui_strip_shell_codec.takeIf { state.codecChoices.containsKey(outputKey) && !shell.codecReady },
    ).map { stringResource(it) }
}
/** What an effect is doing right now, in a few words. */
@Composable
private fun effectDetail(effect: EffectState, state: AppState, output: OutputInfo, scheduledNight: Boolean, reverbApps: List<String>): String? {
    val tone = state.current.tone
    fun pct(value: Double) = "${kotlin.math.round(value * 100).toInt()}%"
    return when (effect.name) {
        "Night" -> {
            val amount = if (scheduledNight) maxOf(state.nightMode, state.nightSchedule.amount) else state.nightMode
            stringResource(if (scheduledNight && state.nightMode < state.nightSchedule.amount) R.string.ui_strip_scheduled else R.string.ui_strip_at, pct(amount))
        }
        "Level" -> stringResource(R.string.ui_strip_at, pct(state.leveller))
        "Mono" -> if (io.github.dragjon.eigentone.data.Mono.full(tone.mono)) stringResource(R.string.ui_mono_full) else stringResource(R.string.ui_strip_at, pct(tone.mono))
        "Crossfeed" -> stringResource(R.string.ui_strip_at, pct(tone.crossfeed))
        "Studio" -> stringResource(R.string.ui_strip_at, pct(tone.studioMix))
        "Quiet" -> stringResource(R.string.ui_strip_at, pct(state.loudnessStrengthFor(output.key)))
        "Comp" -> if (effect.on) {
            io.github.dragjon.eigentone.data.Dynamics.styles.firstOrNull { it.compressor == tone.compressor }?.name
                ?: stringResource(R.string.ui_strip_comp_custom)
        } else {
            stringResource(R.string.ui_strip_comp_off)
        }
        "Width" -> if (effect.on) stringResource(R.string.ui_strip_width, pct(tone.surround)) else stringResource(R.string.ui_strip_width_off)
        "Surround" -> if (effect.on) stringResource(R.string.ui_strip_at, pct(tone.surround)) else stringResource(R.string.ui_strip_surround_off)
        "Ears" -> when {
            effect.on -> stringResource(R.string.ui_strip_ears_on, output.label)
            state.hearings.containsKey(output.key) -> stringResource(R.string.ui_strip_ears_saved)
            else -> stringResource(R.string.ui_strip_ears_none)
        }
        "Reverb" -> when {
            !effect.on -> stringResource(R.string.ui_strip_reverb_off)
            reverbApps.isEmpty() -> stringResource(R.string.ui_strip_reverb_waiting, stringResource(reverbRoomName(tone.reverb)), pct(tone.reverbAmount))
            else -> stringResource(R.string.ui_strip_reverb_on, stringResource(reverbRoomName(tone.reverb)), pct(tone.reverbAmount), reverbApps.joinToString())
        }
        "Tame" -> stringResource(
            R.string.ui_strip_tame,
            if (tone.harshTamer > 0.0) pct(tone.harshTamer) else stringResource(R.string.ui_mode_off).lowercase(),
            if (tone.boomTamer > 0.0) pct(tone.boomTamer) else stringResource(R.string.ui_mode_off).lowercase(),
        )
        else -> null
    }
}

internal fun reverbRoomName(room: io.github.dragjon.eigentone.data.ReverbRoom): Int = when (room) {
    io.github.dragjon.eigentone.data.ReverbRoom.OFF -> R.string.ui_mode_off
    io.github.dragjon.eigentone.data.ReverbRoom.SMALL_ROOM -> R.string.ui_reverb_small_room
    io.github.dragjon.eigentone.data.ReverbRoom.MEDIUM_ROOM -> R.string.ui_reverb_medium_room
    io.github.dragjon.eigentone.data.ReverbRoom.LARGE_ROOM -> R.string.ui_reverb_large_room
    io.github.dragjon.eigentone.data.ReverbRoom.MEDIUM_HALL -> R.string.ui_reverb_medium_hall
    io.github.dragjon.eigentone.data.ReverbRoom.LARGE_HALL -> R.string.ui_reverb_large_hall
    io.github.dragjon.eigentone.data.ReverbRoom.PLATE -> R.string.ui_reverb_plate
}

private fun effectLabel(name: String): Int = when (name) {
    "Mono" -> R.string.ui_chain_mono
    "Crossfeed" -> R.string.ui_crossfeed
    "Studio" -> R.string.ui_studio
    "Quiet" -> R.string.ui_quiet_listening
    "Night" -> R.string.ui_fx_night
    "Level" -> R.string.ui_fx_level
    "Width" -> R.string.ui_fx_width
    "Surround" -> R.string.ui_fx_surround
    "Ears" -> R.string.ui_fx_ears
    "Tame" -> R.string.ui_fx_tame
    "Reverb" -> R.string.ui_fx_reverb
    else -> R.string.ui_fx_comp
}

/**
 * An icon for the effect, lit in the theme's colour while it's on, and dim and faded while it's off, so the state shows
 * in brightness as well as colour. A tick or a cross after each crowded the strip (user decision).
 */
@Composable
private fun EffectTag(effect: EffectState, iconModifier: Modifier = Modifier) {
    val colour = if (effect.on) Palette.StripOn else Palette.StripDim
    // Announced by the name shown in the drawer, not the short code used inside the app.
    val description = stringResource(if (effect.on) R.string.ui_effect_on else R.string.ui_effect_off, stringResource(effectLabel(effect.name)))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Icon(
            painterResource(effectIcon(effect.name)),
            contentDescription = null,
            tint = if (effect.on) colour else colour.copy(alpha = OFF_ICON_ALPHA),
            modifier = iconModifier.size(18.dp),
        )
    }
}

private fun effectIcon(name: String): Int = when (name) {
    "Mono" -> R.drawable.ic_fx_mono
    "Crossfeed" -> R.drawable.ic_fx_crossfeed
    "Studio" -> R.drawable.ic_fx_studio
    "Quiet" -> R.drawable.ic_fx_quiet
    "Night" -> R.drawable.ic_fx_night
    "Level" -> R.drawable.ic_fx_level
    "Width" -> R.drawable.ic_fx_width
    "Surround" -> R.drawable.ic_fx_surround
    "Ears" -> R.drawable.ic_fx_ears
    "Tame" -> R.drawable.ic_fx_tame
    "Reverb" -> R.drawable.ic_fx_reverb
    else -> R.drawable.ic_fx_comp
}

@Composable
private fun EffectPill(name: String, colour: androidx.compose.ui.graphics.Color = Palette.StripOn) {
    Text(
        name,
        style = MaterialTheme.typography.labelSmall,
        color = colour,
        maxLines = 1,
    )
}

/** The curve in use, for each ear when they differ, over the live spectrum if the analyser is on. */
@Composable
private fun MiniCurve(state: AppState, outputKey: String, working: Boolean) {
    val attenuation by Repo.attenuationDb.collectAsStateWithLifecycle()
    val spectrum = Repo.spectrum.collectAsStateWithLifecycle()
    val filters = remember(state, attenuation, outputKey) { Processing.effectiveFilters(state, attenuation, outputKey) }
    val realWidth = io.github.dragjon.eigentone.engine.MonoSwitch.status.collectAsStateWithLifecycle().value.realWidth
    val channels = remember(filters, state.current.filters, state.earCorrections, outputKey, state.widthKind, realWidth) {
        Processing.channelFilters(state, outputKey, filters, leanWidth = !realWidth)
    }
    fun sample(list: List<io.github.dragjon.eigentone.dsp.Filter>) =
        DoubleArray(MINI_POINTS + 1) { i -> Eq.curveDb(list, Eq.logFreq(i.toDouble() / MINI_POINTS)) }
    val left = remember(filters, channels) { sample(channels?.first ?: filters) }
    val right = remember(channels) { channels?.second?.let(::sample) }
    // Drawn in the theme's own colours, which the strip follows.
    val strip = Palette.colors
    val leftColour = when {
        !working -> strip.textDim
        right != null -> strip.leftEar
        // The second accent, as the EQ's own curve (user decision).
        else -> Palette.Accent
    }
    val rightColour = if (working) strip.rightEar else strip.textDim

    Canvas(
        Modifier
            .size(width = 52.dp, height = 26.dp)
            .clip(Corner.tiny)
            .background(strip.bar)
            .semantics { contentDescription = appText(R.string.ui_current_sound_curve) },
    ) {
        spectrum.value?.let { bands -> drawBars(bands) }
        val zero = size.height / 2
        drawLine(strip.line, Offset(0f, zero), Offset(size.width, zero), strokeWidth = 1f)
        drawMiniLine(left, leftColour, dashed = false)
        right?.let { drawMiniLine(it, rightColour, dashed = true) }
    }
}

private fun DrawScope.drawBars(bands: FloatArray) {
    if (bands.isEmpty()) return
    val barWidth = size.width / MINI_BARS
    for (bar in 0 until MINI_BARS) {
        val from = bar * bands.size / MINI_BARS
        val to = ((bar + 1) * bands.size / MINI_BARS).coerceAtLeast(from + 1).coerceAtMost(bands.size)
        val level = (from until to).maxOf { bands[it] }
        if (level > 0f) {
            val height = level * size.height
            drawRect(
                Palette.colors.textDim.copy(alpha = 0.35f),
                topLeft = Offset(bar * barWidth, size.height - height),
                size = Size(barWidth * 0.8f, height),
            )
        }
    }
}

private fun DrawScope.drawMiniLine(points: DoubleArray, colour: androidx.compose.ui.graphics.Color, dashed: Boolean) {
    val path = Path()
    points.forEachIndexed { i, db ->
        val x = size.width * i / MINI_POINTS
        val y = ((MINI_RANGE_DB - db.coerceIn(-MINI_RANGE_DB, MINI_RANGE_DB)) / (2 * MINI_RANGE_DB) * size.height).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val dash = 2.dp.toPx()
    drawPath(
        path,
        colour,
        style = Stroke(
            width = 1.5.dp.toPx(),
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(dash, dash)) else null,
        ),
    )
}

