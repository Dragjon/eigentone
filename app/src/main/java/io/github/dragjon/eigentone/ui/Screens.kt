package io.github.dragjon.eigentone.ui

import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import io.github.dragjon.eigentone.data.widthChoice
import io.github.dragjon.eigentone.data.phoneSurround
import io.github.dragjon.eigentone.data.widthKind
import io.github.dragjon.eigentone.data.WidthKind
import androidx.compose.material.icons.filled.Settings

import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.layout.positionInRoot

import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.ui.draw.drawBehind

import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import io.github.dragjon.eigentone.data.Mono
import io.github.dragjon.eigentone.data.NightSchedule
import androidx.compose.ui.graphics.graphicsLayer
import io.github.dragjon.eigentone.data.ClipRisk
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import io.github.dragjon.eigentone.data.PresetOrganiser
import io.github.dragjon.eigentone.engine.MonoSwitch
import io.github.dragjon.eigentone.engine.PresetShortcuts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.drawText
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.DeviceSettings
import io.github.dragjon.eigentone.data.Disclosure
import io.github.dragjon.eigentone.data.AutoEqCatalog
import io.github.dragjon.eigentone.data.BackupCodec
import io.github.dragjon.eigentone.data.BuiltIns
import io.github.dragjon.eigentone.data.CatalogEntry
import io.github.dragjon.eigentone.data.EngineMode
import io.github.dragjon.eigentone.data.EngineStatus
import io.github.dragjon.eigentone.data.ListeningMode
import io.github.dragjon.eigentone.data.Preset
import io.github.dragjon.eigentone.data.Processing
import io.github.dragjon.eigentone.data.Profiles
import io.github.dragjon.eigentone.data.PresetSame
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.ReverbRoom
import io.github.dragjon.eigentone.data.EqualLoudness
import io.github.dragjon.eigentone.dsp.GraphicEq
import io.github.dragjon.eigentone.data.LimiterSettings
import io.github.dragjon.eigentone.data.ShapeText
import io.github.dragjon.eigentone.data.ThemeMode
import io.github.dragjon.eigentone.data.Tone
import io.github.dragjon.eigentone.dsp.AutoEqParser
import io.github.dragjon.eigentone.dsp.Eq
import io.github.dragjon.eigentone.dsp.Filter
import io.github.dragjon.eigentone.dsp.FilterType
import io.github.dragjon.eigentone.engine.SpectrumAnalyser
import io.github.dragjon.eigentone.engine.readAtMost
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import io.github.dragjon.eigentone.data.PresetChanges
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.fillMaxHeight
import io.github.dragjon.eigentone.data.OutputKind
import io.github.dragjon.eigentone.data.OutputLevel
import androidx.compose.animation.togetherWith
import kotlin.math.log10
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.pow

/** Each tab's icon comes outlined, and filled for the tab in view, as Material's own tab bars do (user decision). */
private enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val filledIcon: Int) {
    EQ(R.string.ui_tab_eq, R.drawable.ic_tab_eq, R.drawable.ic_tab_eq_filled),
    SOUND(R.string.ui_tab_sound, R.drawable.ic_tab_sound, R.drawable.ic_tab_sound_filled),
    PRESETS(R.string.ui_tab_presets, R.drawable.ic_tab_presets, R.drawable.ic_tab_presets_filled),
    HEADPHONES(R.string.ui_tab_headphones, R.drawable.ic_tab_headphones, R.drawable.ic_tab_headphones_filled),
    SYSTEM(R.string.ui_tab_system, R.drawable.ic_tab_system, R.drawable.ic_tab_system),
}

@Composable
private fun listeningModeLabel(mode: ListeningMode) = stringResource(
    when (mode) {
        ListeningMode.NOISE_CANCELLING -> R.string.ui_mode_cancelling
        ListeningMode.TRANSPARENCY -> R.string.ui_mode_transparency
        ListeningMode.NORMAL -> R.string.ui_mode_off
    },
)

@Composable
private fun engineModeLabel(mode: EngineMode) = stringResource(
    when (mode) {
        EngineMode.AUTO -> R.string.ui_route_auto
        EngineMode.GLOBAL -> R.string.ui_route_global
        EngineMode.SESSIONS -> R.string.ui_route_per_app
    },
)

private const val MAX_FILTERS = 20
private const val MAX_IMPORT_BYTES = 256 * 1024
/** Room for thousands of presets: cut at 1 MB, a big library's own backup couldn't be read back. */
private const val MAX_BACKUP_BYTES = 16 * 1024 * 1024

/** Brief feedback for actions, shown by the screen's snackbar. */
internal val LocalSnackbar = compositionLocalOf<SnackbarHostState> { error("No snackbar host") }

/** Messages run on the app's scope, so one shown by a bar that then goes away, such as Undo after Discard, stays. */
internal val LocalSnackScope = compositionLocalOf<CoroutineScope> { error("No snackbar scope") }

/** Opens the guided listening test from anywhere in the main screens. */
private val LocalOpenFinder = compositionLocalOf<() -> Unit> { error("No finder") }

private val LocalOpenHearing = compositionLocalOf<() -> Unit> { error("No hearing check") }

private val LocalOpenRefine = compositionLocalOf<() -> Unit> { error("No refine") }

private const val SEARCH_FROM_PRESETS = 6

/** Just after the theme toggle's thumb has finished sliding, so recolouring the app never stalls it midway. */
private const val THEME_SWITCH_AFTER_MS = 260L
private const val TAB_SLIDE_MS = 240
/** How long a tab's icon takes to turn from outlined to filled. */
private const val TAB_ICON_FADE_MS = 100
/** The lit pill settles with barely any overshoot as it grows (calmed, user decision), and shrinks back quickly when left. */
private const val PILL_DAMPING = 0.85f
private const val PILL_SHRINK_MS = 120
/** How far a tab's icon dips as it fills in, and how much it bounces back. */
private const val ICON_DIP = 0.92f
private const val ICON_DAMPING = 0.7f
/** In a fade-through, how much of the time the old page takes to fade out before the new one fades in. */
private const val FADE_THROUGH_SPLIT = 0.35f
/** The size the new page grows from as it fades in. */
private const val FADE_THROUGH_SCALE = 0.96f

/** How long after the app appears the tabs not yet visited are built, so the opening isn't slowed by them. */
private const val TAB_PREBUILD_DELAY_MS = 400L
/** Short enough that the app is in reach soon after the welcome closes (user decision). */
internal const val OPEN_MS = 1000
/** When, as a share of the opening, the app starts to fade in behind the line. */
private const val OPEN_UNFOLD_AT = 0.52f
private const val OPEN_BARS = 41

/** How far through the window from [start] to [end] the progress is, from 0 to 1. */
private fun phase(progress: Float, start: Float, end: Float) = ((progress - start) / (end - start)).coerceIn(0f, 1f)

/**
 * The power-on drawn over the app as it opens: the lit line, two pulses ringing out from its middle, and a
 * spectrum that bursts out of the line from the centre outward, moves like live sound, then settles back
 * into the line, edges first, as the app fades in.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPowerOn(p: Float) {
    val centre = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
    val reach = kotlin.math.hypot(size.width, size.height) / 2f
    // Pulses.
    for (k in 0..1) {
        val r = phase(p, 0.02f + k * 0.13f, 0.6f + k * 0.13f)
        if (r > 0f && r < 1f) {
            drawCircle(
                Palette.Lit.copy(alpha = (1f - r) * 0.55f),
                radius = r * reach * 1.1f,
                center = centre,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = (1f + 3f * (1f - r)) * density),
            )
        }
    }
    // The line, brightest at the start and gone once the app is open.
    val lineAlpha = 1f - phase(p, OPEN_UNFOLD_AT, OPEN_UNFOLD_AT + 0.25f)
    drawLine(
        Palette.Lit.copy(alpha = lineAlpha),
        androidx.compose.ui.geometry.Offset(0f, centre.y),
        androidx.compose.ui.geometry.Offset(size.width, centre.y),
        strokeWidth = 3f * density,
    )
    // The spectrum.
    val rise = phase(p, 0.06f, 0.42f)
    val settle = phase(p, OPEN_UNFOLD_AT - 0.06f, 0.9f)
    val slot = size.width / OPEN_BARS
    val barWidth = slot * 0.55f
    val tallest = size.height * 0.26f
    for (i in 0 until OPEN_BARS) {
        // 0 in the middle, 1 at the edges.
        val distance = kotlin.math.abs(i - (OPEN_BARS - 1) / 2f) / ((OPEN_BARS - 1) / 2f)
        val up = ((rise * 1.5f - distance * 0.5f)).coerceIn(0f, 1f)
        val down = ((settle * 1.5f - (1f - distance) * 0.5f)).coerceIn(0f, 1f)
        val upEased = 1f - (1f - up) * (1f - up)
        // Moves like music: two waves at different speeds, louder in the middle, as bass and mids are.
        val motion = 0.55f + 0.45f * kotlin.math.sin(i * 0.9f + p * 22f) * kotlin.math.sin(i * 0.31f - p * 9f)
        val height = tallest * upEased * (1f - down) * motion * (1f - 0.55f * distance)
        if (height < 0.5f) continue
        val x = slot * i + (slot - barWidth) / 2f
        drawRoundRect(
            Palette.Lit.copy(alpha = 0.9f * (1f - down * 0.5f)),
            topLeft = androidx.compose.ui.geometry.Offset(x, centre.y - height),
            size = androidx.compose.ui.geometry.Size(barWidth, height * 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
        )
    }
}
private const val UNSAVED_BAR_ROOM_DP = 80
private const val NAV_EDGE_DP = 8

private val LocalOpenPresets = compositionLocalOf<() -> Unit> { error("No presets tab") }

private val LocalOpenPeaks = compositionLocalOf<() -> Unit> { error("No peak finder") }
private val LocalOpenCurves = compositionLocalOf<() -> Unit> { error("No curve comparison") }

private val LocalOpenConsole = compositionLocalOf<() -> Unit> { error("No debug console") }

private const val SOURCE_URL = "https://github.com/Dragjon/eigentone"

private val LocalOpenSweep = compositionLocalOf<() -> Unit> { error("No sweep") }

private val LocalOpenCompare = compositionLocalOf<() -> Unit> { error("No comparison") }

/** Opens the faders across the whole screen. */
private val LocalOpenFaders = compositionLocalOf<() -> Unit> { error("No expanded faders") }

/** Opens the shape library from the graphic EQ. */
private val LocalOpenShapes =compositionLocalOf<() -> Unit> { error("No shape library") }

/** Opens Studio's library from the Space section. */
internal val LocalOpenStudio = compositionLocalOf<() -> Unit> { error("No Studio library") }

@Composable
fun EigentoneApp(onSetEnabled: (Boolean) -> Unit) {
    val state by Repo.state.collectAsStateWithLifecycle()
    val status by Repo.status.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.EQ) }
    // Settings opens from the top bar, so Back returns to whichever tab it was opened from.
    var beforeSettings by rememberSaveable { mutableStateOf(Tab.EQ) }
    // Each tab has its own position. Moving to one starts it at the top; Back from Settings returns to where you were.
    val scrolls: Map<Tab, ScrollState> = Tab.entries.associateWith { rememberScrollState() }
    val tabScope = rememberCoroutineScope()
    val toggleSettings = {
        if (tab == Tab.SYSTEM) {
            tab = beforeSettings
        } else {
            beforeSettings = tab
            tabScope.launch { scrolls.getValue(Tab.SYSTEM).scrollTo(0) }
            tab = Tab.SYSTEM
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val appContext = LocalContext.current
    LaunchedEffect(state.favorites, state.presets) {
        val available = BuiltIns.all + state.presets
        withContext(Dispatchers.Default) {
            PresetShortcuts.update(appContext, PresetOrganiser.shortcuts(state, available))
        }
    }
    var finding by rememberSaveable { mutableStateOf(false) }
    var refining by rememberSaveable { mutableStateOf(false) }
    var browsingShapes by rememberSaveable { mutableStateOf(false) }
    var browsingStudio by rememberSaveable { mutableStateOf(false) }
    var checkingHearing by rememberSaveable { mutableStateOf(false) }
    var comparing by rememberSaveable { mutableStateOf(false) }
    var sweeping by rememberSaveable { mutableStateOf(false) }
    var findingPeaks by rememberSaveable { mutableStateOf(false) }
    var consoleOpen by rememberSaveable { mutableStateOf(false) }
    var expandingFaders by rememberSaveable { mutableStateOf(false) }
    var comparingCurves by rememberSaveable { mutableStateOf(false) }

    val pages = androidx.compose.runtime.saveable.rememberSaveableStateHolder()

    // Which full screen is open over the app, if any. Each slides in from the right and back out the way it came.
    val screen = when {
        expandingFaders -> Overlay.FADERS
        findingPeaks -> Overlay.PEAKS
        consoleOpen -> Overlay.CONSOLE
        sweeping -> Overlay.SWEEP
        comparing -> Overlay.COMPARE
        checkingHearing -> Overlay.HEARING
        finding -> Overlay.FINDER
        refining -> Overlay.REFINE
        browsingShapes -> Overlay.SHAPES
        browsingStudio -> Overlay.STUDIO
        comparingCurves -> Overlay.CURVES
        // After the tools above, so Find your sound opens over the welcome and returns to it.
        !state.welcomeDone -> Overlay.WELCOME
        else -> null
    }
    AnimatedContent(
        targetState = screen,
        // The app's own page behind every change of screen, so a cross-fade never shows the window beneath, which
        // follows the phone's light or dark setting rather than Eigentone's and flashed through (user decision).
        modifier = Modifier.background(Palette.Background),
        transitionSpec = {
            // The landscape faders turn the phone, which a slide would only make look broken. The welcome closes
            // into the line the app then opens out of, so that change needs no transition of its own either.
            if (initialState == Overlay.FADERS || targetState == Overlay.FADERS ||
                (initialState == Overlay.WELCOME && targetState == null)
            ) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (targetState != null && initialState == null || targetState == Overlay.WELCOME) {
                (slideInHorizontally(screenSlide()) { it } + fadeIn(screenFade())) togetherWith
                    (slideOutHorizontally(screenSlide()) { -it / 4 } + fadeOut(screenFade()))
            } else {
                (slideInHorizontally(screenSlide()) { -it / 4 } + fadeIn(screenFade())) togetherWith
                    (slideOutHorizontally(screenSlide()) { it } + fadeOut(screenFade()))
            }
        },
        label = "screen",
    ) { shown ->
    when (shown) {
        Overlay.FADERS -> ExpandedFaders(onClose = { expandingFaders = false })
        Overlay.PEAKS -> PeakFinderScreen(onClose = { findingPeaks = false })
        Overlay.CONSOLE -> DebugConsoleScreen(onClose = { consoleOpen = false })
        Overlay.SWEEP -> SweepScreen(onClose = { sweeping = false })
        Overlay.COMPARE -> CompareScreen(onSetEnabled = onSetEnabled, onClose = { comparing = false })
        Overlay.HEARING -> HearingScreen(onClose = { checkingHearing = false })
        Overlay.FINDER -> FinderScreen(onSetEnabled = onSetEnabled, onClose = { finding = false })
        Overlay.REFINE -> RefineScreen(onSetEnabled = onSetEnabled, onClose = { refining = false })
        Overlay.SHAPES -> ShapeBrowser(onClose = { browsingShapes = false })
        Overlay.STUDIO -> StudioLibraryScreen(onClose = { browsingStudio = false })
        Overlay.CURVES -> CurveCompareScreen(onClose = { comparingCurves = false })
        Overlay.WELCOME -> WelcomeScreen(onSetEnabled = onSetEnabled, onFindSound = { finding = true })
        // What was open or chosen on the app's pages is kept while a tool covers them, and is there on coming back.
        null -> pages.SaveableStateProvider("app") { AppScreen(state, status, tab, { tab = it }, beforeSettings, { beforeSettings = it }, scrolls, tabScope, toggleSettings, snackbar, onSetEnabled,
            open = OverlayOpeners(
                finder = { finding = true },
                refine = { refining = true },
                shapes = { browsingShapes = true },
                studio = { browsingStudio = true },
                hearing = { checkingHearing = true },
                compare = { comparing = true },
                sweep = { sweeping = true },
                peaks = { findingPeaks = true },
                console = { consoleOpen = true },
                faders = { expandingFaders = true },
                curves = { comparingCurves = true },
            ),
        ) }
    }
    }
}

private enum class Overlay { FADERS, PEAKS, CONSOLE, SWEEP, COMPARE, HEARING, FINDER, REFINE, SHAPES, STUDIO, CURVES, WELCOME }

/** Opens each full screen; passed down, since the screens are chosen above the app's own content. */
private class OverlayOpeners(
    val finder: () -> Unit,
    val refine: () -> Unit,
    val shapes: () -> Unit,
    val studio: () -> Unit,
    val hearing: () -> Unit,
    val compare: () -> Unit,
    val sweep: () -> Unit,
    val peaks: () -> Unit,
    val console: () -> Unit,
    val faders: () -> Unit,
    val curves: () -> Unit,
)

// Decelerating from full speed, so a page moves on the very first frame after the tap rather than easing in.
private fun <T> screenSlide() = tween<T>(SCREEN_MS, easing = androidx.compose.animation.core.LinearOutSlowInEasing)
private fun <T> screenFade() = tween<T>(SCREEN_MS / 2)
private const val SCREEN_MS = 300

/** The app itself: the bars, the strip, and the tab that's open. */
@Composable
private fun AppScreen(
    state: AppState,
    status: EngineStatus,
    tab: Tab,
    setTab: (Tab) -> Unit,
    beforeSettings: Tab,
    setBeforeSettings: (Tab) -> Unit,
    scrolls: Map<Tab, ScrollState>,
    tabScope: CoroutineScope,
    toggleSettings: () -> Unit,
    snackbar: SnackbarHostState,
    onSetEnabled: (Boolean) -> Unit,
    open: OverlayOpeners,
) {

    // The tour runs on the Equaliser tab, scrolled so the control it points at is in view.
    val tourStop = Tour.stop
    val screenHeight = with(LocalDensity.current) { androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val navRoom = with(LocalDensity.current) { 140.dp.toPx() }
    LaunchedEffect(tourStop) {
        if (tourStop == null) return@LaunchedEffect
        if (tab != Tab.EQ) setTab(Tab.EQ)
        when (tourStop) {
            TourStop.FADERS -> {
                kotlinx.coroutines.delay(60)
                val r = Tour.anchors[tourStop] ?: return@LaunchedEffect
                val over = r.bottom - (screenHeight - navRoom)
                if (over > 0f) scrolls.getValue(Tab.EQ).animateScrollBy(over)
            }
            TourStop.POWER -> scrolls.getValue(Tab.EQ).animateScrollTo(0)
            else -> Unit
        }
    }

    // Straight after the welcome, the app powers on out of the lit line it closed into: a pulse rings out,
    // a spectrum bursts from the line, and the app fades in as the bars settle back into it.
    // Straight after the welcome it carries on from wherever the welcome's last page had played it to.
    val opening = remember { Animatable(if (openingFromWelcome.value) openingFrom.value else 1f) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        if (openingFromWelcome.value) {
            launch {
                kotlinx.coroutines.delay(((OPEN_UNFOLD_AT - opening.value).coerceAtLeast(0f) * OPEN_MS).toLong())
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            }
            opening.animateTo(1f, tween(((1f - opening.value) * OPEN_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
            openingFromWelcome.value = false
            // A new user goes straight on to the tour of the screen they've just arrived at.
            if (!Repo.state.value.tourSeen) Tour.start()
        }
    }
    // Back, or a tap anywhere outside the strip, closes its drawer. The tap still does what it was for,
    // such as switching tab, so closing the drawer never costs an extra tap.
    androidx.activity.compose.BackHandler(enabled = StripDrawer.open) { StripDrawer.open = false }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!StripDrawer.open || StripDrawer.bounds.contains(down.position)) return@awaitEachGesture
                    StripDrawer.open = false
                }
            }
            .drawWithContent {
                val p = opening.value
                if (p >= 1f) {
                    drawContent()
                    return@drawWithContent
                }
                drawRect(Palette.Background)
                drawContent()
                drawPowerOn(p)
            }
            .graphicsLayer {
                val unfold = phase(opening.value, OPEN_UNFOLD_AT, 1f)
                // The app fades up in place as the line and bars die away, quickly at first and settling gently.
                alpha = 1f - (1f - unfold) * (1f - unfold) * (1f - unfold)
            },
    ) {
    CompositionLocalProvider(
        LocalSnackbar provides snackbar,
        LocalSnackScope provides tabScope,
        LocalOpenFinder provides open.finder,
        LocalOpenRefine provides open.refine,
        LocalOpenShapes provides open.shapes,
        LocalOpenStudio provides open.studio,
        LocalOpenHearing provides open.hearing,
        LocalOpenCompare provides open.compare,
        LocalOpenSweep provides open.sweep,
        LocalOpenPeaks provides open.peaks,
        LocalOpenConsole provides open.console,
        LocalOpenFaders provides open.faders,
        LocalOpenCurves provides open.curves,
        LocalOpenPresets provides {
            tabScope.launch { scrolls.getValue(Tab.PRESETS).scrollTo(0) }
            setTab(Tab.PRESETS)
        },
        // A row in the strip's drawer goes to the tab and section where that effect is set.
        LocalOpenEffect provides { name ->
            // The audio chain in Settings reaches every stage's setting through here too.
            val (target, section) = when (name) {
                "Night", "Level" -> Tab.SYSTEM to R.string.ui_dynamics
                "Input", "Limiter" -> Tab.SYSTEM to R.string.ui_level
                "Shell" -> Tab.SYSTEM to R.string.ui_shell_access
                "Chain" -> Tab.SYSTEM to R.string.ui_chain
                "AppVolume" -> Tab.SYSTEM to R.string.ui_app_volume
                "LeaveAlone" -> Tab.SYSTEM to R.string.ui_leave_alone
                "PerApp" -> Tab.PRESETS to R.string.ui_per_app_presets
                "Quiet" -> Tab.HEADPHONES to R.string.ui_quiet_listening
                "Ears", "Balance" -> Tab.HEADPHONES to R.string.ui_your_ears
                "Correction" -> Tab.HEADPHONES to R.string.ui_hp_correction
                "Codec" -> Tab.HEADPHONES to R.string.ui_bluetooth
                "Device" -> Tab.HEADPHONES to null
                "EQ" -> Tab.EQ to null
                "Tone" -> Tab.SOUND to R.string.ui_tone
                "Comp" -> Tab.SOUND to R.string.ui_compressor
                "Tame" -> Tab.SOUND to R.string.ui_dynamic_eq
                else -> Tab.SOUND to R.string.ui_space
            }
            // Space is long, so its effects stop at their own row rather than at the section's heading.
            SectionFocus.row = when (name) {
                "Width", "Surround" -> "Width"
                "Crossfeed", "Mono", "Studio", "Reverb" -> name
                else -> null
            }
            if (target == Tab.SYSTEM && tab != Tab.SYSTEM) setBeforeSettings(tab)
            if (target != tab) tabScope.launch { scrolls.getValue(target).scrollTo(0) }
            setTab(target)
            SectionFocus.request = section?.let { appText(it) }
        },
    ) {
        Scaffold(
            containerColor = Palette.Background,
            topBar = { TopBar(state, status, showCurve = tab != Tab.EQ, settingsOpen = tab == Tab.SYSTEM, onSettings = toggleSettings, onSetEnabled) },
            bottomBar = {
                // The tabs float in a rounded, frosted pill, matching the strip at the top (user decision), over a band
                // that tints in towards the bottom of the screen, so the page fades away rather than ending at an edge.
                // The band is a plain tint: a blur that grew towards the bottom cost about 8 ms a frame on a Galaxy A54
                // and was liked less (user decision). Phones before Android 12 can't blur, so there the pill is a tint too.
                val barColour = Palette.Bar
                Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(barColour.copy(alpha = 0f), barColour.copy(alpha = TAB_BAR_ALPHA)),
                            ),
                        ),
                )
                Box(Modifier.fillMaxWidth().padding(top = TAB_BAND_FADE_DP.dp)) {
                // From the pill's top down to the screen's edge, beside and below it, taps stop here rather than
                // reaching the page behind, so one that just misses a tab doesn't press a button under the bar (tester
                // feedback). The fade above still lets the page be tapped and scrolled. It sits behind the tabs rather
                // than around them: around them, it swallowed their own touches, and a tap that moved at all, as a
                // finger's does, was taken for a drag and lost (user report).
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        },
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        // As far from the bottom as from the sides, counting the gesture bar's own room, rather than a
                        // gap on top of it, which left the pill floating about twice as high as it sat from the sides
                        // (user report, Galaxy A54).
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = TAB_PILL_INSET_DP.dp)))
                        .padding(start = TAB_PILL_INSET_DP.dp, end = TAB_PILL_INSET_DP.dp),
                ) {
                // Settings lives in the top bar, which leaves the bottom for the four everyday tabs. They share
                // the width equally, with labels of similar length, so the spacing is even edge to edge.
                Row(
                    Modifier
                        .fillMaxWidth()
                        // Softer by day, where a shadow on white reads far stronger than on the dark page (tester feedback).
                        .shadow(
                            (if (Palette.dark) TAB_PILL_SHADOW_DP else TAB_PILL_SHADOW_LIGHT_DP).dp,
                            TabPillShape,
                            ambientColor = Color.Black.copy(alpha = if (Palette.dark) 1f else LIGHT_SHADOW_ALPHA),
                            spotColor = Color.Black.copy(alpha = if (Palette.dark) 1f else LIGHT_SHADOW_ALPHA),
                        )
                        .clip(TabPillShape)
                        // Clear lets more of the page show through, so the pill reads as floating over it.
                        .glass(barColour)
                        // A faint outline gives the pill a crisp edge against the dark page (user decision).
                        .border(1.dp, Palette.Line.copy(alpha = 0.6f), TabPillShape)
                        // Room above and below the tabs to roughly match the room at their sides, so the bar doesn't feel squeezed.
                        .padding(horizontal = 4.dp, vertical = TAB_BAR_PAD_DP.dp)
                        .tourTarget(TourStop.TABS)
                        .selectableGroup(),
                ) {
                    val navOutput by Repo.output.collectAsStateWithLifecycle()
                    Tab.entries.filter { it != Tab.SYSTEM }.forEach { t ->
                        NavItem(t, selected = tab == t, device = navOutput.kind.takeIf { t == Tab.HEADPHONES }, modifier = Modifier.weight(1f)) {
                            // Moving to a tab starts it at the top, and tapping the one already open scrolls it back up.
                            if (tab == t) {
                                tabScope.launch { scrolls.getValue(t).animateScrollTo(0) }
                            } else {
                                tabScope.launch { scrolls.getValue(t).scrollTo(0) }
                                setTab(t)
                            }
                        }
                    }
                }
                }
                }
                }
            },
        ) { padding ->
            // Android's predictive back (MD3 audit): as Back is swiped, Settings shrinks towards the swipe's edge and the
            // page it opened over shows beneath, so where Back leads is seen before letting go. Let go to return, or
            // swipe back out to stay.
            var backProgress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
            var backFromLeft by remember { mutableStateOf(true) }
            androidx.activity.compose.PredictiveBackHandler(enabled = tab == Tab.SYSTEM && !StripDrawer.open) { events ->
                try {
                    events.collect { event ->
                        backFromLeft = event.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT
                        backProgress = event.progress
                    }
                    setTab(beforeSettings)
                    // Kept shrunk while it fades away, then made ready for next time.
                    tabScope.launch {
                        kotlinx.coroutines.delay(TAB_SLIDE_MS.toLong())
                        backProgress = 0f
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    backProgress = 0f
                    throw e
                }
            }
            // Back from Effects, Presets or the device tab goes to the Equaliser, the app's home, and only Back from
            // there leaves the app (user decision). Settings keeps returning to the page it opened over, above. An open
            // drawer still closes first.
            androidx.activity.compose.BackHandler(enabled = tab != Tab.EQ && tab != Tab.SYSTEM && !StripDrawer.open) {
                setTab(Tab.EQ)
            }
            var pageOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            var pageSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
            // The page runs on under both bars, which fade into it, so these keep its content clear of them.
            val topInset = padding.calculateTopPadding()
            val bottomInset = padding.calculateBottomPadding()
            // Floating notes sit just above the tab pill, not above the fade band over it, so they keep their usual gap.
            val barsInset = (bottomInset - TAB_BAND_FADE_DP.dp).coerceAtLeast(0.dp)
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        pageOrigin = it.positionInRoot()
                        pageSize = androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())
                    }
                    // Sees each touch first and leaves it be, so a tap away from the faders lets the chosen one go.
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            FaderFocus.touched(down.position + pageOrigin)
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                // The strip's band height, so each page starts below it and then scrolls up under it.
                var stripBandPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                val stripBand = with(androidx.compose.ui.platform.LocalDensity.current) { stripBandPx.toDp() }
                // Every tab stays built once made, so a switch only slides pages rather than first building one.
                // The rest are built shortly after the app appears, one at a time, so opening stays quick.
                var built by remember { mutableStateOf(setOf(tab)) }
                LaunchedEffect(Unit) {
                    androidx.compose.runtime.snapshotFlow { opening.value >= 1f }.first { it }
                    kotlinx.coroutines.delay(TAB_PREBUILD_DELAY_MS)
                    Tab.entries.forEach { t ->
                        if (t in built) return@forEach
                        built = built + t
                        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                    }
                }
                // What each page last showed while in view. A page out of view keeps it, so changes elsewhere,
                // such as a fader being dragged, don't make the hidden pages redo their work.
                val lastSeen = remember { HashMap<Tab, Pair<AppState, EngineStatus>>() }
                // Tabs slide towards where they sit in the bar, so moving right slides the page left, and back.
                val pages = androidx.compose.animation.core.updateTransition(tab, label = "tab")
                // The pages alone are what the glass surfaces show frosted beneath them; the strip and notes, drawn
                // after, are glass themselves.
                Box(Modifier.fillMaxSize().hazeSource(GlassHaze, GLASS_PAGE_Z), contentAlignment = Alignment.TopCenter) {
                Tab.entries.forEach { t ->
                    if (t !in built && t != tab) return@forEach
                    androidx.compose.runtime.key(t) {
                        val presence = pages.animateFloat(
                            transitionSpec = { tween(TAB_SLIDE_MS, easing = LinearOutSlowInEasing) },
                            label = "page",
                        ) { if (it == t) 1f else 0f }
                        val seen = if (t == tab) (state to status).also { lastSeen[t] = it } else lastSeen.getOrPut(t) { state to status }
                        val shownNow = remember(t) { { pages.targetState == t } }
                        val pageScroll = remember(t) {
                            PageScroll(scrolls.getValue(t)) { androidx.compose.ui.geometry.Rect(pageOrigin, pageSize) }
                        }
                        CompositionLocalProvider(
                            LocalPageShown provides shownNow,
                            LocalTopCover provides topInset + stripBand + PAGE_TOP_DP.dp,
                            LocalBottomCover provides bottomInset,
                            LocalPageScroll provides pageScroll,
                        ) {
                            // The whole width scrolls, so the space beside the page works too, as on a tablet or in landscape.
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    // Out of view, the page isn't read out.
                                    .then(if (t == tab) Modifier else Modifier.clearAndSetSemantics { })
                                    // A page out of view stays laid out and drawn just past the edge of the screen, where it
                                    // can't be touched, so bringing it into view only slides it rather than drawing it anew.
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(constraints)
                                        layout(placeable.width, placeable.height) {
                                            val inView = t == pages.targetState || presence.value > 0f ||
                                                (t == beforeSettings && pages.targetState == Tab.SYSTEM && backProgress > 0f)
                                            placeable.place(if (inView) 0 else placeable.width * 2, 0)
                                        }
                                    }
                                    .graphicsLayer {
                                        val p = presence.value
                                        val entering = t == pages.targetState
                                        if (pages.targetState == Tab.SYSTEM || pages.currentState == Tab.SYSTEM) {
                                            // Settings opens from the gear rather than sitting beside the tabs, so it fades
                                            // through instead of sliding, which would place it to the right of the last tab
                                            // (user decision). The old page fades out first, then Settings fades in while
                                            // growing very slightly, and the reverse on the way back.
                                            translationX = 0f
                                            val arriving = ((p - FADE_THROUGH_SPLIT) / (1f - FADE_THROUGH_SPLIT)).coerceIn(0f, 1f)
                                            alpha = if (entering) arriving else ((p - (1f - FADE_THROUGH_SPLIT)) / FADE_THROUGH_SPLIT).coerceIn(0f, 1f)
                                            val scale = if (entering) FADE_THROUGH_SCALE + (1f - FADE_THROUGH_SCALE) * arriving else 1f
                                            scaleX = scale
                                            scaleY = scale
                                            val back = backProgress
                                            if (back > 0f) {
                                                if (t == Tab.SYSTEM) {
                                                    // Material's back motion: down to 90%, edging away from the swipe.
                                                    val shrink = 1f - BACK_SHRINK * back
                                                    scaleX = shrink
                                                    scaleY = shrink
                                                    translationX = (if (backFromLeft) 1f else -1f) * BACK_SHIFT * size.width * back
                                                } else if (t == beforeSettings) {
                                                    alpha = maxOf(alpha, back)
                                                }
                                            }
                                        } else {
                                            val sign = if (pages.targetState.ordinal >= pages.currentState.ordinal) 1f else -1f
                                            translationX = (if (entering) sign else -sign) * (1f - p) * size.width / 3f
                                            // Fades over the first half: the new page arrives quickly, the old one leaves quickly.
                                            alpha = if (entering) (p * 2f).coerceAtMost(1f) else ((p - 0.5f) * 2f).coerceIn(0f, 1f)
                                            scaleX = 1f
                                            scaleY = 1f
                                        }
                                    }
                                    .verticalScroll(scrolls.getValue(t)),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Column(
                                    Modifier
                                        .widthIn(max = 640.dp)
                                        .fillMaxWidth()
                                        // Room at the end, so the last setting can scroll clear of the floating save bar.
                                        .padding(start = 16.dp, end = 16.dp, top = topInset + stripBand + PAGE_TOP_DP.dp, bottom = bottomInset + UNSAVED_BAR_ROOM_DP.dp),
                                    verticalArrangement = SectionSpacing,
                                ) {
                                    when (t) {
                                        Tab.EQ -> EqTab(seen.first)
                                        Tab.SOUND -> SoundTab(seen.first)
                                        Tab.PRESETS -> PresetsTab(seen.first)
                                        Tab.HEADPHONES -> HeadphonesTab(seen.first)
                                        Tab.SYSTEM -> SystemTab(seen.first, seen.second)
                                    }
                                }
                            }
                        }
                    }
                }
                }
                // The status strip floats over the top of the page (tester feedback): the page scrolls on up under it,
                // seen faintly through a band of the page colour that fades away below the strip.
                val stripFade = Palette.Bar
                // One frosting from the top of the screen down behind the strip, under the top bar, which is clear, and
                // fading out below the strip. Two frostings, the bar's and one below it, each blurred only their own
                // part of the page, so a sharp line showed where they met (tester feedback).
                val topPx = with(androidx.compose.ui.platform.LocalDensity.current) { topInset.toPx() }
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(topInset + stripBand)
                        .hazeEffect(GlassHaze, glassStyle(stripFade)) {
                            // The page alone, not the bars drawn over it.
                            canDrawArea = { it.zIndex < GLASS_BARS_Z }
                            inputScale = GLASS_INPUT_SCALE
                            val total = (topPx + stripBandPx).coerceAtLeast(1f)
                            val barEnd = (topPx / total).coerceIn(0f, 1f)
                            mask = androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to Color.Black,
                                barEnd to Color.Black,
                                barEnd + (1f - barEnd) * 0.45f to Color.Black.copy(alpha = BAR_EDGE_ALPHA),
                                1f to Color.Transparent,
                            )
                        },
                )
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = topInset)
                        .onSizeChanged { stripBandPx = it.height }
                        // Beside the strip too, as the bar above it.
                        .holdsTouches()
                        // Shown through a menu over it, and frosted itself over the page alone.
                        .hazeSource(GlassHaze, GLASS_BARS_Z)
                        .tourTarget(TourStop.STRIP),
                ) {
                    LiveStrip(state, showCurve = tab != Tab.EQ)
                }
                // Floats over the page rather than sitting in it, so appearing can never move anything,
                // such as a fader under a finger that's still dragging it.
                val savedVersion = Repo.allPresets(state).firstOrNull { it.id == state.current.id }
                // Shown as an example while the tour explains it, so that stop has something to point at.
                val touring = Tour.stop == TourStop.SAVE
                val unsaved = PresetSame.edited(savedVersion, state.current) || touring
                // Kept while the bar slides away, so it leaves showing what it said rather than going blank.
                var lastSaved by remember { mutableStateOf(savedVersion) }
                if (unsaved) lastSaved = savedVersion ?: state.current
                // The device tab's own changes, which live outside presets, wait to be saved the same way.
                val deviceSaved by Repo.deviceSaved.collectAsStateWithLifecycle()
                var lastDeviceSaved by remember { mutableStateOf(deviceSaved) }
                if (deviceSaved != null) lastDeviceSaved = deviceSaved
                // Each bar's height, so a message can sit just above whichever bars are showing.
                var deviceBarPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                var unsavedBarPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = barsInset)
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(BAR_GAP_DP.dp),
                ) {
                    // Rises from the bottom when there's something to save, and sinks back the same way.
                    // While the preset has changes too, its bar carries both, so there's one bar rather than two
                    // stacked (tester feedback).
                    AnimatedVisibility(
                        visible = deviceSaved != null && !unsaved,
                        enter = slideInVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(SCREEN_MS)),
                        exit = slideOutVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(SCREEN_MS)),
                    ) {
                        Box(Modifier.onSizeChanged { deviceBarPx = it.height }) {
                            lastDeviceSaved?.let { DeviceUnsavedBar(state, it) }
                        }
                    }
                    AnimatedVisibility(
                        visible = unsaved,
                        enter = slideInVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(SCREEN_MS)),
                        exit = slideOutVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(SCREEN_MS)),
                        modifier = Modifier.tourTarget(TourStop.SAVE),
                    ) {
                        Box(Modifier.onSizeChanged { unsavedBarPx = it.height }) {
                            lastSaved?.let { UnsavedBar(state, it, device = deviceSaved) }
                        }
                    }
                }
                // Messages wear the same card as the save bars and sit just above whichever are showing. They're
                // apart from the bars' own layout and glide to their new place on the bars' own curve and time, so a
                // bar sliding away carries the message smoothly down rather than dropping it once the bar has gone.
                val density = androidx.compose.ui.platform.LocalDensity.current
                val deviceBarShown = deviceSaved != null && !unsaved
                val barsPx = (if (deviceBarShown) deviceBarPx else 0) + (if (unsaved) unsavedBarPx else 0)
                val barsCount = (if (deviceBarShown) 1 else 0) + (if (unsaved) 1 else 0)
                val noticeLift by androidx.compose.animation.core.animateDpAsState(
                    with(density) { barsPx.toDp() } + BAR_GAP_DP.dp * barsCount,
                    tween(SCREEN_MS, easing = FastOutSlowInEasing),
                    label = "noticeLift",
                )
                NoticeHost(
                    snackbar,
                    longer = state.longNotices,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = barsInset)
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .padding(bottom = noticeLift),
                )
            }
        }
    }
    TourOverlay()
    }
}

/** One bottom tab: a lit pill behind the icon when chosen, and the name below. */
@Composable
private fun NavItem(tab: Tab, selected: Boolean, device: OutputKind? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // The whole tab takes the touch, but the press ripples inside the rounded pill, as Android's own tabs do,
    // rather than as a tight box around the narrow tab.
    val presses = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier
            .selectable(selected = selected, interactionSource = presses, indication = null, role = Role.Tab, onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Lit icon and word on a faint tint of the colour, quiet like the rest of the app (user decision).
        val tint = if (selected) Palette.LitBright else Palette.TextDim
        // Chosen, the lit pill grows out from the middle with a little give, and shrinks back when left, as the tab
        // bars in WhatsApp and Telegram do (user decision).
        val grow by androidx.compose.animation.core.animateFloatAsState(
            if (selected) 1f else 0f,
            if (selected) {
                androidx.compose.animation.core.spring(dampingRatio = PILL_DAMPING, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium)
            } else {
                tween(PILL_SHRINK_MS)
            },
            label = "tabPill",
        )
        // The icon dips a little as it fills in and springs back, so the change reads as a press.
        val bump = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(selected) {
            if (selected) {
                bump.snapTo(ICON_DIP)
                bump.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = ICON_DAMPING, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium))
            }
        }
        val pillColour = Palette.LitFill.copy(alpha = QUIET_TINT)
        // The device tab's icon sits over the pill rather than in it, so its change animation isn't clipped.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = bump.value
                scaleY = bump.value
            },
        ) {
            Box(
                Modifier
                    .size(width = 64.dp, height = 32.dp)
                    .drawBehind {
                        val w = size.width * grow.coerceAtLeast(0f)
                        if (w > 0.5f) {
                            drawRoundRect(
                                pillColour,
                                topLeft = androidx.compose.ui.geometry.Offset((size.width - w) / 2f, 0f),
                                size = androidx.compose.ui.geometry.Size(w, size.height),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
                                alpha = grow.coerceIn(0f, 1f),
                            )
                        }
                    }
                    .clip(Corner.medium)
                    .indication(presses, androidx.compose.material3.ripple()),
                contentAlignment = Alignment.Center,
            ) {
                // The label below already names the tab for screen readers. Filled while the tab is in view.
                if (device == null) {
                    androidx.compose.animation.Crossfade(selected, animationSpec = tween(TAB_ICON_FADE_MS), label = "tabIcon") { on ->
                        Icon(painterResource(if (on) tab.filledIcon else tab.icon), contentDescription = null, tint = tint)
                    }
                }
            }
            if (device != null) DeviceTabIcon(device, tint = tint, ring = Palette.Lit, filled = selected)
        }
        val label = stringResource(device?.tabLabel() ?: tab.label)
        androidx.compose.animation.AnimatedContent(
            targetState = label,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(220, delayMillis = 200)) + androidx.compose.animation.slideInVertically(tween(260, delayMillis = 200)) { it / 2 })
                    .togetherWith(androidx.compose.animation.fadeOut(tween(180)) + androidx.compose.animation.slideOutVertically(tween(200)) { -it / 2 })
            },
            label = "deviceLabel",
        ) { text ->
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Palette.Text else Palette.TextDim,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = 4.dp),
        )
        }
    }
}

/** Stays on screen, so power and Bypass are always one tap away. */
@Composable
private fun TopBar(
    state: AppState,
    status: EngineStatus,
    showCurve: Boolean,
    settingsOpen: Boolean,
    onSettings: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
) {
    // Here because the strip below always shows the live spectrum. It still stops when the app is closed.
    AnalyserEffect(state.analyser)
    // The strip floats on the page below the bar rather than sitting in it (tester feedback).
    // Shown through a menu over it.
    Column(Modifier.fillMaxWidth().hazeSource(GlassHaze, GLASS_BARS_Z).holdsTouches()) {
    Column(
        Modifier
            .fillMaxWidth()
            // Clear: the page's one top frosting lies beneath it and carries on down behind the strip, so there's no
            // line where the bar ends (tester feedback).
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val quickPresets = remember(state.current.id, state.favorites, state.presets) {
            PresetOrganiser.quickKeys(state, BuiltIns.all + state.presets)
        }
        PresetSwitcher(
            label = statusLine(state, status),
            problem = state.enabled && (status.error != null || !status.hasControl),
            presets = quickPresets,
            currentId = state.current.id,
            favorites = state.favorites,
            onPick = Repo::loadPreset,
            onAll = LocalOpenPresets.current,
            modifier = Modifier
                .weight(1f)
                .tourTarget(TourStop.PRESETS),
        ) {
            // The version beside the name, small and quiet, so which build is running is plain at a glance.
            val context = LocalContext.current
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            }
            // Neither wraps: when the bar is tight the version is clipped rather than pushed into the name.
            Row {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = Palette.Text,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline(),
                )
                // Left out with Large or Larger text, where there's no room for it beside the name (tester feedback).
                if (version.isNotEmpty() && state.textScale <= 1.0) {
                    // Shown whole or not at all: where the bar is tight it shrinks a little, and if it still doesn't
                    // fit it's hidden, rather than clipped to a wrong-looking "0.44." (tester feedback).
                    val full = MaterialTheme.typography.labelMedium.fontSize
                    var scale by remember(version) { mutableFloatStateOf(1f) }
                    var fits by remember(version) { mutableStateOf(true) }
                    Text(
                        version,
                        style = Readout.copy(fontSize = full * scale),
                        color = Palette.TextDim,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        onTextLayout = { layout ->
                            if (layout.hasVisualOverflow) {
                                if (scale > VERSION_MIN_SCALE) scale = (scale - VERSION_SCALE_STEP).coerceAtLeast(VERSION_MIN_SCALE) else fits = false
                            }
                        },
                        modifier = Modifier
                            .alignByBaseline()
                            .weight(1f, fill = false)
                            .padding(start = 6.dp)
                            .graphicsLayer { alpha = if (fits) 1f else 0f },
                    )
                }
            }
        }
        // Even gaps: version, Bypass, switch and settings sit 12 dp apart (the settings icon carries its own 12 dp).
        Row(Modifier.padding(start = 8.dp).tourTarget(TourStop.POWER), verticalAlignment = Alignment.CenterVertically) {
            if (state.enabled) BypassButton(state.bypass)
            val view = androidx.compose.ui.platform.LocalView.current
            // A shell in the thumb while shell access is running, so it's plain at a glance whether Studio, crossfeed
            // and the rest can work. It isn't an effect, so it stays out of the strip (user decision).
            val shell by io.github.dragjon.eigentone.engine.MonoSwitch.status.collectAsStateWithLifecycle()
            val shellRunning = shell.stageReady
            val shellWords = stringResource(R.string.ui_power_shell_running)
            Switch(
                // In the second accent, since it's the switch that matters most (user decision).
                colors = switchColors(accent = true),
                checked = state.enabled,
                thumbContent = if (shellRunning) {
                    { Icon(painterResource(R.drawable.ic_shell), contentDescription = null, modifier = Modifier.size(androidx.compose.material3.SwitchDefaults.IconSize)) }
                } else {
                    null
                },
                // Felt as well as seen, since it's the switch that matters most.
                onCheckedChange = { on ->
                    Haptics.toggle(view, on)
                    onSetEnabled(on)
                },
                modifier = Modifier
                    .litGlow(state.enabled && !state.bypass && leftAloneNow() == null)
                    .padding(start = 8.dp)
                    // Said with the name, so the switch's own on or off is still read as its state.
                    .semantics { contentDescription = if (shellRunning) "Eigentone, $shellWords" else "Eigentone" },
            )
        }
        // The gear turns as Settings opens, and turns back as it closes (tester feedback).
        val gearTurn by androidx.compose.animation.core.animateFloatAsState(
            if (settingsOpen) GEAR_TURN_DEG else 0f,
            androidx.compose.animation.core.tween(GEAR_TURN_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "gear",
        )
        IconButton(onClick = onSettings) {
            Icon(
                // Filled while Settings is open, as the tabs' icons are while they're in view.
                if (settingsOpen) Icons.Filled.Settings else Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.ui_tab_system),
                tint = if (settingsOpen) Palette.Lit else Palette.TextDim,
                // The tour outlines the gear itself rather than its whole touch area, which would reach the switch.
                modifier = Modifier
                    .tourTarget(TourStop.SETTINGS)
                    .graphicsLayer { rotationZ = gearTurn },
            )
        }
    }
    }
    }
}

/** How far the gear turns as Settings opens, and how long it takes. */
private const val GEAR_TURN_DEG = 120f
private const val GEAR_TURN_MS = 450

// Room for "Bypassed" clear of the pill's rounded ends.
private val BypassPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** Distinct from the power switch: neutral until engaged, when it's clearly a held state. */
@Composable
private fun BypassButton(bypassed: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    val toggle = {
        Haptics.toggle(view, !bypassed)
        Repo.update { it.copy(bypass = !it.bypass) }
    }
    // Both words are laid out and only one shows, so the button keeps one width and nothing beside it moves.
    val label: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.ui_bypassed), maxLines = 1, modifier = Modifier.alpha(if (bypassed) 1f else 0f))
            Text(stringResource(R.string.ui_bypass), maxLines = 1, modifier = Modifier.alpha(if (bypassed) 0f else 1f))
        }
    }
    if (bypassed) {
        // Engaged, it's a warning: the EQ is silently off. Orange, since red belongs to the right ear.
        androidx.compose.material3.Button(
            onClick = { toggle() },
            shape = KeyShape,
            contentPadding = BypassPadding,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = androidx.compose.ui.graphics.lerp(Palette.Surface, Palette.Danger, 0.3f),
                contentColor = Palette.Danger,
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, Palette.Danger.copy(alpha = 0.6f)),
        ) { label() }
    } else {
        FilledTonalButton(onClick = { toggle() }, contentPadding = BypassPadding) { label() }
    }
}

private fun statusLine(state: AppState, status: EngineStatus): String {
    val saved = Repo.allPresets(state).firstOrNull { it.id == state.current.id }
    // A preset deleted while in use isn't "edited": there's nothing left to compare it with.
    val name = when (saved) {
        null -> appText(R.string.ui_not_saved, state.current.name)
        else -> if (PresetSame.same(saved, state.current)) state.current.name else appText(R.string.ui_edited, state.current.name)
    }
    return when {
        !state.enabled -> appText(R.string.ui_mode_off)
        status.error != null -> appText(R.string.ui_problem_see_the_system_tab)
        !status.running -> appText(R.string.ui_starting)
        !status.hasControl -> appText(R.string.ui_another_audio_app_has_taken_control)
        // An app's preset layered over this one is named after it, so it's plain both are playing.
        else -> state.appLayer()?.let { appText(R.string.ui_preset_plus_layer, name, it.name) } ?: name
    }
}

@Composable
private fun EqTab(state: AppState) {
    val filters = state.current.filters
    var selectedId by rememberSaveable { mutableStateOf<Int?>(filters.firstOrNull()?.id) }
    var graphicMode by rememberSaveable { mutableStateOf(true) }
    val openFinder = LocalOpenFinder.current
    // The chosen filter can stop existing without a tap here, as when Discard, undo or switching preset
    // removes it. Falling back to the first filter keeps the editor open rather than leaving nothing chosen.
    val swipeFocus = remember { SwipeFocus() }
    val selected = filters.firstOrNull { it.id == selectedId } ?: filters.firstOrNull()
    LaunchedEffect(selected?.id) { if (selected?.id != selectedId) selectedId = selected?.id }
    val showParametric = Disclosure.parametric(state)
    val inGraphic = graphicMode || !showParametric
    // The graph grows for parametric editing and shrinks back above the faders, rather than jumping.
    val graphHeight = androidx.compose.animation.core.animateDpAsState(if (inGraphic) 170.dp else 260.dp, tween(TAB_SLIDE_MS, easing = LinearOutSlowInEasing), label = "graphHeight")
    val attenuation by Repo.attenuationDb.collectAsStateWithLifecycle()
    val curveFilters = remember(state, attenuation, Repo.output.value.key) { Processing.effectiveFilters(state, attenuation, Repo.output.value.key) }
    val graphOutput by Repo.output.collectAsStateWithLifecycle()
    val realWidth = MonoSwitch.status.collectAsStateWithLifecycle().value.realWidth
    val earCurves = remember(curveFilters, state.current.filters, state.earCorrections, graphOutput.key, state.widthKind, state.bypass, realWidth) {
        if (state.bypass) null else Processing.channelFilters(state, graphOutput.key, curveFilters, leanWidth = !realWidth)
    }
    // The measured points of the ear correction, sitting on each ear's own curve.
    val earMarkers = remember(earCurves, state.earCorrections, graphOutput.key) {
        val ears = state.earsFor(graphOutput.key)?.takeIf { it.enabled }
        if (ears == null || earCurves == null) {
            null
        } else {
            io.github.dragjon.eigentone.data.EarCorrection(
                left = ears.left.map { io.github.dragjon.eigentone.data.ShapePoint(it.hz, Eq.curveDb(earCurves.first, it.hz)) },
                right = ears.right.map { io.github.dragjon.eigentone.data.ShapePoint(it.hz, Eq.curveDb(earCurves.second, it.hz)) },
            )
        }
    }
    val savedPreset = Repo.allPresets(state).firstOrNull { it.id == state.current.id }
    val savedCurve = remember(savedPreset, state.current, state.loudness, state.loudnessStrength, attenuation, state.bypass) {
        savedPreset?.takeIf { PresetSame.edited(it, state.current) && !state.bypass }
            ?.let { Processing.effectiveFilters(state.copy(current = it), attenuation, Repo.output.value.key) }
    }
    val spectrumState = Repo.spectrum.collectAsStateWithLifecycle()
    val pageShown = LocalPageShown.current

    if (!state.tourSeen && Tour.stop == null) {
        TourOffer()
    } else if (!state.guidedSetupSeen) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(PanelShape)
                .background(Palette.SurfaceHigh)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.ui_new_here_find_your_sound), style = MaterialTheme.typography.titleMedium, color = Palette.Text)
            Text(
                stringResource(R.string.ui_compare_two_versions_of_a_song_a_few_tim),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextDim,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = openFinder) { Text(stringResource(R.string.ui_start)) }
                TextButton(onClick = { Repo.update { it.copy(guidedSetupSeen = true) } }) { Text(stringResource(R.string.ui_not_now)) }
            }
        }
    } else {
        OutputPrompts(state)
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(Palette.Surface)
            // The graph sits inset in its rounded panel, so its labels and the info icon keep clear of the corners.
            .padding(start = GRAPH_INSET_DP.dp, top = GRAPH_INSET_DP.dp, bottom = GRAPH_INSET_DP.dp)
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
    ) {
        Box(Modifier.weight(1f)) {
        EqGraph(
            legendInsetDp = if (state.analyser) SPECTRUM_INFO_INSET_DP else 0,
            // Graphic mode has its own faders, so the parametric nodes would only get in the way.
            filters = if (inGraphic) emptyList() else filters,
            height = { graphHeight.value },
            curveFilters = earCurves?.first ?: curveFilters,
            rightCurveFilters = earCurves?.second,
            ghostFilters = savedCurve,
            morphKey = state.current.id,
            earMarkers = earMarkers,
            // Not read while the page is out of view, so the graph isn't redrawn off screen with every reading.
            spectrum = { if (pageShown() && state.analyser) spectrumState.value else null },
            selectedId = selectedId,
            focus = { swipeFocus.of(it, selectedId) },
            dimmed = !state.enabled || state.bypass || leftAloneNow() != null,
            onSelect = { selectedId = it },
            onDrag = { id, freq, gain ->
                updateFilter(id) { f -> f.copy(freq = freq, gainDb = if (f.type.hasGain) gain else f.gainDb) }
            },
            onDragEnd = Repo::commit,
        )
            // Explains the spectrum while it shows, faint so it doesn't compete with the curve.
            if (state.analyser) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        // Centres the icon over the column of dB labels below it, clear of the panel's edge,
                        // and in line with the ear legend's row.
                        .offset(x = (-10).dp, y = (-10).dp)
                        .alpha(SPECTRUM_INFO_ALPHA),
                ) { InfoButton(Help.analyser) }
            }
        }
        // The output level beside the spectrum it comes from, at the graph's right edge.
        // Tapping it explains it. The touch area is wider than the bar, so it's easy to hit.
        if (state.analyser) TipOnTap(Help.meter, Modifier.requiredWidth(28.dp).fillMaxHeight()) {
            OutputMeterBar(Modifier.padding(top = 12.dp, bottom = 12.dp))
        }
    }
    if (state.analyser && analyserUnavailable.value) {
        Text(stringResource(R.string.ui_this_phone_refused_the_analyser), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
        modifier = Modifier.fillMaxWidth().stripCover(),
    ) {
        // Without the mode switch beside it, the analyser is a labelled chip, so it doesn't sit alone as a bare icon.
        if (!showParametric) {
            AnalyserChip(state)
        } else SlidingToggle(
            options = listOf(ToggleOption(stringResource(R.string.ui_graphic)), ToggleOption(stringResource(R.string.ui_parametric))),
            selected = if (graphicMode) 0 else 1,
            onSelect = { graphicMode = it == 0 },
            modifier = Modifier.weight(1f),
        )
        // Beside the mode rather than on the graph, where the ear legends sit.
        // Room before it, so it sits evenly between the outlined switch and the info button.
        if (showParametric) AnalyserToggle(state, Modifier.padding(start = 8.dp))
        if (showParametric) InfoButton(Help.eqMode)
    }

    // The faders and the filter list: each is built the first time it's shown and then kept, so switching only
    // slides them rather than first building the other, which cost a dropped frame as the switch began (tester
    // feedback).
    val eqPane: @Composable (Boolean) -> Unit = { graphic ->
    Column(verticalArrangement = SectionSpacing) {
    if (graphic) {
        GraphicEqConsole(state.current.tone, state.current.id, onBrowseShapes = LocalOpenShapes.current, onExpand = LocalOpenFaders.current)
        // A shortcut to Refine, which is also on the device tab with the other listening tools.
        SettingsSection(null) {
            ActionRow(stringResource(R.string.ui_refine_this), Help.refine, detail = stringResource(R.string.ui_refine_this_detail), onClick = LocalOpenRefine.current)
        }
        return@Column
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        FilledTonalButton(
            enabled = filters.size < MAX_FILTERS,
            onClick = {
                // The id comes from the filters at the moment of adding, so two quick taps can't share one.
                var id = 0
                Repo.edit { p ->
                    id = (p.filters.maxOfOrNull { it.id } ?: 0) + 1
                    p.copy(filters = p.filters + Filter(id))
                }
                Repo.commit()
                selectedId = id
            },
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.ui_add_filter))
        }
        UndoRedoButtons()
    }

    if (selected == null) {
        Text(
            if (filters.isEmpty()) stringResource(R.string.ui_no_filters_yet_add_one_to)
            else stringResource(R.string.ui_tap_a_point_on_the_curve),
            color = Palette.TextDim,
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        val snackbar = LocalSnackbar.current
        val snackScope = LocalSnackScope.current
        val filterDeleted = stringResource(R.string.ui_filter_deleted)
        val dynamicPlaced = remember(state) {
            val target = Processing.target(state.copy(bypass = false), 0.0)
            io.github.dragjon.eigentone.data.Dynamics.placedIds(target.dynamics, target.tamers)
        }
        // Swiped to, or slid in from the side it sits on, by its place in the list.
        // Kept between edits, so moving a slider only builds its own panel again and not the ones ready beside it.
        val latest = androidx.compose.runtime.rememberUpdatedState(filters)
        val onStep = remember { { id: Int, by: Int -> latest.value.let { all -> all.getOrNull(all.indexOfFirst { it.id == id } + by)?.let { selectedId = it.id } }; Unit } }
        val onDelete = remember(snackbar, snackScope, filterDeleted) { { shown: Filter ->
            val index = latest.value.indexOfFirst { it.id == shown.id }
            val deletedId = shown.id
            val presetId = Repo.state.value.current.id
            Repo.commit()
            Repo.edit { p -> p.copy(filters = p.filters.filterNot { it.id == deletedId }) }
            Repo.commit()
            val remaining = Repo.state.value.current.filters
            selectedId = remaining.getOrNull(index.coerceAtMost(remaining.lastIndex))?.id
            // Deleting a preset offers Undo, and so does deleting a filter.
            snackScope.offerUndo(
                snackbar,
                filterDeleted,
                // The filter itself is put back, as undoing one step took back whatever was changed since instead.
                undo = {
                    Repo.commit()
                    Repo.edit { p ->
                        if (p.id != presetId || p.filters.size >= MAX_FILTERS || p.filters.any { it.id == deletedId }) p
                        else p.copy(filters = p.filters.toMutableList().apply { add(index.coerceIn(0, size), shown) })
                    }
                    Repo.commit()
                    selectedId = deletedId
                },
                redo = {
                    Repo.edit { p -> if (p.id != presetId) p else p.copy(filters = p.filters.filterNot { it.id == deletedId }) }
                    Repo.commit()
                    val left = Repo.state.value.current.filters
                    selectedId = left.getOrNull(index.coerceAtMost(left.lastIndex))?.id
                },
            )
        } }
        SwipeBetween(ids = filters.map { it.id }, selected = selected.id, onSelect = { selectedId = it }, focus = swipeFocus) { shownId ->
        val shown = filters.firstOrNull { it.id == shownId } ?: return@SwipeBetween
        FilterEditor(
            filter = shown,
            place = filters.indexOf(shown),
            count = filters.size,
            dynamicPlaced = shownId in dynamicPlaced,
            onStep = onStep,
            onDelete = onDelete,
        )
        }
    }
    }
    }
    KeptPanes(showFirst = inGraphic, pane = eqPane)
}

/**
 * Two panes shown one at a time, each built the first time it's shown and kept after, so a switch only moves them.
 * They swap with a slide that follows the switch above them: the first comes in from the left, the second from the
 * right, fading as they go, while the height eases from one to the other on the same curve.
 */
@Composable
private fun KeptPanes(showFirst: Boolean, pane: @Composable (Boolean) -> Unit) {
    var builtFirst by remember { mutableStateOf(showFirst) }
    var builtSecond by remember { mutableStateOf(!showFirst) }
    if (showFirst) builtFirst = true else builtSecond = true
    // 0 is the first pane, 1 the second.
    val at = androidx.compose.animation.core.animateFloatAsState(
        if (showFirst) 0f else 1f,
        tween(TAB_SLIDE_MS, easing = LinearOutSlowInEasing),
        label = "panes",
    )
    androidx.compose.ui.layout.Layout(
        content = {
            Box(if (showFirst) Modifier else Modifier.clearAndSetSemantics { }) { if (builtFirst) pane(true) }
            Box(if (!showFirst) Modifier else Modifier.clearAndSetSemantics { }) { if (builtSecond) pane(false) }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0)
        val first = measurables[0].measure(loose)
        val second = measurables[1].measure(loose)
        val t = at.value
        val width = maxOf(first.width, second.width).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (first.height + (second.height - first.height) * t).roundToInt().coerceAtLeast(constraints.minHeight)
        layout(width, height) {
            // A pane out of view is placed off to the side, where it can't be touched.
            val away = width * 2
            first.placeWithLayer(if (t < 1f) 0 else away, 0) {
                alpha = (1f - t * 2f).coerceIn(0f, 1f)
                translationX = -t * width / 4f
            }
            second.placeWithLayer(if (t > 0f) 0 else away, 0) {
                alpha = (t * 2f - 1f).coerceIn(0f, 1f)
                translationX = (1f - t) * width / 4f
            }
        }
    }
}

/** The unsaved changes in a few words, such as "1 added filter, faders and bass". */
@Composable
private fun changeSummary(parts: List<Pair<PresetChanges.Part, Int>>): String {
    val words = parts.map { (part, count) ->
        when (part) {
            PresetChanges.Part.ADDED_FILTERS -> pluralStringResource(R.plurals.ui_changes_added_filters, count, count)
            PresetChanges.Part.REMOVED_FILTERS -> pluralStringResource(R.plurals.ui_changes_removed_filters, count, count)
            PresetChanges.Part.CHANGED_FILTERS -> pluralStringResource(R.plurals.ui_changes_changed_filters, count, count)
            PresetChanges.Part.PREAMP -> stringResource(R.string.ui_changes_preamp)
            PresetChanges.Part.FADERS -> stringResource(R.string.ui_changes_faders)
            PresetChanges.Part.BASS -> stringResource(R.string.ui_changes_bass)
            PresetChanges.Part.TREBLE -> stringResource(R.string.ui_changes_treble)
            PresetChanges.Part.VOCALS -> stringResource(R.string.ui_changes_vocals)
            PresetChanges.Part.STRENGTH -> stringResource(R.string.ui_changes_strength)
            PresetChanges.Part.CORRECTION -> stringResource(R.string.ui_changes_correction)
            PresetChanges.Part.WIDTH -> stringResource(R.string.ui_changes_width)
            PresetChanges.Part.CROSSFEED -> stringResource(R.string.ui_changes_crossfeed)
            PresetChanges.Part.STUDIO -> stringResource(R.string.ui_changes_studio)
            PresetChanges.Part.MONO -> stringResource(R.string.ui_changes_mono)
            PresetChanges.Part.COMPRESSOR -> stringResource(R.string.ui_changes_compressor)
            PresetChanges.Part.CLARITY -> stringResource(R.string.ui_changes_clarity)
            PresetChanges.Part.REVERB -> stringResource(R.string.ui_changes_reverb)
            PresetChanges.Part.OTHER -> stringResource(R.string.ui_changes_other)
        }
    }
    return when (words.size) {
        0 -> ""
        1 -> words[0]
        else -> stringResource(R.string.ui_changes_and, words.dropLast(1).joinToString(", "), words.last())
    }
}

/**
 * Shown while the preset has changes, so they can be kept or dropped without leaving the EQ. With [device], the device
 * tab's changes waiting too, it carries those as well, and Save and Discard act on both.
 */
@Composable
private fun UnsavedBar(state: AppState, saved: Preset, modifier: Modifier = Modifier, device: DeviceSettings? = null) {
    val scope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current
    var naming by remember { mutableStateOf(false) }
    val own = state.presets.any { it.id == saved.id }
    val output by Repo.output.collectAsStateWithLifecycle()
    val deviceWords = device?.let { deviceSummary(state, it) }
    Row(
        modifier
            .fillMaxWidth()
            .shadow(6.dp, PanelShape)
            .clip(PanelShape)
            .glass(Palette.Note)
            .holdsTouches()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Says what's unsaved, so it's plain what Discard would drop before it's tapped.
        val presetWords = changeSummary(remember(saved, state.current) { PresetChanges.of(saved, state.current) })
        val changes = listOf(presetWords, deviceWords.orEmpty()).filter { it.isNotEmpty() }.joinToString("; ")
        Column(Modifier.weight(1f)) {
            Text(
                if (device == null) stringResource(R.string.ui_unsaved_changes, saved.name)
                else stringResource(R.string.ui_unsaved_changes_and_device, saved.name, output.label),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Text,
                // Two lines, so the preset's name isn't cut to its first letter beside the two keys.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (changes.isNotEmpty()) {
                Text(
                    changes,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        TextButton(onClick = {
            val edited = Repo.state.value.current
            // Straight back to those edits, rather than one step of the history, which by then may be a later change.
            fun bringBack() {
                Repo.commit()
                Repo.edit { if (it.id == edited.id) edited else it }
                Repo.commit()
            }
            Repo.discardEdits()
            val dropped = if (device != null) Repo.discardDevice() else null
            if (dropped == null) {
                scope.offerUndo(snackbar, appText(R.string.ui_edits_discarded, saved.name), undo = ::bringBack, redo = Repo::discardEdits)
            } else {
                scope.offerUndo(
                    snackbar,
                    appText(R.string.ui_all_discarded, saved.name),
                    undo = { bringBack(); Repo.restoreDevice(dropped) },
                    redo = { Repo.discardEdits(); Repo.discardDevice() },
                )
            }
        }) { Text(stringResource(R.string.ui_discard)) }
        val view = androidx.compose.ui.platform.LocalView.current
        Button(onClick = {
            if (own) {
                Haptics.confirm(view)
                Repo.overwriteCurrent()
                val deviceBefore = Repo.saveDevice()
                // Saving over a preset can be taken back, which leaves the edits waiting to be saved again.
                scope.offerUndo(
                    snackbar,
                    appText(R.string.ui_updated, saved.name),
                    undo = {
                        Repo.update { s -> s.copy(presets = s.presets.map { if (it.id == saved.id) saved else it }) }
                        deviceBefore?.let(Repo::unsaveDevice)
                    },
                    redo = {
                        if (Repo.state.value.current.id == saved.id) Repo.overwriteCurrent()
                        if (deviceBefore != null) Repo.saveDevice()
                    },
                )
            } else {
                naming = true
            }
        }) { Text(stringResource(if (own) R.string.ui_save else R.string.ui_save_as_new), maxLines = 1) }
    }
    if (naming) {
        SaveDialog(initial = saved.name, onDismiss = { naming = false }) { name ->
            Repo.saveCurrentAs(name)
            Repo.saveDevice()
            naming = false
            scope.notify(snackbar, appText(R.string.ui_saved_as, name))
        }
    }
}

/**
 * How many of a slider's extra rows show: more as soon as they're [wanted], fewer only once it isn't [held], so sweeping
 * through zero hides nothing. The rows size themselves as they move, so the panel's own resizing is off until they've
 * finished. It trailed behind them as an empty space (user report).
 */
@Composable
private fun rememberRowsShown(wanted: Int, held: Boolean): Int {
    var shown by remember { mutableIntStateOf(wanted) }
    val resize = LocalPanelResize.current
    val scope = rememberCoroutineScope()
    val settle = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    LaunchedEffect(wanted, held) {
        val next = if (held) maxOf(shown, wanted) else wanted
        if (next == shown) return@LaunchedEffect
        resize?.value = true
        shown = next
        settle[0]?.cancel()
        settle[0] = scope.launch {
            kotlinx.coroutines.delay(SCREEN_MS + 60L)
            resize?.value = false
        }
    }
    return shown
}

private const val BAR_GAP_DP = 8
/** Space between the strip and the page's first panel, matching the space above the strip. */
private const val PAGE_TOP_DP = 8
/** How far Settings shrinks, and moves aside as a share of its width, at the end of a back swipe. */
private const val BACK_SHRINK = 0.1f
private const val BACK_SHIFT = 0.05f
/** How solid the fades beside the bars are partway through, where the page starts to show. */
private const val BAR_EDGE_ALPHA = 0.85f
/** How solid the tab bar's even tint is where the phone can't blur, before Android 12. */
private const val TAB_BAR_ALPHA = 0.94f
/** Over the blur, the tint can be lighter, since the blur already softens what's behind. */
internal const val TAB_BAR_BLUR_TINT = 0.75f
private const val TAB_BAR_BLUR_DP = 24
/** Room above and below the tabs: slim, chosen from a trial of the tab bar's looks (user decision). */
private const val TAB_BAR_PAD_DP = 6

/**
 * What the glass surfaces show frosted beneath them. The page draws into it lowest, and the top bar and the strip
 * above it, so a menu over the strip shows the strip through it, while the strip itself shows only the page.
 */
val GlassHaze = dev.chrisbanes.haze.HazeState()
internal const val GLASS_PAGE_Z = 0f
internal const val GLASS_BARS_Z = 1f
/** A tool's own page, drawn over the app's, so a menu over it frosts the tool rather than the page beneath. */
internal const val GLASS_TOOL_Z = 2f

/**
 * A surface over the page, frosted as the tab bar is, so the bars, the strip, menus and notes all match it (user
 * decision). Before Android 12, which can't blur, it's an even tint instead. Clip to the surface's shape first.
 */
/**
 * Makes this the one touched wherever a touch lands on it, its gaps, padding and words included, so nothing beneath
 * it hears the touch, while the controls on it still do. For what floats over the page: without it, a tap between
 * the top bar's buttons, beside the strip, or on a save bar's words pressed whatever was scrolled underneath (user
 * report). Listens without consuming, which is enough, as only the topmost thing touched hears a touch.
 */
fun Modifier.holdsTouches(): Modifier = pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

fun Modifier.glass(colour: Color, tint: Float = TAB_BAR_BLUR_TINT): Modifier =
    hazeEffect(state = GlassHaze, style = glassStyle(colour, tint)) { inputScale = GLASS_INPUT_SCALE }

/**
 * Blurs at a fraction of the screen's resolution, which looks the same under a blur this wide and costs a fraction of
 * the work. At full resolution the frostings took about 18 ms a frame together on a Galaxy A54, so nothing could
 * animate at the screen's rate (tester feedback).
 */
val GLASS_INPUT_SCALE = dev.chrisbanes.haze.HazeInputScale.Fixed(0.33f)

/**
 * The frosting itself. A vivid colour takes a stronger [tint], since mixed thinly with the dark page it turns muddy
 * and darker than itself (tester feedback).
 */
fun glassStyle(colour: Color, tint: Float = TAB_BAR_BLUR_TINT) = dev.chrisbanes.haze.HazeStyle(
    backgroundColor = Palette.Background,
    tints = listOf(dev.chrisbanes.haze.HazeTint(colour.copy(alpha = tint))),
    blurRadius = TAB_BAR_BLUR_DP.dp,
    noiseFactor = 0f,
    fallbackTint = dev.chrisbanes.haze.HazeTint(colour.copy(alpha = maxOf(tint, TAB_BAR_ALPHA))),
)


/** How far above the pill the band starts, so the page has room to fade into it. */
private const val TAB_BAND_FADE_DP = 24
/** The pill's inset from the sides, matching the strip's at the top. */
private const val TAB_PILL_INSET_DP = 12
private const val TAB_PILL_SHADOW_DP = 6
private const val TAB_PILL_SHADOW_LIGHT_DP = 3
/** How dark shadows are in the light theme, against white. */
private const val LIGHT_SHADOW_ALPHA = 0.35f
// Concentric with the selected tab's highlight inside it: its 16 dp corners plus the 8 dp between them.
internal val TabPillShape = Corner.largeIncreased

/**
 * The colour the app is made from: the phone's own wallpaper colours where Android has them, one of a few
 * swatches, or any hue of your own.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ThemeColourRow(state: AppState) {
    val context = LocalContext.current
    val wallpaperAvailable = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val seed = state.themeColor
    val custom = seed != null && seed !in SeedScheme.SWATCHES
    // The picked colour's hue, saturation and lightness, kept apart from the saved colour while a slider is dragged:
    // the sliders, the swatch and the strip follow the finger, and the rest of the app recolours once it pauses.
    // One set of values for as long as the picker's shown. Made afresh each time the saved colour changed, they
    // left the save on release reading the first set, so only the first change ever took (tester feedback).
    val start = remember { seed?.takeIf { custom }?.let { SeedScheme.picked(it, state.themeVivid) } }
    var hue by remember { mutableStateOf(start?.hue ?: seed?.let { SeedScheme.hueOf(Color(it.toInt())).toFloat() } ?: 220f) }
    var saturation by remember { mutableStateOf(start?.saturation ?: 1f) }
    var lightness by remember { mutableStateOf(start?.lightness ?: 0.5f) }
    var tint by remember { mutableStateOf(state.themeTint.toFloat()) }
    // The colour these sliders last saved, so only a change made elsewhere, such as a swatch, moves them.
    val lastKept = remember { longArrayOf(seed ?: 0L) }
    LaunchedEffect(state.themeTint) { tint = state.themeTint.toFloat() }
    LaunchedEffect(seed) {
        if (seed != null && seed != lastKept[0]) {
            lastKept[0] = seed
            if (custom) {
                val now = SeedScheme.picked(seed, state.themeVivid)
                hue = now.hue
                saturation = now.saturation
                lightness = now.lightness
            } else {
                hue = SeedScheme.hueOf(Color(seed.toInt())).toFloat()
            }
        }
    }
    fun pick(value: Long?) = Repo.update { it.copy(themeColor = value) }
    val previewScope = rememberCoroutineScope()
    val preview = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    // Read as they are now, as the sliders' callbacks outlive a change of style.
    val vividNow = androidx.compose.runtime.rememberUpdatedState(state.themeVivid)
    fun colourAt(s: Float = saturation, l: Float = lightness) = SeedScheme.fromPicked(hue, s, l, vividNow.value)
    fun current() = colourAt()
    fun currentLook() = SeedScheme.Look(current(), vividNow.value, tint)
    // The strip takes the colour with every move, which costs little, so the colour is seen as it's dragged. The
    // whole app takes it once the finger pauses: recolouring all of it took about 40 ms, and doing so during the
    // drag made the slider stutter, even a few times a second (tester feedback, user decision).
    fun showSoon() {
        ThemePreview.strip(currentLook())
        preview[0]?.cancel()
        preview[0] = previewScope.launch {
            kotlinx.coroutines.delay(COLOUR_PREVIEW_REST_MS)
            ThemePreview.look = currentLook()
        }
    }
    fun keep() {
        preview[0]?.cancel()
        val colour = current()
        lastKept[0] = colour
        Repo.update { it.copy(themeColor = colour, themeTint = tint.toDouble()) }
        ThemePreview.look = null
        ThemePreview.strip(null)
    }
    // Should the picker go mid-drag, the strip and the app go back to the saved colour.
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            ThemePreview.look = null
            ThemePreview.strip(null)
        }
    }
    val names = listOf(
        R.string.ui_colour_blue, R.string.ui_colour_teal, R.string.ui_colour_green, R.string.ui_colour_amber,
        R.string.ui_colour_orange, R.string.ui_colour_red, R.string.ui_colour_pink, R.string.ui_colour_purple,
    )
    SettingBlock(header = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui_theme_colour), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
            InfoButton(Help.themeColour)
        }
        androidx.compose.foundation.layout.FlowRow(
            Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (wallpaperAvailable) {
                val wallpaper = remember(context) { androidx.compose.material3.dynamicLightColorScheme(context).primary }
                ColourSwatch(wallpaper, stringResource(R.string.ui_colour_phone), selected = seed == null, wallpaper = true) { pick(null) }
            }
            SeedScheme.SWATCHES.forEachIndexed { i, colour ->
                // Before Android 12 the blue stands for the default, so choosing it clears the choice.
                val chosen = seed == colour || (!wallpaperAvailable && seed == null && colour == SeedScheme.DEFAULT_SEED)
                ColourSwatch(Color(colour.toInt()), stringResource(names[i]), selected = chosen) {
                    pick(if (!wallpaperAvailable && colour == SeedScheme.DEFAULT_SEED) null else colour)
                }
            }
            ColourSwatch(Color(current().toInt()), stringResource(R.string.ui_colour_custom), selected = custom, rainbow = true) {
                pick(current())
            }
        }
        if (custom) {
            SlidingToggle(
                options = listOf(ToggleOption(stringResource(R.string.ui_colour_soft)), ToggleOption(stringResource(R.string.ui_colour_vivid))),
                selected = if (state.themeVivid) 1 else 0,
                onSelect = { i ->
                    // The sliders stay where they are, and the colour becomes what they mean in the other style.
                    val colour = SeedScheme.fromPicked(hue, saturation, lightness, i == 1)
                    lastKept[0] = colour
                    Repo.update { it.copy(themeColor = colour, themeVivid = i == 1) }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            ColourSlider(
                label = stringResource(R.string.ui_colour_hue),
                readout = "${hue.toInt()}°",
                value = hue,
                range = 0f..359f,
                origin = 0f,
                default = hue,
                onChange = { hue = it; showSoon() },
                onFinished = { keep() },
                trackColours = RAINBOW,
            )
            ColourSlider(
                label = stringResource(R.string.ui_colour_saturation),
                readout = "${(saturation * 100).roundToInt()}%",
                value = saturation,
                range = 0f..1f,
                origin = 0f,
                default = 1f,
                onChange = { saturation = it; showSoon() },
                onFinished = { keep() },
                trackColours = listOf(Color(colourAt(s = 0f).toInt()), Color(colourAt(s = 1f).toInt())),
            )
            ColourSlider(
                label = stringResource(R.string.ui_colour_lightness),
                readout = "${(lightness * 100).roundToInt()}%",
                value = lightness,
                range = 0f..1f,
                origin = 0f,
                default = 0.5f,
                onChange = { lightness = it; showSoon() },
                onFinished = { keep() },
                trackColours = listOf(
                    Color(colourAt(l = 0f).toInt()),
                    Color(colourAt(l = 0.5f).toInt()),
                    Color(colourAt(l = 1f).toInt()),
                ),
            )
            ColourSlider(
                label = stringResource(R.string.ui_colour_tint),
                readout = "${(tint * 100).roundToInt()}%",
                value = tint,
                range = 0f..SeedScheme.MAX_TINT,
                origin = 0f,
                default = 1f,
                onChange = { tint = it; showSoon() },
                onFinished = { keep() },
                trackColours = listOf(0f, SeedScheme.MAX_TINT).map { SeedScheme.scheme(currentLook().copy(tint = it), Palette.dark).surfaceVariant },
            )
            if (wallpaperAvailable) {
                TextButton(onClick = {
                    val look = SeedScheme.lookOf(
                        androidx.compose.material3.dynamicLightColorScheme(context),
                        androidx.compose.material3.dynamicDarkColorScheme(context),
                    )
                    Repo.update { it.copy(themeColor = look.seed, themeVivid = look.vivid, themeTint = look.tint.toDouble()) }
                }) { Text(stringResource(R.string.ui_colour_from_phone)) }
            }
        }
    }
}

/** A colour slider with its name and value above it, the value growing while it's held, as the others' do. */
@Composable
private fun ColourSlider(
    label: String,
    readout: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    origin: Float,
    default: Float,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    trackColours: List<Color>,
) {
    var held by remember { mutableStateOf(false) }
    val grow = androidx.compose.animation.core.animateFloatAsState(if (held) 1.18f else 1f, tween(if (held) 120 else 260), label = "colourReadout")
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Text, modifier = Modifier.weight(1f))
        Text(
            readout,
            style = Readout,
            color = Palette.TextDim,
            modifier = Modifier.graphicsLayer {
                scaleX = grow.value
                scaleY = grow.value
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
            },
        )
    }
    ValueTrack(
        label = label,
        readout = readout,
        value = value,
        range = range,
        origin = origin,
        default = default,
        onChange = onChange,
        onFinished = onFinished,
        trackColours = trackColours,
        onHeld = { held = it },
    )
}

/** How long a colour slider has to rest before the whole app, not just the strip, takes the colour it shows. */
private const val COLOUR_PREVIEW_REST_MS = 200L

/** One round colour to choose, ringed while chosen. */
@Composable
private fun ColourSwatch(colour: Color, name: String, selected: Boolean, wallpaper: Boolean = false, rainbow: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(40.dp)) {
            val ring = 2.5.dp.toPx()
            if (selected) drawCircle(Palette.Text, radius = size.minDimension / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(ring))
            val inner = size.minDimension / 2 - ring * 2
            if (rainbow) {
                drawCircle(
                    androidx.compose.ui.graphics.Brush.sweepGradient(
                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
                    ),
                    radius = inner,
                )
                drawCircle(colour, radius = inner * 0.5f)
            } else {
                drawCircle(colour, radius = inner)
            }
            // The phone's colours are marked with a small dot of the page colour, so it's told apart from a swatch.
            if (wallpaper) drawCircle(Palette.Surface, radius = inner * 0.3f)
        }
    }
}

/** Settings that make the app easier to read, feel and keep up with. */
@Composable
private fun AccessibilitySection(state: AppState) {
    SettingsSection(stringResource(R.string.ui_accessibility), contents = stringResource(R.string.ui_fold_accessibility)) {
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_text_size), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                InfoButton(Help.textSize)
            }
            val scales = TEXT_SCALES
            SlidingToggle(
                options = listOf(
                    ToggleOption(stringResource(R.string.ui_text_size_phone)),
                    ToggleOption(stringResource(R.string.ui_text_size_large)),
                    ToggleOption(stringResource(R.string.ui_text_size_larger)),
                ),
                selected = scales.indexOfFirst { kotlin.math.abs(it - state.textScale) < 0.01 }.coerceAtLeast(0),
                onSelect = { i -> Repo.update { it.copy(textScale = scales[i]) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // Only means something once the text is larger than the phone's.
        if (state.textScale > 1.0) {
            RowDivider()
            SwitchSetting(stringResource(R.string.ui_scale_controls), Help.scaleControls, state.scaleControls) { on ->
                Repo.update { it.copy(scaleControls = on) }
            }
        }
        RowDivider()
        SwitchSetting(stringResource(R.string.ui_high_contrast), Help.highContrast, state.highContrast) { on ->
            Repo.update { it.copy(highContrast = on) }
        }
        RowDivider()
        SwitchSetting(stringResource(R.string.ui_haptics), Help.haptics, state.haptics) { on ->
            Repo.update { it.copy(haptics = on) }
        }
        RowDivider()
        SwitchSetting(stringResource(R.string.ui_long_notices), Help.longNotices, state.longNotices) { on ->
            Repo.update { it.copy(longNotices = on) }
        }
    }
}

private val TEXT_SCALES = listOf(1.0, 1.15, 1.3)

/** The hues round the wheel, as the theme would make them, for the hue slider's track. */
private val RAINBOW: List<Color> = (0..12).map { Color(SeedScheme.fromHue(it * 30f).toInt()) }

/** The device tab's changes waiting to be saved, in a few words, such as "noise mode and quiet listening". */
@Composable
private fun deviceSummary(state: AppState, saved: DeviceSettings): String {
    val parts = remember(saved, state) { DeviceSettings.of(state).changedParts(saved) }
    val words = parts.map {
        when (it) {
            DeviceSettings.Part.MODE -> stringResource(R.string.ui_device_changes_mode)
            DeviceSettings.Part.AUTO_SWITCH -> stringResource(R.string.ui_device_changes_auto)
            DeviceSettings.Part.EARS -> stringResource(R.string.ui_device_changes_ears)
            DeviceSettings.Part.QUIET -> stringResource(R.string.ui_device_changes_quiet)
        }
    }
    return when (words.size) {
        0 -> ""
        1 -> words[0]
        else -> stringResource(R.string.ui_changes_and, words.dropLast(1).joinToString(", "), words.last())
    }
}

/** Shown while the device tab has changes waiting, so they can be kept or put back as a preset's can. */
@Composable
private fun DeviceUnsavedBar(state: AppState, saved: DeviceSettings) {
    val scope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current
    val output by Repo.output.collectAsStateWithLifecycle()
    val summary = deviceSummary(state, saved)
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, PanelShape)
            .clip(PanelShape)
            .glass(Palette.Note)
            .holdsTouches()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.ui_device_unsaved, output.label),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary.isNotEmpty()) {
                Text(summary, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        TextButton(onClick = {
            val dropped = Repo.discardDevice() ?: return@TextButton
            scope.offerUndo(
                snackbar,
                appText(R.string.ui_device_discarded),
                undo = { Repo.restoreDevice(dropped) },
                redo = { Repo.discardDevice() },
            )
        }) { Text(stringResource(R.string.ui_discard)) }
        val view = androidx.compose.ui.platform.LocalView.current
        Button(onClick = {
            Haptics.confirm(view)
            Repo.saveDevice()
            scope.notify(snackbar, appText(R.string.ui_device_saved))
        }) { Text(stringResource(R.string.ui_save), maxLines = 1) }
    }
}

/** Runs the analyser only while the EQ tab is visible, and only if it has been turned on. */
@Composable
private fun AnalyserEffect(enabled: Boolean) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Again once the microphone is allowed, which can happen with this already switched on.
    val micAllowed = rememberMicAllowed()
    DisposableEffect(enabled, lifecycle, micAllowed) {
        // A reading already on its way when the analyser stops is dropped, so turning it off always clears the
        // bars rather than sometimes leaving the last ones behind.
        val live = java.util.concurrent.atomic.AtomicBoolean(true)
        val analyser = SpectrumAnalyser(
            onBands = { if (live.get()) Repo.spectrum.value = it },
            onLevel = { peak, rms -> if (live.get()) Repo.updateLevel(peak, rms) },
        )
        val observer = LifecycleEventObserver { _, event ->
            val allowed = enabled && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            when (event) {
                Lifecycle.Event.ON_START -> if (allowed) {
                    live.set(true)
                    // The background level meter shares the analyser's effect, so it lets go first: the first to open
                    // the effect controls it.
                    Repo.analyserOnScreen.value = true
                    io.github.dragjon.eigentone.engine.BackgroundLevel.release()
                    analyserUnavailable.value = !analyser.start()
                    Repo.analyserOnScreen.value = !analyserUnavailable.value
                }
                Lifecycle.Event.ON_STOP -> {
                    live.set(false)
                    analyser.stop()
                    Repo.analyserOnScreen.value = false
                    Repo.spectrum.value = null
                    Repo.level.value = null
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            live.set(false)
            lifecycle.removeObserver(observer)
            analyser.stop()
            Repo.analyserOnScreen.value = false
            Repo.spectrum.value = null
            Repo.level.value = null
        }
    }
}

private val analyserUnavailable = mutableStateOf(false)

/** Turns the live spectrum on or off, first asking for the microphone permission Android requires to read it. */
@Composable
internal fun rememberAnalyserSwitch(): (Boolean) -> Unit {
    val ask = rememberMicRequest { granted -> if (granted) Repo.update { it.copy(analyser = true) } }
    return { on -> if (on) ask() else Repo.update { it.copy(analyser = false) } }
}

/** The analyser as a labelled chip, for when it stands on its own row. */
@Composable
private fun AnalyserChip(state: AppState) {
    val switch = rememberAnalyserSwitch()
    // Without the microphone permission nothing is read, so it shows as off, and a tap asks for it.
    val on = state.analyser && rememberMicAllowed()
    FilterChip(
        selected = on,
        onClick = { switch(!on) },
        label = { Text(stringResource(R.string.ui_live_spectrum), maxLines = 1) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_spectrum), contentDescription = null, modifier = Modifier.size(18.dp)) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Palette.LitFill.copy(alpha = QUIET_TINT),
            selectedLabelColor = Palette.LitBright,
            selectedLeadingIconColor = Palette.LitBright,
            labelColor = Palette.Text,
            iconColor = Palette.TextDim,
        ),
    )
}

/** Shows the live spectrum behind the curve, as an icon beside the EQ mode switch. */
@Composable
private fun AnalyserToggle(state: AppState, modifier: Modifier) {
    val switch = rememberAnalyserSwitch()
    androidx.compose.material3.IconToggleButton(
        checked = state.analyser && rememberMicAllowed(),
        onCheckedChange = { on -> switch(on) },
        modifier = modifier,
    ) {
        Icon(
            painterResource(R.drawable.ic_spectrum),
            contentDescription = stringResource(R.string.ui_spectrum_analyser),
            tint = if (state.analyser) Palette.Lit else Palette.TextDim,
        )
    }
}

private const val SPECTRUM_INFO_INSET_DP = 24

/** The graph's room inside its rounded panel. */
private const val GRAPH_INSET_DP = 8
private const val SPECTRUM_INFO_ALPHA = 0.7f

private fun updateFilter(id: Int, transform: (Filter) -> Filter) {
    Repo.edit { p -> p.copy(filters = p.filters.map { if (it.id == id) transform(it) else it }) }
}

@Composable
private fun FilterEditor(filter: Filter, place: Int, count: Int, dynamicPlaced: Boolean, onStep: (Int, Int) -> Unit, onDelete: (Filter) -> Unit) {
    SettingsSection(
        stringResource(R.string.ui_filter_of, place + 1, count),
        trailing = {
            // Nodes can overlap on the graph, so every filter is also reachable from here.
            IconButton(enabled = place > 0, onClick = { onStep(filter.id, -1) }) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.ui_previous_filter))
            }
            IconButton(enabled = place < count - 1, onClick = { onStep(filter.id, 1) }) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.ui_next_filter))
            }
            IconButton(onClick = { onDelete(filter) }) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.ui_delete_filter), tint = Palette.TextDim)
            }
        },
    ) {
        SwitchSetting(stringResource(R.string.ui_enabled), Help.filterEnabled, filter.enabled) { on ->
            updateFilter(filter.id) { it.copy(enabled = on) }
            Repo.commit()
        }
        RowDivider()
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_type), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                InfoButton(Help.filterType)
            }
            // Each chip takes the width its name needs and the rows wrap, so no name is ever cut short.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TypeChip(filter, FilterType.BELL, stringResource(R.string.ui_bell), Modifier)
                TypeChip(filter, FilterType.LOW_SHELF, stringResource(R.string.ui_low_shelf), Modifier)
                TypeChip(filter, FilterType.HIGH_SHELF, stringResource(R.string.ui_high_shelf), Modifier)
                TypeChip(filter, FilterType.TILT, stringResource(R.string.ui_tilt), Modifier)
                TypeChip(filter, FilterType.HIGH_PASS, stringResource(R.string.ui_high_pass), Modifier)
                TypeChip(filter, FilterType.LOW_PASS, stringResource(R.string.ui_low_pass), Modifier)
                TypeChip(filter, FilterType.NOTCH, stringResource(R.string.ui_notch), Modifier)
                TypeChip(filter, FilterType.BAND_PASS, stringResource(R.string.ui_band_pass), Modifier)
            }
        }
        RowDivider()
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_channel), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                InfoButton(Help.channel)
            }
            val channels = listOf(
                io.github.dragjon.eigentone.dsp.FilterChannel.BOTH to stringResource(R.string.ui_channel_both),
                io.github.dragjon.eigentone.dsp.FilterChannel.LEFT to stringResource(R.string.ui_channel_left),
                io.github.dragjon.eigentone.dsp.FilterChannel.RIGHT to stringResource(R.string.ui_channel_right),
            )
            SlidingToggle(
                options = channels.map { (_, name) -> ToggleOption(name) },
                selected = channels.indexOfFirst { it.first == filter.channel }.coerceAtLeast(0),
                onSelect = { i ->
                    val channel = channels[i].first
                    if (filter.channel != channel) {
                        updateFilter(filter.id) { it.copy(channel = channel) }
                        Repo.commit()
                    }
                },
                modifier = Modifier.fillMaxWidth().keepsSwipes(),
            )
        }
        if (filter.type.hasSlope) {
            RowDivider()
            SettingBlock(header = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_slope), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                    InfoButton(Help.slope)
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.ui_db_per_octave), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
                }
                val current = Eq.slopeOf(filter)
                SlidingToggle(
                    options = Eq.SLOPES.map { ToggleOption("$it", description = appText(R.string.ui_slope_option, it)) },
                    selected = Eq.SLOPES.indexOf(current).coerceAtLeast(0),
                    onSelect = { i ->
                        val option = Eq.SLOPES[i]
                        if (current != option) {
                            updateFilter(filter.id) { it.copy(slope = option) }
                            Repo.commit()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().keepsSwipes(),
                )
            }
        }
        RowDivider()
        SliderSetting(
            title = stringResource(R.string.ui_frequency),
            tip = Help.frequency,
            readout = formatHz(filter.freq),
            value = Eq.logPosition(filter.freq).toFloat(),
            range = 0f..1f,
            // Frequency has no "off" value, so every position reads as a plain value.
            default = Eq.logPosition(filter.freq).toFloat(),
            onChange = { t -> updateFilter(filter.id) { it.copy(freq = Eq.logFreq(t.toDouble())) } },
            onFinished = Repo::commit,
        )
        if (filter.type.hasGain) {
            RowDivider()
            SliderSetting(
                title = stringResource(R.string.ui_gain),
                tip = Help.gain,
                readout = formatDb(filter.gainDb),
                value = filter.gainDb.toFloat(),
                range = -Eq.MAX_GAIN.toFloat()..Eq.MAX_GAIN.toFloat(),
                default = 0f,
                origin = 0f,
                onChange = { g -> updateFilter(filter.id) { it.copy(gainDb = snapDb(g)) } },
                onFinished = Repo::commit,
            )
        }
        // A 6 dB slope has a single gentle bend, so there's no Q to set.
        if (!(filter.type.hasSlope && Eq.slopeOf(filter) == 6)) {
        RowDivider()
        SliderSetting(
            title = stringResource(R.string.ui_q),
            tip = Help.q,
            readout = String.format(Locale.US, "%.2f", filter.q),
            value = qPosition(filter.q),
            range = 0f..1f,
            default = qPosition(1.0),
            onChange = { t -> updateFilter(filter.id) { it.copy(q = qFromPosition(t)) } },
            onFinished = Repo::commit,
        )
        }
        if (filter.canBeDynamic) DynamicFilterRows(filter, placed = dynamicPlaced)
    }
}

/**
 * Turns a bell or shelf into a dynamic one, which also turns its range down while that range is loud. It
 * uses a band of Android's multiband compressor, which the compressor and Clarity share, so it says when
 * there's no band left for it.
 */
@Composable
private fun DynamicFilterRows(filter: Filter, placed: Boolean) {
    val dynamic = filter.dynamic
    RowDivider()
    SwitchSetting(
        stringResource(R.string.ui_dynamic),
        Help.dynamicFilter,
        dynamic != null,
        detail = when {
            dynamic == null -> stringResource(R.string.ui_dynamic_detail)
            placed -> null
            else -> stringResource(R.string.ui_dynamic_no_room)
        },
    ) { on ->
        updateFilter(filter.id) { it.copy(dynamic = if (on) it.dynamic ?: io.github.dragjon.eigentone.dsp.FilterDynamics() else null) }
        Repo.commit()
    }
    if (dynamic == null) return
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_threshold),
        tip = Help.dynamicFilter,
        readout = String.format(Locale.US, "%.0f dB", dynamic.thresholdDb),
        value = dynamic.thresholdDb.toFloat(),
        range = -60f..0f,
        default = -30f,
        onChange = { v -> updateFilter(filter.id) { it.copy(dynamic = dynamic.copy(thresholdDb = kotlin.math.round(v.toDouble()))) } },
        onFinished = Repo::commit,
    )
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_ratio),
        tip = Help.dynamicFilter,
        readout = String.format(Locale.US, "%.1f:1", dynamic.ratio),
        value = dynamic.ratio.toFloat(),
        range = 1f..10f,
        default = 3f,
        onChange = { v -> updateFilter(filter.id) { it.copy(dynamic = dynamic.copy(ratio = kotlin.math.round(v * 2.0) / 2.0)) } },
        onFinished = Repo::commit,
    )
}

@Composable
private fun TypeChip(filter: Filter, type: FilterType, label: String, modifier: Modifier) {
    FilterChip(
        modifier = modifier,
        selected = filter.type == type,
        onClick = {
            updateFilter(filter.id) { it.copy(type = type) }
            Repo.commit()
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Palette.LitFill.copy(alpha = QUIET_TINT),
            selectedLabelColor = Palette.LitBright,
            labelColor = Palette.Text,
        ),
    )
}

private fun qPosition(q: Double): Float =
    (log10(q / Eq.MIN_Q) / log10(Eq.MAX_Q / Eq.MIN_Q)).toFloat()

private fun qFromPosition(t: Float): Double = Eq.MIN_Q * (Eq.MAX_Q / Eq.MIN_Q).pow(t.toDouble())

private fun formatHz(hz: Double): String =
    if (hz >= 1000) String.format(Locale.US, "%.2f kHz", hz / 1000) else String.format(Locale.US, "%.0f Hz", hz)

private fun formatDb(db: Double): String = signedDb(db)

internal fun formatPercent(amount: Double): String = "${(amount * 100).roundToInt()}%"

/** Half-dB steps, which also makes it easy to land on exactly zero. */
private fun snapTone(value: Float): Double = kotlin.math.round(value * 2.0) / 2.0

private val toneRange = -Processing.MAX_TONE_DB.toFloat()..Processing.MAX_TONE_DB.toFloat()

/** The preset as last saved, where a double tap on one of its settings returns it. */
@Composable
private fun savedPreset(state: AppState): Preset? =
    remember(state.presets, state.current.id) { Repo.allPresets(state).firstOrNull { it.id == state.current.id } }

/** Says which settings a tab changes: the preset in use, or every preset. */
@Composable
private fun ScopeNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextDim,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** Everything here is part of the preset in use, saved and shared with it. */
@Composable
private fun SoundTab(state: AppState) {
    val saved = savedPreset(state)?.tone
    ScopeNote(stringResource(R.string.ui_sound_scope, state.current.name))
    // The note above already names the preset, so the legend says what the group is.
    if (Disclosure.presetLevel(state)) SettingsSection(stringResource(R.string.ui_preset_level)) {
        SliderSetting(
            title = stringResource(R.string.ui_preset_strength),
            tip = Help.strength,
            readout = formatPercent(state.current.tone.strength),
            value = state.current.tone.strength.toFloat(),
            range = 0f..1.5f,
            default = 1f,
            origin = 1f,
            onChange = { v -> Repo.editTone { it.copy(strength = kotlin.math.round(v * 20.0) / 20.0) } },
            onFinished = Repo::commit,
            resetTo = (saved?.strength ?: 1.0).toFloat(),
        )
        RowDivider()
        SliderSetting(
            title = stringResource(R.string.ui_preamp),
            tip = Help.preamp,
            readout = formatDb(state.current.preampDb),
            value = state.current.preampDb.toFloat(),
            range = -24f..12f,
            default = 0f,
            origin = 0f,
            detail = Processing.heldPreampDb(state)?.let { stringResource(R.string.ui_preamp_held, formatDb(it)) },
            onChange = { v -> Repo.edit { it.copy(preampDb = snapDb(v)) } },
            onFinished = Repo::commit,
            resetTo = (savedPreset(state)?.preampDb ?: 0.0).toFloat(),
        )
    }
    ToneSection(state, saved)
    SpaceSection(state, saved)
    CompressorSection(state)
}

/**
 * A heading over several sections of Settings, larger than theirs and in plain case, with room above, so the page
 * reads as a few chapters rather than one long list (user decision).
 */
@Composable
private fun SettingsGroup(title: String, first: Boolean = false) {
    // A rule across the page before each but the first, with room above it, so a group plainly starts a new part,
    // and the title larger and bolder than the sections' small capitals (user feedback: they didn't feel like headers).
    Column(Modifier.fillMaxWidth().padding(top = if (first) 4.dp else 24.dp)) {
        if (!first) androidx.compose.material3.HorizontalDivider(color = Palette.Line, modifier = Modifier.padding(horizontal = 4.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = Palette.Text,
            modifier = Modifier
                .padding(start = 4.dp, top = if (first) 0.dp else 16.dp)
                .semantics { heading() },
        )
    }
}

/** What applies whichever preset is in use, at the top of Settings. */
@Composable
private fun EveryPresetSections(state: AppState) {
    val attenuation by Repo.attenuationDb.collectAsStateWithLifecycle()
    // That these apply to every preset is said under each one's ⓘ. As a line of its own it floated between folded
    // headings with nothing to show what it was about (user report).
    DynamicsSection(state, attenuation)
    LevelSection(state, attenuation)
}

@Composable
private fun ToneSection(state: AppState, saved: Tone?) {
    val tone = state.current.tone
    val modified = tone.bassDb != 0.0 || tone.trebleDb != 0.0 || tone.vocalsDb != 0.0 || tone.bassTunerDb != 0.0 ||
        tone.bassHz != Tone.DEFAULT_BASS_HZ
    SettingsSection(
        stringResource(R.string.ui_tone),
        trailing = {
            if (modified) {
                val snackbar = LocalSnackbar.current
                val snackScope = LocalSnackScope.current
                TextButton(onClick = {
                    Repo.commit()
                    Repo.editTone {
                        it.copy(
                            bassDb = 0.0,
                            bassHz = Tone.DEFAULT_BASS_HZ,
                            trebleDb = 0.0,
                            vocalsDb = 0.0,
                            bassTunerDb = 0.0,
                            bassCharacter = Tone().bassCharacter,
                        )
                    }
                    Repo.commit()
                    // This tab has no undo key of its own, so the reset offers one.
                    snackScope.offerUndo(snackbar, appText(R.string.ui_tone_reset), undo = Repo::undo, redo = Repo::redo)
                }) { Text(stringResource(R.string.ui_reset_tone)) }
            }
        },
    ) {
        var bassHeld by remember { mutableStateOf(false) }
        ToneSlider(stringResource(R.string.ui_bass), Help.bass, tone.bassDb, saved?.bassDb ?: 0.0, onHeld = { bassHeld = it }) { v -> Repo.editTone { it.copy(bassDb = v) } }
        // Only means something once there's a bass change to place. They open at once, as
        // everything else here does (user report), and close once the slider's let go, so sliding it through zero doesn't
        // flick them in and out and jolt the page (tester feedback).
        val bassRows = rememberRowsShown(if (tone.bassDb > 0.0) 2 else if (tone.bassDb < 0.0) 1 else 0, bassHeld)
        AnimatedVisibility(
            visible = bassRows >= 1 && Disclosure.bassDetail(state),
            enter = expandVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) + fadeIn(tween(SCREEN_MS)),
            exit = shrinkVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) + fadeOut(tween(SCREEN_MS)),
        ) {
          Column {
            RowDivider()
            SliderSetting(
                title = stringResource(R.string.ui_bass_frequency),
                tip = Help.bassFrequency,
                readout = formatHz(tone.bassHz),
                value = tone.bassHz.toFloat(),
                range = 30f..250f,
                default = Tone.DEFAULT_BASS_HZ.toFloat(),
                onChange = { v -> Repo.editTone { it.copy(bassHz = v.toDouble()) } },
                onFinished = Repo::commit,
                resetTo = (saved?.bassHz ?: Tone.DEFAULT_BASS_HZ).toFloat(),
            )
          }
        }
        // Only shapes bass that's been added, so it only shows then.
        AnimatedVisibility(
            visible = bassRows >= 2 && Disclosure.bassDetail(state),
            enter = expandVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) + fadeIn(tween(SCREEN_MS)),
            exit = shrinkVertically(tween(SCREEN_MS, easing = FastOutSlowInEasing)) + fadeOut(tween(SCREEN_MS)),
        ) {
          Column {
            RowDivider()
            SettingBlock(header = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_bass_character), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                    InfoButton(Help.bassCharacter)
                }
                WordSegments(
                    labels = listOf(
                        stringResource(R.string.ui_bass_natural),
                        stringResource(R.string.ui_bass_punch),
                        stringResource(R.string.ui_bass_sustain),
                    ),
                    selected = io.github.dragjon.eigentone.data.BassCharacter.entries.indexOf(tone.bassCharacter),
                    onSelect = { i ->
                        Repo.editTone { it.copy(bassCharacter = io.github.dragjon.eigentone.data.BassCharacter.entries[i]) }
                        Repo.commit()
                    },
                )
            }
          }
        }
        RowDivider()
        ToneSlider(stringResource(R.string.help_vocals_title), Help.vocals, tone.vocalsDb, saved?.vocalsDb ?: 0.0) { v -> Repo.editTone { it.copy(vocalsDb = v) } }
        RowDivider()
        ToneSlider(stringResource(R.string.ui_treble), Help.treble, tone.trebleDb, saved?.trebleDb ?: 0.0) { v -> Repo.editTone { it.copy(trebleDb = v) } }
        // Only on a sound from an earlier version that used both bass controls. Setting it to zero retires it.
        if (tone.bassTunerDb != 0.0) {
            RowDivider()
            ToneSlider(stringResource(R.string.ui_extra_bass, formatHz(tone.bassTunerHz)), Help.extraBass, tone.bassTunerDb) { v ->
                Repo.editTone { it.copy(bassTunerDb = v) }
            }
        }
    }
}

@Composable
private fun ToneSlider(title: String, tip: Tip, value: Double, saved: Double = 0.0, onHeld: (Boolean) -> Unit = {}, onChange: (Double) -> Unit) {
    SliderSetting(
        title = title,
        tip = tip,
        readout = formatDb(value),
        value = value.toFloat(),
        range = toneRange,
        default = 0f,
        origin = 0f,
        onChange = { onChange(snapTone(it)) },
        onFinished = Repo::commit,
        resetTo = saved.toFloat(),
        onHeld = onHeld,
    )
}

@Composable
private fun SpaceSection(state: AppState, saved: Tone?) {
    val openEffect = LocalOpenEffect.current
    val status by Repo.status.collectAsStateWithLifecycle()
    val systemSpatialAudio = rememberSystemSpatialAudio()
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val width = state.current.tone.surround
    val spaceParts = buildList {
        val surround = state.current.tone.surround
        if (surround > 0.0) {
            add(stringResource(if (state.phoneSurround) R.string.help_surround_title else R.string.help_stereo_width_title) + " " + formatPercent(surround))
        }
        if (state.current.tone.crossfeed >= io.github.dragjon.eigentone.data.Crossfeed.OFF) {
            add(stringResource(R.string.ui_crossfeed) + " " + formatPercent(state.current.tone.crossfeed))
        }
        if (state.current.tone.studio.isNotEmpty() && state.current.tone.studioMix >= io.github.dragjon.eigentone.data.Studio.OFF) {
            add(stringResource(R.string.ui_studio) + " " + formatPercent(state.current.tone.studioMix))
        }
        if (state.current.tone.mono >= Mono.OFF) {
            add(stringResource(R.string.help_mono_title) + " " + if (Mono.full(state.current.tone.mono)) stringResource(R.string.ui_mono_full).lowercase() else formatPercent(state.current.tone.mono))
        }
        if (state.current.tone.reverb != ReverbRoom.OFF) add(stringResource(R.string.ui_reverb) + " " + stringResource(reverbName(state.current.tone.reverb)).lowercase())
    }
    val kind = state.widthKind
    SettingsSection(stringResource(R.string.ui_space), summary = foldSummary(spaceParts)) {
        // Which kind of width, right above the slider it changes, so it's plain what the slider is doing, and the two
        // in one group.
        RowGroup {
        Column(Modifier.fillMaxWidth().focusRow("Width")) {
        SettingBlock(stringResource(R.string.ui_width_kind), Help.widthKind, spacing = 8.dp) {
            WordSegments(
                labels = listOf(
                    stringResource(R.string.ui_width_kind_gentle),
                    stringResource(R.string.ui_width_kind_real),
                    stringResource(R.string.ui_width_kind_surround),
                ),
                selected = WidthKind.entries.indexOf(kind),
                onSelect = { i ->
                    val chosen = state.widthChoice(WidthKind.entries[i])
                    Repo.editTone { it.copy(width = chosen) }
                    Repo.commit()
                },
            )
        }
        // Real, chosen while shell access isn't running: gentle stands in, and starting it is one tap away.
        val realWaiting = kind == WidthKind.REAL && !shell.realWidth && !shell.stageReady
        SliderSetting(
            title = stringResource(if (kind == WidthKind.PHONE) R.string.help_surround_title else R.string.help_stereo_width_title),
            tip = if (kind == WidthKind.PHONE) Help.surround else Help.stereoWidth,
            readout = if (width <= 0.0) stringResource(R.string.ui_mode_off) else formatPercent(width),
            value = width.toFloat(),
            range = 0f..1f,
            default = 0f,
            detail = when {
                kind == WidthKind.PHONE && status.spatialError != null -> status.spatialError
                width > 0.0 && systemSpatialAudio -> stringResource(R.string.ui_android_s_own_spatial_audio_is)
                kind != WidthKind.REAL -> null
                shell.realWidth -> stringResource(R.string.ui_width_real)
                shell.widthError != null && width > 0.0 -> stringResource(R.string.ui_width_failed, shell.widthError.orEmpty())
                realWaiting -> stringResource(R.string.ui_width_gentle)
                else -> stringResource(R.string.ui_uses_shell)
            }?.let { if (kind == WidthKind.REAL) shellDetail(it) else it },
            onChange = { v -> Repo.editTone { it.copy(surround = if (v < 0.02f) 0.0 else v.toDouble()) } },
            onFinished = Repo::commit,
            resetTo = (saved?.surround ?: 0.0).toFloat(),
            // Every setting that needs shell access links to it, as Mono does (user decision).
            onOpen = if (kind == WidthKind.REAL) { { openEffect("Shell") } } else null,
            openLabel = stringResource(R.string.ui_open_shell_access),
        )
        }
        }
        // Grouped by what they do, rather than loose rows between groups (user feedback): mixing left and right,
        // then the room around the sound.
        RowGroup {
            Column(Modifier.fillMaxWidth().focusRow("Crossfeed")) { CrossfeedRow(state, saved) }
            Column(Modifier.fillMaxWidth().focusRow("Mono")) { MonoRow(state, saved) }
        }
        RowGroup {
            Column(Modifier.fillMaxWidth().focusRow("Studio")) { StudioRows(state, saved) }
            Column(Modifier.fillMaxWidth().focusRow("Reverb")) { ReverbRow(state, status, saved) }
        }
    }
}

/** Crossfeed for headphones, through shell access, which mixes the channels as Android's effects can't. */
@Composable
private fun CrossfeedRow(state: AppState, saved: Tone?) {
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val output by Repo.output.collectAsStateWithLifecycle()
    val openEffect = LocalOpenEffect.current
    val chosen = state.current.tone.crossfeed
    val on = chosen >= io.github.dragjon.eigentone.data.Crossfeed.OFF
    val ready = shell.stageReady
    val detail = when {
        !on -> stringResource(R.string.ui_crossfeed_off_detail)
        !ready -> stringResource(R.string.ui_crossfeed_needs_shell)
        shell.crossfeedWanted <= 0.0 -> stringResource(if (Mono.full(state.current.tone.mono)) R.string.ui_crossfeed_mono else R.string.ui_mono_paused)
        shell.crossfeeding > 0.0 && output.key == "speaker" -> stringResource(R.string.ui_crossfeed_speaker)
        shell.crossfeeding > 0.0 -> stringResource(R.string.ui_crossfeed_on)
        shell.crossfeedError != null -> stringResource(R.string.ui_crossfeed_failed, shell.crossfeedError.orEmpty())
        else -> stringResource(R.string.ui_uses_shell)
    }
    SliderSetting(
        title = stringResource(R.string.ui_crossfeed),
        tip = Help.crossfeed,
        readout = if (!on) stringResource(R.string.ui_mode_off) else formatPercent(chosen),
        value = chosen.toFloat(),
        range = 0f..1f,
        default = 0f,
        detail = shellDetail(detail),
        onChange = { v -> Repo.editTone { it.copy(crossfeed = if (v < 0.02f) 0.0 else v.toDouble()) } },
        onFinished = Repo::commit,
        resetTo = (saved?.crossfeed ?: 0.0).toFloat(),
        onOpen = { openEffect("Shell") },
        openLabel = stringResource(R.string.ui_open_shell_access),
    )
}

/**
 * Mono and blending. Full mono switches Android's Mono audio, and anything between blends media as the shell. Both
 * need shell access, so this says how far that is from ready, with one row for the next step.
 */
@Composable
private fun MonoRow(state: AppState, saved: Tone?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mono by MonoSwitch.status.collectAsStateWithLifecycle()
    val openEffect = LocalOpenEffect.current
    val shell by io.github.dragjon.eigentone.adb.ShellHelper.status.collectAsStateWithLifecycle()
    // Shell access is set up in Settings or the Shizuku app, so coming back here is when something may have changed.
    LifecycleResumeEffect(Unit) {
        MonoSwitch.refresh()
        onPauseOrDispose { }
    }
    val chosen = state.current.tone.mono
    val access = mono.access
    val on = chosen >= Mono.OFF
    val full = Mono.full(chosen)
    val detail = when {
        mono.leftOn -> stringResource(R.string.ui_mono_left_on)
        !on -> stringResource(R.string.ui_mono_off_detail)
        access == MonoSwitch.Access.NONE -> stringResource(R.string.ui_mono_needs_access)
        // The stage runs in Eigentone once it holds the permission, so a stopped helper only matters before that.
        access == MonoSwitch.Access.HELPER_STOPPED && !mono.stageReady -> when {
            shell.state == io.github.dragjon.eigentone.adb.ShellHelper.State.STARTING -> stringResource(R.string.ui_shell_starting)
            else -> stringResource(R.string.ui_mono_helper_stopped)
        }
        access == MonoSwitch.Access.SHIZUKU_NOT_RUNNING -> stringResource(R.string.ui_mono_not_running)
        access == MonoSwitch.Access.SHIZUKU_NOT_ALLOWED -> stringResource(R.string.ui_mono_not_allowed)
        access == MonoSwitch.Access.SHIZUKU_DENIED -> stringResource(R.string.ui_mono_denied)
        mono.wanted <= 0.0 -> stringResource(R.string.ui_mono_paused)
        full && mono.isOn && !mono.owned -> stringResource(R.string.ui_mono_already_on)
        mono.blending > 0.0 -> stringResource(R.string.ui_mono_blending)
        else -> stringResource(R.string.ui_mono_blend_failed, mono.blendError ?: "")
    }
    SliderSetting(
        title = stringResource(R.string.help_mono_title),
        tip = Help.mono,
        readout = when {
            !on -> stringResource(R.string.ui_mode_off)
            full -> stringResource(R.string.ui_mono_full)
            else -> formatPercent(chosen)
        },
        value = chosen.toFloat(),
        range = 0f..1f,
        default = 0f,
        detail = shellDetail(detail),
        // Snapped at both ends, so off and full mono are easy to land on.
        onChange = { v -> Repo.editTone { it.copy(mono = if (v < 0.02f) 0.0 else if (v > 0.98f) 1.0 else v.toDouble()) } },
        onFinished = {
            Repo.commit()
            if (access == MonoSwitch.Access.SHIZUKU_NOT_ALLOWED && state.current.tone.mono > 0.0) MonoSwitch.requestShizukuAccess()
        },
        resetTo = (saved?.mono ?: 0.0).toFloat(),
        onOpen = { openEffect("Shell") },
        openLabel = stringResource(R.string.ui_open_shell_access),
    )
    fun open(intent: Intent?) {
        if (intent != null) runCatching { context.startActivity(intent) }
    }
    when {
        mono.leftOn -> ActionRow(stringResource(R.string.ui_mono_open_accessibility), Help.mono) {
            open(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        !on -> Unit
        access == MonoSwitch.Access.NONE -> ActionRow(stringResource(R.string.ui_shell_set_up), Help.shellAccess) {
            beginShellPairing(context)
        }
        access == MonoSwitch.Access.HELPER_STOPPED -> ActionRow(stringResource(R.string.ui_shell_start), Help.shellAccess, opens = false, actionIcon = androidx.compose.ui.graphics.vector.rememberVectorPainter(androidx.compose.material.icons.Icons.Filled.PlayArrow)) {
            scope.launch { if (!io.github.dragjon.eigentone.adb.ShellHelper.start()) openWirelessDebugging(context) }
        }
        access == MonoSwitch.Access.SHIZUKU_NOT_ALLOWED -> ActionRow(stringResource(R.string.ui_mono_allow), Help.mono, opens = false) {
            MonoSwitch.requestShizukuAccess()
        }
        access == MonoSwitch.Access.SHIZUKU_NOT_RUNNING || access == MonoSwitch.Access.SHIZUKU_DENIED ->
            ActionRow(stringResource(R.string.ui_mono_open_shizuku), Help.mono) { open(MonoSwitch.shizukuLaunchIntent(context)) }
    }
}


/** Left and right, kept for each device, as headphones that play louder on one side need it and nothing else does. */
@Composable
private fun BalanceRow(state: AppState, output: io.github.dragjon.eigentone.data.OutputInfo) {
    val balance = state.balanceFor(output.key)
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    SliderSetting(
        title = stringResource(R.string.ui_balance),
        tip = Help.balance,
        readout = when {
            balance < -0.005 -> stringResource(R.string.ui_balance_left, formatPercent(-balance))
            balance > 0.005 -> stringResource(R.string.ui_balance_right, formatPercent(balance))
            else -> stringResource(R.string.ui_centre)
        },
        value = balance.toFloat(),
        range = -1f..1f,
        default = 0f,
        origin = 0f,
        // Each output keeps its own, as headphones that play louder on one side need it and nothing else does.
        detail = when {
            shell.balanceLeftOn -> stringResource(R.string.ui_balance_left_on)
            shell.trueBalance -> stringResource(R.string.ui_balance_true, output.label)
            !shell.balanceOwned && kotlin.math.abs(shell.balanceNow) > io.github.dragjon.eigentone.data.TrueBalance.SAME ->
                stringResource(R.string.ui_balance_android_set, output.label)
            else -> stringResource(R.string.ui_balance_for_output, output.label)
        },
        onChange = { v ->
            Repo.update { it.withLegacyBalanceMovedTo(output).let { s -> s.copy(balances = s.balances + (output.key to v.toDouble())) } }
        },
    )
}

/** Says which apps it really reaches, because Android only allows a reverb on apps that announce their audio. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReverbRow(state: AppState, status: EngineStatus, saved: Tone?) {
    val context = LocalContext.current
    val chosen = state.current.tone.reverb
    val openEffect = LocalOpenEffect.current
    SettingBlock(header = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui_reverb), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
            InfoButton(Help.reverb)
        }
        // No Off chip: with none chosen it's off, and tapping the chosen room again turns it off (user decision).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReverbRoom.entries.filter { it != ReverbRoom.OFF }.forEach { room ->
                FilterChip(
                    selected = chosen == room,
                    onClick = {
                        Repo.editTone { it.copy(reverb = if (chosen == room) ReverbRoom.OFF else room) }
                        Repo.commit()
                    },
                    label = { Text(stringResource(reverbName(room)), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Palette.LitFill.copy(alpha = QUIET_TINT),
                        selectedLabelColor = Palette.LitBright,
                        labelColor = Palette.Text,
                    ),
                )
            }
        }
        fun names(packages: List<String>) = packages.joinToString { appLabel(context, it) }
        val shell by MonoSwitch.status.collectAsStateWithLifecycle()
        val shellReady = shell.stageReady
        // It reaches every app through shell access, so it links there as every such setting does (user decision).
        DetailWithOpen(
            shellDetail(note = R.string.ui_reverb_shell_note, detail = when {
                status.reverbEveryApp -> stringResource(R.string.ui_reverb_every_app)
                !state.enabled -> stringResource(R.string.ui_reverb_detail_off)
                chosen != ReverbRoom.OFF && shell.reverbError != null ->
                    stringResource(R.string.ui_reverb_every_app_failed, shell.reverbError.orEmpty())
                chosen == ReverbRoom.OFF && shellReady -> stringResource(R.string.ui_reverb_detail_shell)
                status.reverbApps.isNotEmpty() -> stringResource(R.string.ui_reverb_reaching, names(status.reverbApps))
                chosen != ReverbRoom.OFF -> stringResource(R.string.ui_reverb_waiting)
                status.announcedApps.isNotEmpty() -> stringResource(R.string.ui_reverb_can_reach, names(status.announcedApps))
                else -> stringResource(R.string.ui_reverb_detail_off)
            }),
            onOpen = { openEffect("Shell") },
            openLabel = stringResource(R.string.ui_open_shell_access),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    // Inset like every other slider, rather than twice over inside the chips' column.
    if (chosen != ReverbRoom.OFF) {
        SliderSetting(
            title = stringResource(R.string.ui_reverb_amount),
            tip = Help.reverbAmount,
            readout = formatPercent(state.current.tone.reverbAmount),
            value = state.current.tone.reverbAmount.toFloat(),
            range = 0f..1f,
            default = 0.6f,
            onChange = { v -> Repo.editTone { it.copy(reverbAmount = v.toDouble()) } },
            onFinished = Repo::commit,
            resetTo = (saved?.takeIf { it.reverb != ReverbRoom.OFF }?.reverbAmount ?: 0.6).toFloat(),
        )
    }
}

private fun reverbName(room: ReverbRoom): Int = when (room) {
    ReverbRoom.OFF -> R.string.ui_mode_off
    ReverbRoom.SMALL_ROOM -> R.string.ui_reverb_small_room
    ReverbRoom.MEDIUM_ROOM -> R.string.ui_reverb_medium_room
    ReverbRoom.LARGE_ROOM -> R.string.ui_reverb_large_room
    ReverbRoom.MEDIUM_HALL -> R.string.ui_reverb_medium_hall
    ReverbRoom.LARGE_HALL -> R.string.ui_reverb_large_hall
    ReverbRoom.PLATE -> R.string.ui_reverb_plate
}

/** This output's correction, or the offer to make one from its latest hearing check. */
@Composable
private fun EarCorrectionRows(state: AppState) {
    val output by Repo.output.collectAsStateWithLifecycle()
    val key = output.key
    val ears = state.earsFor(key)
    val record = state.hearings[key]
    val measured = remember(record) { record?.result() }
    fun setEars(new: io.github.dragjon.eigentone.data.EarCorrection?) = Repo.editDevice {
        it.copy(earCorrections = if (new == null) it.earCorrections - key else it.earCorrections + (key to new))
    }
    val snackbar = LocalSnackbar.current
    val snackScope = LocalSnackScope.current

    /** Replacing or removing a correction acts at once, so it can be taken back for a moment. */
    fun replaceEars(new: io.github.dragjon.eigentone.data.EarCorrection?, message: String) {
        val old = state.earCorrections[key]
        setEars(new)
        snackScope.offerUndo(snackbar, message, undo = { setEars(old) }, redo = { setEars(new) })
    }

    if (Profiles.supportsModes(key)) {
        if (ears != null) {
            RowDivider()
            SwitchSetting(stringResource(R.string.ui_ear_correction), Help.earCorrection, ears.enabled, detail = stringResource(R.string.ui_a_separate_eq_for_each_ear, output.label)) { on ->
                setEars(ears.copy(enabled = on))
            }
            EarCurvesGraph(ears, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), markers = true)
            // The latest check is always shown, so a new one replaces the old graph even with a correction in use.
            if (measured != null && record != null) {
                val latest = remember(measured) { measured.earCorrection() }
                val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(record.measuredAt))
                RowDivider()
                HearingGraph(measured, Modifier.padding(16.dp))
                if (latest.hasChanges && (latest.left != ears.left || latest.right != ears.right)) {
                    RowDivider()
                    ActionRow(
                        stringResource(R.string.ui_use_latest_check),
                        Help.earCorrection,
                        detail = stringResource(R.string.ui_correction_from_check_on, date),
                        opens = false,
                    ) { replaceEars(latest.copy(enabled = ears.enabled), appText(R.string.ui_ear_correction_updated)) }
                }
            }
            RowDivider()
            ActionRow(stringResource(R.string.ui_remove_ear_correction), Help.earCorrection, opens = false, danger = true) {
                replaceEars(null, appText(R.string.ui_ear_correction_removed))
            }
        } else if (measured != null && record != null) {
            // Offered until it's used, so leaving the hearing check without choosing doesn't lose it.
            val correction = remember(measured) { measured.earCorrection() }
            val recommended = measured.earCorrectionIsRecommended()
            val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(record.measuredAt))
            RowDivider()
            HearingGraph(measured, Modifier.padding(16.dp))
            RowDivider()
            if (correction.hasChanges) {
                ActionRow(
                    if (recommended) stringResource(R.string.ui_correct_each_ear) else stringResource(R.string.ui_correct_each_ear_anyway),
                    Help.earCorrection,
                    detail = if (recommended) {
                        stringResource(R.string.ui_for_from_your_hearing_check_on, output.label, date)
                    } else {
                        stringResource(R.string.ui_for_from_your_check_on, output.label, date, earsCloseNote(measured))
                    },
                    opens = false,
                ) { setEars(correction) }
            } else {
                Text(
                    earsCloseNote(measured),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextDim,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
    val others = (state.earCorrections.keys - key).map { state.hearings[it]?.headphones ?: it.substringAfter(':') }
    if (others.isNotEmpty()) {
        RowDivider()
        Text(
            stringResource(R.string.ui_ear_correction_is_also_saved_for, others.joinToString()),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextDim,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun DynamicsSection(state: AppState, attenuation: Double) {
    val scheduledNight by Repo.scheduledNight.collectAsStateWithLifecycle()
    val volumeParts = buildList {
        if (state.nightMode > 0.001) add(stringResource(R.string.ui_night_mode) + " " + formatPercent(state.nightMode))
        if (state.leveller > 0.001) add(stringResource(R.string.ui_volume_leveller) + " " + formatPercent(state.leveller))
        if (state.nightSchedule.enabled) add(stringResource(R.string.ui_night_mode_schedule))
    }
    // Adapt to volume lives only on the device tab, beside the usual volume and strength it needs. A second switch
    // here changed the same setting (user decision).
    SettingsSection(stringResource(R.string.ui_dynamics), summary = foldSummary(volumeParts), tip = Help.everyPreset) {
        SliderSetting(
            title = stringResource(R.string.ui_night_mode),
            tip = Help.nightMode,
            readout = if (state.nightMode <= 0.001) stringResource(R.string.ui_mode_off) else formatPercent(state.nightMode),
            value = state.nightMode.toFloat(),
            range = 0f..1f,
            default = 0f,
            onChange = { v -> Repo.update { it.copy(nightMode = v.toDouble()) } },
        )
        RowDivider()
        SliderSetting(
            title = stringResource(R.string.ui_volume_leveller),
            tip = Help.leveller,
            readout = if (state.leveller <= 0.001) stringResource(R.string.ui_mode_off) else formatPercent(state.leveller),
            value = state.leveller.toFloat(),
            range = 0f..1f,
            default = 0f,
            detail = when {
                state.leveller <= 0.001 -> null
                state.nightMode > 0.001 || scheduledNight -> stringResource(R.string.ui_night_mode_is_on_so_it)
                state.current.tone.compressor.enabled -> stringResource(R.string.ui_this_preset_s_compressor_is_on)
                else -> null
            },
            onChange = { v -> Repo.update { it.copy(leveller = if (v < 0.02f) 0.0 else v.toDouble()) } },
        )
        RowDivider()
        val schedule = state.nightSchedule
        fun updateSchedule(change: (io.github.dragjon.eigentone.data.NightSchedule) -> io.github.dragjon.eigentone.data.NightSchedule) =
            Repo.update { it.copy(nightSchedule = change(it.nightSchedule)) }
        SwitchSetting(stringResource(R.string.ui_night_mode_schedule), Help.nightSchedule, schedule.enabled) { on -> updateSchedule { it.copy(enabled = on) } }
        if (schedule.enabled) {
            TimeSetting(stringResource(R.string.help_night_schedule_start_title), Help.nightScheduleStart, schedule.startMinute) { m -> updateSchedule { it.copy(startMinute = m) } }
            TimeSetting(stringResource(R.string.help_night_schedule_end_title), Help.nightScheduleEnd, schedule.endMinute) { m -> updateSchedule { it.copy(endMinute = m) } }
            if (schedule.startMinute == schedule.endMinute) {
                Text(
                    stringResource(R.string.ui_the_start_and_end_are_the_same_so_night),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Danger,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            SliderSetting(
                title = stringResource(R.string.ui_scheduled_strength),
                tip = Help.nightScheduleAmount,
                readout = formatPercent(schedule.amount),
                value = schedule.amount.toFloat(),
                range = 0.1f..1f,
                default = 0.6f,
                onChange = { v -> updateSchedule { it.copy(amount = v.toDouble()) } },
            )
        }
    }
}

/**
 * Equal loudness: what's being added right now, drawn live, and the usual volume it works from, which each
 * pair of headphones keeps separately because they play at different levels.
 */
@Composable
private fun EqualLoudnessRows(state: AppState, attenuation: Double) {
    val output by Repo.output.collectAsStateWithLifecycle()
    val usual = state.usualVolumeDb(output.key)
    val quieter = EqualLoudness.quieter(attenuation, usual)
    val strength = state.loudnessStrengthFor(output.key)
    val added = remember(quieter, strength) { EqualLoudness.correction(quieter, strength) }
    fun at(hz: Double) = if (added.isEmpty()) 0.0 else GraphicEq.interpolate(added.map { it.hz to it.db }, hz)
    fun setUsual(db: Double) = Repo.editDevice { it.copy(loudnessUsual = it.loudnessUsual + (output.key to db.coerceIn(0.0, USUAL_MAX_DB))) }

    // What it's adding now, straight under its switch, as ear correction shows its curves, with the same spacing.
    VisualBlock {
        LoudnessGraph(added, Modifier)
        Text(
            if (added.isEmpty()) {
                stringResource(R.string.ui_loudness_none)
            } else {
                stringResource(R.string.ui_loudness_now, formatAmount(quieter), formatDb(at(LOUDNESS_LOW_HZ)), formatDb(at(LOUDNESS_HIGH_HZ)))
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (added.isEmpty()) Palette.TextDim else Palette.Text,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_strength),
        tip = Help.loudnessStrength,
        readout = formatPercent(strength),
        value = strength.toFloat(),
        range = 0f..1f,
        default = 1f,
        detail = stringResource(R.string.ui_strength_for, output.label),
        onChange = { v -> Repo.editDevice { it.copy(loudnessStrengths = it.loudnessStrengths + (output.key to kotlin.math.round(v * 20.0) / 20.0)) } },
    )
    RowDivider()
    // Setting it from the volume now is part of this setting, so it's a quiet button on it rather than a row of its
    // own between two sliders (tester feedback), and only usable when it would change something.
    SliderSetting(
        title = stringResource(R.string.ui_usual_volume),
        tip = Help.usualVolume,
        readout = stringResource(R.string.ui_db_below_full, formatHalfDb(usual)),
        value = usual.toFloat(),
        range = 0f..USUAL_MAX_DB.toFloat(),
        default = EqualLoudness.DEFAULT_USUAL_DB.toFloat(),
        detail = stringResource(R.string.ui_usual_volume_for, output.label, formatHalfDb(attenuation)),
        onChange = { v -> setUsual(kotlin.math.round(v * 2.0) / 2.0) },
        action = stringResource(R.string.ui_use_current_volume_short),
        // By the half dB both are shown in. By the unrounded volume, it lit while both read the same, and moved the
        // bar a little when pressed (user report).
        actionEnabled = halfDb(usual) != halfDb(attenuation),
        onAction = { setUsual(halfDb(attenuation)) },
    )
}

/** The correction being added right now, from 20 Hz to 20 kHz, on a 0 to 15 dB scale. */
@Composable
private fun LoudnessGraph(points: List<io.github.dragjon.eigentone.data.ShapePoint>, modifier: Modifier) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(color = Palette.TextDim, fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp), fontFamily = ReadoutFamily)
    androidx.compose.foundation.Canvas(
        modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(PanelShape)
            .background(Palette.SurfaceHigh)
            .semantics { contentDescription = appText(R.string.ui_loudness_graph) },
    ) {
        val pad = 6.dp.toPx()
        val h = size.height - pad * 2
        fun x(hz: Double) = (Eq.logPosition(hz) * size.width).toFloat()
        fun y(db: Double) = (pad + (1 - (db + LOUDNESS_GRAPH_FLOOR) / (EqualLoudness.MAX_BOOST_DB + LOUDNESS_GRAPH_FLOOR)) * h).toFloat()
        for (hz in listOf(100.0, 1000.0, 10000.0)) {
            drawLine(Palette.Line, androidx.compose.ui.geometry.Offset(x(hz), 0f), androidx.compose.ui.geometry.Offset(x(hz), size.height), strokeWidth = 1f)
        }
        drawLine(Palette.Outline, androidx.compose.ui.geometry.Offset(0f, y(0.0)), androidx.compose.ui.geometry.Offset(size.width, y(0.0)), strokeWidth = 1f)
        val curve = androidx.compose.ui.graphics.Path()
        val samples = 64
        for (i in 0..samples) {
            val hz = Eq.logFreq(i.toDouble() / samples)
            val db = if (points.isEmpty()) 0.0 else GraphicEq.interpolate(points.map { it.hz to it.db }, hz)
            if (i == 0) curve.moveTo(x(hz), y(db)) else curve.lineTo(x(hz), y(db))
        }
        drawPath(curve, if (points.isEmpty()) Palette.TextDim else Palette.Lit, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        val top = measurer.measure("+${EqualLoudness.MAX_BOOST_DB.toInt()}", labelStyle)
        drawText(top, topLeft = androidx.compose.ui.geometry.Offset(4.dp.toPx(), y(EqualLoudness.MAX_BOOST_DB)))
        val zero = measurer.measure("0", labelStyle)
        drawText(zero, topLeft = androidx.compose.ui.geometry.Offset(4.dp.toPx(), y(0.0) - zero.size.height))
    }
}

private const val USUAL_MAX_DB = 45.0
private const val LOUDNESS_LOW_HZ = 50.0
private const val LOUDNESS_HIGH_HZ = 10000.0
private const val LOUDNESS_GRAPH_FLOOR = 3.0

private fun formatAmount(db: Double): String = String.format(Locale.US, "%.0f", db)

/** To the half dB the usual volume is kept in. */
private fun halfDb(db: Double): Double = kotlin.math.round(db * 2.0) / 2.0

/** A half-dB amount as it's kept: "21" or "20.5". */
private fun formatHalfDb(db: Double): String = halfDb(db).let { if (it % 1.0 == 0.0) String.format(Locale.US, "%.0f", it) else String.format(Locale.US, "%.1f", it) }

/** One-tap limiter settings. Each is a designed starting point, adjustable afterwards. */
private enum class LimiterStyle(val label: Int, val settings: LimiterSettings) {
    SAFE(R.string.ui_limiter_safe, LimiterSettings()),
    TRANSPARENT(R.string.ui_limiter_transparent, LimiterSettings(attackMs = 5.0, releaseMs = 250.0, ratio = 10.0, thresholdDb = -1.0)),
    BRICKWALL(R.string.ui_limiter_brickwall, LimiterSettings(attackMs = 0.5, releaseMs = 40.0, ratio = 50.0, thresholdDb = -1.0)),
    LOUD(R.string.ui_limiter_loud, LimiterSettings(attackMs = 1.0, releaseMs = 80.0, ratio = 20.0, thresholdDb = -6.0, postGainDb = 5.0)),
}

private fun AppState.withLimiter(l: LimiterSettings) = copy(
    limiterAttackMs = l.attackMs,
    limiterReleaseMs = l.releaseMs,
    limiterRatio = l.ratio,
    limiterThresholdDb = l.thresholdDb,
    limiterPostGainDb = l.postGainDb,
)

/** Styles, and the timing and gain controls tucked away until wanted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimiterDetails(state: AppState) {
    val current = state.limiterSettings()
    var open by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LimiterStyle.entries.forEach { style ->
            FilterChip(
                selected = current == style.settings.clamped(),
                onClick = { Repo.update { it.withLimiter(style.settings) } },
                label = { Text(stringResource(style.label), maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Palette.LitFill.copy(alpha = QUIET_TINT),
                    selectedLabelColor = Palette.LitBright,
                    labelColor = Palette.Text,
                ),
            )
        }
    }
    Text(
        stringResource(R.string.ui_limiter_ceiling, formatDb(current.ceilingDb)),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextDim,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    )
    DisclosureRow(stringResource(R.string.ui_limiter_more), open) { open = !open }
    if (!open) return
    SliderSetting(
        title = stringResource(R.string.ui_limiter_attack),
        tip = Help.limiterAttack,
        readout = String.format(Locale.US, "%.1f ms", current.attackMs),
        value = current.attackMs.toFloat(),
        range = 0.1f..50f,
        default = 1f,
        onChange = { v -> Repo.update { it.copy(limiterAttackMs = kotlin.math.round(v * 10.0) / 10.0) } },
    )
    SliderSetting(
        title = stringResource(R.string.ui_limiter_release),
        tip = Help.limiterRelease,
        readout = String.format(Locale.US, "%.0f ms", current.releaseMs),
        value = current.releaseMs.toFloat(),
        range = 10f..1000f,
        default = 60f,
        onChange = { v -> Repo.update { it.copy(limiterReleaseMs = kotlin.math.round(v).toDouble()) } },
    )
    SliderSetting(
        title = stringResource(R.string.ui_limiter_ratio),
        tip = Help.limiterRatio,
        readout = String.format(Locale.US, "%.0f : 1", current.ratio),
        value = current.ratio.toFloat(),
        range = 1f..50f,
        default = 10f,
        onChange = { v -> Repo.update { it.copy(limiterRatio = kotlin.math.round(v).toDouble()) } },
    )
    SliderSetting(
        title = stringResource(R.string.ui_limiter_post_gain),
        tip = Help.limiterPostGain,
        readout = formatDb(current.postGainDb),
        value = current.postGainDb.toFloat(),
        range = 0f..12f,
        default = 0f,
        detail = if (state.limiterPostGainDb > current.postGainDb + 0.01) stringResource(R.string.ui_limiter_post_gain_capped) else null,
        onChange = { v -> Repo.update { it.copy(limiterPostGainDb = snapTone(v)) } },
    )
}

/** Opens a clock, which follows the phone's 12 or 24 hour setting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeSetting(title: String, tip: Tip, minute: Int, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    var picking by remember { mutableStateOf(false) }
    ActionRow(title, tip, detail = NightSchedule.formatTime(minute, is24Hour)) { picking = true }
    if (picking) {
        val clock = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60, is24Hour = is24Hour)
        MotionDialog(
            onDismissRequest = { picking = false },
            containerColor = Palette.Tooltip,
            title = { Text(title) },
            text = { TimePicker(state = clock) },
            confirmButton = {
                TextButton(onClick = {
                    onChange(clock.hour * 60 + clock.minute)
                    picking = false
                }) { Text(stringResource(R.string.ui_set)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

/** Says when these settings could push peaks over, which they can't do while automatic headroom has room. */
@Composable
private fun ClipWarning(saved: AppState, attenuation: Double) {
    // As it's heard: with Eigentone off, or an app left alone, nothing here is adding to the level.
    val left = leftAloneNow()
    val state = remember(saved, left) { io.github.dragjon.eigentone.data.LeaveAlone.heard(saved, left) }
    if (!state.enabled) return
    val output by Repo.output.collectAsStateWithLifecycle()
    val scheduledNight by Repo.scheduledNight.collectAsStateWithLifecycle()
    val estimate = remember(state, attenuation, output.key, scheduledNight) {
        Processing.peakEstimate(state, attenuation, output.key, scheduledNight)
    }
    if (estimate.risk == ClipRisk.NONE) return
    val peak = formatDb(estimate.peakDb)
    Text(
        if (estimate.risk == ClipRisk.CLIPPING) {
            stringResource(R.string.ui_loud_music_could_reach_which_can, peak)
        } else {
            stringResource(R.string.ui_loud_music_could_reach_the_limiter, peak)
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (estimate.risk == ClipRisk.CLIPPING) Palette.Danger else Palette.TextDim,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
}

@Composable
private fun LevelSection(state: AppState, attenuation: Double) {
    val effective = Processing.effectiveFilters(state, attenuation, Repo.output.value.key)
    val input = Processing.inputOf(state.current, effective, state.autoHeadroom)
    val levelParts = buildList {
        if (!state.autoHeadroom) add(stringResource(R.string.ui_automatic_headroom) + " " + stringResource(R.string.ui_mode_off).lowercase())
        add(
            if (state.limiter) stringResource(R.string.ui_limiter) + " " + formatDb(state.limiterSettings().ceilingDb)
            else stringResource(R.string.ui_limiter) + " " + stringResource(R.string.ui_mode_off).lowercase(),
        )
    }
    SettingsSection(stringResource(R.string.ui_level), summary = foldSummary(levelParts), tip = Help.everyPreset) {
        SwitchSetting(
            stringResource(R.string.ui_automatic_headroom),
            Help.headroom,
            state.autoHeadroom,
            detail = stringResource(R.string.ui_level_going_into_the_eq, formatDb(input)),
        ) { on -> Repo.update { it.copy(autoHeadroom = on) } }
        RowDivider()
        ClipWarning(state, attenuation)
        SwitchSetting(stringResource(R.string.ui_limiter), Help.limiter, state.limiter) { on -> Repo.update { it.copy(limiter = on) } }
        if (state.limiter) {
            SliderSetting(
                title = stringResource(R.string.ui_limiter_threshold),
                tip = Help.limiterThreshold,
                readout = formatDb(state.limiterThresholdDb),
                value = state.limiterThresholdDb.toFloat(),
                range = -12f..0f,
                default = -1f,
                origin = 0f,
                onChange = { v -> Repo.update { it.copy(limiterThresholdDb = snapTone(v)) } },
            )
            if (Disclosure.limiterDetail(state)) LimiterDetails(state)
        }
        if (Disclosure.matchBypass(state)) {
            RowDivider()
            SwitchSetting(stringResource(R.string.ui_level_matched_bypass), Help.matchBypass, state.matchBypass) { on ->
                Repo.update { it.copy(matchBypass = on) }
            }
        }
    }
}

/** Shows a message through the screen's snackbar. */
/** Why something failed, in words, never "null" when an error carries no message. */
private fun reason(error: Throwable?): String = error?.message ?: error?.javaClass?.simpleName ?: "unknown error"

/** Opens another app's screen, without crashing when no app on this phone can handle it. */
private fun android.content.Context.openSafely(intent: Intent): Boolean =
    runCatching { startActivity(intent) }.isSuccess


/**
 * Everything about what's connected: its correction, the preset it switches to, your ears, and how it adapts
 * to quiet listening. Each output keeps its own, so this page follows whatever is plugged in.
 */
@Composable
private fun HeadphonesTab(state: AppState) {
    val scope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current
    val output by Repo.output.collectAsStateWithLifecycle()
    val attenuation by Repo.attenuationDb.collectAsStateWithLifecycle()
    var finding by remember { mutableStateOf(false) }
    var tuning by remember { mutableStateOf(false) }
    var measuringRoom by remember { mutableStateOf(false) }
    val preset = state.current
    val saved = savedPreset(state)?.tone

    val kind = output.kind
    val hasCorrection = preset.hasCorrection

    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(kind.icon()), contentDescription = null, tint = Palette.Lit, modifier = Modifier.padding(end = 12.dp).size(28.dp))
        Column {
            Text(output.label, style = MaterialTheme.typography.titleLarge, color = Palette.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(
                    when (kind) {
                        OutputKind.PHONE -> R.string.ui_device_scope_phone
                        OutputKind.SPEAKER -> R.string.ui_device_scope_speaker
                        OutputKind.CAR -> R.string.ui_device_scope_car
                        else -> R.string.ui_hp_scope
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextDim,
            )
        }
    }

    // Straight into the ears, so how loud it is matters most here (user request), and it leads the tab (user decision).
    if (kind.isWorn) SafeVolumeSection(io.github.dragjon.eigentone.data.LeaveAlone.heard(state, leftAloneNow()))

    // Headphone corrections are measured on heads, so finding one only makes sense for something worn.
    // Anything else still shows the strength of a correction its preset already has.
    // A speaker or a car can be measured where you listen. The phone's own speaker can't, since its
    // microphone sits right beside it and would hear the phone rather than the room.
    val canMeasure = kind == OutputKind.SPEAKER || kind == OutputKind.CAR
    if (kind.isWorn || hasCorrection || canMeasure) SettingsSection(stringResource(R.string.ui_hp_correction)) {
        if (kind.isWorn) {
            ActionRow(stringResource(if (kind == OutputKind.EARBUDS) R.string.ui_find_earbuds else R.string.ui_find_headphones), Help.find) { finding = true }
        }
        if (canMeasure) {
            ActionRow(stringResource(R.string.ui_measure_action), Help.measure, detail = stringResource(R.string.ui_measure_action_detail)) { measuringRoom = true }
        }
        if (hasCorrection) {
            if (kind.isWorn || canMeasure) RowDivider()
            SliderSetting(
                title = stringResource(if (kind.isWorn) R.string.ui_headphone_correction else R.string.ui_hp_correction),
                tip = Help.correction,
                readout = if (preset.tone.correction <= 0.0) stringResource(R.string.ui_mode_off) else formatPercent(preset.tone.correction),
                value = preset.tone.correction.toFloat(),
                range = 0f..1f,
                default = 1f,
                detail = stringResource(R.string.ui_saved_with, preset.name),
                onChange = { v -> Repo.editTone { it.copy(correction = kotlin.math.round(v * 20.0) / 20.0) } },
                onFinished = Repo::commit,
                resetTo = (saved?.correction ?: 1.0).toFloat(),
            )
        }
        if (preset.filters.any { it.gainDb != 0.0 } || preset.tone.importedCurve.isNotEmpty()) {
            RowDivider()
            ActionRow(stringResource(R.string.ui_tune_correction), Help.tuner, detail = stringResource(R.string.ui_use_less_of_it_or_add_bass_or_treble_bac)) { tuning = true }
        }
    }

    OutputSection(state, output.key, output.label)

    BluetoothCodecSection(state, output.key)

    SettingsSection(stringResource(R.string.ui_your_ears)) {
        // Balance is about the ears too, and belongs to the device, so it's here on every output (user decision).
        BalanceRow(state, output)
        RowDivider()
        if (kind.isWorn) {
            ActionRow(stringResource(R.string.ui_hearing_check), Help.hearing, detail = stringResource(R.string.ui_builds_a_curve_for_how_you_hear), onClick = LocalOpenHearing.current)
            EarCorrectionRows(state)
        } else {
            // A speaker reaches both ears at once, and the room changes what each one hears.
            Text(
                stringResource(R.string.ui_ears_need_headphones, output.label),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextDim,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    SettingsSection(stringResource(R.string.ui_quiet_listening)) {
        // The switch stays at the top whether it's on or off, as every other feature's does, and turning it on shows
        // its settings under it. It used to give way to them once on, which left Strength as the only way to quiet it
        // from here (tester feedback).
        SwitchSetting(
            stringResource(R.string.ui_adapt_to_volume),
            Help.loudness,
            state.loudness,
            detail = if (state.loudness) null else stringResource(R.string.ui_quiet_turn_on, output.label),
        ) { on -> Repo.editDevice { it.copy(loudness = on) } }
        if (state.loudness) {
            RowDivider()
            EqualLoudnessRows(state, attenuation)
        }
    }

    SettingsSection(stringResource(R.string.ui_listening_tools)) {
        ActionRow(stringResource(R.string.ui_find_my_sound), Help.finder, detail = stringResource(R.string.ui_a_short_guided_listening_test), onClick = LocalOpenFinder.current)
        RowDivider()
        ActionRow(stringResource(R.string.ui_refine), Help.refine, detail = stringResource(R.string.ui_refine_detail), onClick = LocalOpenRefine.current)
        // On every output, phone speaker included (tester feedback). A speaker's peaks are partly the room's, which the
        // microphone measurement handles better, but its own worst ones are just as easy to hear and mark by ear.
        if (Disclosure.measureTools(state)) {
            RowDivider()
            ActionRow(stringResource(R.string.ui_find_peaks_for_me), Help.peakFinder, detail = stringResource(R.string.ui_a_guided_test_that_finds_peaks_and_dips), onClick = LocalOpenPeaks.current)
            RowDivider()
            ActionRow(stringResource(R.string.ui_frequency_sweep), Help.sweep, detail = stringResource(R.string.ui_find_and_fix_peaks_in_your_headphones_by), onClick = LocalOpenSweep.current)
        }
    }

    if (finding) {
        AutoEqDialog(onDismiss = { finding = false }) { result ->
            scope.notify(snackbar, result)
            finding = false
            // A correction is the moment people find it too neutral, so offer this straight away, once the
            // search has finished closing rather than over it.
            scope.launch {
                kotlinx.coroutines.delay(DIALOG_GAP_MS)
                tuning = true
            }
        }
    }
    if (tuning) CorrectionTuner(onDismiss = { tuning = false })
    if (measuringRoom) {
        RoomMeasureDialog(output, onDismiss = { measuringRoom = false }) { name ->
            measuringRoom = false
            scope.notify(snackbar, appText(R.string.ui_added, name))
        }
    }
}

@Composable
private fun PresetsTab(state: AppState) {
    PresetListSection(state)
    if (Disclosure.perApp(state)) PerAppSection(state)
    ManageSection(state)
}

@Composable
private fun OutputSection(state: AppState, outputKey: String, outputLabel: String) {
    val supportsModes = Profiles.supportsModes(outputKey)
    val assignKey = if (supportsModes) Profiles.modeKey(outputKey, state.listeningMode) else outputKey
    val assigned = Profiles.presetIdFor(state, outputKey)?.let(Repo::findPreset)
    val alreadyAssigned = assigned?.id == state.current.id
    var choosing by rememberSaveable { mutableStateOf(false) }
    val snackScope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current

    // Kept at once rather than waiting in the device tab's draft, since it's a choice about presets, not a setting of
    // the device (tester feedback), so it says so and offers Undo, as other instant changes do.
    fun assign(key: String, presetId: String?) {
        val before = Repo.assignToOutput(key, presetId)
        val message = presetId?.let(Repo::findPreset)?.let { appText(R.string.ui_assigned_to_output, it.name, outputLabel) }
            ?: appText(R.string.ui_unassigned_output, outputLabel)
        snackScope.offerUndo(snackbar, message, undo = { Repo.assignToOutput(key, before) }, redo = { Repo.assignToOutput(key, presetId) })
    }

    SettingsSection(stringResource(R.string.ui_hp_preset)) {
        // Rows like the rest of the tab: what's assigned, its name beneath and Clear beside it, then each way to change
        // it as a row of its own. Buttons stacked under the name, with Clear floating between lines, read as untidy
        // (tester feedback).
        // Tapping it lists every preset to choose from, rather than having to switch to one elsewhere first and come
        // back to assign it (tester feedback).
        val choosePress = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(
                    interactionSource = choosePress,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.ui_choose_assigned_label),
                ) { choosing = true }
                .insetPress(choosePress)
                .padding(start = (16 - ROW_PRESS_INSET_DP).dp, end = (8 - ROW_PRESS_INSET_DP).dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SettingLabel(stringResource(R.string.ui_assigned_preset), Help.outputPreset)
                Row(
                    Modifier.padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        assigned?.name ?: stringResource(R.string.ui_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (assigned != null) Palette.Lit else Palette.TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // The preset in use is the assigned one, said as a fact beside it rather than as a button that
                    // does nothing (tester feedback).
                    if (alreadyAssigned) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = stringResource(R.string.ui_current_preset_assigned),
                            tint = Palette.Lit,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            if (assigned != null) {
                // Clears the mode's own choice first, then the output's main one.
                val clearKey = if (assignKey in state.outputProfiles) assignKey else outputKey
                TextButton(onClick = { assign(clearKey, null) }) { Text(stringResource(R.string.ui_clear)) }
            }
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = Palette.TextDim,
                modifier = Modifier.padding(horizontal = 4.dp).size(24.dp),
            )
        }
        if (choosing) {
            AssignPresetDialog(
                state = state,
                outputLabel = outputLabel,
                assignedId = assigned?.id,
                onDismiss = { choosing = false },
            ) { preset ->
                choosing = false
                assign(assignKey, preset.id)
                // These are connected, so they switch to it now too, rather than showing one preset while playing
                // another (user decision).
                Repo.loadPreset(preset)
            }
        }
        if (supportsModes) {
            RowDivider()
            SettingBlock(header = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_earbud_noise_mode), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                    InfoButton(Help.noiseMode)
                }
                val modes = ListeningMode.entries
                // Equal thirds, as the theme's choice is, rather than chips as wide as their words (tester feedback).
                SlidingToggle(
                    options = modes.map { ToggleOption(listeningModeLabel(it)) },
                    selected = modes.indexOf(state.listeningMode),
                    onSelect = { Repo.setListeningMode(modes[it]) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
        RowDivider()
        SwitchSetting(stringResource(R.string.ui_switch_automatically), Help.autoSwitch, state.autoSwitch) { on ->
            Repo.editDevice { it.copy(autoSwitch = on) }
        }
    }
}

/** Every preset, the user's own first with starred ones at the top, then the built-in ones, to assign to an output. */
@Composable
internal fun AssignPresetDialog(
    state: AppState,
    outputLabel: String,
    assignedId: String?,
    onDismiss: () -> Unit,
    onPick: (Preset) -> Unit,
) {
    val own = remember(state.presets, state.favorites) { PresetOrganiser.starredFirst(state.presets, state.favorites) }
    val builtIn = BuiltIns.all
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_choose_assigned_title, outputLabel)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                fun heading(text: Int) = item(key = "h$text") {
                    Text(
                        stringResource(text).uppercase(),
                        style = PanelLegendSmall,
                        color = Palette.TextDim,
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                if (own.isNotEmpty()) {
                    heading(R.string.ui_your_presets)
                    items(own, key = { "o" + it.id }) { AssignChoice(it, inUse = it.id == state.current.id, assigned = it.id == assignedId) { onPick(it) } }
                }
                heading(R.string.ui_built_in_presets)
                items(builtIn, key = { "b" + it.id }) { AssignChoice(it, inUse = it.id == state.current.id, assigned = it.id == assignedId) { onPick(it) } }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}

/** One preset in [AssignPresetDialog]: the one assigned is lit with a tick, and the one in use says so. */
@Composable
private fun AssignChoice(preset: Preset, inUse: Boolean, assigned: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        modifier = Modifier.fillMaxWidth().menuPress(),
        contentPadding = MenuItemPadding,
        text = {
            Column {
                Text(
                    preset.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (assigned) Palette.Lit else Palette.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val note = listOfNotNull(
                    stringResource(R.string.ui_assign_choice_assigned).takeIf { assigned },
                    stringResource(R.string.ui_assign_choice_in_use).takeIf { inUse },
                )
                if (note.isNotEmpty()) Text(note.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
            }
        },
        trailingIcon = if (assigned) {
            { Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Lit, modifier = Modifier.size(18.dp)) }
        } else {
            null
        },
        onClick = onClick,
    )
}

@Composable
fun segmentColors() = SegmentedButtonDefaults.colors(
    // Quiet, as the sliding toggles are: a faint tint and lit words on the choice, an outline on the rest (user decision).
    activeContainerColor = Palette.LitFill.copy(alpha = QUIET_TINT),
    activeContentColor = Palette.LitBright,
    activeBorderColor = Palette.LitFill.copy(alpha = QUIET_EDGE),
    inactiveContainerColor = androidx.compose.ui.graphics.Color.Transparent,
    inactiveContentColor = Palette.TextDim,
    inactiveBorderColor = Palette.KeyBorder,
)

@Composable
private fun PresetListSection(state: AppState) {
    val snackbar = LocalSnackbar.current
    val scope = LocalSnackScope.current
    val editedIds by Repo.editedIds.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val allFolders = PresetOrganiser.folders(state.presets)
    fun shown(presets: List<Preset>) = presets.filter { PresetOrganiser.matches(it, query) }
    val general = shown(BuiltIns.all)
    val own = shown(state.presets)

    // Only worth the space once there's a list to search.
    if (state.presets.size + general.size > SEARCH_FROM_PRESETS || query.isNotEmpty()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text(stringResource(R.string.ui_search_presets)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            colors = fieldColors(unfocusedBorder = Palette.Track),
            trailingIcon = if (query.isEmpty()) null else ({
                IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.ui_clear_search)) }
            }),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    @Composable
    fun Group(title: String, presets: List<Preset>, deletable: Boolean, tip: Tip? = null) {
        if (presets.isEmpty()) return
        SettingsSection(title, trailing = tip?.let { { InfoButton(it) } }) {
            PresetOrganiser.starredFirst(presets, state.favorites).forEachIndexed { i, preset ->
                if (i > 0) RowDivider()
                PresetRow(
                    preset = preset,
                    selected = preset.id == state.current.id,
                    // The list holds the saved version, so the one in use differs from it as soon as it's edited.
                    edited = preset.id in editedIds || (preset.id == state.current.id && PresetSame.edited(preset, state.current)),
                    favorite = preset.id in state.favorites,
                    folders = allFolders,
                    onDelete = if (deletable) {
                        {
                            val bringBack = Repo.deletePreset(preset.id)
                            scope.offerUndo(
                                snackbar,
                                appText(R.string.ui_deleted, preset.name),
                                undo = bringBack,
                                redo = { Repo.deletePreset(preset.id) },
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }

    Group(stringResource(R.string.ui_your_presets), own.filter { it.folder == null }, deletable = true, tip = Help.favorites)
    PresetOrganiser.folders(own).forEach { folder ->
        Group(folder, own.filter { it.folder == folder }, deletable = true)
    }
    Group(stringResource(R.string.ui_general), general, deletable = false, tip = if (state.presets.isEmpty()) Help.favorites else null)
    if (query.isNotBlank() && own.isEmpty() && general.isEmpty()) {
        Text(stringResource(R.string.ui_no_presets_match_that), style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
    }
}

@Composable
private fun PresetRow(preset: Preset, selected: Boolean, edited: Boolean, favorite: Boolean, folders: List<String>, onDelete: (() -> Unit)?) {
    var renaming by remember { mutableStateOf(false) }
    if (renaming) {
        PresetDetailsDialog(preset, folders, onDismiss = { renaming = false })
    }
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, interactionSource = press, indication = null, role = Role.RadioButton) { Repo.loadPreset(preset) }
            .insetPress(press)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.CenterStart) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Lit, modifier = Modifier.size(20.dp))
            }
        }
        // Padded so a second line keeps clear of the row's edges rather than pushing the name to the top.
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(
                preset.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) Palette.Lit else Palette.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Edits from earlier that come back when this preset is chosen again.
            if (edited) {
                Text(
                    stringResource(R.string.ui_has_unsaved_edits),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        IconButton(onClick = { Repo.toggleFavorite(preset.id) }) {
            Icon(
                // Filled against outlined, so the state doesn't rely on colour alone.
                if (favorite) painterResource(R.drawable.ic_star) else painterResource(R.drawable.ic_star_border),
                contentDescription = if (favorite) stringResource(R.string.ui_remove_from_favourites, preset.name) else stringResource(R.string.ui_add_to_favourites, preset.name),
                tint = if (favorite) Palette.Lit else Palette.TextDim,
            )
        }
        if (onDelete != null) {
            IconButton(onClick = { renaming = true }) {
                Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.ui_edit, preset.name), tint = Palette.TextDim)
            }
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.ui_delete, preset.name), tint = Palette.TextDim)
            }
        }
    }
}

@Composable
private fun ManageSection(state: AppState) {
    val context = LocalContext.current
    val scope = LocalSnackScope.current
    val snackbar = LocalSnackbar.current
    var saving by remember { mutableStateOf(false) }
    val saved = state.presets.firstOrNull { it.id == state.current.id }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val resolver = context.contentResolver
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = resolver.openInputStream(uri)!!.use { s ->
                        // Real EQ files are tiny. The limit protects against opening the wrong file.
                        io.github.dragjon.eigentone.dsp.EqText.decode(s.readAtMost(MAX_IMPORT_BYTES))
                    }
                    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    Triple(AutoEqParser.parse(text), ShapeText.parseGraphicEq(text), name)
                }
            }
            val (parsed, curve, name) = result.getOrElse {
                notify(snackbar, appText(R.string.ui_could_not_read_that_file, reason(it)))
                return@launch
            }
            val title = name?.substringBeforeLast('.')?.removeSuffix(" ParametricEQ")?.removeSuffix(" GraphicEQ")?.ifBlank { null }
            when {
                parsed != null -> {
                    Repo.importPreset(title ?: appText(R.string.ui_imported_eq), parsed)
                    notify(snackbar, appText(R.string.ui_imported_filters, parsed.filters.size))
                }
                curve != null -> {
                    Repo.importCurve(title ?: appText(R.string.ui_imported_eq), curve)
                    notify(snackbar, appText(R.string.ui_imported_a_curve_with_points, curve.size))
                }
                else -> notify(snackbar, appText(R.string.ui_no_eq_found_choose_an_autoeq))
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = BackupCodec.encode(Repo.state.value)
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(text.encodeToByteArray()) } }
            }
            notify(snackbar, if (written.isSuccess) appText(R.string.ui_backup_saved) else appText(R.string.ui_could_not_save_backup, reason(written.exceptionOrNull())))
        }
    }
    val eqExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = ShapeText.graphicEq(Processing.exportCurve(Repo.state.value.current))
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(text.encodeToByteArray()) } }
            }
            notify(snackbar, if (written.isSuccess) appText(R.string.ui_eq_file_saved) else appText(R.string.ui_could_not_save_file, reason(written.exceptionOrNull())))
        }
    }
    val parametricExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val preset = Repo.state.value.current
        val filters = Processing.exportFilters(preset) ?: return@rememberLauncherForActivityResult
        val text = AutoEqParser.format(Processing.preampOf(preset), filters)
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(text.encodeToByteArray()) } }
            }
            notify(snackbar, if (written.isSuccess) appText(R.string.ui_eq_file_saved) else appText(R.string.ui_could_not_save_file, reason(written.exceptionOrNull())))
        }
    }
    val restorer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { io.github.dragjon.eigentone.dsp.EqText.decode(it.readAtMost(MAX_BACKUP_BYTES)) }
                }.getOrNull()
            }
            // A restore replaces presets with the same names, so it can be taken back for a while.
            val before = Repo.state.value
            when {
                text == null -> notify(snackbar, appText(R.string.ui_could_not_read_that_file_2))
                Repo.restoreBackup(text) -> {
                    val after = Repo.state.value
                    offerUndo(snackbar, appText(R.string.ui_backup_restored), undo = { Repo.undoRestore(before, after) }, redo = { Repo.restoreBackup(text) })
                }
                else -> notify(snackbar, appText(R.string.ui_that_isn_t_an_eigentone_backup))
            }
        }
    }

    SettingsSection(stringResource(R.string.ui_this_preset)) {
        ActionRow(stringResource(R.string.ui_save_as_new), Help.saveNew) { saving = true }
        ShareRows { message -> scope.notify(snackbar, message) }
    }
    // Choosing between presets, by ear and by eye, side by side.
    SettingsSection(stringResource(R.string.ui_compare_presets)) {
        ActionRow(stringResource(R.string.ui_compare_two_sounds), Help.compare, detail = stringResource(R.string.ui_switch_instantly_with_an_optional_blind), onClick = LocalOpenCompare.current)
        RowDivider()
        ActionRow(stringResource(R.string.ui_compare_curves), Help.compareCurves, detail = stringResource(R.string.ui_compare_curves_detail), onClick = LocalOpenCurves.current)
    }
    SettingsSection(stringResource(R.string.ui_files_and_backup)) {
        ActionRow(stringResource(R.string.ui_import_eq_file), Help.importFile) {
            importer.launch(arrayOf("text/*", "application/octet-stream"))
        }
        RowDivider()
        ActionRow(stringResource(R.string.ui_export_eq_file), Help.exportFile) { eqExporter.launch("${state.current.name} GraphicEQ.txt") }
        RowDivider()
        val canExportFilters = remember(state.current) { Processing.exportFilters(state.current) != null }
        ActionRow(
            stringResource(R.string.ui_export_filters_file),
            Help.exportParametric,
            detail = if (canExportFilters) null else stringResource(R.string.ui_this_preset_uses_faders_or_a),
            enabled = canExportFilters,
        ) { parametricExporter.launch("${state.current.name} ParametricEQ.txt") }
        RowDivider()
        ActionRow(stringResource(R.string.ui_back_up_presets), Help.backup) { exporter.launch("eigentone-backup.json") }
        RowDivider()
        ActionRow(stringResource(R.string.ui_restore_presets), Help.restore) {
            restorer.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
        }
    }

    if (saving) {
        SaveDialog(initial = state.current.name, onDismiss = { saving = false }) { name ->
            Repo.saveCurrentAs(name)
            saving = false
        }
    }
}

/** Finds and imports a headphone profile from AutoEq's published results. */
@Composable
fun AutoEqDialog(onDismiss: () -> Unit, onImported: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<CatalogEntry>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var measurements by remember { mutableStateOf<List<CatalogEntry>?>(null) }
    // The connected headphones, found by their name, so the search opens on them. Kept above the steps below,
    // so coming back from comparing measurements still says where the search came from.
    val connected = rememberConnectedOutputNames()
    var detected by remember { mutableStateOf<Pair<String, CatalogEntry>?>(null) }
    // Chosen, but waiting for the search to finish closing, so the comparison opens after it rather than over it.
    var nextMeasurements by remember { mutableStateOf<List<CatalogEntry>?>(null) }
    nextMeasurements?.let { waiting ->
        LaunchedEffect(waiting) {
            kotlinx.coroutines.delay(DIALOG_GAP_MS)
            measurements = waiting
            nextMeasurements = null
        }
        return
    }

    measurements?.let { options ->
        MeasurementCompare(
            options,
            onDismiss = { measurements = null },
            onChosen = { message ->
                measurements = null
                onImported(message)
            },
        )
        return
    }

    // Runs again from Try again, so a failed download isn't a dead end.
    LaunchedEffect(attempt) {
        problem = null
        val loaded = withContext(Dispatchers.IO) { runCatching { AutoEqCatalog.loadIndex(context.cacheDir) } }
        entries = loaded.getOrNull()
        problem = loaded.exceptionOrNull()?.let { appText(R.string.ui_could_not_load_the_headphone_list, reason(it)) }
    }

    LaunchedEffect(entries) {
        val list = entries ?: return@LaunchedEffect
        if (query.isNotBlank() || detected != null) return@LaunchedEffect
        // The phone's own speaker reports the phone's model, which is never a pair of headphones.
        val found = connected
            .filter { it.isNotBlank() && it != android.os.Build.MODEL }
            .firstNotNullOfOrNull { name -> AutoEqCatalog.bestMatch(list, name)?.let { name to it } }
            ?: return@LaunchedEffect
        detected = found
        query = found.second.name
    }
    val results = remember(entries, query, detected) {
        val found = AutoEqCatalog.search(entries.orEmpty(), query)
        // The best measurement of the connected pair comes first.
        val best = detected?.second?.takeIf { it in found }
        if (best == null) found else listOf(best) + (found - best)
    }
    MotionDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Tooltip,
        title = { Text(stringResource(R.string.ui_find_headphones)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(colors = fieldColors(), 
                    value = query,
                    onValueChange = {
                        query = it
                        // A failed download belongs to the earlier search, so it goes once the search changes.
                        if (entries != null) problem = null
                    },
                    singleLine = true,
                    label = { Text(stringResource(R.string.ui_headphone_model)) },
                    enabled = entries != null && !busy,
                )
                when {
                    problem != null -> Column {
                        Text(problem.orEmpty(), color = Palette.Danger, style = MaterialTheme.typography.bodySmall)
                        if (entries == null) TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.ui_try_again)) }
                    }
                    entries == null -> Text(stringResource(R.string.ui_loading_the_list), color = Palette.TextDim)
                    busy -> Text(stringResource(R.string.ui_downloading), color = Palette.TextDim)
                    query.isNotBlank() && results.isEmpty() -> Text(stringResource(R.string.ui_no_matches), color = Palette.TextDim)
                    detected?.takeIf { it.second.name == query } != null -> Text(
                        stringResource(R.string.ui_autoeq_detected, detected!!.first),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Lit,
                    )
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(results) { entry ->
                        Text(
                            entry.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RowPressShape)
                                .clickable(enabled = !busy, role = Role.Button) {
                                    // Several measurements are worth hearing before choosing one.
                                    val same = AutoEqCatalog.measurementsOf(entries.orEmpty(), entry)
                                    if (same.size > 1) {
                                        nextMeasurements = same
                                        return@clickable
                                    }
                                    busy = true
                                    problem = null
                                    scope.launch {
                                        val text = withContext(Dispatchers.IO) {
                                            runCatching { AutoEqCatalog.loadProfile(entry) }
                                        }
                                        val parsed = text.getOrNull()?.let(AutoEqParser::parse)
                                        val info = if (parsed == null) null else withContext(Dispatchers.IO) { AutoEqCatalog.loadCorrectionInfo(entry) }
                                        busy = false
                                        if (parsed == null) {
                                            problem = appText(R.string.ui_could_not_download_that_profile_it)
                                        } else {
                                            Repo.importPreset(entry.title, parsed, info)
                                            onImported(appText(R.string.ui_added, entry.title))
                                        }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_close)) } },
    )
}

@Composable
private fun SaveDialog(
    title: String = stringResource(R.string.ui_save_preset),
    initial: String = "",
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val state by Repo.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf(io.github.dragjon.eigentone.data.PresetOrganiser.freeName(state, initial).takeIf { initial.isNotBlank() } ?: "") }
    val taken = io.github.dragjon.eigentone.data.PresetOrganiser.nameTaken(state, name)
    MotionDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Tooltip,
        title = { Text(title) },
        text = {
            OutlinedTextField(colors = fieldColors(), 
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.ui_name)) },
                isError = taken,
                supportingText = if (taken) ({ Text(stringResource(R.string.ui_name_taken, name.trim())) }) else null,
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !taken, onClick = { onSave(name.trim()) }) { Text(stringResource(R.string.ui_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}

@SuppressLint("BatteryLife")
@Composable
private fun SystemTab(state: AppState, status: EngineStatus) {
    val context = LocalContext.current
    val output by Repo.output.collectAsStateWithLifecycle()
    var exempt by remember { mutableStateOf(true) }
    // Rechecked on every return, since the user can decline the system prompt.
    LifecycleResumeEffect(Unit) {
        exempt = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        onPauseOrDispose { }
    }

    // The version beside the title, always in full, since the top bar may have to hide it on a narrow phone (tester
    // feedback).
    val appVersion = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    Row(Modifier.padding(horizontal = 4.dp)) {
        Text(
            stringResource(R.string.ui_tab_system),
            // A size above the groups' headings, so the page's own title stays above them.
            style = MaterialTheme.typography.headlineSmall,
            color = Palette.Text,
            // Fills the row, so the version sits at the right end (tester feedback).
            modifier = Modifier.alignByBaseline().weight(1f),
        )
        if (appVersion.isNotEmpty()) {
            Text(
                stringResource(R.string.ui_settings_version, appVersion),
                style = Readout.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                color = Palette.TextDim,
                maxLines = 1,
                modifier = Modifier.alignByBaseline().padding(start = 8.dp, end = 12.dp),
            )
        }
    }
    // Under a few group headings, most used first: sound, then each app's, then how the app looks and works, then
    // setup, then help (user decision). Thirteen sections side by side read as one long list.
    SettingsGroup(stringResource(R.string.ui_group_sound), first = true)
    EveryPresetSections(state)
    // The whole path the sound takes, with each stage leading to its setting.
    AudioChainSection(state)

    SettingsGroup(stringResource(R.string.ui_group_apps))

    AppVolumesSection(state)
    LeaveAloneSection(state)
    // App-wide, not part of any preset, so they live with the other settings for kinds of app rather than among the
    // effects they skip, or inside Shell access, where they read as part of setting it up (user report).
    // Every section on this tab folds, showing what's inside, so none stands open among the rest (user report).
    SettingsSection(stringResource(R.string.ui_video_and_games), contents = stringResource(R.string.ui_fold_video_and_games)) {
        SwitchSetting(
            title = stringResource(R.string.ui_video_in_sync),
            tip = Help.videoInSync,
            checked = state.videoInSync,
            detail = stringResource(if (state.videoInSync) R.string.ui_video_in_sync_on else R.string.ui_video_in_sync_off),
        ) { on -> Repo.update { it.copy(videoInSync = on) } }
        RowDivider()
        SwitchSetting(
            title = stringResource(R.string.ui_games_in_sync),
            tip = Help.gamesInSync,
            checked = state.gamesInSync,
            detail = stringResource(if (state.gamesInSync) R.string.ui_games_in_sync_on else R.string.ui_games_in_sync_off),
        ) { on -> Repo.update { it.copy(gamesInSync = on) } }
        RowDivider()
        // With the sync switches, as all three are about delay, where someone with a lagging video looks (user request).
        SwitchSetting(stringResource(R.string.ui_low_latency), Help.lowLatency, state.lowLatency) { on ->
            Repo.update { it.copy(lowLatency = on) }
        }
    }


    SettingsGroup(stringResource(R.string.ui_group_look))
    SettingsSection(stringResource(R.string.ui_appearance), contents = stringResource(R.string.ui_fold_appearance)) {
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_theme), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                InfoButton(Help.theme)
            }
            // The same joined selector as the audio route, so every few-way choice looks alike (user decision).
            val modes = ThemeMode.entries
            val names = listOf(
                stringResource(R.string.ui_theme_device),
                stringResource(R.string.ui_theme_light),
                stringResource(R.string.ui_theme_dark),
            )
            // Recolouring the whole app is heavy, so the thumb slides first and the theme follows once it's there,
            // rather than the toggle waiting for the recolour before it can move.
            var picked by remember { mutableStateOf<Int?>(null) }
            val themeScope = rememberCoroutineScope()
            SlidingToggle(
                options = names.map { ToggleOption(it) },
                selected = picked ?: modes.indexOf(state.themeMode),
                onSelect = { i ->
                    picked = i
                    themeScope.launch {
                        kotlinx.coroutines.delay(THEME_SWITCH_AFTER_MS)
                        Repo.update { it.copy(themeMode = modes[i]) }
                        picked = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RowDivider()
        ThemeColourRow(state)
    }


    AccessibilitySection(state)

    // Which controls the whole app shows, set once and seldom changed, so it sits with the other setup, kept
    // apart from Appearance, where it read as a theming option (tester feedback). One switch, so it stays open rather
    // than folding (user decision).
    SettingsSection(stringResource(R.string.ui_controls_section), contents = stringResource(R.string.ui_fold_controls)) {
        SwitchSetting(
            stringResource(R.string.ui_advanced_controls),
            Help.advanced,
            state.advancedControls,
            detail = stringResource(if (state.advancedControls) R.string.ui_advanced_on else R.string.ui_advanced_off),
        ) { on -> Repo.update { it.copy(advancedControls = on) } }
    }


    SettingsGroup(stringResource(R.string.ui_group_setup))
    ShellAccessSection()

    SettingsSection(stringResource(R.string.ui_engine), tip = Help.power, contents = stringResource(R.string.ui_fold_engine)) {
        if (Disclosure.engine(state)) {
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_audio_route), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                InfoButton(Help.engineMode)
            }
            val modes = EngineMode.entries
            SlidingToggle(
                options = modes.map { ToggleOption(engineModeLabel(it)) },
                selected = modes.indexOf(state.engineMode),
                onSelect = { i -> Repo.update { it.copy(engineMode = modes[i]) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RowDivider()
        SettingBlock(header = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_eq_precision), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                InfoButton(Help.eqPrecision)
            }
            SlidingToggle(
                options = listOf(
                    ToggleOption(stringResource(R.string.ui_eq_precision_standard)),
                    ToggleOption(stringResource(R.string.ui_eq_precision_fine)),
                ),
                selected = if (state.fineEq) 1 else 0,
                onSelect = { i -> Repo.update { it.copy(fineEq = i == 1) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RowDivider()
        }
        SwitchSetting(stringResource(R.string.ui_start_automatically), Help.startOnBoot, state.startOnBoot) { on ->
            Repo.update { it.copy(startOnBoot = on) }
        }
        if (!exempt) {
            RowDivider()
            ActionRow(stringResource(R.string.ui_allow_background_use), Help.battery, detail = stringResource(R.string.ui_battery_optimisation_may_stop_the_eq_whe)) {
                // Some phones don't offer the direct request, so their battery list opens instead.
                context.openSafely(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))) ||
                    context.openSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    var showGuide by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    SettingsGroup(stringResource(R.string.ui_group_help))
    SettingsSection(stringResource(R.string.ui_help_and_reset), contents = stringResource(R.string.ui_fold_help)) {
        ActionRow(stringResource(R.string.tour_take), Help.tour) { Tour.start() }
        RowDivider()
        ActionRow(stringResource(R.string.welcome_show_again), Help.welcome) {
            Repo.update { it.copy(welcomeDone = false, welcomeStep = 0) }
        }
        RowDivider()
        ActionRow(stringResource(R.string.ui_getting_the_best_sound), Help.guide) { showGuide = true }
        RowDivider()
        ActionRow(stringResource(R.string.ui_reset_sound_settings_2), Help.reset) { confirmReset = true }
    }
    if (showGuide) GuideDialog(onDismiss = { showGuide = false })
    if (confirmReset) {
        MotionDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Palette.Tooltip,
            title = { Text(stringResource(R.string.ui_reset_sound_settings)) },
            text = { Text(stringResource(R.string.ui_the_sound_goes_back_to_flat_your_saved_p)) },
            confirmButton = {
                TextButton(onClick = {
                    Repo.resetSound()
                    confirmReset = false
                }) { Text(stringResource(R.string.ui_reset), color = Palette.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }

    DiagnosticsSection(status, output, onConsole = LocalOpenConsole.current)

    if (Disclosure.status(state)) SettingsSection(stringResource(R.string.ui_status), contents = stringResource(R.string.ui_fold_status)) {
        Fact(stringResource(R.string.help_status_running_title), Help.statusRunning, if (status.running) stringResource(R.string.ui_yes) else stringResource(R.string.ui_no))
        RowDivider()
        Fact(stringResource(R.string.help_status_mode_title), Help.statusMode, status.mode)
        RowDivider()
        Fact(stringResource(R.string.help_status_bands_title), Help.statusBands, if (status.bandCount > 0) "${status.bandCount}" else stringResource(R.string.ui_none))
        RowDivider()
        Fact(stringResource(R.string.help_status_control_title), Help.statusControl, if (status.hasControl) stringResource(R.string.ui_yes) else stringResource(R.string.ui_no))
        RowDivider()
        Fact(stringResource(R.string.help_status_readback_title), Help.statusReadback, status.readback ?: stringResource(R.string.ui_not_checked_yet))
        RowDivider()
        Fact(stringResource(R.string.help_status_repairs_title), Help.statusRepairs, "${status.rebuilds}")
        RowDivider()
        Fact(stringResource(R.string.help_status_output_title), Help.statusOutput, output.label)
        if (status.sessions.isNotEmpty()) {
            RowDivider()
            Fact(stringResource(R.string.help_status_apps_title), Help.statusApps, status.sessions.joinToString())
        }
        if (status.bandCount in 1 until 64) {
            RowDivider()
            Text(
                stringResource(R.string.ui_this_phone_only_allowed_bands_so, status.bandCount),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextDim,
                modifier = Modifier.padding(16.dp),
            )
        }
        status.error?.let {
            RowDivider()
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Danger,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    SettingsSection(stringResource(R.string.ui_open_source), contents = stringResource(R.string.ui_fold_open_source)) {
        val version = remember {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
        }
        Text(
            stringResource(R.string.ui_open_source_body, version),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextDim,
            modifier = Modifier.padding(16.dp),
        )
        RowDivider()
        ActionRow(stringResource(R.string.ui_view_source), Help.openSource, detail = SOURCE_URL.removePrefix("https://")) {
            context.openSafely(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)))
        }
        RowDivider()
        ActionRow(stringResource(R.string.ui_report_problem), Help.reportProblem, detail = stringResource(R.string.ui_report_problem_detail)) {
            context.openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("$SOURCE_URL/issues")))
        }
    }

}

@Composable
private fun GuideDialog(onDismiss: () -> Unit) {
    val tips = listOf(
        stringResource(R.string.ui_get_a_good_seal) to stringResource(R.string.ui_with_earbuds_fit_matters_more_than),
        stringResource(R.string.ui_use_one_eq_at_a_time) to stringResource(R.string.ui_eq_in_a_headphone_app_such_2),
        stringResource(R.string.ui_start_with_find_my_sound) to stringResource(R.string.ui_it_picks_a_correction_for_your),
        stringResource(R.string.ui_change_a_little_at_a_time) to stringResource(R.string.ui_a_change_of_2_or_3),
        stringResource(R.string.ui_prefer_cuts_to_boosts) to stringResource(R.string.ui_if_something_is_too_loud_cutting),
        stringResource(R.string.ui_compare_with_bypass) to stringResource(R.string.ui_your_ears_adapt_within_minutes_so),
        stringResource(R.string.ui_try_several_songs) to stringResource(R.string.ui_one_track_can_mislead_you_test),
    )
    MotionDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Tooltip,
        title = { Text(stringResource(R.string.ui_getting_the_best_sound)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                tips.forEach { (title, body) ->
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_close)) } },
    )
}

@Composable
private fun Fact(label: String, tip: Tip, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The same size and height as every other setting row.
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
        InfoButton(tip)
        // Mono digits are for numbers that change; words such as a mode or a device name read as text.
        val numeric = value.all { it.isDigit() || it == '/' || it == ' ' || it == '.' }
        Text(
            value,
            Modifier
                .weight(1f)
                .padding(start = 8.dp),
            style = if (numeric) Readout else MaterialTheme.typography.bodyMedium,
            color = Palette.TextDim,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val VERSION_MIN_SCALE = 0.8f
private const val VERSION_SCALE_STEP = 0.05f
