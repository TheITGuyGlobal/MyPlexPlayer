package com.biskyt.myplexplayer.ui.vod

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.core.plex.DiscoverTitle
import com.biskyt.myplexplayer.core.tmdb.TmdbEpisode
import com.biskyt.myplexplayer.core.tmdb.TmdbTitle
import com.biskyt.myplexplayer.core.vod.CastMember
import com.biskyt.myplexplayer.core.vod.EpisodeInfo
import com.biskyt.myplexplayer.core.vod.SeriesDetails
import com.biskyt.myplexplayer.core.vod.VodDetails
import com.biskyt.myplexplayer.data.SeriesUnwatched
import com.biskyt.myplexplayer.data.VodRepository
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.SeriesEntity
import com.biskyt.myplexplayer.data.db.WatchProgressEntity
import com.biskyt.myplexplayer.data.offlineOk
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.Backdrop
import com.biskyt.myplexplayer.ui.common.BoardActionsPanel
import com.biskyt.myplexplayer.ui.common.CastPanel
import com.biskyt.myplexplayer.ui.common.ConfirmPanel
import com.biskyt.myplexplayer.ui.common.ErrorRetry
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.LocalTopBarInset
import com.biskyt.myplexplayer.ui.common.Muted
import com.biskyt.myplexplayer.ui.common.OptionPlace
import com.biskyt.myplexplayer.ui.common.PillButton
import com.biskyt.myplexplayer.ui.common.Poster
import com.biskyt.myplexplayer.ui.common.ProgressLine
import com.biskyt.myplexplayer.ui.common.Tab
import com.biskyt.myplexplayer.ui.common.Thumbnail
import com.biskyt.myplexplayer.ui.common.TvCard
import com.biskyt.myplexplayer.ui.common.favouriteAction
import com.biskyt.myplexplayer.ui.common.focusGlow
import com.biskyt.myplexplayer.ui.common.formatDate
import com.biskyt.myplexplayer.ui.common.formatDuration
import com.biskyt.myplexplayer.ui.common.onOptionsKey
import com.biskyt.myplexplayer.ui.common.onOptionsKeyAfter
import com.biskyt.myplexplayer.ui.common.ratingText
import com.biskyt.myplexplayer.ui.common.rememberFirstFocus
import com.biskyt.myplexplayer.ui.common.rememberTrailerOpener
import com.biskyt.myplexplayer.ui.common.restoreFocusIf
import com.biskyt.myplexplayer.ui.common.shortEpisodeLabel
import com.biskyt.myplexplayer.ui.common.timeLeft
import com.biskyt.myplexplayer.ui.phone.PhoneArt
import com.biskyt.myplexplayer.ui.phone.PhoneSeriesPage
import com.biskyt.myplexplayer.ui.player.DescribedEpisode
import com.biskyt.myplexplayer.ui.player.EpisodeDescriptionPanel
import com.biskyt.myplexplayer.ui.player.describe
import com.biskyt.myplexplayer.ui.player.episodeName
import com.biskyt.myplexplayer.ui.theme.BOLD
import com.biskyt.myplexplayer.ui.theme.BoardStyle
import com.biskyt.myplexplayer.ui.theme.EXTRA_BOLD
import com.biskyt.myplexplayer.ui.theme.LocalAccent
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.MEDIUM
import com.biskyt.myplexplayer.ui.theme.Palette
import com.biskyt.myplexplayer.ui.theme.bd
import com.biskyt.myplexplayer.ui.theme.boardLineBox
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SeriesDetailsViewModel(
    private val c: AppContainer,
    private val playlistId: Long,
    private val seriesId: Long,
    season: Int?
) : ViewModel() {
    var series by mutableStateOf<SeriesEntity?>(null)
        private set
    var details by mutableStateOf<SeriesDetails?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** What Plex's Discover service knows of the show: null until it is read, or when it cannot be read. */
    var discover by mutableStateOf<DiscoverTitle?>(null)
        private set

    /** What TMDB knows of the show: null without a TMDB key, until it is read, or when TMDB has nothing. */
    var tmdb by mutableStateOf<TmdbTitle?>(null)
        private set

    /** The show's trailers for Other trailers: the server's (with its details), then TMDB's (with a key). */
    val trailers by derivedStateOf { TitleTrailers(details?.info?.trailers.orEmpty(), tmdb?.trailers.orEmpty()) }

    /** Whether the server's details and TMDB (with a key) have both answered or failed: no more art will come. */
    private var settled by mutableStateOf(false)

    /** The art a phone's page can show at its top: the server's, then TMDB's. */
    val art by derivedStateOf { PhoneArt(listOfNotNull(details?.info?.backdropUrl, tmdb?.backdropUrl), settled) }

    /** The show as a whole (its status, counts and next episode), from Discover, then TMDB. */
    val status by derivedStateOf { seriesStatusOf(discover, tmdb) }

    /** TMDB's episodes of each season read so far, by season number, then by episode number. */
    private val tmdbSeasons = mutableMapOf<Int, Map<Int, TmdbEpisode>>()

    /** Seasons asked of TMDB, or being asked: each once, unless it gave nothing (then again when shown again). */
    private val tmdbAsked = mutableSetOf<Int>()

    /** The series was deleted (or its last episode was), here or on a page opened from this one: the page closes. */
    var gone by mutableStateOf(false)
        private set

    /** The season asked for or picked (until then, the one with the episode to carry on with). */
    var season by mutableStateOf(season)

    /** What is open over the page: an episode's options (its More… button, holding OK, or Menu), or a panel from them. */
    var open by mutableStateOf<SeriesPanel?>(null)

    /** The episode options open now, or that the panel open now came from: Back from the panel goes back to them. */
    private var options: SeriesPanel.Options? = null

    /** The place of the option used last in the episode's options: back from the panel it opened, it has the focus again. */
    val optionsUsed = mutableStateOf<OptionPlace?>(null)

    /** Back on a panel: the options it came from (the owner, 2026-11-26); on the options, none. */
    fun back() {
        open = if (open is SeriesPanel.Options) null else options
    }

    /** Who has the remote in Cast and crew: back from their page, the panel opens on them again. */
    var castFocus = 0

    /** Cast and crew, on its first person. */
    fun showCast() {
        castFocus = 0
        open = SeriesPanel.Cast
    }

    /** An episode to give the remote to as the page opens (one asked for from the TV guide), until it has. */
    var focusEpisodePending = true

    /** Progress per episode id. */
    val progress = c.vod.observeSeriesProgress(playlistId, seriesId).map { list -> list.associateBy { it.itemId } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** The episodes not watched, as the server has them: null until its answer is read. */
    val unwatched = c.vod.observeUnwatched(playlistId, seriesId).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val favourite = c.vod.observeFavourite(playlistId, CAT_SERIES, seriesId).stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        load()
        // A key added from More…: TMDB's data come without the page being opened again. Before the page has settled,
        // its own look-up uses the new key.
        onTmdbKeyAdded(c) {
            // The episodes' descriptions read without a key are read again, with TMDB's words where the server has none.
            details?.episodes?.filter { it.id in described }?.forEach { loadDescribed(it, again = true) }
            if (settled) details?.info?.let { loadExtras(it) }
        }
        viewModelScope.launch {
            c.vod.awaitDeleted(playlistId, seriesId)
            gone = true
        }
    }

    fun load() = viewModelScope.launch {
        // With no details yet (Try again after a failed read), more art can still come. A read again after a delete
        // keeps the page's details, so its header does not change size.
        if (details == null) settled = false
        try {
            error = null
            series = c.vod.series(playlistId, seriesId)
            try {
                // The seasons already read from TMDB fill the server's new details too.
                details = c.vod.seriesDetails(c.source(playlistId), seriesId).filledFrom(tmdbSeasons)
            } catch (e: java.io.IOException) {
                error = e.message ?: appString(R.string.vod_episodes_failed)
            }
            details?.info?.let { loadExtras(it) }
        } finally {
            settled = true
        }
    }

    /**
     * What Discover and TMDB (with a key) add to the show's page, each read once when the page opens, while the page
     * shows the server's details. A part that cannot be read is left out. Discover's read goes on after this returns.
     */
    private suspend fun loadExtras(info: VodDetails) {
        if (discover == null) info.discoverId?.let { id -> viewModelScope.launch { discover = offlineOk { c.plex.discoverTitle(id) } } }
        val id = info.tmdbId
        if (tmdb == null && id != null) tmdb = c.tmdb.title(series = true, id)
    }

    /**
     * Reads TMDB's episodes of [season] (once), when the server gives the show's TMDB id and an episode of that season
     * has no description or no picture. Without a TMDB key, TMDB is not asked. The episodes it gives fill [details]
     * once, as they come (see [filledFrom]): the server's own words and pictures win.
     */
    fun loadTmdbSeason(season: Int) {
        val d = details ?: return
        val id = d.info.tmdbId ?: return
        // Without a key, the season is not noted as asked: a key added later asks for it.
        if (tmdbOn.value != true || d.episodes.none { it.season == season && it.missesWords() } || !tmdbAsked.add(season)) return
        viewModelScope.launch {
            val episodes = c.tmdb.season(id, season).orEmpty()
            // Nothing (a failure gives nothing too, as does a season that TMDB does not have): not asked again while the
            // page is open, so that each mark as watched does not ask again.
            if (episodes.isEmpty()) return@launch
            val byNumber = episodes.associateBy { it.number }
            tmdbSeasons[season] = byNumber
            details = details?.filledFrom(mapOf(season to byNumber))
        }
    }

    /** Marks [e] watched or unwatched on the server, and its row follows (out of reach, nothing changes). */
    fun setWatched(e: EpisodeInfo, watched: Boolean) {
        // The list stays on this season (it otherwise follows the episode to carry on with, which this may move on).
        if (season == null) season = e.season
        viewModelScope.launch { c.vod.setWatched(playlistId, e.id, seriesId, watched) }
    }

    /** Opens the options of [season] (holding OK or Menu on its button, or a long press on its chip). */
    fun openSeasonOptions(season: Int) {
        optionsUsed.value = null
        open = SeriesPanel.SeasonOptions(season)
    }

    /** Marks [season] (its [key] on the server) watched or unwatched there: all its episodes. The list then shows it. */
    fun setSeasonWatched(season: Int, key: Long, watched: Boolean) {
        this.season = season
        val episodes = details?.episodes.orEmpty().filter { it.season == season }.map { it.id }
        // In the app's scope: Back straight after the choice must not stop it part of the way through.
        c.appScope.launch { c.vod.setWatched(playlistId, key, seriesId, watched, episodes) }
    }

    /** Whether the remote is in the episode list: changes made there (marking one watched) leave it there. */
    var listFocused by mutableStateOf(false)

    /** The episode played from the list: back from the player, it has the remote again. */
    var playedFromList: Long? = null

    fun toggleFavourite() = viewModelScope.launch { c.vod.setFavourite(playlistId, CAT_SERIES, seriesId, !favourite.value) }

    /** Whether the server lets episodes be deleted (asked once, then known for the source). */
    suspend fun canDelete() = c.vod.canDelete(playlistId)

    /** The series' "Delete watched episodes", read when an episode's options first open. */
    var autoDelete: AutoDeleteChoice? = null
        private set

    /** Opens [e]'s options afresh, on their first option. */
    fun openOptions(e: EpisodeInfo) {
        optionsUsed.value = null
        options = SeriesPanel.Options(e)
        open = options
        if (autoDelete == null) autoDelete = AutoDeleteChoice(viewModelScope, c.vod, playlistId, seriesId)
        loadDescribed(e)
    }

    /** Each episode as its description tells of it, by its id, once read (see [loadDescribed]). */
    private val described = mutableStateMapOf<Long, DescribedEpisode>()

    /** The episodes whose read runs now: a quick second opening starts no second read. */
    private val reading = mutableSetOf<Long>()

    /**
     * [e] as its description tells of it, as the player has it: [e] as the page has it now, with its scores and people
     * once read, and TMDB's words where [e] has none.
     */
    fun described(e: EpisodeInfo): DescribedEpisode {
        val read = described[e.id] ?: return DescribedEpisode(series?.title, e)
        return read.copy(show = series?.title, episode = e.copy(plot = e.plot ?: read.episode.plot))
    }

    /**
     * Reads what [e]'s description and its own Cast and crew show as its options open: the same read as the player's
     * (see [describe]). A read the server did not answer is not kept, so the next opening tries again. [again] reads
     * one already kept (a TMDB key was added); it shows the old one until the new one comes.
     */
    private fun loadDescribed(e: EpisodeInfo, again: Boolean = false) {
        if ((!again && e.id in described) || !reading.add(e.id)) return
        viewModelScope.launch {
            try {
                val server = c.vod.episodeFacts(playlistId, e.id) ?: return@launch
                described[e.id] = c.tmdb.describe(series?.title, e, server, details?.info?.tmdbId)
            } finally {
                reading.remove(e.id)
            }
        }
    }

    /**
     * Deletes [e] on the server; the list follows (refused or out of reach, a notice says so). The series' last episode
     * takes the series with it, and the page closes.
     */
    fun delete(e: EpisodeInfo) {
        if (season == null) season = e.season
        viewModelScope.launch {
            when (c.vod.deleteEpisode(playlistId, seriesId, e.id)) {
                VodRepository.EpisodeDeleted.EPISODE -> load()
                // With its last episode, the series went too: the page closes (see [gone]).
                VodRepository.EpisodeDeleted.SERIES, VodRepository.EpisodeDeleted.NOTHING -> Unit
            }
        }
    }

    /** The player for the show's trailer [id]. */
    fun trailer(id: Long) = Screen.VodPlayer(playlistId, seriesId, seriesId, trailer = id)

    /** Whether the user has a TMDB key (null until the settings are read): More like this opens only then. */
    val tmdbOn = c.tmdbOn

    /** More like this for the show called [title], by its TMDB id. */
    fun similar(title: String, tmdbId: Int) = Screen.MoreLike(playlistId, tmdbId, series = true, title, Tab.SERIES)

    /** Deletes the series on the server, every episode with it; the page closes (refused or out of reach, a notice says so). */
    fun deleteSeries() = viewModelScope.launch { c.vod.deleteSeries(playlistId, seriesId) }
}

/** The panels over the series page. */
sealed interface SeriesPanel {
    /** An episode's options: this episode's, then the show's. */
    data class Options(val e: EpisodeInfo) : SeriesPanel

    /** A season's options: mark all its episodes watched or unwatched. */
    data class SeasonOptions(val season: Int) : SeriesPanel
    data object Cast : SeriesPanel
    data object About : SeriesPanel
    data object Trailers : SeriesPanel
    data class Describe(val e: EpisodeInfo) : SeriesPanel

    /** An episode's own cast and crew. */
    data class EpisodeCast(val e: EpisodeInfo) : SeriesPanel
}

/**
 * These details with the episodes of [seasons] (TMDB's, by season number, then by episode number) filled in (see
 * [filledFrom]); the episodes of other seasons as they are.
 */
private fun SeriesDetails.filledFrom(seasons: Map<Int, Map<Int, TmdbEpisode>>): SeriesDetails =
    if (seasons.isEmpty()) this else copy(episodes = episodes.map { e -> e.filledFrom(seasons[e.season]?.get(e.number)) })

/** Whether the server gave [this] episode no description or no picture. */
private fun EpisodeInfo.missesWords() = plot.isNullOrBlank() || imageUrl == null

/**
 * [this] episode with [t]'s (TMDB's) description and picture where the server gave none. Not its name or date: the
 * server's stay.
 */
@VisibleForTesting
internal fun EpisodeInfo.filledFrom(t: TmdbEpisode?): EpisodeInfo = if (t == null) {
    this
} else {
    copy(plot = plot?.takeIf { it.isNotBlank() } ?: t.overview, imageUrl = imageUrl ?: t.stillUrl)
}

/**
 * Where to carry on: the last episode watched if it isn't finished, otherwise the one after it; the first episode
 * when nothing has been watched yet.
 */
fun continueEpisode(episodes: List<EpisodeInfo>, progress: Map<Long, WatchProgressEntity>): EpisodeInfo? {
    val last = progress.values.maxByOrNull { it.updatedAt } ?: return episodes.firstOrNull()
    val index = episodes.indexOfFirst { it.id == last.itemId }
    if (index < 0) return episodes.firstOrNull()
    return if (last.finished) episodes.getOrNull(index + 1) ?: episodes[index] else episodes[index]
}

@Composable
fun SeriesDetailsScreen(screen: Screen.SeriesDetails) {
    val vm = appViewModel { SeriesDetailsViewModel(it, screen.playlistId, screen.seriesId, screen.season) }
    val nav = LocalNavigator.current
    if (vm.gone) LaunchedEffect(Unit) { nav.pop() }
    val show = vm.series ?: return
    val d = vm.details
    val progress by vm.progress.collectAsState()
    val play = { e: EpisodeInfo, fromStart: Boolean ->
        nav.push(Screen.VodPlayer(screen.playlistId, e.id, screen.seriesId, fromStart = fromStart))
    }
    val next = remember(d, progress) { d?.let { continueEpisode(it.episodes, progress) } }
    // Opened for one episode (from the TV guide): it has the remote rather than Continue.
    val asked = remember(d) { d?.episodes?.firstOrNull { it.season == screen.season && it.number == screen.episode } }
    // The season shown: the one picked; else the one to carry on with (a season the server doesn't have, as the guide
    // may number them differently, shows the usual one).
    val season = remember(d, vm.season, asked, next) {
        d?.let {
            vm.season?.takeIf { s -> it.episodes.any { e -> e.season == s } } ?: (asked ?: next)?.season
                ?: it.seasons.firstOrNull()?.number
        }
    }
    // TMDB's episodes of the season shown, for those the server says nothing about.
    val tmdbOn by vm.tmdbOn.collectAsState()
    LaunchedEffect(vm.details, season, tmdbOn) { season?.let(vm::loadTmdbSeason) }

    if (LocalFormFactor.current.isTv) {
        TvSeriesPage(vm, show, d, season, next, asked, progress) { play(it, false) }
    } else {
        // A phone or an unfolded foldable (the owner, 2026-11-25): its own layout. The panels below stay.
        PhoneSeriesPage(vm, show, d, season, next, asked, progress) { play(it, false) }
    }
    SeriesPanels(vm, show.title, progress, play) { i, person, acting ->
        vm.castFocus = i
        personScreen(screen.playlistId, person, show.title, Tab.SERIES, acting)?.let(nav::push)
    }
}

/**
 * The series page on a TV: the left column ([SeriesColumn]) with Continue ([next]), and [season]'s episodes beside it.
 * [asked] is the episode asked for (from the TV guide), which has the remote as the page opens.
 */
@Composable
@Suppress("LongParameterList") // the page's state, passed down rather than read again
private fun TvSeriesPage(
    vm: SeriesDetailsViewModel,
    show: SeriesEntity,
    d: SeriesDetails?,
    season: Int?,
    next: EpisodeInfo?,
    asked: EpisodeInfo?,
    progress: Map<Long, WatchProgressEntity>,
    play: (EpisodeInfo) -> Unit
) {
    // Right from the left column goes into the episode list (at its first unplayed episode), not up to the top bar
    // when the list is too short to be beside the buttons. Only while the list is shown.
    val episodes = remember { FocusRequester() }
    val toEpisodes = if (vm.error == null && d?.episodes?.isNotEmpty() == true) Modifier.focusProperties { right = episodes } else Modifier
    // The remote's Menu button opens the options of the episode it is on (its row's own handler), or else, from
    // anywhere else on the page, of the one asked for or to carry on with.
    Box(Modifier.fillMaxSize().onOptionsKeyAfter { (asked ?: next)?.let(vm::openOptions) }) {
        Backdrop(d?.info?.backdropUrl)
        Row(
            Modifier.padding(start = 48.bd, end = 40.bd, top = LocalTopBarInset.current, bottom = 16.bd),
            horizontalArrangement = Arrangement.spacedBy(30.bd)
        ) {
            SeriesColumn(show, d, vm.status, season, vm.unwatched.collectAsState().value, moreModifier = toEpisodes) {
                if (next != null) {
                    val focus = if (asked == null || !vm.focusEpisodePending) playFocus(vm, next.id) else Modifier
                    ContinueButton(next, progress, play, { vm.openOptions(next) }, focus.then(toEpisodes))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.bd)) {
                when {
                    vm.error != null -> ErrorRetry(vm.error.orEmpty()) { vm.load() }
                    d == null -> Muted(stringResource(R.string.vod_loading_episodes))
                    d.episodes.isEmpty() -> NoEpisodes(vm)
                    else -> Episodes(vm, d, season, progress, asked, episodes, play)
                }
            }
        }
    }
}

/** What is open over the series page ([SeriesDetailsViewModel.open]): its own composable, so the page does not recompose with it. */
@Composable
private fun SeriesPanels(
    vm: SeriesDetailsViewModel,
    title: String,
    progress: Map<Long, WatchProgressEntity>,
    play: (EpisodeInfo, Boolean) -> Unit,
    /** Opens the page of the person at [Int] in a cast list ([Boolean]: their role is their part). */
    openPerson: (Int, CastMember, Boolean) -> Unit
) {
    val d = vm.details
    val back = vm::back
    // Out here, so that the trailer's panel (where nothing can open it) stays while the options change.
    val playTrailer = rememberTrailerOpener()
    when (val p = vm.open) {
        null -> Unit
        is SeriesPanel.Options -> {
            val trailer = trailerAction(d?.info?.trailer, vm::trailer, vm.trailers.tmdbTrailer, playTrailer, film = false)
            EpisodeOptions(vm, title, d, p.e, progress[p.e.id], play, trailer)
        }
        is SeriesPanel.SeasonOptions -> SeasonOptions(vm, title, d, p.season, progress)
        SeriesPanel.Cast -> {
            val crew = remember(d) { castAndCrew(d?.info) }
            val acting = d?.info?.cast.orEmpty().size
            CastPanel(title, crew, stringResource(R.string.vod_cast_crew), vm.castFocus, { openPerson(it, crew[it], it < acting) }, back)
        }
        // Back on each panel from the options goes back to them, on the option that opened it.
        SeriesPanel.About -> AboutPanel(d?.info, back)
        SeriesPanel.Trailers -> OtherTrailersPanel(title, vm.trailers, vm::trailer, back) { vm.open = null }
        is SeriesPanel.Describe -> EpisodeDescriptionPanel(vm.described(p.e), back)
        is SeriesPanel.EpisodeCast -> EpisodeCastPanel(vm.described(p.e), vm.castFocus, openPerson, back)
    }
}

/** A series with no episodes: says so, and offers to delete it where the server allows it (asked first). */
@Composable
private fun NoEpisodes(vm: SeriesDetailsViewModel) {
    val canDelete by produceState(false) { value = vm.canDelete() }
    if (!canDelete) {
        Muted(stringResource(R.string.vod_no_episodes))
        return
    }
    var asking by remember { mutableStateOf(false) }
    Muted(stringResource(R.string.vod_no_episodes_delete), maxLines = 3)
    PillButton(stringResource(R.string.vod_delete_series_button), { asking = true }, rememberFirstFocus())
    if (asking) DeleteSeriesQuestion(vm) { asking = false }
}

/** Asks whether to delete the series with no episodes, as every delete asks first; yes deletes it. */
@Composable
internal fun DeleteSeriesQuestion(vm: SeriesDetailsViewModel, onDismiss: () -> Unit) {
    val title = vm.series?.title.orEmpty()
    ConfirmPanel(title, remember(title) { deleteSeriesAction(title, 0) { vm.deleteSeries() } }, onDismiss)
}

/**
 * The series page's left column (board "PlexSeries"), 300 wide: the season's poster (else the show's), the title, the
 * facts ([season]'s name, its year, the number of seasons, genres, then the age rating and the scores), the show's
 * [status] and next episode, the plot (4 lines at most), and [buttons] (Continue).
 */
@Composable
private fun SeriesColumn(
    show: SeriesEntity,
    d: SeriesDetails?,
    status: SeriesStatusInfo?,
    season: Int?,
    /** The episodes not watched, as the server has them, for the count over the poster. */
    unwatched: SeriesUnwatched?,
    /** For Read more under the plot: where Right goes from it. */
    moreModifier: Modifier = Modifier,
    buttons: @Composable () -> Unit
) {
    val info = d?.info
    val current = d?.seasons?.firstOrNull { it.number == season }
    // It scrolls when it is taller than the screen (large text): the button with focus is then brought into view.
    Column(Modifier.width(300.bd).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.bd)) {
        Box {
            Poster(current?.posterUrl ?: show.coverUrl ?: info?.posterUrl, show.title, 120.bd, radius = 10.bd)
            UnwatchedBadge(showUnwatched(show, unwatched))
        }
        Text(
            show.title,
            style = SeriesTitle.current,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.boardLineBox(26, 1.15f)
        )
        val facts = seriesFacts(show, d)
        val rating = info?.contentRating
        val scores = info?.scores.orEmpty()
        if (facts.isNotEmpty() || rating != null || scores.isNotEmpty()) {
            WrapRow(8.bd) {
                if (facts.isNotEmpty()) Text(facts, style = SeriesFacts.current, color = Palette.textMuted, maxLines = 2)
                rating?.let { BoardAgeBadge(it, small = true) }
                scores.forEach { BoardScore(it) }
            }
        }
        // The whole show: whether it goes on, its seasons and episodes, and when the next episode is shown.
        ShowCounts(status, d)
        nextEpisodeLine(status)?.let { Text(it, style = SeriesFacts.current, color = Palette.textMuted, maxLines = 2) }
        // 4 lines at most, so the buttons stay in reach; Read more shows the rest.
        info?.plot?.let { PlotWithMore(show.title, it, SeriesPlot.current, maxLines = 4, moreModifier) }
        Box(Modifier.padding(top = 4.bd, bottom = 3.bd)) { buttons() }
    }
}

/**
 * A series' facts, for a TV's page and a phone's: "2019 · Drama · ★ 7.9", all of the whole show. Its seasons and
 * episodes are labels under them ([ShowCounts]), and the season's year is with the season's own labels
 * ([SeasonCounts]).
 */
@Composable
internal fun seriesFacts(show: SeriesEntity, d: SeriesDetails?): String {
    val info = d?.info
    return listOfNotNull(
        (show.year ?: info?.year)?.toString(),
        genresOf(info?.genres.orEmpty()),
        ratingText(info?.rating)
    ).joinToString(" · ")
}

/**
 * How many of [show]'s episodes are not watched, for its poster: the server's count as the page reads it ([now]), and
 * until then the one saved with the show (the count on its poster in the grid).
 */
internal fun showUnwatched(show: SeriesEntity, now: SeriesUnwatched?): Int = now?.show ?: show.unwatched ?: 0

/** A season's name: the server's, else the app's ("Series 2"). */
@Composable
internal fun seasonName(number: Int, name: String?) = name ?: stringResource(R.string.vod_season, number)

/** "Continue S2 E4 · 21 min left", "Continue S2 E5" (the next one), or "Play S1 E1" when nothing is watched yet. */
@Composable
internal fun continueText(e: EpisodeInfo, progress: Map<Long, WatchProgressEntity>): String {
    val label = shortEpisodeLabel(e.season, e.number)
    val started = progress[e.id].partWatched()
    val any = remember(progress) { progress.values.any { it.started || it.finished } }
    return when {
        started != null -> stringResource(R.string.vod_continue_left, label, timeLeft(started))
        any -> stringResource(R.string.vod_continue_episode, label)
        else -> stringResource(R.string.vod_play_episode, label)
    }
}

/** Continue (see [continueText]): it plays [e]. */
@Composable
@Suppress("LongParameterList") // the page's state, passed down rather than read again
private fun ContinueButton(
    e: EpisodeInfo,
    progress: Map<Long, WatchProgressEntity>,
    play: (EpisodeInfo) -> Unit,
    options: () -> Unit,
    modifier: Modifier
) {
    // Holding OK opens the options of the episode it plays, as on the film page's buttons.
    DetailButton(continueText(e, progress), { play(e) }, modifier, strong = true, horizontal = 18.bd, onLongClick = options)
}

/** Focus for Continue as the page opens and whenever where to carry on changes, unless the remote is in the episode list. */
@Composable
private fun playFocus(vm: SeriesDetailsViewModel, key: Any): Modifier {
    val r = remember { FocusRequester() }
    LaunchedEffect(key) { if (!vm.listFocused && vm.playedFromList == null) runCatching { r.requestFocus() } }
    return Modifier.focusRequester(r)
}

@Composable
@Suppress("LongParameterList") // the page's state, passed down rather than read again
private fun Episodes(
    vm: SeriesDetailsViewModel,
    d: SeriesDetails,
    season: Int?,
    progress: Map<Long, WatchProgressEntity>,
    target: EpisodeInfo?,
    /** Focus coming into the list goes to its first unplayed episode, or its first when all are watched. */
    entry: FocusRequester,
    play: (EpisodeInfo) -> Unit
) {
    val unwatched by vm.unwatched.collectAsState()
    if (d.seasons.isNotEmpty()) {
        // In by the glow's room, as the episode list is, so the numbers line up with the pills' text.
        LazyRow(Modifier.padding(start = GLOW_EDGE), horizontalArrangement = Arrangement.spacedBy(8.bd)) {
            items(d.seasons, key = { it.number }) { s ->
                SeasonPill(
                    seasonName(s.number, s.name),
                    s.number == season,
                    onLongClick = s.key?.let { { vm.openSeasonOptions(s.number) } },
                    unwatched = unwatched?.seasons?.get(s.number) ?: 0
                ) { vm.season = s.number }
            }
        }
    }
    // The season's own line, with the episode list that it counts: the left column says only the whole show.
    SeasonCounts(vm.tmdb, d, season, Modifier.padding(start = GLOW_EDGE + 2.bd))
    val shown = remember(d, season) { d.episodes.filter { season == null || it.season == season } }
    val list = rememberLazyListState()
    // Scrolled into view first, so the row exists to take focus.
    LaunchedEffect(target, shown) {
        val i = shown.indexOf(target)
        if (vm.focusEpisodePending && i >= 0) list.scrollToItem(i)
    }
    // Gone (the player opened over the page), the list has no focus: back, the page decides it again.
    DisposableEffect(Unit) { onDispose { vm.listFocused = false } }
    val firstUnplayed = remember(shown, progress) { shown.firstOrNull { progress[it.id]?.finished != true } ?: shown.firstOrNull() }
    val firstUnplayedRow = remember { FocusRequester() }
    LazyColumn(
        state = list,
        modifier = Modifier.onFocusChanged { vm.listFocused = it.hasFocus }
            .focusRequester(entry)
            // Its row if it is laid out (a long list may have it out of view): otherwise the usual first row in view.
            // Only coming in with Right (from the buttons): a row asked for by name (from the TV guide) keeps focus.
            .focusProperties {
                onEnter = {
                    if (requestedFocusDirection ==
                        FocusDirection.Right
                    ) {
                        runCatching { firstUnplayedRow.requestFocus(requestedFocusDirection) }
                    }
                }
            }
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(8.bd),
        // Room for the open row's glow, just outside it.
        contentPadding = PaddingValues(start = GLOW_EDGE, end = GLOW_EDGE, top = GLOW_EDGE, bottom = 24.bd)
    ) {
        items(shown, key = { it.id }) { e ->
            val back = vm.playedFromList == e.id
            val focus = Modifier.restoreFocusIf(back || vm.focusEpisodePending && e == target) {
                vm.focusEpisodePending = false
                if (back) vm.playedFromList = null
            }.then(if (e == firstUnplayed) Modifier.focusRequester(firstUnplayedRow) else Modifier)
            EpisodeRow(e, progress[e.id], focus, options = { vm.openOptions(e) }) {
                vm.playedFromList = e.id
                // The list stays on this season when the one to carry on with moves to the next.
                if (vm.season == null) vm.season = e.season
                play(e)
            }
        }
    }
}

/**
 * A season's options (holding OK or Menu on its button): Mark season as watched, unless every episode is watched,
 * and Mark season as unwatched, if one has started.
 */
@Composable
private fun SeasonOptions(
    vm: SeriesDetailsViewModel,
    title: String,
    d: SeriesDetails?,
    season: Int,
    progress: Map<Long, WatchProgressEntity>
) {
    val close = { vm.open = null }
    val info = d?.seasons?.firstOrNull { it.number == season }
    val key = info?.key ?: return
    val saved = d?.episodes.orEmpty().filter { it.season == season }.map { progress[it.id] }
    val set = { watched: Boolean ->
        close()
        vm.setSeasonWatched(season, key, watched)
    }
    val actions = buildList {
        if (saved.any { it?.finished != true }) add(ItemAction.Run(appString(R.string.vod_season_mark_watched)) { set(true) })
        if (saved.any { it?.started == true }) add(ItemAction.Run(appString(R.string.vod_season_mark_unwatched)) { set(false) })
    }
    val name = seasonName(season, info.name)
    BoardActionsPanel(name, title, actions, close, used = vm.optionsUsed)
}

/** An episode's options (board "PlexSeriesMore"): this episode's, then the show's (shared with the film page's More…). */
@Composable
@Suppress("LongParameterList") // the page's state, passed down rather than read again
private fun EpisodeOptions(
    vm: SeriesDetailsViewModel,
    title: String,
    d: SeriesDetails?,
    e: EpisodeInfo,
    saved: WatchProgressEntity?,
    play: (EpisodeInfo, Boolean) -> Unit,
    trailer: ItemAction?
) {
    val favourite by vm.favourite.collectAsState()
    val tmdbOn by vm.tmdbOn.collectAsState()
    // Null until the server answers: Delete is greyed out until then, so that the options do not move.
    val canDelete by produceState<Boolean?>(null) { value = vm.canDelete() }
    val close = { vm.open = null }
    val set = { watched: Boolean ->
        close()
        vm.setWatched(e, watched)
    }
    val resumable = saved?.takeUnless { it.finished || it.positionMs <= 0 }
    val start = { fromStart: Boolean ->
        close()
        play(e, fromStart)
    }
    // One partly watched can be counted as watched, or started again (its progress forgotten).
    val episode = listOfNotNull(
        resumable?.let { ItemAction.Run(appString(R.string.vod_resume_from, formatDuration(it.positionMs))) { start(false) } },
        resumable?.let { ItemAction.Run(appString(R.string.common_from_start)) { start(true) } },
    ) + episodeOwnActions(
        vm.described(e),
        finished = saved?.finished == true,
        started = saved?.started == true,
        describe = { vm.open = SeriesPanel.Describe(e) },
        showCast = {
            vm.castFocus = 0
            vm.open = SeriesPanel.EpisodeCast(e)
        },
        setWatched = set,
        delete = if (canDelete == true) ({ vm.delete(e) }) else null,
    )
    val showActions = titleActions(
        d?.info,
        tmdbOn,
        LocalContext.current.container.askForTmdbKey,
        trailer,
        otherTrailers = { vm.open = SeriesPanel.Trailers }.takeIf { vm.trailers.more },
        similar = { id -> vm.similar(title, id) },
        showCast = vm::showCast,
        showAbout = { vm.open = SeriesPanel.About }
    ) +
        listOfNotNull(
            favouriteAction(favourite) { vm.toggleFavourite() },
            vm.autoDelete?.action(),
            if (canDelete == true) {
                deleteSeriesAction(title, d?.episodes?.size) { vm.deleteSeries() }
            } else {
                greyedDelete(series = true)
            }
        )
    val name = episodeLabel(e)
    BoardActionsPanel("$title · $name", null, episodeAndShowActions(episode, showActions), close, smallTitle = true, used = vm.optionsUsed)
}

/**
 * An episode (board "PlexSeries"). Without focus: one line, its number, its name, a tick when watched, its length (and
 * what is left, with a short bar, when part-watched). With focus it opens out: its picture if it has one, two lines of
 * its name, its length, what is left and when it was first shown, two lines of its plot, its picture and sound labels,
 * a bar, and a More… button on the right (Right moves to it) that opens its options, as holding OK does.
 */
@Composable
private fun EpisodeRow(e: EpisodeInfo, progress: WatchProgressEntity?, modifier: Modifier, options: () -> Unit, onClick: () -> Unit) {
    // Worked out once, not at each focus change (again when the language changes: it may be the app's "Episode 2").
    val name = remember(e, LocalConfiguration.current) { episodeName(e) }
    var open by remember { mutableStateOf(false) }
    val bring = remember { BringIntoViewRequester() }
    // Open, it is taller than when the list scrolled to it: all of it is brought into view, once it has its size.
    LaunchedEffect(open) {
        if (open) {
            withFrameNanos { }
            bring.bringIntoView()
        }
    }
    val shape = if (open) OpenShape else ClosedShape
    Row(
        Modifier.fillMaxWidth().bringIntoViewRequester(bring).onFocusChanged { open = it.hasFocus }
            .focusGlow(shape, LocalAccent.current.color, grow = false)
            .clip(shape).background(if (open) Palette.surfaceHigh else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvCard(
            onClick = onClick,
            onLongClick = options,
            color = Color.Transparent,
            focusedColor = Color.Transparent,
            ring = false,
            shape = shape,
            modifier = modifier.weight(1f)
        ) {
            if (open) OpenEpisode(e, name, progress) else ClosedEpisode(e, name, progress)
        }
        if (open) {
            DetailButton(
                stringResource(R.string.vod_more),
                options,
                Modifier.padding(end = 14.bd).onOptionsKey(options),
                horizontal = 16.bd,
                vertical = 8.bd,
                style = MoreText.current,
                background = Palette.background
            )
        }
    }
}

private val OpenShape = RoundedCornerShape(12.bd)
private val ClosedShape = RoundedCornerShape(10.bd)
private val PictureShape = RoundedCornerShape(6.bd)

/** What is left of a part-watched episode, or null. */
internal fun WatchProgressEntity?.partWatched() = this?.takeIf { it.started && !it.finished && it.durationMs > 0 }

@Composable
private fun EpisodeNumber(e: EpisodeInfo, open: Boolean) =
    Text("${e.number}", style = NumberText.current, color = if (open) Palette.text else Palette.textDim, modifier = Modifier.width(24.bd))

@Composable
private fun ClosedEpisode(e: EpisodeInfo, name: String, progress: WatchProgressEntity?) {
    Row(
        Modifier.padding(horizontal = 14.bd, vertical = 7.bd),
        horizontalArrangement = Arrangement.spacedBy(14.bd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EpisodeNumber(e, open = false)
        Column(verticalArrangement = Arrangement.spacedBy(2.bd)) {
            EpisodeTitleRow(name, progress, open = false)
            val part = progress.partWatched()
            val length = episodeLength(e, part)
            if (length.isNotEmpty()) Text(length, style = EpisodeSmall.current, color = Palette.textDim, maxLines = 1)
            if (part != null) ProgressLine(part.fraction, Modifier.padding(top = 3.bd).width(160.bd), height = 3.bd)
        }
    }
}

@Composable
private fun OpenEpisode(e: EpisodeInfo, name: String, progress: WatchProgressEntity?) {
    Row(Modifier.padding(horizontal = 14.bd, vertical = 10.bd), horizontalArrangement = Arrangement.spacedBy(14.bd)) {
        EpisodeNumber(e, open = true)
        e.imageUrl?.let { Thumbnail(it, name, 128.bd, 72.bd, PictureShape) }
        Column(verticalArrangement = Arrangement.spacedBy(3.bd)) {
            EpisodeTitleRow(name, progress, open = true)
            val part = progress.partWatched()
            val info = episodeLength(e, part, firstShown = true)
            if (info.isNotEmpty()) {
                Text(info, style = EpisodeSmall.current, color = Palette.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            e.plot?.let { Text(it, style = OpenPlot.current, color = Palette.textDim, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            if (e.badges.isNotEmpty()) LabelRow(e.badges, small = true)
            if (part != null) ProgressLine(part.fraction, Modifier.padding(top = 3.bd).width(260.bd), height = 4.bd)
        }
    }
}

/** An episode's name (1 line, or 2 when [open]: the long-title rule), then a tick when it is watched. */
@Composable
private fun EpisodeTitleRow(name: String, progress: WatchProgressEntity?, open: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.bd), verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            style = if (open) OpenTitle.current else EpisodeTitle.current,
            maxLines = if (open) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (progress?.finished == true) WatchedTick()
    }
}

/**
 * An episode's running time, and what is left of it when [part]-watched: "45 min · 21 min left". With [firstShown],
 * when it was first shown too.
 */
@Composable
internal fun episodeLength(e: EpisodeInfo, part: WatchProgressEntity?, firstShown: Boolean = false): String = listOfNotNull(
    runtimeOf(e.durationSec),
    part?.let { stringResource(R.string.common_time_left, timeLeft(it)) },
    e.airDate?.takeIf { firstShown }?.let { stringResource(R.string.vod_first_shown, formatDate(it)) }
).joinToString(" · ")

/** "✓ Watched", in the accent colour. */
@Composable
private fun WatchedTick() {
    val accent = LocalAccent.current.color
    Row(horizontalArrangement = Arrangement.spacedBy(3.bd), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(12.bd))
        Text(stringResource(R.string.vod_watched), style = WatchedText.current, color = accent, maxLines = 1)
    }
}

// The series page's text (the board's sizes; colours are given where they differ).
private val SeriesTitle = BoardStyle(26, EXTRA_BOLD, 1.15f)
private val SeriesFacts = BoardStyle(14, BOLD)
private val SeriesPlot = BoardStyle(14, MEDIUM, 1.4f)
private val NumberText = BoardStyle(20, EXTRA_BOLD)
private val EpisodeTitle = BoardStyle(15, EXTRA_BOLD)
private val OpenTitle = BoardStyle(15, EXTRA_BOLD, 1.25f)
private val EpisodeSmall = BoardStyle(13, MEDIUM)
private val OpenPlot = BoardStyle(13, MEDIUM, 1.35f)
private val WatchedText = BoardStyle(12, EXTRA_BOLD)
private val MoreText = BoardStyle(14, BOLD)

/** Room around the episode list for the open row's glow (see focusGlow). */
private val GLOW_EDGE = 12.bd

/** "S1E2 Its name": an episode as its options panel and its Cast and crew name it. */
internal fun episodeLabel(e: EpisodeInfo) = "${shortEpisodeLabel(e.season, e.number)} ${episodeName(e)}"
