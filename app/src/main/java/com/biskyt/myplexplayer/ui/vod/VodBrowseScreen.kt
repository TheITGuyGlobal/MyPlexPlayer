package com.biskyt.myplexplayer.ui.vod

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.data.VodShow
import com.biskyt.myplexplayer.data.VodSort
import com.biskyt.myplexplayer.data.VodView
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.CategoryEntity
import com.biskyt.myplexplayer.data.db.PlaylistEntity
import com.biskyt.myplexplayer.data.db.VodCard
import com.biskyt.myplexplayer.data.label
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.PickedLists
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.AmbientSource
import com.biskyt.myplexplayer.ui.common.AppIcons
import com.biskyt.myplexplayer.ui.common.FavouriteMover
import com.biskyt.myplexplayer.ui.common.GLOW_ROOM
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.ItemActionsPanel
import com.biskyt.myplexplayer.ui.common.KeepInView
import com.biskyt.myplexplayer.ui.common.MovableTile
import com.biskyt.myplexplayer.ui.common.MoveBackHandler
import com.biskyt.myplexplayer.ui.common.MoveHint
import com.biskyt.myplexplayer.ui.common.MoveLayout
import com.biskyt.myplexplayer.ui.common.Muted
import com.biskyt.myplexplayer.ui.common.OneLine
import com.biskyt.myplexplayer.ui.common.PageFocus
import com.biskyt.myplexplayer.ui.common.PillButton
import com.biskyt.myplexplayer.ui.common.Poster
import com.biskyt.myplexplayer.ui.common.PosterTile
import com.biskyt.myplexplayer.ui.common.ProgressLine
import com.biskyt.myplexplayer.ui.common.RatingBadge
import com.biskyt.myplexplayer.ui.common.Tab
import com.biskyt.myplexplayer.ui.common.TabScaffold
import com.biskyt.myplexplayer.ui.common.afterRemoval
import com.biskyt.myplexplayer.ui.common.collectIds
import com.biskyt.myplexplayer.ui.common.formatRuntime
import com.biskyt.myplexplayer.ui.common.glowRoom
import com.biskyt.myplexplayer.ui.common.glowRoomPadding
import com.biskyt.myplexplayer.ui.common.markWatched
import com.biskyt.myplexplayer.ui.common.moveAction
import com.biskyt.myplexplayer.ui.common.pageItem
import com.biskyt.myplexplayer.ui.common.pageKeys
import com.biskyt.myplexplayer.ui.common.raiseOnFocus
import com.biskyt.myplexplayer.ui.common.restoreFocusIf
import com.biskyt.myplexplayer.ui.common.reveal
import com.biskyt.myplexplayer.ui.common.rowsInView
import com.biskyt.myplexplayer.ui.common.vodActions
import com.biskyt.myplexplayer.ui.common.vodDetails
import com.biskyt.myplexplayer.ui.phone.PhoneBrowse
import com.biskyt.myplexplayer.ui.theme.LocalAccent
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Movies or series ([type] is CAT_MOVIE or CAT_SERIES): a grid of posters, with its category, filter and order in pills. */
@OptIn(ExperimentalCoroutinesApi::class)
class VodBrowseViewModel(
    private val c: AppContainer,
    val type: String,
    initialView: VodView?,
    private val picked: PickedLists
) : ViewModel() {
    private val activePlaylist = c.settings.activePlaylistId
    val isMovies = type == CAT_MOVIE

    val playlist: StateFlow<PlaylistEntity?> = activePlaylist.map { c.playlists.get(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The view asked for, else the one picked earlier while the app has been open, else everything, newest first. */
    val view = MutableStateFlow(initialView ?: picked.vod[type] ?: VodView())

    /** Shows [v], from its first title. */
    fun show(v: VodView) {
        view.value = v
        picked.vod[type] = v
        focusId = null
        restoreFocusPending = true
    }

    val categories: StateFlow<List<CategoryEntity>> = activePlaylist.flatMapLatest { c.vod.observeCategories(it, type) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The favourites among the titles, marked on their posters. */
    val favouriteIds = c.favourites.of(type)

    val items: Flow<PagingData<VodCard>> =
        combine(activePlaylist, view) { pid, v -> pid to v }
            .distinctUntilChanged()
            .flatMapLatest { (pid, v) -> c.vod.pageCards(type, pid, v) }
            .cachedIn(viewModelScope)

    /** The tab this screen comes under. */
    val tab: Tab get() = if (isMovies) Tab.MOVIES else Tab.SERIES

    /** A poster whose options are open. */
    var optionsFor by mutableStateOf<VodCard?>(null)

    /** A pill whose choices are open. */
    var picking by mutableStateOf<Pick?>(null)

    /** A pill, and its choices' title. */
    enum class Pick(
        @param:StringRes val title: Int
    ) {
        CATEGORY(R.string.vod_pick_category),
        SHOW(R.string.vod_pick_filter),
        SORT(R.string.vod_pick_sort)
    }

    /**
     * A poster leaving the list with the remote on it: one taken off Favourites while they're shown, or the film last
     * opened, deleted on its page. Focus moves on once it has gone.
     */
    var removedId by mutableStateOf<Long?>(null)

    /**
     * The poster with focus (the one whose options open) and its place; [removedAt]: the place of [removedId] as it was
     * taken off, only when it was the one with focus (a long touch opens the options without focus).
     */
    var focusedId: Long? = null
    var focusedAt: Int? = null
    var removedAt: Int? = null

    /** [focusedAt], if the poster with focus is [id]. */
    fun placeOf(id: Long): Int? = focusedAt.takeIf { focusedId == id }

    init {
        // The title last opened, deleted on its page: the list catches up only after the remote has gone back to it.
        viewModelScope.launch {
            c.vod.deletedTitles.collect { (pid, id) ->
                if (pid == playlist.value?.id && id == focusId) {
                    removedAt = placeOf(id)
                    removedId = id
                }
            }
        }
    }

    /** Moving a favourite within Favourites. */
    val mover = FavouriteMover(viewModelScope, c.favourites, c.movedOrders) { playlist.value?.id ?: 0 }

    /** Whether [card] has been watched, for its menu; null where it can't be marked. */
    suspend fun watched(card: VodCard): Boolean? = playlist.value?.let { c.vod.watched(it.id, type, card) }

    fun setWatched(pid: Long, card: VodCard, watched: Boolean) = viewModelScope.launch {
        c.vod.setWatched(pid, card.id, series = card.id.takeIf { type == CAT_SERIES }, watched)
    }

    /** Whether a title can be deleted here (the server allows it), for its menu. */
    suspend fun canDelete(): Boolean = playlist.value?.let { c.vod.canDelete(it.id) } == true

    /** Deletes film or series [card] on the server; the grid follows (refused or out of reach, a notice says so). */
    fun delete(pid: Long, card: VodCard) = viewModelScope.launch {
        if (type == CAT_SERIES) c.vod.deleteSeries(pid, card.id) else c.vod.deleteMovie(pid, card.id)
    }

    /** A series' "Delete watched episodes", for its menu. */
    fun autoDelete(pid: Long, card: VodCard): AutoDeleteChoice? =
        if (type == CAT_SERIES) AutoDeleteChoice(viewModelScope, c.vod, pid, card.id) else null

    fun setFavourite(card: VodCard, favourite: Boolean) = viewModelScope.launch {
        c.vod.setFavourite(playlist.value?.id ?: return@launch, type, card.id, favourite)
    }

    /** The title last opened, to return focus to it when coming back (state: the grid reads it, see focusGone). */
    var focusId by mutableStateOf<Long?>(null)

    /** Pending from the start: the tab opens on its first title (as Live TV does on its first channel), not nowhere. */
    var restoreFocusPending by mutableStateOf(true)

    /** Downloads the movie and series lists (progress shows in the top bar). */
    fun loadNow() {
        c.sync.refreshVod(playlist.value?.id ?: return)
    }

    fun open(card: VodCard, pid: Long): Screen {
        focusId = card.id
        restoreFocusPending = true
        return vodDetails(pid, type, card.id)
    }
}

@Composable
fun VodBrowseScreen(type: String, initialView: VodView?) {
    val nav = LocalNavigator.current
    val vm = appViewModel(key = "vod-$type") { VodBrowseViewModel(it, type, initialView, nav.picked) }
    // A phone or an unfolded foldable (the owner, 2026-11-25): its own layout, from the same lists.
    if (!LocalFormFactor.current.isTv) {
        PhoneBrowse(vm)
        return
    }
    val view by vm.view.collectAsState()
    val categories by vm.categories.collectAsState()
    val playlist by vm.playlist.collectAsState()
    val tab = remember { FocusRequester() }
    val pills = remember { FocusRequester() }
    // Where the pills start across the screen: posters reaching under them go up to them, not to the menu.
    var pillsLeft by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    // Something on the screen given focus before the first title is shown (the remote moved, as there was none yet):
    // the first title does not take it from there when it comes. With nothing focused again ("Load now" gone once
    // the titles are in), it does. (The first title taking focus ends it too.)
    val firstTitleWaits = Modifier.onFocusChanged { if (vm.focusId == null) vm.restoreFocusPending = !it.hasFocus }
    TabScaffold(vm.tab, firstTitleWaits, tabFocus = tab) {
        Column(Modifier.fillMaxSize().padding(horizontal = 56.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.End) {
                Row(
                    Modifier.onGloballyPositioned { pillsLeft = it.boundsInRoot().left },
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PillButton(
                        categoryPill(view, categories),
                        { vm.picking = VodBrowseViewModel.Pick.CATEGORY },
                        Modifier.focusRequester(pills)
                    )
                    PillButton(stringResource(R.string.vod_pill_filter, showName(view.show)), { vm.picking = VodBrowseViewModel.Pick.SHOW })
                    // Favourites keep the user's own order.
                    if (view.show != VodShow.FAVOURITES) {
                        PillButton(
                            stringResource(R.string.vod_pill_sort, sortName(view.sort, vm.isMovies)),
                            { vm.picking = VodBrowseViewModel.Pick.SORT }
                        )
                    }
                }
            }
            MoveHint(vm.mover, type, MoveLayout.GRID, Modifier.padding(bottom = 8.dp))
            PosterGrid(vm, playlist?.id ?: 0, GridRoutes(tab, pills) { pillsLeft })
        }
    }
    VodBrowsePanels(vm, view, categories, playlist?.id ?: 0)
}

/**
 * What the grid opens over itself, on a TV and a touch screen: a poster's options and a pill's choices. Also, a category
 * no longer listed (hidden in Settings, gone from the server) goes back to all of them.
 */
@Composable
internal fun VodBrowsePanels(vm: VodBrowseViewModel, view: VodView, categories: List<CategoryEntity>, pid: Long) {
    LaunchedEffect(categories, view.category) {
        if (categories.isNotEmpty() && view.category != null && categories.none { it.categoryId == view.category }) {
            vm.show(view.copy(category = null))
        }
    }
    vm.optionsFor?.let { card -> PosterOptions(vm, card, view, pid) }
    vm.picking?.let { Picker(vm, it, view, categories) }
}

/** The Category pill's text: "Category: All", or the category shown. */
@Composable
internal fun categoryPill(view: VodView, categories: List<CategoryEntity>): String {
    val category = view.category?.let { id -> categories.firstOrNull { it.categoryId == id }?.label }
    return stringResource(R.string.vod_pill_category, category ?: stringResource(R.string.vod_all))
}

/**
 * What a list with no titles shows, on a TV and a touch screen: its [message] and its buttons ([actions], the first the
 * main one).
 */
internal class EmptyTitles(@param:StringRes val message: Int, val actions: List<Pair<Int, () -> Unit>> = emptyList())

/**
 * Favourites with none: how to add some. A category or filter with none: that none are shown. Everything with none: Load
 * now, and Choose categories.
 */
@Composable
internal fun emptyTitles(vm: VodBrowseViewModel, pid: Long, view: VodView): EmptyTitles {
    val nav = LocalNavigator.current
    return when {
        view.show == VodShow.FAVOURITES -> EmptyTitles(R.string.vod_no_favourites)
        // The lowest rated leave out the titles with no rating: these are loaded, just not shown.
        view.category != null || view.show != VodShow.ALL || view.sort == VodSort.RATING_LOW -> EmptyTitles(R.string.vod_none_shown)
        else -> EmptyTitles(
            R.string.vod_nothing_here,
            listOf(R.string.vod_load_now to vm::loadNow, R.string.vod_choose_categories to { nav.push(Screen.Categories(pid)) })
        )
    }
}

/** Where the remote goes from the grid's top row: up to the menu's [tab] or the [pills], right to them from a short row. */
private class GridRoutes(val tab: FocusRequester, val pills: FocusRequester, val pillsLeft: () -> Float)

internal fun showName(show: VodShow) = appString(
    when (show) {
        VodShow.ALL -> R.string.vod_all
        VodShow.UNWATCHED -> R.string.vod_unwatched
        VodShow.FAVOURITES -> R.string.common_favourites
    }
)

internal fun sortName(sort: VodSort, movies: Boolean) = appString(
    when (sort) {
        VodSort.NEWEST -> if (movies) R.string.vod_recently_added else R.string.vod_newest_episode
        VodSort.TITLE -> R.string.vod_sort_title
        VodSort.YEAR -> R.string.vod_sort_year
        VodSort.RATING_HIGH -> R.string.vod_sort_rating_high
        VodSort.RATING_LOW -> R.string.vod_sort_rating_low
    }
)

/** A pill's choices, the current one first (ticked, with the remote on it). */
@Composable
private fun Picker(vm: VodBrowseViewModel, pick: VodBrowseViewModel.Pick, view: VodView, categories: List<CategoryEntity>) {
    val close = { vm.picking = null }
    val choices: List<Pair<String, VodView>> = when (pick) {
        VodBrowseViewModel.Pick.CATEGORY -> listOf(appString(R.string.vod_all) to view.copy(category = null)) +
            categories.map { it.label to view.copy(category = it.categoryId) }
        VodBrowseViewModel.Pick.SHOW -> VodShow.entries.map { showName(it) to view.copy(show = it) }
        VodBrowseViewModel.Pick.SORT -> VodSort.entries.map { sortName(it, vm.isMovies) to view.copy(sort = it) }
    }
    val actions = choices.sortedByDescending { it.second == view }.map { (label, v) ->
        ItemAction.Run(if (v == view) "✓ $label" else label) {
            close()
            if (v != view) vm.show(v)
        }
    }
    ItemActionsPanel(appString(pick.title), actions, close)
}

/**
 * Holding OK on a poster: open it, favourites, and in Favourites, move it. The options show once the app's own data is
 * read (favourites, watched), and what the server answers (Delete, Delete watched episodes) is greyed out until then, so
 * that the options do not move (the owner, 2026-12-10).
 */
@Composable
private fun PosterOptions(vm: VodBrowseViewModel, card: VodCard, view: VodView, pid: Long) {
    val close = { vm.optionsFor = null }
    val favourites by vm.favouriteIds.collectAsState()
    val favourite = favourites?.let { card.id in it }
    val inFavourites = view.show == VodShow.FAVOURITES
    // Null until read; read, it holds null when it is not known (a series not counted yet).
    val watchedRead by produceState<List<Boolean?>?>(null, card) { value = listOf(vm.watched(card)) }
    val watched = watchedRead?.single()
    val canDelete by produceState<Boolean?>(null, card) { value = vm.canDelete() }
    val autoDelete = remember(card) { vm.autoDelete(pid, card) }
    val actions = vodActions(pid, vm.type, card.id, favourite) {
        vm.setFavourite(card, it)
        if (!it && inFavourites) {
            close()
            vm.removedAt = vm.placeOf(card.id)
            vm.removedId = card.id
        }
    } + listOfNotNull(
        moveAction(vm.mover, vm.type, card.id, close)?.takeIf { inFavourites && favourite == true },
        watched?.let { w ->
            markWatched(w) {
                close()
                vm.setWatched(pid, card, it)
            }
        } ?: greyedOption(appString(R.string.common_mark_watched)),
        when {
            canDelete != true -> greyedDelete(series = vm.type == CAT_SERIES)
            vm.type == CAT_SERIES -> deleteSeriesAction(card.title, card.episodes) { vm.delete(pid, card) }
            else -> deleteAction(card.title) { vm.delete(pid, card) }
        },
        autoDelete?.action()
    )
    if (favourites != null && watchedRead != null) ItemActionsPanel(card.title, actions, close)
}

@Composable
private fun PosterGrid(vm: VodBrowseViewModel, pid: Long, routes: GridRoutes) {
    val nav = LocalNavigator.current
    val items = vm.items.collectAsLazyPagingItems()
    val favourites = vm.favouriteIds.collectIds()
    val view by vm.view.collectAsState()
    if (items.itemCount == 0) {
        val empty = emptyTitles(vm, pid, view)
        if (empty.actions.isEmpty()) {
            Muted(stringResource(empty.message), Modifier.padding(top = 24.dp))
        } else {
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Muted(stringResource(empty.message), maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    empty.actions.forEachIndexed { i, (label, action) -> PillButton(stringResource(label), action, primary = i == 0) }
                }
            }
        }
        return
    }
    MoveBackHandler(vm.mover, view)
    val state = rememberLazyGridState()
    vm.removedId?.let { removed ->
        LaunchedEffect(removed) {
            afterRemoval(items, removed, vm.removedAt, { it.id }) { next ->
                vm.focusId = next
                vm.restoreFocusPending = true
            }
            vm.removedId = null
        }
    }
    KeepInView(state) { vm.mover.movingId(vm.type)?.let { p -> items.itemSnapshotList.indexOfFirst { it?.id == p } } }
    val page = remember(view) { PageFocus() } // a page not reached in another list is not taken in this one
    // Each poster's width, worked out once for the grid rather than measured in every cell.
    BoxWithConstraints {
        PosterGridCells(
            vm,
            pid,
            routes,
            state,
            page,
            items,
            favourites,
            (maxWidth - GRID_GAP * (COLUMNS - 1)) / COLUMNS
        )
    }
}

@Composable
@Suppress("LongParameterList") // the grid's state, passed down rather than read again
private fun PosterGridCells(
    vm: VodBrowseViewModel,
    pid: Long,
    routes: GridRoutes,
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
    page: PageFocus,
    items: androidx.paging.compose.LazyPagingItems<VodCard>,
    favourites: Set<Long>,
    posterWidth: androidx.compose.ui.unit.Dp
) {
    val nav = LocalNavigator.current
    // Back from a title that's no longer listed (deleted from its page, say): the first takes the remote instead.
    val focusId = vm.focusId
    val shown = items.itemSnapshotList
    val focusGone = remember(focusId, shown) { focusId == null || shown.none { it?.id == focusId } }
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        // Room for the glow at its sides only: drawn past its top, a card would cover the pills above it.
        modifier = Modifier.glowRoom(vertical = false).pageKeys(
            page,
            { items.itemCount },
            COLUMNS,
            enabled = { vm.mover.movingId(vm.type) == null },
            rows = { state.rowsInView() }
        ) { state.reveal(it, COLUMNS) },
        state = state,
        horizontalArrangement = Arrangement.spacedBy(GRID_GAP),
        verticalArrangement = Arrangement.spacedBy(GRID_GAP),
        contentPadding = glowRoomPadding(PaddingValues(top = GLOW_ROOM, bottom = 40.dp), vertical = false)
    ) {
        items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
            val card = items[index]
            if (card == null) {
                Box(Modifier.fillMaxWidth().height(PLACEHOLDER_HEIGHT))
            } else {
                // Back from a title, on it; after a change of view, on the first; after one is taken off, on the one in its
                // place.
                val wantsFocus = vm.restoreFocusPending && (if (focusGone) index == 0 else vm.focusId == card.id)
                val lastOfTopRow = index == minOf(items.itemCount, COLUMNS) - 1
                // Drawn over the cards beside it while it has focus, as it grows and glows (see focusGlow).
                Box(Modifier.raiseOnFocus()) {
                    MovableTile(vm.mover, vm.type, card.id, MoveLayout.GRID, COLUMNS) {
                        GridCard(
                            card,
                            vm.isMovies,
                            posterWidth,
                            Modifier.restoreFocusIf(wantsFocus) { vm.restoreFocusPending = false }
                                .then(if (index < COLUMNS) topRow(routes, lastOfTopRow) else Modifier)
                                .pageItem(page, index)
                                .onFocusChanged {
                                    if (it.hasFocus) {
                                        vm.focusedId = card.id
                                        vm.focusedAt = index
                                    }
                                },
                            favourite = card.id in favourites,
                            onLongClick = { vm.optionsFor = card }
                        ) { nav.push(vm.open(card, pid)) }
                    }
                }
            }
        }
    }
}

/**
 * A top-row poster's routes (the owner's rule): up goes to the pills only from a poster reaching under them, otherwise
 * to the menu; right from the row's last poster goes to the pills only when it doesn't reach under them (a short row),
 * and otherwise nowhere.
 */
@Composable
private fun topRow(routes: GridRoutes, last: Boolean): Modifier {
    var right by remember { mutableFloatStateOf(0f) }
    return Modifier.onGloballyPositioned { right = it.boundsInRoot().right }.focusProperties {
        val underPills = right > routes.pillsLeft()
        up = if (underPills) routes.pills else routes.tab
        if (last) this.right = if (underPills) FocusRequester.Cancel else routes.pills
    }
}

/**
 * A poster in a grid: watched films and series ticked, a film part-watched with its progress, a series with its
 * unwatched episodes counted; its year and running time (or episodes) show while it has focus.
 */
@Composable
@Suppress("LongParameterList") // a card: what it shows and what it does
private fun GridCard(
    card: VodCard,
    movie: Boolean,
    width: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    favourite: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit
) {
    // Only the poster grows and glows, as on Home (see PosterTile). A screen reader reads the title and the line under
    // it, also while that line is not shown. (The poster's initials are not read.)
    val line = cardLine(card, movie)
    PosterTile(onClick, onLongClick, modifier, listOf(card.title, line), width, AmbientSource.picture(card.imageUrl), {
        Box {
            Poster(card.imageUrl, card.title, width, Modifier.clearAndSetSemantics {})
            Marks(card, favourite)
        }
    }) { focused ->
        OneLine(card.title, MaterialTheme.typography.labelMedium, focused = focused)
        // Only the focused card says more, so the grid stays calm; the line is kept so nothing moves.
        Box(Modifier.height(16.dp)) {
            if (focused) Muted(line)
        }
    }
}

/** A poster's marks: watched (a tick) or episodes unwatched (a count), favourite, and a film's progress. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.Marks(card: VodCard, favourite: Boolean) {
    val accent = LocalAccent.current
    val unwatched = card.unwatched
    if (card.watched) {
        Box(
            Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp).clip(CircleShape).background(accent.color),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Check, stringResource(R.string.vod_watched), tint = accent.onAccent, modifier = Modifier.size(15.dp))
        }
    } else if (unwatched != null && unwatched > 0) {
        val description = pluralStringResource(R.plurals.vod_unwatched_episodes, unwatched, unwatched)
        Text(
            unwatched.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = accent.onAccent,
            modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).clip(RoundedCornerShape(50)).background(accent.color)
                .padding(horizontal = 7.dp, vertical = 1.dp).semantics { contentDescription = description }
        )
    }
    if (favourite) {
        Icon(
            AppIcons.Heart,
            stringResource(R.string.common_favourite_mark),
            tint = accent.color,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(16.dp)
        )
    }
    // A film part watched has its progress there in place of its rating.
    val played = card.partWatched
    if (played != null) {
        ProgressLine(played, Modifier.align(Alignment.BottomCenter).padding(6.dp).fillMaxWidth())
    } else {
        RatingBadge(card.rating)
    }
}

/** "2019 · 1 h 52 min", or a series' "2021 · 24 episodes". */
@Composable
private fun cardLine(card: VodCard, movie: Boolean): String = listOfNotNull(
    card.year?.toString(),
    if (movie) {
        card.durationSec?.takeIf { it > 0 }?.let(::formatRuntime)
    } else {
        card.episodes?.let { pluralStringResource(R.plurals.vod_episode_count, it, it) }
    }
).joinToString(" · ")

private const val COLUMNS = 7
private val GRID_GAP = 14.dp

/** About a card's height in a grid on a TV: the poster, the gap for its glow (GLOW_GAP) and the two lines under it. */
private val PLACEHOLDER_HEIGHT = 220.dp
