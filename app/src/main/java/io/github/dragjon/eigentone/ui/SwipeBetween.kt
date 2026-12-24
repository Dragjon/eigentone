package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** The page's own margin, which the panels slide across to reach the screen's edges, and the gap between two. */
private const val PAGE_MARGIN_DP = 16

/**
 * How far each panel is swiped to, for showing the same choice elsewhere as the finger moves. Read it only while
 * drawing: [onSelect][SwipeBetween] waits for the swipe to settle, which left the graph behind it (user report).
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
internal class SwipeFocus {
    var pager by mutableStateOf<PagerState?>(null)
    var ids by mutableStateOf(emptyList<Int>())

    /** What was chosen as a finger took hold, until its swipe settles. A choice made any other way shows at once. */
    var heldFrom by mutableStateOf<Int?>(null)

    /** 1 for the panel shown, 0 for one out of view, and between the two while one is swiped to the other. */
    fun of(id: Int, selected: Int?): Float {
        val moving = pager
        if (moving == null || selected == null || heldFrom != selected) return if (id == selected) 1f else 0f
        return focusAt(ids.indexOf(id), moving.currentPage + moving.currentPageOffsetFraction)
    }
}

/** How much of the panel at [index] shows with the swipe at [position]. */
internal fun focusAt(index: Int, position: Float): Float = if (index < 0) 0f else (1f - abs(index - position)).coerceIn(0f, 1f)

/**
 * One panel of [ids] at a time, swiped between as the welcome's pages are, with the same pager and the same light swipe
 * to turn (user request). The ones either side are ready before they're swiped to, so they slide in already drawn:
 * built as the drag began, they made it stutter (user report). [onSelect] is called once a swipe has settled, as
 * choosing one redraws the graph and the page round it. Chosen any other way, [selected] slides in from its side.
 * Anything inside that takes sideways drags for itself, such as a slider, keeps them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SwipeBetween(ids: List<Int>, selected: Int, onSelect: (Int) -> Unit, focus: SwipeFocus, content: @Composable (Int) -> Unit) {
    val list by rememberUpdatedState(ids)
    val chosen by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val view = LocalView.current
    val at = ids.indexOf(selected)
    val pager = rememberPagerState(initialPage = at.coerceAtLeast(0)) { list.size }

    SideEffect {
        focus.pager = pager
        focus.ids = ids
    }
    DisposableEffect(focus) {
        onDispose {
            focus.pager = null
            focus.heldFrom = null
        }
    }
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) focus.heldFrom = chosen }
    }
    LaunchedEffect(selected, at) {
        focus.heldFrom = null
        if (at >= 0 && at != pager.settledPage) pager.animateScrollToPage(at)
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            val id = list.getOrNull(page) ?: return@collect
            if (id != chosen) {
                Haptics.tick(view)
                select(id)
            }
        }
    }

    // Each panel's own height. The pager alone would be as tall as the tallest of the three it keeps ready.
    val heights = remember { mutableStateMapOf<Int, Int>() }
    HorizontalPager(
        state = pager,
        beyondViewportPageCount = 1,
        flingBehavior = PagerDefaults.flingBehavior(state = pager, snapPositionalThreshold = SNAP_AT),
        contentPadding = PaddingValues(horizontal = PAGE_MARGIN_DP.dp),
        pageSpacing = PAGE_MARGIN_DP.dp,
        verticalAlignment = Alignment.Top,
        key = { list.getOrNull(it) ?: -it - 1 },
        modifier = Modifier.layout { measurable, constraints ->
            // Eases from one panel's height to the next's as they slide.
            val page = pager.currentPage
            val off = pager.currentPageOffsetFraction
            val here = list.getOrNull(page)?.let { heights[it] }
            val beside = list.getOrNull(page + sign(off).toInt())?.let { heights[it] } ?: here
            val height = if (here == null || beside == null) null else (here + (beside - here) * abs(off)).roundToInt()
            val margin = PAGE_MARGIN_DP.dp.roundToPx()
            val width = constraints.maxWidth + margin * 2
            val placeable = measurable.measure(
                constraints.copy(minWidth = width, maxWidth = width, minHeight = height ?: 0, maxHeight = height ?: constraints.maxHeight),
            )
            layout(constraints.maxWidth, placeable.height) { placeable.place(-margin, 0) }
        },
    ) { page ->
        val id = list.getOrNull(page) ?: return@HorizontalPager
        Box(
            Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .onSizeChanged { heights[id] = it.height },
        ) { content(id) }
    }
}

/** Keeps sideways drags on this from swiping the panel it's in, for a choice a finger may slide across. */
internal fun Modifier.keepsSwipes(): Modifier = pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
