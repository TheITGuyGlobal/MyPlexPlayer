package com.biskyt.myplexplayer.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.core.vod.EpisodeInfo
import com.biskyt.myplexplayer.data.CHANNEL_ROW_LIMIT
import com.biskyt.myplexplayer.data.ChannelFilter
import com.biskyt.myplexplayer.data.VodRepository
import com.biskyt.myplexplayer.data.db.CAT_LIVE
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.VOD_MOVIE
import com.biskyt.myplexplayer.data.db.VOD_TYPES
import com.biskyt.myplexplayer.data.db.VodCard
import com.biskyt.myplexplayer.data.db.WatchProgressEntity
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.BackdropImage
import com.biskyt.myplexplayer.ui.common.BackdropShade
import com.biskyt.myplexplayer.ui.common.ChannelCard
import com.biskyt.myplexplayer.ui.common.FavouriteMover
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.ItemActionsPanel
import com.biskyt.myplexplayer.ui.common.KeepInView
import com.biskyt.myplexplayer.ui.common.MovableRow
import com.biskyt.myplexplayer.ui.common.MovableTile
import com.biskyt.myplexplayer.ui.common.MoveBackHandler
import com.biskyt.myplexplayer.ui.common.MoveHint
import com.biskyt.myplexplayer.ui.common.MoveLayout
import com.biskyt.myplexplayer.ui.common.Muted
import com.biskyt.myplexplayer.ui.common.NowNextLoader
import com.biskyt.myplexplayer.ui.common.OneLine
import com.biskyt.myplexplayer.ui.common.POSTER_WIDTH
import com.biskyt.myplexplayer.ui.common.PillButton
import com.biskyt.myplexplayer.ui.common.Poster
import com.biskyt.myplexplayer.ui.common.PosterCard
import com.biskyt.myplexplayer.ui.common.PosterTile
import com.biskyt.myplexplayer.ui.common.ProgressLine
import com.biskyt.myplexplayer.ui.common.SectionTitle
import com.biskyt.myplexplayer.ui.common.Tab
import com.biskyt.myplexplayer.ui.common.TabScaffold
import com.biskyt.myplexplayer.ui.common.arranged
import com.biskyt.myplexplayer.ui.common.channelActions
import com.biskyt.myplexplayer.ui.common.favouriteAction
import com.biskyt.myplexplayer.ui.common.glowRoom
import com.biskyt.myplexplayer.ui.common.glowRoomPadding
import com.biskyt.myplexplayer.ui.common.guideNowNext
import com.biskyt.myplexplayer.ui.common.liveTvShown
import com.biskyt.myplexplayer.ui.common.moveAction
import com.biskyt.myplexplayer.ui.common.onAnyTouch
import com.biskyt.myplexplayer.ui.common.raiseOnFocus
import com.biskyt.myplexplayer.ui.common.rememberFirstFocus
import com.biskyt.myplexplayer.ui.common.rememberMinuteClock
import com.biskyt.myplexplayer.ui.common.settleFor
import com.biskyt.myplexplayer.ui.common.sidewaysOnly
import com.biskyt.myplexplayer.ui.common.titledRow
import com.biskyt.myplexplayer.ui.common.vodActions
import com.biskyt.myplexplayer.ui.common.vodDetails
import com.biskyt.myplexplayer.ui.phone.PhoneHome
import com.biskyt.myplexplayer.ui.player.DescribedEpisode
import com.biskyt.myplexplayer.ui.player.describe
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.vod.TitleExtrasRead
import com.biskyt.myplexplayer.ui.vod.TitleOptions
import com.biskyt.myplexplayer.ui.vod.TitlePanel
import com.biskyt.myplexplayer.ui.vod.carryOnEpisode
import com.biskyt.myplexplayer.ui.vod.episodeAndShowActions
import com.biskyt.myplexplayer.ui.vod.episodeOwnActions
import com.biskyt.myplexplayer.ui.vod.filmOwnActions
import com.biskyt.myplexplayer.ui.vod.greyedOption
import com.biskyt.myplexplayer.ui.vod.rememberTitleExtras
import com.biskyt.myplexplayer.ui.vod.titleExtraActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How many favourite movies, and series, Home shows. */
private const val VOD_ROW_LIMIT = 20

/** How many favourite channels, and recently watched ones, Home shows. */

/** How long the remote rests on a card before its picture shows behind Home. */
private const val BACKDROP_AFTER_MS = 500L

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val activePlaylist = c.settings.activePlaylistId
    val playlistId = activePlaylist.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    /** The picture behind Home: the film's or series' whose card has the remote, once it rests there; null for none. */
    var backdrop by mutableStateOf<String?>(null)
        private set
    private var backdropFor: Job? = null
    private var backdropTitle: Pair<String, Long>? = null

    /** The Continue watching card played last ([cardKey]), while it plays (see [PlayedCardEffect]). */
    var played: String? = null

    /** Each key press or touch on Home, counted (see [PlayedCardEffect]). */
    var inputs = 0

    init {
        // Another server's titles: the last one's picture goes.
        viewModelScope.launch {
            activePlaylist.collect {
                backdropFor?.cancel()
                backdropTitle = null
                backdrop = null
            }
        }
    }

    /**
     * A card got the remote: film or series [id] ([type] [CAT_MOVIE] or [CAT_SERIES]), or (null) a channel's. The picture
     * follows once the remote rests on it, so moving along a row asks the server for none of those passed.
     */
    fun focusedTitle(type: String?, id: Long = 0) {
        val title = type?.let { it to id }
        if (title == backdropTitle) return
        backdropTitle = title
        backdropFor?.cancel()
        backdropFor = viewModelScope.launch {
            delay(BACKDROP_AFTER_MS)
            backdrop = title?.let { (t, i) -> c.vod.backdropOf(playlistId.value, t, i) }
        }
    }

    /** As [focusedTitle], for a film or episode carried on (an episode has its series' picture; none without one). */
    fun focusedTitle(p: WatchProgressEntity) = when {
        p.kind == VOD_MOVIE -> focusedTitle(CAT_MOVIE, p.itemId)
        p.seriesId != null -> focusedTitle(CAT_SERIES, p.seriesId)
        else -> focusedTitle(null)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val favourites = activePlaylist.flatMapLatest {
        c.channels.observeFavourites(it, CHANNEL_ROW_LIMIT)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val recent = activePlaylist.flatMapLatest {
        c.channels.observeRecent(it, CHANNEL_ROW_LIMIT)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The first favourite series and movies, by type ([VOD_TYPES]); null until read. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val favouriteVod: Map<String, StateFlow<List<VodCard>?>> = VOD_TYPES.associateWith { type ->
        activePlaylist.flatMapLatest { c.vod.observeFavouriteCards(it, type, VOD_ROW_LIMIT) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

    /** The series with the newest episodes, and the newest movies, by type ([VOD_TYPES]); null until read. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val newestVod: Map<String, StateFlow<List<VodCard>?>> = VOD_TYPES.associateWith { type ->
        activePlaylist.flatMapLatest { c.vod.observeNewestCards(it, type, VOD_ROW_LIMIT) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

    /** Moving a favourite within its row. */
    val mover = FavouriteMover(viewModelScope, c.favourites, c.movedOrders) { playlistId.value }

    // The user's changes run on the app's scope: the launcher's options (see ItemOptionsActivity) close as they start one.
    fun setVodFavourite(pid: Long, type: String, id: Long, favourite: Boolean) = c.appScope.launch {
        c.vod.setFavourite(pid, type, id, favourite)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val carryOn = activePlaylist.flatMapLatest { c.vod.observeCarryOn(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Which channels, movies and series are favourites, for their options. */
    val favouriteSets = c.favourites

    fun setFavourite(ch: ChannelEntity, favourite: Boolean) = c.appScope.launch {
        c.channels.setFavourite(ch.playlistId, ch.streamId, favourite)
    }

    fun removeRecent(ch: ChannelEntity) = c.appScope.launch { c.channels.removeRecent(ch.playlistId, ch.streamId) }

    val nowNext = guideNowNext(viewModelScope, c) { playlistId.value }

    /**
     * The Continue watching card last played or opened ([cardKey]): back on Home, it has the remote wherever it has
     * moved to on the row (played last, it's usually first). Until a key is pressed on Home, or Home is touched.
     */
    var returnTo by mutableStateOf<String?>(null)
}

/** [action] on every key pressed within (and whether it is a held key's repeat), which still goes where it's going. */
private fun Modifier.onAnyKeyDown(action: (repeat: Boolean) -> Unit) = onPreviewKeyEvent { e ->
    if (e.type == KeyEventType.KeyDown) action(e.nativeKeyEvent.repeatCount > 0)
    false
}

/**
 * Whether a new row on top takes focus: once every row is read and no options are open, when Home has no focus, or has
 * it but has not been used yet (see HomeScreen).
 */
private fun takesTopFocus(ready: Boolean, optionsOpen: Boolean, focused: Boolean, used: Boolean) =
    ready && !optionsOpen && !(focused && used)

/** Whether Home stays where it is: its rows are not read yet, the options of a card are open, or a card moves. */
private fun busy(ready: Boolean, options: HomeTile?, mover: FavouriteMover) = !ready || options != null || mover.moving != null

/**
 * When the app comes back to the front (not its first start: Home's first focus does that), [toTop], unless [busy]
 * (see [busy]).
 */
@Composable
private fun OnBackToFront(busy: () -> Boolean, toTop: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    val isBusy by rememberUpdatedState(busy)
    val goToTop by rememberUpdatedState(toTop)
    var stopped by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) {
        if (stopped && !isBusy()) scope.launch { goToTop() }
        stopped = false
        onStopOrDispose { stopped = true }
    }
}

/**
 * Back from playing a Continue watching card: if the card goes from the row soon after (the player's last save, which it
 * starts as it closes, takes off a film watched to its end), [toTop]: the first card of the row. A card still there
 * keeps focus, as does a series' card moved on to the next episode (see [HomeViewModel.returnTo]). Not once the remote
 * is used, nor while [busy]. The owner, 2026-11-14 (MyTVPlayer 1.17.3).
 */
@Composable
private fun PlayedCardEffect(vm: HomeViewModel, rows: () -> List<WatchProgressEntity>?, busy: () -> Boolean, toTop: () -> Unit) {
    LaunchedEffect(Unit) {
        val played = vm.played ?: return@LaunchedEffect
        vm.played = null
        val inputs = vm.inputs
        val gone = withTimeoutOrNull(PLAYED_SAVE_MS) {
            snapshotFlow { rows() }.filterNotNull().first { list -> list.none { it.cardKey() == played } }
        }
        if (gone != null && vm.inputs == inputs && !busy()) toTop()
    }
}

/** How long the player's last save can take to show on Home (a slow box's database included). */
private const val PLAYED_SAVE_MS = 5_000L

/** A Continue watching card's lasting identity: its series' (a series' card moves on to the next episode), or its movie's. */
private fun WatchProgressEntity.cardKey() = seriesId?.let { "series$it" } ?: "$kind$itemId"

@Composable
fun HomeScreen() {
    val vm = appViewModel { HomeViewModel(it) }
    vm.nowNext.PauseWhenHidden()
    // A phone or an unfolded foldable (the owner, 2026-11-25): its own layout, from the same rows.
    if (LocalFormFactor.current.isTv) TvHome(vm) else PhoneHome(vm)
}

/**
 * Home on a TV: Continue watching, recently added series and movies, favourite series and movies, then Live TV, with
 * the art of the title that has the remote behind them.
 */
@Composable
private fun TvHome(vm: HomeViewModel) {
    val nav = LocalNavigator.current
    // States, read where used: shown() below must see a row change after its card is taken off, and Home recomposes
    // when what it shows changes, not with every row's update (as during a sync).
    val favourites by vm.favourites.collectAsState()
    val recent by vm.recent.collectAsState()
    val carryOn by vm.carryOn.collectAsState()
    val favouriteVod = VOD_TYPES.associateWith { vm.favouriteVod.getValue(it).collectAsState() }
    val newestVod = VOD_TYPES.associateWith { vm.newestVod.getValue(it).collectAsState() }
    val pid = vm.playlistId.collectAsState().value
    val liveTv = liveTvShown()
    val ready by remember {
        derivedStateOf {
            listOf(favourites, recent, carryOn).all { it != null } && (favouriteVod.values + newestVod.values).all { it.value != null }
        }
    }
    val top by remember {
        derivedStateOf {
            topRow(
                carryOn.orEmpty(),
                newestVod.mapValues { it.value.value },
                favouriteVod.mapValues { it.value.value },
                favourites.orEmpty(),
                recent.orEmpty()
            )
        }
    }
    var options by remember { mutableStateOf<HomeTile?>(null) }
    // The row on top takes focus once every row is read, and again when focus has nowhere to be: after a card is
    // taken off its row, or the row it was on goes (a sync changes what's on top), but not away from the top bar.
    var refocus by remember { mutableIntStateOf(0) }
    var screenFocused by remember { mutableStateOf(false) }
    val first = rememberFirstFocus(ready to refocus)
    // Until the remote or a touch is used on Home, a new row on top takes focus even from another row (or the top bar),
    // with the page back at its top: a sync fills the rows at different times (the films before the series, Continue
    // watching last), and Home starts on the first card of the first row (the owner, 2026-11-11: it "sometimes starts
    // half-way down the page"). Once used, only when focus has nowhere to be, as above.
    var used by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(top) {
        if (!takesTopFocus(ready, options != null, screenFocused, used)) return@LaunchedEffect
        if (!used) list.scrollToItem(0)
        refocus++
    }
    // Back to the front, Home is at its top again, on its first card (the owner, 2026-11-11; MyTVPlayer 1.15.5).
    // Saved with Home: the cards' saved state and their return focus (see ReturnFocus) are kept by it.
    var rowsMade by rememberSaveable { mutableIntStateOf(0) }
    OnBackToFront(busy = { busy(ready, options, vm.mover) }) {
        used = false
        vm.returnTo = null
        rowsMade++
        list.scrollToItem(0)
        // Asked each frame until a card has it: the new rows are made as the next frames lay them out.
        settleFor {
            refocus++
            screenFocused
        }
    }

    PlayedCardEffect(vm, { carryOn }, { busy(ready, options, vm.mover) }) {
        vm.returnTo = null
        refocus++
    }

    /** Focus for the first card of [row], when it's the row on top. */
    fun focusOn(row: HomeRow) = if (row == top) first else Modifier
    val scope = rememberCoroutineScope()
    fun shown(tile: HomeTile) = when (tile) {
        is HomeTile.Channel -> (
            if (tile.list ==
                ChannelFilter.Recent
            ) {
                recent
            } else {
                favourites
            }
            ).orEmpty().any { it.streamId == tile.ch.streamId }
        is HomeTile.CarryOn -> carryOn.orEmpty().any { it.kind == tile.p.kind && it.itemId == tile.p.itemId }
        is HomeTile.Vod -> favouriteVod.getValue(tile.type).value.orEmpty().any { it.id == tile.card.id }
        is HomeTile.New -> true // never taken off its row (its options don't)
    }

    MoveBackHandler(vm.mover)
    // The picture of the film or series with the remote, faded, as on its page (and behind the top bar, as there).
    Box(Modifier.fillMaxSize()) {
        HomeBackdrop(vm)
        TabScaffold(
            Tab.HOME,
            Modifier.onFocusChanged { screenFocused = it.hasFocus }.onAnyKeyDown { repeat ->
                vm.returnTo = null
                // Not a key held from the screen before (its repeats arrive here): Home itself is not used yet.
                if (!repeat) {
                    used = true
                    vm.inputs++
                }
            }.onAnyTouch {
                vm.returnTo = null
                vm.inputs++
                used = true
            }
        ) {
            // Made again when the app comes back to the front: every row starts at its first card again (its own place is
            // kept within the row), so that the top row's first card is there to take focus.
            key(rowsMade) {
                // Continue watching, recently added series and movies, favourite series and movies, then Live TV last.
                LazyColumn(
                    state = list,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 56.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    val carryOnRow = carryOn.orEmpty()
                    if (carryOnRow.isNotEmpty()) {
                        item {
                            Column {
                                SectionTitle(stringResource(R.string.home_carry_on))
                                // (Not while its options are open: they have the remote.)
                                CarryOnRow(carryOnRow, vm.returnTo.takeIf { options == null }, focusOn(HomeRow.CarryOn), {
                                    vm.returnTo = it.cardKey()
                                    options = HomeTile.CarryOn(it)
                                }, onFocused = { vm.focusedTitle(it) }) {
                                    vm.returnTo = it.cardKey()
                                    vm.played = it.cardKey()
                                    nav.push(Screen.VodPlayer(pid, it.itemId, it.seriesId, continueSeries = true))
                                }
                            }
                        }
                    }
                    newestVod.forEach { (type, cards) ->
                        val row = cards.value.orEmpty()
                        titledRow(newestRowTitle(type), row, { it.id }, stopAtEnds = true) { card ->
                            val focus = if (card == row.first()) focusOn(HomeRow.Newest(type)) else Modifier
                            PosterCard(card, focus.showsBackdrop(vm, type, card.id), onLongClick = {
                                options = HomeTile.New(type, card)
                            }) { nav.push(vodDetails(pid, type, card.id)) }
                        }
                    }
                    favouriteVod.forEach { (type, cards) ->
                        val row = cards.value.orEmpty()
                        titledRow(favouriteRowTitle(type), row, { it.id }, move = MovableRow(vm.mover, type), stopAtEnds = true) { card ->
                            MovableTile(vm.mover, type, card.id, MoveLayout.ROW) {
                                val focus = if (card == row.first()) focusOn(HomeRow.Favourites(type)) else Modifier
                                PosterCard(card, focus.showsBackdrop(vm, type, card.id), onLongClick = {
                                    options = HomeTile.Vod(type, card)
                                }) { nav.push(vodDetails(pid, type, card.id)) }
                            }
                        }
                    }
                    channelRows(favourites, recent.orEmpty(), top, ::focusOn, vm, liveTv) { options = it }
                }
            }
        }
    }
    options?.let { tile ->
        val key = (tile as? HomeTile.CarryOn)?.p?.cardKey()
        // The card's place as the panel opens. A server's answer can come after the card has gone from the row.
        val place = remember(tile) { carryOn.orEmpty().indexOfFirst { it.cardKey() == key } }
        TileOptions(tile, vm, pid) { removed ->
            // A server's answer can come after this panel closed: it does not close another card's panel.
            if (options === tile) options = null
            if (!removed) return@TileOptions
            // Taken off Continue watching: the card now in its place has the remote (or its own, moved on to the
            // next episode). Else the row on top's first card.
            scope.launch {
                snapshotFlow { shown(tile) }.first { !it }
                vm.focusAfterRemoving(key, place, carryOn.orEmpty()) { refocus++ }
            }
        }
    }
}

/**
 * After a card is taken off Home: the Continue watching card ([key], at [place]) gives the remote to its own card, moved
 * on to the next episode, or else to the one now in its place on [now] ([HomeViewModel.returnTo]). Any other card, or
 * an empty row: [elsewhere].
 */
private fun HomeViewModel.focusAfterRemoving(key: String?, place: Int, now: List<WatchProgressEntity>, elsewhere: () -> Unit) {
    val next = key?.let { k -> now.firstOrNull { it.cardKey() == k } ?: now.getOrNull(place) ?: now.lastOrNull() }
    if (next != null) returnTo = next.cardKey() else elsewhere()
}

/** A film's or series' card ([type] and [id]): its picture goes behind Home while it has the remote. A channel's (null): none. */
private fun Modifier.showsBackdrop(vm: HomeViewModel, type: String?, id: Long = 0) =
    onFocusChanged { if (it.hasFocus) vm.focusedTitle(type, id) }

/**
 * Home's background ([HomeViewModel.backdrop]), under the art's fade. The last picture stays under a new one until that
 * one shows, so the background doesn't blink between titles. Its own composable, so a new picture redraws only this.
 */
@Composable
private fun HomeBackdrop(vm: HomeViewModel) {
    val url = vm.backdrop
    var shown by remember { mutableStateOf<String?>(null) }
    var under by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(url) {
        under = if (url == null) null else shown
        shown = url
    }
    under?.let { BackdropImage(it) }
    shown?.let { key(it) { BackdropImage(it, Modifier.testTag("backdrop")) { under = null } } }
    if (shown != null) BackdropShade()
}

/**
 * A Home card whose options are open: a channel (from [list]: favourites or recently watched), a title carried on, or a
 * favourite movie or series.
 */
internal sealed interface HomeTile {
    data class Channel(val ch: ChannelEntity, val list: ChannelFilter) : HomeTile

    data class CarryOn(val p: WatchProgressEntity) : HomeTile

    data class Vod(val type: String, val card: VodCard) : HomeTile

    /** A movie or series on a recently added row. */
    data class New(val type: String, val card: VodCard) : HomeTile
}

/** Home's rows, top to bottom (each shown only when it has something). */
private sealed interface HomeRow {
    data object CarryOn : HomeRow
    data class Newest(val type: String) : HomeRow
    data class Favourites(val type: String) : HomeRow
    data object Channels : HomeRow
    data object Recent : HomeRow
}

/** The first row with something in it (it takes focus); the favourite channels' (with a hint) when none has. */
private fun topRow(
    carryOn: List<WatchProgressEntity>,
    newest: Map<String, List<VodCard>?>,
    favouriteVod: Map<String, List<VodCard>?>,
    channels: List<ChannelEntity>,
    recent: List<ChannelEntity>,
): HomeRow = when {
    carryOn.isNotEmpty() -> HomeRow.CarryOn
    else -> VOD_TYPES.firstOrNull { !newest[it].isNullOrEmpty() }?.let(HomeRow::Newest)
        ?: VOD_TYPES.firstOrNull { !favouriteVod[it].isNullOrEmpty() }?.let(HomeRow::Favourites)
        ?: if (channels.isEmpty() && recent.isNotEmpty()) HomeRow.Recent else HomeRow.Channels
}

/**
 * Live TV, last: favourite channels with what's on, then those watched lately. With nothing else on Home, an empty
 * favourites row says how to add some.
 */
@Suppress("LongParameterList") // Home's state for its last rows, read where Home reads it
private fun LazyListScope.channelRows(
    favourites: List<ChannelEntity>?,
    recent: List<ChannelEntity>,
    top: HomeRow,
    focusOn: (HomeRow) -> Modifier,
    vm: HomeViewModel,
    liveTv: Boolean,
    onOptions: (HomeTile) -> Unit,
) {
    val favs = favourites ?: return
    // The empty row's hint says how to add channels: not with no Live TV to add them from.
    if (favs.isNotEmpty() || top == HomeRow.Channels && liveTv) {
        item {
            val nav = LocalNavigator.current
            Column(Modifier.showsBackdrop(vm, null)) {
                SectionTitle(stringResource(R.string.home_on_now))
                MoveHint(vm.mover, CAT_LIVE, MoveLayout.ROW)
                val focus = focusOn(HomeRow.Channels)
                if (favs.isEmpty()) {
                    EmptyFavourites(focus) { nav.reset(Screen.Live()) }
                } else {
                    ChannelCardRow(favs, vm.nowNext, { onOptions(HomeTile.Channel(it, ChannelFilter.Favourites)) }, focus, vm.mover) {
                        nav.push(Screen.Player(vm.playlistId.value, it.streamId, ChannelFilter.Favourites))
                    }
                }
            }
        }
    }
    if (recent.isNotEmpty()) {
        item {
            val nav = LocalNavigator.current
            Column(Modifier.showsBackdrop(vm, null)) {
                SectionTitle(stringResource(R.string.common_recent))
                val focus = focusOn(HomeRow.Recent)
                ChannelCardRow(recent, vm.nowNext, { onOptions(HomeTile.Channel(it, ChannelFilter.Recent)) }, focus) {
                    nav.push(Screen.Player(vm.playlistId.value, it.streamId, ChannelFilter.Recent))
                }
            }
        }
    }
}

/**
 * Holding OK on a Home card: watch it, and favourites and the guide source, or take it off its row. The TV's home screen
 * shows the same options for its cards (see ItemOptionsActivity), without Move ([movable]): the launcher cannot show a
 * card moving in its row.
 */
@Composable
internal fun TileOptions(tile: HomeTile, vm: HomeViewModel, pid: Long, movable: Boolean = true, onDismiss: (removed: Boolean) -> Unit) {
    val close = { onDismiss(false) }
    when (tile) {
        is HomeTile.Channel -> {
            val ch = tile.ch
            // Shown once read (the launcher's options can open before anything else), so that the option does not
            // change under the remote (the owner, 2026-12-10).
            val favourites by vm.favouriteSets.channels.collectAsState()
            val favourite = ch.streamId in (favourites ?: return)
            val watch = stringResource(R.string.common_watch)
            val removeRecent = stringResource(R.string.home_remove_recent)
            val actions = buildList {
                add(ItemAction.Open(watch, Screen.Player(ch.playlistId, ch.streamId, tile.list)))
                addAll(
                    channelActions(favourite) { favourite ->
                        vm.setFavourite(ch, favourite)
                        if (!favourite && tile.list == ChannelFilter.Favourites) onDismiss(true)
                    }
                )
                if (movable &&
                    tile.list == ChannelFilter.Favourites
                ) {
                    moveAction(vm.mover, CAT_LIVE, ch.streamId, close, CHANNEL_ROW_LIMIT)?.let(::add)
                }
                if (tile.list == ChannelFilter.Recent) {
                    add(
                        ItemAction.Run(removeRecent) {
                            vm.removeRecent(ch)
                            onDismiss(true)
                        }
                    )
                }
            }
            ItemActionsPanel(ch.name, actions, close)
        }
        is HomeTile.CarryOn -> CarryOnOptions(tile.p, onDismiss)
        is HomeTile.New -> {
            // Shown once read, as a channel's.
            val favourites by vm.favouriteSets.of(tile.type).collectAsState()
            val favourite = tile.card.id in (favourites ?: return)
            val actions = vodActions(pid, tile.type, tile.card.id, favourite) { vm.setVodFavourite(pid, tile.type, tile.card.id, it) }
            ItemActionsPanel(tile.card.title, actions, close)
        }
        is HomeTile.Vod -> FavouriteOptions(tile, vm, pid, movable, onDismiss)
    }
}

/**
 * A Continue watching card's options (MyTVPlayer 1.39.0, the owner, 2026-11-25): play it, take it off the row, its page
 * (a series' All episodes), then what its page's More… offers for it, once the server answers. For a film: Watched,
 * favourites, the trailer, Cast and crew, More like this… and Delete. For an episode (the one that Play plays, as its
 * description tells of it): its own options (description, cast and crew, Watched, Delete), then the show's.
 * The TV's home screen shows the same options for its card (see ItemOptionsActivity), so they need nothing of Home's.
 */
@Composable
private fun CarryOnOptions(p: WatchProgressEntity, onDismiss: (removed: Boolean) -> Unit) {
    val close = { onDismiss(false) }
    val series = p.seriesId
    val c = LocalContext.current.container
    val read = rememberTitleExtras(c, p.playlistId, if (series == null) CAT_MOVIE else CAT_SERIES, series ?: p.itemId)
    val extras = read.extras
    // Null until the server answers: Delete is greyed out until then.
    val canDelete by produceState<Boolean?>(null, p.playlistId) { value = c.vod.canDelete(p.playlistId) }
    // Read before the options show (the app's own database): the favourite option does not change under the remote.
    val favourite = rememberVodFavourite(c, p.playlistId, if (series == null) CAT_MOVIE else CAT_SERIES, series ?: p.itemId)
    val card = listOf(
        ItemAction.Open(
            stringResource(if (p.upNext) R.string.home_play_next_episode else R.string.home_resume),
            Screen.VodPlayer(p.playlistId, p.itemId, series, continueSeries = true)
        ),
        ItemAction.Run(
            stringResource(R.string.home_remove_carry_on),
            stringResource(if (series == null) R.string.home_forget_movie else R.string.home_forget_series)
        ) {
            c.appScope.launch { c.vod.forgetProgress(p) }
            onDismiss(true)
        },
        if (series == null) {
            ItemAction.Open(stringResource(R.string.common_about_movie), Screen.MovieDetails(p.playlistId, p.itemId))
        } else {
            ItemAction.Open(stringResource(R.string.common_all_episodes), Screen.SeriesDetails(p.playlistId, series, p.season, p.episode))
        }
    )
    val id = series ?: p.itemId
    TitleOptions(c, p.playlistId, id, film = series == null, p.title, extras, card, close, ready = favourite != null) { open ->
        if (series == null) {
            filmMore(p, read, favourite, canDelete, open, onDismiss)
        } else {
            episodeMore(p, series, read, favourite, canDelete, open, onDismiss)
        }
    }
}

/**
 * What the film page's More… offers for film [p]. These are Watched, favourites and then the server's details' options.
 * [open] opens their panels. Delete is greyed out until the server says it allows it ([canDelete]), and when it does
 * not. [favourite] is the film's, read before. Watched and Delete call [onAnswer]
 * when the server answers, and this closes the panel. The answer is true if the server took the change, as the card
 * then goes.
 */
@Composable
@Suppress("LongParameterList") // the card and what its options need
private fun filmMore(
    p: WatchProgressEntity,
    read: TitleExtrasRead,
    favourite: Boolean?,
    canDelete: Boolean?,
    open: (TitlePanel) -> Unit,
    onAnswer: (removed: Boolean) -> Unit
): List<ItemAction> {
    val c = LocalContext.current.container
    // A film on the row is not watched yet.
    return filmOwnActions(
        p.title,
        watched = false,
        setWatched = { watched -> c.answer({ vod.setWatched(p.playlistId, p.itemId, null, watched) }, onAnswer) },
        favourite,
        { c.appScope.launch { c.vod.setFavourite(p.playlistId, CAT_MOVIE, p.itemId, it) } },
        titleExtraActions(c, p.playlistId, p.itemId, film = true, p.title, read.extras, open, read.reading),
        delete = if (canDelete == true) {
            { c.answer({ vod.deleteMovie(p.playlistId, p.itemId) }, onAnswer) }
        } else {
            null
        }
    )
}

/**
 * Runs [work] in the app's scope, which outlives the options (on Home or over the launcher), and gives its answer to
 * [done] on the main thread. The server's refusal or no answer posts a notice (see VodRepository).
 */
private fun AppContainer.answer(work: suspend AppContainer.() -> Boolean, done: (Boolean) -> Unit) {
    appScope.launch {
        val ok = work()
        withContext(Dispatchers.Main) { done(ok) }
    }
}

/** Whether film or series [id] ([type] CAT_MOVIE or CAT_SERIES) on [playlistId] is a favourite: null until read. */
@Composable
private fun rememberVodFavourite(c: AppContainer, playlistId: Long, type: String, id: Long): Boolean? {
    val favourite by remember(playlistId, type, id) { c.vod.observeFavourite(playlistId, type, id) }.collectAsState(initial = null)
    return favourite
}

/**
 * What the series page's More… offers under "This episode" and "The show" for card [p] of [series]. [open] opens
 * their panels. "This episode" is the episode that Play plays, once the server has listed the episodes ([read]).
 * While it lists them, its options are greyed out in their places (the owner, 2026-12-10: the options must not move).
 * If the list does not come, it is the card's own episode, with only Watched and Delete. [favourite] is the show's,
 * read before. Delete is greyed out until the server says it allows it ([canDelete]), and when it does not.
 * Watched, Not watched and Delete call [onAnswer] when the server answers, and this closes the panel. The answer is
 * true only if the card's own episode changed, as only then does the card go from the row.
 */
@Composable
@Suppress("LongParameterList") // the card and what its options need
private fun episodeMore(
    p: WatchProgressEntity,
    series: Long,
    read: TitleExtrasRead,
    favourite: Boolean?,
    canDelete: Boolean?,
    open: (TitlePanel) -> Unit,
    onAnswer: (removed: Boolean) -> Unit
): List<ItemAction> {
    val c = LocalContext.current.container
    val extras = read.extras
    val episode = extras?.episodes?.let { carryOnEpisode(it, p.itemId, p.finished) }
    // As the series page and the player describe it: the server's words, scores and people, then TMDB's where it has none.
    val described by produceState<DescribedEpisode?>(null, episode, extras?.details?.tmdbId) {
        val e = episode ?: return@produceState
        value = DescribedEpisode(p.title, e)
        val server = c.vod.episodeFacts(p.playlistId, e.id) ?: return@produceState
        value = c.tmdb.describe(p.title, e, server, extras.details?.tmdbId)
    }

    // A change to another episode (the next one, after one watched) leaves the card on the row.
    fun setWatched(id: Long): (Boolean) -> Unit = { watched ->
        c.answer({ vod.setWatched(p.playlistId, id, series, watched) }) { onAnswer(it && id == p.itemId) }
    }
    fun delete(id: Long): (() -> Unit)? = if (canDelete == true) {
        {
            c.answer({ vod.deleteEpisode(p.playlistId, series, id) != VodRepository.EpisodeDeleted.NOTHING }) {
                onAnswer(it && id == p.itemId)
            }
        }
    } else {
        null
    }
    val d = described
    val own = if (d != null && episode != null) {
        val e = d.episode
        // The card's own episode has its progress. The next one, after one watched, has none yet.
        val same = e.id == p.itemId
        episodeOwnActions(
            d,
            finished = same && p.finished,
            started = same && p.started,
            describe = { open(TitlePanel.Describe(d)) },
            showCast = { open(TitlePanel.EpisodeCast(d)) },
            setWatched = setWatched(e.id),
            delete = delete(e.id)
        )
    } else {
        carryOnEpisodeStandIn(p, reading = read.reading || episode != null, setWatched(p.itemId), delete(p.itemId))
    }
    // The owner, 2026-11-25: the card can delete its episode, but not the series or its watched episodes.
    val show = titleExtraActions(c, p.playlistId, series, film = false, p.title, extras, open, read.reading) +
        listOfNotNull(
            favourite?.let { f ->
                favouriteAction(f) { c.appScope.launch { c.vod.setFavourite(p.playlistId, CAT_SERIES, series, it) } }
            }
        )
    return episodeAndShowActions(own, show)
}

/**
 * "This episode" for card [p] before the episode that Play plays is known: [episodeOwnActions] for the card's own
 * episode, as its card tells of it, so the same options in the same places. While the server lists the episodes
 * ([reading]), all are greyed out, and Watched is as it will be: an episode watched to its end
 * ([WatchProgressEntity.finished]) has the next one up, not watched yet. When the list does not come, the card's own
 * episode can still be marked ([setWatched]) and deleted ([delete]).
 */
private fun carryOnEpisodeStandIn(
    p: WatchProgressEntity,
    reading: Boolean,
    setWatched: (Boolean) -> Unit,
    delete: (() -> Unit)?
): List<ItemAction> {
    val e = EpisodeInfo(p.itemId, p.season ?: 0, p.episode ?: 0, p.episodeTitle.orEmpty(), "", null, null, null)
    // The next one, after one watched to its end, has no progress yet.
    val own = episodeOwnActions(
        DescribedEpisode(p.title, e),
        finished = p.finished && !reading,
        started = p.started && !(reading && p.finished),
        describe = {},
        showCast = {},
        setWatched = setWatched,
        delete = delete
    )
    return if (reading) own.map { greyedOption(it.label, it.help) } else own
}

/** A favourite film's or series' options: open it, favourites and Move, then what its page's More… offers. */
@Composable
private fun FavouriteOptions(tile: HomeTile.Vod, vm: HomeViewModel, pid: Long, movable: Boolean, onDismiss: (removed: Boolean) -> Unit) {
    val close = { onDismiss(false) }
    val c = LocalContext.current.container
    // A card on these rows is a favourite.
    val base = vodActions(pid, tile.type, tile.card.id, favourite = true) { favourite ->
        vm.setVodFavourite(pid, tile.type, tile.card.id, favourite)
        if (!favourite) onDismiss(true)
    } + listOfNotNull(moveAction(vm.mover, tile.type, tile.card.id, close, VOD_ROW_LIMIT)?.takeIf { movable })
    val read = rememberTitleExtras(c, pid, tile.type, tile.card.id)
    TitleOptions(c, pid, tile.card.id, tile.type == CAT_MOVIE, tile.card.title, read.extras, base, close, reading = read.reading)
}

@Composable
private fun EmptyFavourites(modifier: Modifier, onBrowse: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Muted(stringResource(R.string.home_no_favourites), maxLines = 2)
        PillButton(stringResource(R.string.home_browse_channels), onBrowse, modifier, primary = true)
    }
}

@Composable
private fun ChannelCardRow(
    channels: List<ChannelEntity>,
    loader: NowNextLoader,
    onOptions: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier,
    mover: FavouriteMover? = null,
    onPlay: (ChannelEntity) -> Unit
) {
    val now by rememberMinuteClock()

    // A favourite being moved shows in its new place at once (see FavouriteMover).
    @Suppress("NAME_SHADOWING")
    val channels = arranged(mover, CAT_LIVE, channels) { it.streamId }
    val state = rememberLazyListState()
    KeepInView(state) { mover?.movingId(CAT_LIVE)?.let { p -> channels.indexOfFirst { it.streamId == p } } }
    LazyRow(
        Modifier.glowRoom().sidewaysOnly(),
        state = state,
        contentPadding = glowRoomPadding(),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(channels, key = { it.streamId }) { c ->
            // Drawn over the cards beside it while it has focus, as it grows and glows (see focusGlow).
            Box(Modifier.raiseOnFocus()) {
                MovableTile(mover, CAT_LIVE, c.streamId, MoveLayout.ROW) {
                    ChannelCard(c, loader, now, { onOptions(c) }, if (c == channels.first()) modifier else Modifier) { onPlay(c) }
                }
            }
        }
    }
}

/**
 * Movies and episodes part-watched (or the next episode up), as posters with how far they got across the bottom. The
 * card [returnTo] names ([cardKey]) has the remote ([first]) and is scrolled into view wherever it moves to; else the
 * first card has it.
 */
@Composable
private fun CarryOnRow(
    items: List<WatchProgressEntity>,
    returnTo: String?,
    first: Modifier,
    onOptions: (WatchProgressEntity) -> Unit,
    onFocused: (WatchProgressEntity) -> Unit,
    onPlay: (WatchProgressEntity) -> Unit
) {
    val state = rememberLazyListState()
    val back = returnTo?.let { k -> items.indexOfFirst { it.cardKey() == k } }?.takeIf { it >= 0 }
    // Played last, it has usually moved to the start of the row, out of view of where the row was left.
    LaunchedEffect(back) { if (back != null) state.scrollToItem(back) }
    val focused = items[back ?: 0]
    LazyRow(
        Modifier.glowRoom().sidewaysOnly(),
        state = state,
        contentPadding = glowRoomPadding(),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(items, key = { "${it.kind}${it.itemId}" }) { p ->
            val returning = remember { FocusRequester() }
            // The remote goes to it once it's in view (and again wherever it moves to).
            if (back != null && p == focused) LaunchedEffect(back) { runCatching { returning.requestFocus() } }
            val focus = if (p == focused) first.focusRequester(returning) else Modifier
            // Drawn over the cards beside it while it has focus, as it grows and glows (see focusGlow).
            Box(Modifier.raiseOnFocus()) {
                CarryOnCard(p, focus.onFocusChanged { if (it.hasFocus) onFocused(p) }, { onOptions(p) }) { onPlay(p) }
            }
        }
    }
}

/** A movie or episode carried on: its poster with how far it got, its title, and what's left or up next. */
@Composable
private fun CarryOnCard(p: WatchProgressEntity, modifier: Modifier, onLongClick: () -> Unit, onClick: () -> Unit) {
    val left = carryOnLeft(p)
    PosterTile(
        onClick,
        onLongClick,
        modifier,
        listOf(p.title, left),
        poster = {
            Box {
                // (Its initials, shown until the picture loads, are not read: the card's texts are.)
                Poster(p.imageUrl, p.title, POSTER_WIDTH, Modifier.clearAndSetSemantics {})
                // (Not before it has been started: an episode up next.)
                p.carryOnProgress?.let { ProgressLine(it, Modifier.align(Alignment.BottomCenter).padding(6.dp)) }
            }
        }
    ) { focused ->
        OneLine(p.title, MaterialTheme.typography.labelLarge, focused = focused)
        Muted(left)
    }
}

/**
 * How far a Continue watching card got, for the line along its poster: none before it starts (an episode up next) or
 * once it is finished.
 */
internal val WatchProgressEntity.carryOnProgress: Float? get() = fraction.takeIf { !finished && started }

/** What is left of a Continue watching card, short: "S1E3 42m", "1h 5m", or the episode up next. */
@Composable
internal fun carryOnLeft(p: WatchProgressEntity): String = when {
    // A finished episode with another after it that has no card of its own (saved before 0.16.0, or
    // watched already): the card leads on to that one.
    p.finished -> stringResource(R.string.home_up_next_after, episodeCode(p))
    // (The next one up, its running time not known: no time.)
    p.season != null && p.episode != null ->
        if (p.durationMs > 0) "${episodeCode(p)} ${shortLeft(p.remainingMs)}" else episodeCode(p)
    p.durationMs > 0 -> shortLeft(p.remainingMs)
    else -> ""
}

/** An episode, short, as a card has room for: "S1E2". */
@Composable
private fun episodeCode(p: WatchProgressEntity) = stringResource(R.string.home_episode_code, p.season ?: 0, p.episode ?: 0)

/** Time left, short, as a card has room for: "22m", "1h", "1h 5m" (whole minutes, rounded up). */
@Composable
private fun shortLeft(ms: Long): String {
    val minutes = ((ms + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt()
    return when {
        minutes < MINUTES_PER_HOUR -> stringResource(R.string.home_left_m, minutes)
        minutes % MINUTES_PER_HOUR == 0 -> stringResource(R.string.home_left_h, minutes / MINUTES_PER_HOUR)
        else -> stringResource(R.string.home_left_h_m, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }
}

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60

/** The title of Home's row of recently added movies or series ([type]). */
@StringRes
internal fun newestRowTitle(type: String) =
    if (type == CAT_MOVIE) R.string.home_recently_added_movies else R.string.home_recently_added_series

/** The title of Home's row of favourite movies or series ([type]). */
@StringRes
internal fun favouriteRowTitle(type: String) = if (type == CAT_MOVIE) R.string.home_favourite_movies else R.string.home_favourite_series
