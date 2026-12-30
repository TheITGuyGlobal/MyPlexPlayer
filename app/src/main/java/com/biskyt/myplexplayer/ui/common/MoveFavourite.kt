package com.biskyt.myplexplayer.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.data.Favourites
import com.biskyt.myplexplayer.ui.theme.LocalAccent
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How a list of favourites is laid out, which says which keys move one: a row, a column, or a grid of [columns]. */
enum class MoveLayout(val arrows: String) {
    ROW("◀ ▶"),
    COLUMN("▲ ▼"),
    GRID("◀ ▶ ▲ ▼")
}

/** One playlist's favourites of one type (CAT_LIVE, CAT_SERIES or CAT_MOVIE). */
data class FavouriteList(val playlistId: Long, val type: String)

/** The order of a list's favourites as moved so far ([ids]), and whether it is [written] to the database. */
class Arrangement(val list: FavouriteList, val ids: List<Long>, val written: Boolean = false) {
    /** [items] in this order. One that it does not have (a favourite added since) goes after the others. */
    fun <T> order(items: List<T>, id: (T) -> Long): List<T> {
        val places = HashMap<Long, Int>(ids.size * 2)
        ids.forEachIndexed { place, item -> places[item] = place }
        return items.sortedBy { places[id(it)] ?: Int.MAX_VALUE }
    }
}

/**
 * The orders of favourites as moved and not yet shown by the database itself, for every screen (one for the app, see
 * AppContainer): a move shows before it is written (see [FavouriteMover]), so a screen that opens before the write
 * must show it too, and the write must not be lost when the screen that made it closes. [scope] is the app's.
 */
class MovedOrders(private val scope: CoroutineScope, private val favourites: Favourites) {
    // The order of each list as moved so far (steps change it at once), and as written: a write catches the second up
    // (writes queued behind it, from a held arrow, then find nothing left to do). Both on the main thread only.
    private val arrangements = mutableStateMapOf<FavouriteList, Arrangement>()
    private val written = HashMap<FavouriteList, List<Long>>()
    private val lock = Mutex()

    /** The list that a favourite is being moved in: its order as moved stays until the move ends. */
    private var moving: FavouriteList? = null

    /** The order of [list] as moved, while a screen must show it in place of the stored one. */
    fun of(list: FavouriteList): Arrangement? = arrangements[list]

    /** A favourite of [list] is being moved, or (null) none is any more. */
    fun moving(list: FavouriteList?) {
        val ended = moving
        moving = list
        // The order of a move that ended is kept only until the stored one shows.
        if (ended != null && ended != list) arrangements[ended]?.takeIf { it.written }?.let(::forgetLater)
    }

    /** Shows [target] as [list]'s order at once, and writes it when the database lets it. With [all], every place is written. */
    fun store(list: FavouriteList, target: List<Long>, all: Boolean = false) {
        arrangements[list] = Arrangement(list, target)
        scope.launch(Dispatchers.Main.immediate) {
            lock.withLock {
                if (all) written.remove(list)
                // The newest order, which can be a later step's: that step's own write then finds nothing to do.
                val newest = arrangements[list] ?: return@withLock
                val before = written[list].orEmpty()
                if (newest.ids != before) {
                    favourites.setOrder(list.playlistId, list.type, newest.ids, before)
                    written[list] = newest.ids
                }
                if (arrangements[list] === newest && !newest.written) {
                    val done = Arrangement(list, newest.ids, written = true)
                    arrangements[list] = done
                    forgetLater(done)
                }
            }
        }
    }

    /**
     * Plex did not take [list]'s order [refused]: [original] goes back, unless a later move changed the order since (this
     * app's own: Plex's answer can come after the next move started).
     */
    fun putBack(list: FavouriteList, refused: List<Long>, original: List<Long>) {
        if (moving == list || arrangements[list]?.let { it.ids != refused } == true) return
        store(list, original)
    }

    /** A screen shows the stored order as [shown] has it: [shown] is not needed any more. */
    fun shown(shown: Arrangement) {
        if (arrangements[shown.list] === shown && moving != shown.list) arrangements.remove(shown.list)
    }

    /**
     * Forgets [done] after [SHOWN_WAIT_MS]: a screen then shows the stored order, whether it was read again in that
     * order or not (another TV's order can come in, and a screen can be closed when the write ends).
     */
    private fun forgetLater(done: Arrangement) {
        scope.launch(Dispatchers.Main.immediate) {
            delay(SHOWN_WAIT_MS)
            shown(done)
        }
    }

    private companion object {
        const val SHOWN_WAIT_MS = 10_000L
    }
}

/**
 * Moving a favourite within its list (Home's rows, Live TV's Favourites, the Movies and Series Favourites grids). Back
 * puts the order back as it was.
 *
 * A move never waits for the database (the owner, 2026-12-24: while the playlist updated, a favourite on Home did not
 * move, and OK did not keep it in a new place). An update's writes hold the database, each for as long as it takes,
 * and a move's own writes wait behind them. So moving starts at once, each step changes the order in [orders] at once,
 * and a list can show that order (see [arranged]) until the stored order catches up. Channels' order is Plex's: saved
 * there when the move ends ([Favourites.moveEnded]), not at each step, and put back here through [orders] if Plex does
 * not take it, so that it is written after the move's own writes.
 */
class FavouriteMover(
    private val scope: CoroutineScope,
    private val favourites: Favourites,
    private val orders: MovedOrders,
    private val playlistId: () -> Long
) {
    /**
     * The favourite being moved: its list and id, the order before, and how many of them its list shows (Home's rows
     * show the first few).
     */
    class Moving(val list: FavouriteList, val id: Long, val original: List<Long>, val shown: Int) {
        val type get() = list.type
    }

    private var current by mutableStateOf<Moving?>(null)

    val moving: Moving? get() = current

    /** The id of the favourite of [type] being moved, if one is. */
    fun movingId(type: String) = moving?.takeIf { it.type == type }?.id

    /** The order of [type]'s favourites of the playlist in use as moved (see [MovedOrders.of]). */
    fun arrangement(type: String): Arrangement? = orders.of(FavouriteList(playlistId(), type))

    /** A list shows the stored order as [shown] has it (see [MovedOrders.shown]). */
    fun shown(shown: Arrangement) = orders.shown(shown)

    fun start(type: String, id: Long, shown: Int = Int.MAX_VALUE) = scope.launch {
        val list = FavouriteList(playlistId(), type)
        // An order moved just before and not written yet (the database is held): taken before the read, as its write
        // can end during it.
        val waiting = orders.of(list)?.takeIf { !it.written }
        // The stored order: a read does not wait for an update's writes. A favourite added since goes after the others.
        val stored = favourites.order(list.playlistId, type)
        val original = waiting?.order(stored) { it } ?: stored
        setMoving(Moving(list, id, original, shown))
        // Every favourite gets a place of its own (those from before 1.2.0 share place 0).
        orders.store(list, original, all = true)
    }

    fun step(places: Int) {
        val m = moving ?: return
        orders.store(m.list, Favourites.moved(orders.of(m.list)?.ids ?: m.original, m.id, places, m.shown))
    }

    fun save() {
        val m = moving ?: return
        setMoving(null)
        val ids = orders.of(m.list)?.ids ?: m.original
        favourites.moveEnded(m.list.playlistId, m.type, m.original, ids) { orders.putBack(m.list, ids, m.original) }
    }

    fun cancel() {
        val m = moving ?: return
        setMoving(null)
        orders.store(m.list, m.original)
    }

    private fun setMoving(m: Moving?) {
        current = m
        orders.moving(m?.list)
    }
}

/**
 * [items] of [type]'s favourites in the order that [mover] has them as moved so far, for a list that shows a favourite
 * move at once (see [FavouriteMover]); as they are when none was moved. Once that order is written and [items] come
 * in it by themselves (the list was read again), or after [SHOWN_WAIT_MS], the stored order shows again.
 */
@Composable
fun <T> arranged(mover: FavouriteMover?, type: String, items: List<T>, id: (T) -> Long): List<T> {
    val arrangement = mover?.arrangement(type) ?: return items
    val shown = remember(arrangement, items) { arrangement.order(items, id) }
    if (arrangement.written && mover.movingId(type) == null) {
        val same = shown == items
        LaunchedEffect(arrangement, same) {
            // (Not there yet: the list is read again after the write. MovedOrders forgets it after a while itself.)
            if (same) mover.shown(arrangement)
        }
    }
    return shown
}

/**
 * "Move", in a favourite's options: starts moving it ([type] CAT_LIVE, CAT_SERIES or CAT_MOVIE; its list shows [shown]
 * of them) once [close] closes them. Null on a touch layout, which has no way to move it (a TV moves it with the arrows).
 */
@Composable
fun moveAction(mover: FavouriteMover, type: String, id: Long, close: () -> Unit, shown: Int = Int.MAX_VALUE): ItemAction? =
    if (!LocalFormFactor.current.isTv) {
        null
    } else {
        ItemAction.Run(appString(R.string.common_move)) {
            close()
            mover.start(type, id, shown)
        }
    }

/**
 * While a favourite is moved, Back puts its list back as it was. Leaving the list, or changing what it shows ([keys]:
 * its filter and search), keeps the order as moved so far.
 */
@Composable
fun MoveBackHandler(mover: FavouriteMover, vararg keys: Any?) {
    BackHandler(enabled = mover.moving != null) { mover.cancel() }
    DisposableEffect(*keys) { onDispose { mover.save() } }
}

/** A row of favourites of [type] that [mover] can move: Home's. */
class MovableRow(val mover: FavouriteMover, val type: String)

/**
 * A card in a list of favourites of [type], laid out as [layout] ([columns] across in a grid). While it's the one being
 * moved it is outlined in the accent colour with arrows at its ends: the arrow keys (or a tap on an arrow) move it, and
 * OK (or a tap on it) keeps it there. Otherwise it's just the card.
 */
@Composable
fun MovableTile(mover: FavouriteMover?, type: String, id: Long, layout: MoveLayout, columns: Int = 1, content: @Composable () -> Unit) {
    val active = mover != null && mover.movingId(type) == id
    // One Box either way, so the card (and its focus) stays as moving starts and ends.
    val moved = if (mover != null && active) {
        // Laid out afresh (moved past the edge of its list, once the list scrolls to it), the card takes focus.
        // Its glow shows it has focus, and the arrows at its ends that it is being moved (no border: the owner, 2026-11-22).
        rememberFirstFocus().moveKeys(mover, layout, columns)
    } else {
        Modifier
    }
    Box(moved) {
        content()
        if (mover != null && active) MoveControls(mover, layout)
    }
}

/** Over the card being moved: a tap keeps it where it is (rather than opening it), and the arrows at its ends move it. */
@Composable
private fun BoxScope.MoveControls(mover: FavouriteMover, layout: MoveLayout) {
    val accent = LocalAccent.current
    val column = layout == MoveLayout.COLUMN
    Box(Modifier.matchParentSize().onTap(null) { mover.save() })
    val ends = if (column) Alignment.TopCenter to Alignment.BottomCenter else Alignment.CenterStart to Alignment.CenterEnd
    val arrows = if (column) "▲" to "▼" else "◀" to "▶"
    listOf(Triple(arrows.first, ends.first, -1), Triple(arrows.second, ends.second, 1)).forEach { (arrow, align, step) ->
        val nudge = if (column) Modifier.offset(y = (step * 14).dp) else Modifier.offset(x = (step * 14).dp)
        Box(
            Modifier.align(align).then(nudge).size(28.dp).clip(CircleShape).background(accent.color).onTap(null) { mover.step(step) },
            contentAlignment = Alignment.Center
        ) { Text(arrow, style = MaterialTheme.typography.labelMedium, color = accent.onAccent) }
    }
}

/**
 * The keys of the card being moved, seen before the card itself: the arrows of [layout] move it ([columns] places up or
 * down in a grid) and the others are kept from moving focus off it; OK keeps it there.
 */
private fun Modifier.moveKeys(mover: FavouriteMover, layout: MoveLayout, columns: Int) = onPreviewKeyEvent { e ->
    if (e.key.isSelect()) {
        if (e.type == KeyEventType.KeyUp) mover.save()
        return@onPreviewKeyEvent true
    }
    val step = when (e.key) {
        Key.DirectionLeft -> if (layout == MoveLayout.COLUMN) 0 else -1
        Key.DirectionRight -> if (layout == MoveLayout.COLUMN) 0 else 1
        Key.DirectionUp -> when (layout) {
            MoveLayout.ROW -> 0
            MoveLayout.COLUMN -> -1
            MoveLayout.GRID -> -columns
        }
        Key.DirectionDown -> when (layout) {
            MoveLayout.ROW -> 0
            MoveLayout.COLUMN -> 1
            MoveLayout.GRID -> columns
        }
        else -> return@onPreviewKeyEvent false
    }
    // Held, an arrow keeps moving it.
    if (e.type == KeyEventType.KeyDown && step != 0) mover.step(step)
    true
}

/** How to move the favourite while one is moved, under its list's title. */
@Composable
fun MoveHint(mover: FavouriteMover, type: String, layout: MoveLayout, modifier: Modifier = Modifier) {
    if (mover.moving?.type != type) return
    // By touch: the arrows on the card, and the card itself.
    val hint = if (LocalTouch.current) {
        stringResource(
            R.string.common_move_hint_touch
        )
    } else {
        stringResource(R.string.common_move_hint, layout.arrows)
    }
    Muted(hint, modifier)
}

/** Keeps the favourite being moved, at [index] of the list (null when none is), where a card with focus would be. */
@Composable
fun KeepInView(state: LazyListState, index: () -> Int?) = KeepInView(state, index, state::scrollToItem) {
    val info = state.layoutInfo
    LaidOut(info.visibleItemsInfo.map { Tile(it.index, it.offset, it.size) }, info.viewportStartOffset, info.viewportEndOffset)
}

/** Keeps the favourite being moved, at [index] of the grid (null when none is), where a card with focus would be. */
@Composable
fun KeepInView(state: LazyGridState, index: () -> Int?) = KeepInView(state, index, state::scrollToItem) {
    val info = state.layoutInfo
    LaidOut(
        info.visibleItemsInfo.map { Tile(it.index, it.offset.y, it.size.height) },
        info.viewportStartOffset,
        info.viewportEndOffset
    )
}

/**
 * Scrolls as the list does for the card with focus ([LocalBringIntoViewSpec]). On a TV, that is about a third of the
 * way along, so the next places show too (the owner, 2026-12-30). It looks at the list as it is laid out, not only at
 * [index]: a list keeps its first card in place by its key, so the layout after a step can take the card that moved off
 * the screen (the owner, 2026-12-28).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeepInView(
    state: ScrollableState,
    index: () -> Int?,
    scrollTo: suspend (index: Int, offset: Int) -> Unit,
    laidOut: () -> LaidOut
) {
    val current by rememberUpdatedState(index)
    val spec = LocalBringIntoViewSpec.current
    LaunchedEffect(state, spec) {
        // Nothing of the list is read while none is moved.
        snapshotFlow { current()?.takeIf { it >= 0 }?.let { laidOut().scrollFor(it, spec) } }.filterNotNull().collect { scroll ->
            try {
                if (scroll.by == null) scrollTo(scroll.index, scroll.offset) else state.scrollBy(scroll.by.toFloat())
            } catch (_: CancellationException) {
                // Another scroll took over: the next layout is looked at again, unless the list itself has gone.
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

/** A card's place along its list, in pixels. */
private class Tile(val index: Int, val start: Int, val size: Int)

/** The scroll that brings the card at [index] into place: [by] so much, or for one not laid out (null), to it with [offset]. */
private data class ScrollFor(val index: Int, val by: Int?, val offset: Int = 0)

/** The cards laid out, and the list's own room for them, from [from] to [to] (with its padding, as for the focus). */
private class LaidOut(val tiles: List<Tile>, val from: Int, val to: Int) {
    /** Null when [spec] has the card at [index] in place already. */
    @OptIn(ExperimentalFoundationApi::class)
    fun scrollFor(index: Int, spec: BringIntoViewSpec): ScrollFor? {
        fun distance(start: Int, size: Int) =
            spec.calculateScrollDistance((start - from).toFloat(), size.toFloat(), (to - from).toFloat()).roundToInt()
        tiles.find { it.index == index }?.let { tile ->
            return distance(tile.start, tile.size).takeIf { it != 0 }?.let { ScrollFor(index, it) }
        }
        // Not laid out: taken as just past the end that it is beyond, with the size of the card there.
        val last = tiles.lastOrNull() ?: return ScrollFor(index, null)
        val size = last.size
        val start = if (index > last.index) to else from - size
        return ScrollFor(index, null, distance(start, size) - start)
    }
}
