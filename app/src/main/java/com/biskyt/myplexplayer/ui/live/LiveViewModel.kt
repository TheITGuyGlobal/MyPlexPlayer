package com.biskyt.myplexplayer.ui.live

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.core.epg.ProgrammeKind
import com.biskyt.myplexplayer.data.ChannelFilter
import com.biskyt.myplexplayer.data.db.CAT_LIVE
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.CategoryEntity
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.ChannelProgramme
import com.biskyt.myplexplayer.ui.PickedLists
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.common.CategoryFilter
import com.biskyt.myplexplayer.ui.common.FavouriteMover
import com.biskyt.myplexplayer.ui.common.NumberEntry
import com.biskyt.myplexplayer.ui.common.guideNowNext
import com.biskyt.myplexplayer.ui.common.openOnShown
import com.biskyt.myplexplayer.ui.common.reveal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class LiveViewModel(
    private val c: AppContainer,
    initialFilter: ChannelFilter?,
    initialGuide: Boolean,
    private val picked: PickedLists
) : ViewModel() {
    private val activePlaylist = c.settings.activePlaylistId
    val playlistId: StateFlow<Long> = activePlaylist.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    // Opens on the list asked for, else the one picked earlier while the app has been open, else
    // Favourites. A different list: the remembered channel may not be in it, so focus starts from the top.
    val filters =
        CategoryFilter(viewModelScope, initialFilter ?: picked.live ?: ChannelFilter.Favourites, settled = initialFilter != null) { f ->
            picked.live = f
            focusStreamId = null
        }
    val filter = filters.value

    init {
        if (initialFilter == null) {
            viewModelScope.launch {
                val pid = activePlaylist.first()
                filters.openOnShown(ChannelFilter.Favourites, ChannelFilter.All, gone = { f ->
                    f is ChannelFilter.Category && c.db.categories().observeIncluded(pid, CAT_LIVE).first().none { it.categoryId == f.id }
                }) { c.favourites.order(pid, CAT_LIVE).isEmpty() }
            }
        }
    }

    val query = MutableStateFlow("")
    var guideMode by mutableStateOf(initialGuide)
        private set

    /** Shared by the list and the guide grid, so switching between them keeps the same channels on screen. */
    val listState = LazyListState()

    val categories: StateFlow<List<CategoryEntity>> = activePlaylist.flatMapLatest { c.db.categories().observeIncluded(it, CAT_LIVE) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Hides a category (from its options in the column, which shows the one beside it); if still shown, All channels. */
    fun hideCategory(cat: CategoryEntity) = viewModelScope.launch {
        if (filter.value == ChannelFilter.Category(cat.categoryId)) filters.select(ChannelFilter.All)
        c.playlists.hideCategory(cat)
    }

    val totalCount: StateFlow<Int?> = activePlaylist.flatMapLatest { c.channels.observeCount(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null until read. */
    val favouriteIds: StateFlow<Set<Long>?> = c.favourites.channels

    val channels: Flow<PagingData<ChannelEntity>> =
        combine(activePlaylist, filter, query.debounce(250)) { pid, f, q -> Triple(pid, f, q) }
            .distinctUntilChanged()
            .flatMapLatest { (pid, f, q) -> c.channels.page(pid, f, q) }
            .cachedIn(viewModelScope)

    val nowNext =
        guideNowNext(viewModelScope, c) { playlistId.value }

    /** Channel whose options sheet is open. */
    var optionsFor by mutableStateOf<ChannelEntity?>(null)
        private set

    /** The TV guide programme the options were opened on (null from the channel list). */
    var optionsProgramme: ChannelProgramme? = null
        private set

    fun openOptions(ch: ChannelEntity, programme: ChannelProgramme? = null) {
        optionsProgramme = programme
        optionsFor = ch
    }

    fun closeOptions() {
        optionsFor = null
    }

    /**
     * What "find" can offer for a guide programme (a ProgrammeKind): a series, a film, or (unknown) a search for its
     * title. Null for news, sport and the like, and with no title to look for.
     */
    fun findKind(p: ChannelProgramme): Int? = p.kind.takeUnless { it == ProgrammeKind.OTHER || p.title.isBlank() }

    private var findJob: Job? = null

    /** Opens the programme's series (at its episode) or film, or a search for its title when the playlist doesn't have it. */
    fun find(ch: ChannelEntity, p: ChannelProgramme, kind: Int, open: (Screen) -> Unit) {
        if (findJob?.isActive == true) return // a second press while the first is still looking
        findJob = viewModelScope.launch {
            val pid = ch.playlistId
            open(
                when (kind) {
                    ProgrammeKind.SERIES -> c.vod.findTitle(pid, p.title, CAT_SERIES)?.let {
                        Screen.SeriesDetails(pid, it, p.season, p.episode)
                    }
                    ProgrammeKind.MOVIE -> c.vod.findTitle(pid, p.title, CAT_MOVIE)?.let { Screen.MovieDetails(pid, it) }
                    else -> null
                } ?: Screen.Search(p.title)
            )
        }
    }

    /**
     * Channel to give focus to when the list or guide is shown again (after the player, or after switching view).
     * Updated as focus moves; a plain field, so moving focus never recomposes anything.
     */
    var focusStreamId: Long? = null
        set(value) {
            if (value != field) focusIndex = null
            field = value
        }

    // Position of [focusStreamId] in the list, when known (it isn't for a channel picked by number).
    var focusIndex: Int? = null
        private set

    /** Called as focus moves in the list or guide. */
    fun focusMoved(streamId: Long, index: Int) {
        focusStreamId = streamId
        focusIndex = index
    }

    /**
     * Before restoring focus: scrolls the remembered channel fully into view, as row heights differ between the list
     * and the guide. Call from a composition effect: it first waits a frame so the view now shown has been laid out.
     * Returns the channel's position, when known.
     */
    suspend fun revealFocused(): Int? {
        withFrameNanos { }
        val id = focusStreamId ?: return 0.also { listState.scrollToItem(0) } // nothing remembered: the first row
        // Unknown position (e.g. a channel picked by number): look it up, unless a search makes the list different.
        val index = focusIndex ?: run {
            if (query.value.isNotBlank()) return null
            c.channels.ids(playlistId.value, filter.value).indexOf(id).takeIf { it >= 0 } ?: return null
        }
        focusMoved(id, index)
        listState.reveal(index)
        return index
    }
    var restoreFocusPending by mutableStateOf(true)

    /** Set by the screen: what to do with the channel picked by number. */
    var playNumber: (ChannelEntity) -> Unit = {}

    /** Digits typed on the remote jump straight to that channel number. */
    val numberEntry = NumberEntry(viewModelScope) { n -> c.channels.byNumber(playlistId.value, n)?.let { playNumber(it) } }

    fun toggleFavourite(ch: ChannelEntity) = setFavourite(ch, ch.streamId !in favouriteIds.value.orEmpty())

    fun setFavourite(ch: ChannelEntity, favourite: Boolean) = viewModelScope.launch {
        // Taken off Favourites while they show: it leaves the list, so the options close and focus moves on.
        if (!favourite && filter.value == ChannelFilter.Favourites) leaving(ch)
        c.channels.setFavourite(ch.playlistId, ch.streamId, favourite)
    }

    fun hide(ch: ChannelEntity) = viewModelScope.launch {
        leaving(ch)
        c.channels.setHidden(ch.playlistId, ch.streamId, true)
    }

    /**
     * A channel about to leave the list shown: once it has gone, focus goes to the one in its place (the next one, or
     * the one before it at the end), not out of the list (the owner, 2026-11-22). See ChannelList.
     */
    var removedStreamId by mutableStateOf<Long?>(null)

    /** The place of [removedStreamId] in the list, noted as it was taken off (it is the row with focus). */
    var removedAt: Int? = null
        private set

    /** Only the list moves focus on as a channel leaves it: from the guide, nothing is noted, to act on in the list later. */
    private fun leaving(ch: ChannelEntity) {
        closeOptions()
        if (guideMode) return
        removedAt = focusIndex.takeIf { focusStreamId == ch.streamId }
        removedStreamId = ch.streamId
    }

    /**
     * Switches between the list and the guide. Focus follows into the view shown only when [moveFocus] (it was in the
     * view switched from, and would otherwise be lost); the List and TV guide buttons keep it.
     */
    fun showGuide(guide: Boolean, moveFocus: Boolean) {
        if (guide == guideMode) return
        guideMode = guide
        // A removal from the list not yet acted on is forgotten: back in the list, focus goes to the channel used last.
        removedStreamId = null
        removedAt = null
        // (A restore still waiting, e.g. for the list's rows, stays: focus is on neither view yet.)
        restoreFocusPending = restoreFocusPending || moveFocus
    }

    /** Moving a favourite within Favourites (the list, not the guide). */
    val mover = FavouriteMover(viewModelScope, c.favourites, c.movedOrders) { playlistId.value }
    val canMoveFavourite: Boolean get() = filter.value == ChannelFilter.Favourites && !guideMode && query.value.isEmpty()
}
