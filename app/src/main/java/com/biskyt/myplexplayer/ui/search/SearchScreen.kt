package com.biskyt.myplexplayer.ui.search

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.data.ChannelFilter
import com.biskyt.myplexplayer.data.RecordingMark
import com.biskyt.myplexplayer.data.SearchKind
import com.biskyt.myplexplayer.data.SearchLimits
import com.biskyt.myplexplayer.data.SearchRepository
import com.biskyt.myplexplayer.data.SearchResults
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.ProgrammeHit
import com.biskyt.myplexplayer.data.db.VodCard
import com.biskyt.myplexplayer.data.programmeTitle
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.AppIcons
import com.biskyt.myplexplayer.ui.common.ChannelCard
import com.biskyt.myplexplayer.ui.common.ChannelLogo
import com.biskyt.myplexplayer.ui.common.GLOW_GAP
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.ItemActionsPanel
import com.biskyt.myplexplayer.ui.common.Muted
import com.biskyt.myplexplayer.ui.common.OnNowLabel
import com.biskyt.myplexplayer.ui.common.OneLine
import com.biskyt.myplexplayer.ui.common.PillButton
import com.biskyt.myplexplayer.ui.common.PosterCard
import com.biskyt.myplexplayer.ui.common.RecordingDot
import com.biskyt.myplexplayer.ui.common.SectionTitle
import com.biskyt.myplexplayer.ui.common.TabScaffold
import com.biskyt.myplexplayer.ui.common.TvCard
import com.biskyt.myplexplayer.ui.common.TvTextField
import com.biskyt.myplexplayer.ui.common.channelActions
import com.biskyt.myplexplayer.ui.common.collectIds
import com.biskyt.myplexplayer.ui.common.formatDayTime
import com.biskyt.myplexplayer.ui.common.guideNowNext
import com.biskyt.myplexplayer.ui.common.isLive
import com.biskyt.myplexplayer.ui.common.onRecordKey
import com.biskyt.myplexplayer.ui.common.rememberMinuteClock
import com.biskyt.myplexplayer.ui.common.rememberRecordings
import com.biskyt.myplexplayer.ui.common.restoreFocusIf
import com.biskyt.myplexplayer.ui.common.titledRow
import com.biskyt.myplexplayer.ui.common.vodActions
import com.biskyt.myplexplayer.ui.common.vodDetails
import com.biskyt.myplexplayer.ui.live.RecordOptions
import com.biskyt.myplexplayer.ui.phone.PhoneSearch
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.Palette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(private val c: AppContainer, initialQuery: String = "") : ViewModel() {
    val query = MutableStateFlow(initialQuery)

    /** What was searched, in which playlist, and what was found (null: too short to search; see [failed]). */
    data class Found(
        val playlistId: Long = 0,
        val query: String = "",
        val results: SearchResults? = null,
        val failed: Boolean = false,
        val limits: SearchLimits = SearchLimits()
    )

    /** The search (playlist and text) that "More results" raised the limits for, with them: another search starts again. */
    private val raised = MutableStateFlow(Triple(0L, "", SearchLimits()))

    /** The kind that "More results" was last chosen for, and how many it showed then: the first new one takes the focus. */
    var moreFrom: Pair<SearchKind, Int>? = null

    /** Shows more results of [kind], for the search shown. */
    fun showMore(kind: SearchKind) {
        val now = found.value
        moreFrom = kind to (now.results?.count(kind) ?: return)
        raised.value = Triple(now.playlistId, now.query, now.limits.more(kind))
    }

    /** Results for the query once typing pauses; the previous results stay up meanwhile. */
    val found: StateFlow<Found> =
        combine(c.settings.activePlaylistId, query.debounce(300).map { it.trim() }.distinctUntilChanged(), raised) { pid, q, more ->
            Triple(pid, q, more.third.takeIf { more.first == pid && more.second == q } ?: SearchLimits())
        }
            .distinctUntilChanged()
            .mapLatest { (pid, q, limits) ->
                // A failed search (e.g. the database busy rebuilding) is shown, never allowed to end searching.
                try {
                    Found(pid, q, search(pid, q, limits), limits = limits)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    Log.w("Search", "Search failed", e)
                    Found(pid, q, failed = true)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Found())

    /**
     * The results for [q]. When only the limit of one kind differs from the results shown ("More results"), only that
     * kind is read again. Any other search for the same text reads them all again.
     */
    private suspend fun search(pid: Long, q: String, limits: SearchLimits): SearchResults? {
        val shown = found.value.takeIf { it.playlistId == pid && it.query == q && !it.failed }
        val raisedFor = SearchKind.entries.filter { shown != null && limits.of(it) != shown.limits.of(it) }
        val results = shown?.results
        return if (results != null && raisedFor.size == 1) {
            c.search.more(results, raisedFor.single(), SearchRepository.Asked(pid, q, limits))
        } else {
            c.search.search(pid, q, limits)
        }
    }

    private val playlistId = c.settings.activePlaylistId.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    /** What's on the channels found; read again for another playlist (switched to while Search waited behind). */
    val nowNext = guideNowNext(viewModelScope, c) { playlistId.value }

    init {
        viewModelScope.launch { playlistId.drop(1).collect { nowNext.refreshAll() } }
    }

    /** The active playlist's favourites: marked on the results, and for the options panel (null until read). */
    val favourites = c.favourites

    fun setChannelFavourite(pid: Long, streamId: Long, favourite: Boolean) =
        viewModelScope.launch { c.channels.setFavourite(pid, streamId, favourite) }

    fun setVodFavourite(pid: Long, type: String, id: Long, favourite: Boolean) =
        viewModelScope.launch { c.vod.setFavourite(pid, type, id, favourite) }

    /** The result last opened (see [resultKey]): back from it, the focus returns to it. */
    var opened: String? = null

    /** Set on returning to the results, until the result last opened has the focus again. */
    var restoreFocusPending by mutableStateOf(false)

    /** Where the phone's list of results was scrolled to, for back from a result. */
    val phoneList = LazyListState()

    /** The channel of a result (for its options). */
    suspend fun channel(pid: Long, streamId: Long) = c.channels.get(pid, streamId)
}

/** A search result whose options panel is open. */
internal sealed interface Picked {
    /** A channel, or a [programme] on it (which can also be recorded). */
    data class Channel(val streamId: Long, val name: String, val programme: ProgrammeHit? = null) : Picked
    data class Vod(val type: String, val card: VodCard) : Picked
}

/** One search box for channels, series, movies and TV programmes (shown in that order). */
@Composable
fun SearchScreen(initialQuery: String = "") {
    val vm = appViewModel { SearchViewModel(it, initialQuery) }
    vm.nowNext.PauseWhenHidden()
    if (!LocalFormFactor.current.isTv) return PhoneSearch(vm)
    val nav = LocalNavigator.current
    val query by vm.query.collectAsState()
    val found = vm.found.collectAsState().value
    val pid = found.playlistId
    val searched = found.query
    val results = found.results
    val now by rememberMinuteClock()
    val favouriteChannels = vm.favourites.channels.collectIds()
    val favouriteSeries = vm.favourites.series.collectIds()
    val favouriteMovies = vm.favourites.movies.collectIds()
    // The keyboard is up on arrival, ready to type.
    val editing = rememberSaveable { mutableStateOf(true) }
    var picked by remember { mutableStateOf<Picked?>(null) }
    LaunchedEffect(Unit) { vm.restoreFocusPending = vm.opened != null }
    // What's set to record (Plex's DVR), for the programmes' marks.
    val recordings by rememberRecordings(pid)

    /** Back from a result, the focus goes to it again. */
    @Composable
    fun returnFocus(key: String) = Modifier.restoreFocusIf(vm.restoreFocusPending && vm.opened == key) { vm.restoreFocusPending = false }

    // After "More results", the first of the new results takes the focus, as a result does on the way back to it.
    LaunchedEffect(results) {
        val (kind, shown) = vm.moreFrom ?: return@LaunchedEffect
        vm.moreFrom = null
        vm.opened = results?.keyAt(kind, shown) ?: return@LaunchedEffect
        vm.restoreFocusPending = true
    }

    /** "More results" at the end of the [kind] that has more. */
    fun more(kind: SearchKind): (@Composable () -> Unit)? =
        if (results != null && kind in results.more) ({ MoreResults { vm.showMore(kind) } }) else null

    /** Opens [screen] from the result [key], and remembers it for when the user comes back. */
    fun open(key: String, screen: Screen) {
        vm.opened = key
        nav.push(screen)
    }
    TabScaffold(null) {
        LazyColumn(
            // Room above the search box for its glow, which the list would cut off.
            contentPadding = PaddingValues(start = 56.dp, end = 56.dp, top = GLOW_GAP, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                TvTextField(
                    value = query,
                    onValueChange = { vm.query.value = it },
                    placeholder = stringResource(R.string.search_placeholder),
                    modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(AppIcons.Search, null, tint = Palette.textDim, modifier = Modifier.size(20.dp)) },
                    editing = editing
                )
            }
            when {
                searched.isEmpty() -> Unit
                found.failed -> item { Muted(stringResource(R.string.search_failed)) }
                results == null -> item { Muted(stringResource(R.string.search_keep_typing)) }
                results.isEmpty -> item { Muted(stringResource(R.string.search_nothing_found, searched)) }
                else -> {
                    // Series, films, then Live TV: channels, then TV programmes. Holding OK (or the remote's Menu
                    // button) on a result opens its options.
                    @Composable
                    fun VodResult(type: String, card: VodCard, favourites: Set<Long>) {
                        val key = resultKey(type, card.id)
                        val options = { picked = Picked.Vod(type, card) }
                        PosterCard(card, returnFocus(key), favourite = card.id in favourites, onLongClick = options) {
                            open(key, vodDetails(pid, type, card.id))
                        }
                    }
                    titledRow(R.string.common_tab_series, results.series, { it.id }, SECTION_GAP, after = more(SearchKind.SERIES)) {
                        VodResult(CAT_SERIES, it, favouriteSeries)
                    }
                    titledRow(R.string.common_tab_movies, results.movies, { it.id }, SECTION_GAP, after = more(SearchKind.MOVIES)) {
                        VodResult(CAT_MOVIE, it, favouriteMovies)
                    }
                    titledRow(
                        R.string.common_channels,
                        results.channels,
                        { it.streamId },
                        SECTION_GAP,
                        after = more(SearchKind.CHANNELS)
                    ) {
                        val key = resultKey("c", it.streamId)
                        ChannelCard(
                            it,
                            vm.nowNext,
                            now,
                            { picked = Picked.Channel(it.streamId, it.name) },
                            returnFocus(key),
                            favourite = it.streamId in favouriteChannels,
                            // A Plex server's one Live TV category has no name: the full name, with no category line.
                            category = ""
                        ) {
                            open(key, Screen.Player(pid, it.streamId, ChannelFilter.All))
                        }
                    }
                    // TV programmes last: often a long list, it would push the rest out of sight.
                    if (results.programmes.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.search_on_tv), Modifier.padding(top = SECTION_GAP)) }
                        items(results.programmes, key = ::programmeKey) { p ->
                            val key = programmeKey(p)
                            val options = { picked = Picked.Channel(p.streamId, p.channelName, p) }
                            // The remote's Record button opens its options too, which can record it.
                            ProgrammeRow(
                                p,
                                now,
                                recordings.mark(p.guid, p.showGuid, p.startMs),
                                returnFocus(key).onRecordKey(options),
                                options
                            ) {
                                open(key, Screen.Player(pid, p.streamId, ChannelFilter.All))
                            }
                        }
                        more(SearchKind.PROGRAMMES)?.let { item(key = "more-programmes") { it() } }
                    }
                }
            }
        }
    }
    picked?.let { ResultOptions(it, pid, vm) { picked = null } }
}

/**
 * What can be done with a result: watch or open it, favourites, and for channels the guide source. The options show
 * once the favourites (and a channel) are read from the app's own database, so that none comes in later (the owner,
 * 2026-12-10: the options must not move).
 */
@Composable
internal fun ResultOptions(item: Picked, pid: Long, vm: SearchViewModel, onDismiss: () -> Unit) {
    val (title, actions) = when (item) {
        is Picked.Channel -> {
            val favourites by vm.favourites.channels.collectAsState()
            // Null until read; empty when the channel is gone (then it has no favourite option).
            val channel by produceState<List<ChannelEntity>?>(null, item) { value = listOfNotNull(vm.channel(pid, item.streamId)) }
            val f = favourites ?: return
            val ch = (channel ?: return).firstOrNull()
            item.name to
                listOf(ItemAction.Open(stringResource(R.string.common_watch), Screen.Player(pid, item.streamId, ChannelFilter.All))) +
                ch?.let { channelActions(it.streamId in f) { add -> vm.setChannelFavourite(pid, it.streamId, add) } }.orEmpty()
        }
        is Picked.Vod -> {
            val favourites by vm.favourites.of(item.type).collectAsState()
            val f = favourites ?: return
            item.card.title to vodActions(pid, item.type, item.card.id, item.card.id in f) {
                vm.setVodFavourite(pid, item.type, item.card.id, it)
            }
        }
    }
    val programme = (item as? Picked.Channel)?.programme
    ItemActionsPanel(title, actions, onDismiss) {
        // MyPlexPlayer's own: recording it with Plex's DVR.
        if (programme != null) RecordOptions(pid, programme.guid, programme.showGuid, programme.startMs, programme.stopMs, onDismiss)
    }
}

@Composable
private fun ProgrammeRow(
    p: ProgrammeHit,
    now: Long,
    mark: RecordingMark?,
    modifier: Modifier,
    onLongClick: () -> Unit,
    onClick: () -> Unit
) {
    TvCard(
        onClick = onClick,
        onLongClick = onLongClick,
        color = Palette.surfaceLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ChannelLogo(p.logoUrl, p.channelName, 56.dp, 34.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                OneLine(programmeTitle(p.title), MaterialTheme.typography.titleSmall)
                OneLine(
                    listOfNotNull(p.channelName, p.subtitle).joinToString(" · "),
                    MaterialTheme.typography.bodyMedium,
                    color = Palette.textMuted
                )
            }
            // MyPlexPlayer's own: set to record with Plex's DVR.
            mark?.let { RecordingDot(it, Modifier.padding(end = 12.dp)) }
            if (isLive(p.startMs, p.stopMs, now)) OnNowLabel() else Muted(formatDayTime(p.startMs, now))
        }
    }
}

private val SECTION_GAP = 18.dp

/** Names a result for [SearchViewModel.opened]: its kind (a channel, a series or a film) and its id. */
private fun resultKey(kind: String, id: Long) = "$kind$id"

/** A programme's key, in the list and for [SearchViewModel.opened]. */
private fun programmeKey(p: ProgrammeHit) = "p${p.streamId}:${p.startMs}"

/** The key of the result of [kind] at [index] (see [resultKey], [programmeKey]), or null if there is none. */
private fun SearchResults.keyAt(kind: SearchKind, index: Int): String? = when (kind) {
    SearchKind.CHANNELS -> channels.getOrNull(index)?.let { resultKey("c", it.streamId) }
    SearchKind.SERIES -> series.getOrNull(index)?.let { resultKey(CAT_SERIES, it.id) }
    SearchKind.MOVIES -> movies.getOrNull(index)?.let { resultKey(CAT_MOVIE, it.id) }
    SearchKind.PROGRAMMES -> programmes.getOrNull(index)?.let(::programmeKey)
}

/** Shows the next results of a kind (MyTVPlayer 1.65.0, the owner, 2026-12-23), after the last one shown. */
@Composable
internal fun MoreResults(modifier: Modifier = Modifier, onClick: () -> Unit) =
    PillButton(stringResource(R.string.search_more), onClick, modifier.padding(top = 20.dp))
