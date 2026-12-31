package com.biskyt.myplexplayer.ui.vod

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.core.tmdb.TmdbTitle
import com.biskyt.myplexplayer.core.vod.CastMember
import com.biskyt.myplexplayer.core.vod.VodDetails
import com.biskyt.myplexplayer.data.airDateOf
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.MovieEntity
import com.biskyt.myplexplayer.data.db.WatchProgressEntity
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.AccentFillSurface
import com.biskyt.myplexplayer.ui.common.Backdrop
import com.biskyt.myplexplayer.ui.common.BoardActionsPanel
import com.biskyt.myplexplayer.ui.common.CastPanel
import com.biskyt.myplexplayer.ui.common.CirclePhoto
import com.biskyt.myplexplayer.ui.common.LocalTopBarInset
import com.biskyt.myplexplayer.ui.common.OptionPlace
import com.biskyt.myplexplayer.ui.common.Poster
import com.biskyt.myplexplayer.ui.common.Tab
import com.biskyt.myplexplayer.ui.common.formatDate
import com.biskyt.myplexplayer.ui.common.formatDuration
import com.biskyt.myplexplayer.ui.common.onOptionsKey
import com.biskyt.myplexplayer.ui.common.ratingText
import com.biskyt.myplexplayer.ui.common.rememberFirstFocus
import com.biskyt.myplexplayer.ui.common.rememberTrailerOpener
import com.biskyt.myplexplayer.ui.common.timeLeft
import com.biskyt.myplexplayer.ui.phone.PhoneArt
import com.biskyt.myplexplayer.ui.phone.PhoneFilmPage
import com.biskyt.myplexplayer.ui.theme.BOLD
import com.biskyt.myplexplayer.ui.theme.BoardStyle
import com.biskyt.myplexplayer.ui.theme.EXTRA_BOLD
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.LocalLargeText
import com.biskyt.myplexplayer.ui.theme.MEDIUM
import com.biskyt.myplexplayer.ui.theme.Palette
import com.biskyt.myplexplayer.ui.theme.bd
import com.biskyt.myplexplayer.ui.theme.boardLineBox
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MovieDetailsViewModel(private val c: AppContainer, private val playlistId: Long, private val streamId: Long) : ViewModel() {
    var movie by mutableStateOf<MovieEntity?>(null)
        private set

    /** The option of More… used last: back from the panel it opened (and from a person's page), it has the focus again. */
    val moreUsed = mutableStateOf<OptionPlace?>(null)
    var details by mutableStateOf<VodDetails?>(null)
        private set

    val progress = c.vod.observeMovieProgress(playlistId, streamId).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val favourite = c.vod.observeFavourite(playlistId, CAT_MOVIE, streamId).stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Whether the user has a TMDB key (null until the settings are read): More like this opens only then. */
    val tmdbOn = c.tmdbOn

    /** Whether the server lets it be deleted (asked once, then known for the source). */
    suspend fun canDelete() = c.vod.canDelete(playlistId)

    /** The page's own first read of the details: About and Technical info wait for it rather than ask again. */
    private val firstLoad = viewModelScope.async {
        movie = c.vod.movie(playlistId, streamId)
        // The page works without details (title, poster and play come from the list).
        runCatching { c.vod.movieDetails(c.source(playlistId), streamId) }.getOrNull().also { details = it }
    }

    /** The film on TMDB, read with a TMDB key when the server gives the film's TMDB id; null otherwise, or until read. */
    private var tmdb by mutableStateOf<TmdbTitle?>(null)

    /** Whether the server's details and TMDB (with a key) have both answered or failed: no more art will come. */
    private var settled by mutableStateOf(false)

    /** The art a phone's page can show at its top: the server's, then TMDB's. */
    val art by derivedStateOf { PhoneArt(listOfNotNull(details?.backdropUrl, tmdb?.backdropUrl), settled) }

    /**
     * The film's trailers for Other trailers: the server's (with its details), then TMDB's (with a key). "Play trailer"
     * plays TMDB's best ([TitleTrailers.tmdbTrailer]) only when the server has no trailer of its own.
     */
    val trailers by derivedStateOf { TitleTrailers(details?.trailers.orEmpty(), tmdb?.trailers.orEmpty()) }

    /** The film was deleted, here or from a card's options on a page opened from this one: the page closes. */
    var gone by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            try {
                lookUpTmdb()
            } finally {
                settled = true
            }
        }
        // A key added from More…: TMDB's trailers and art come without the page being opened again. Before the page
        // has settled, its own look-up uses the new key.
        onTmdbKeyAdded(c) { if (settled) lookUpTmdb() }
        viewModelScope.launch {
            c.vod.awaitDeleted(playlistId, streamId)
            gone = true
        }
    }

    private suspend fun lookUpTmdb() {
        val id = firstLoad.await()?.tmdbId ?: return
        if (tmdb == null) tmdb = c.tmdb.title(series = false, id)
    }

    /**
     * The film's details for About and Technical info: the page's (waiting for its first read if it is still under
     * way), else read again, without the play state (a failure is for the panel to show, with Retry).
     */
    suspend fun loadDetails(): VodDetails = details ?: firstLoad.await()
        ?: c.vod.movieDetails(c.source(playlistId), streamId, withState = false).also { details = it }

    fun toggleFavourite() = viewModelScope.launch { c.vod.setFavourite(playlistId, CAT_MOVIE, streamId, !favourite.value) }

    fun setWatched(watched: Boolean) = viewModelScope.launch { c.vod.setWatched(playlistId, streamId, series = null, watched) }

    /** Deletes it on the server, and the page closes (refused or out of reach, a notice says so and the page stays). */
    fun delete() = viewModelScope.launch { c.vod.deleteMovie(playlistId, streamId) }
}

/** The panels over the film page. */
private enum class FilmPanel { NONE, MORE, CAST, TECH, TRAILERS }

@Composable
fun MovieDetailsScreen(screen: Screen.MovieDetails) {
    val vm = appViewModel { MovieDetailsViewModel(it, screen.playlistId, screen.streamId) }
    val nav = LocalNavigator.current
    if (vm.gone) LaunchedEffect(Unit) { nav.pop() }
    val movie = vm.movie ?: return
    val progress by vm.progress.collectAsState()
    // What is open over the page: More… (its button, holding OK, or Menu), or a panel opened from it. Kept with the
    // page, as is who had the remote in Cast and crew: back from a person's page, the panel shows them again.
    var open by rememberSaveable { mutableStateOf(FilmPanel.NONE) }
    var castFocus by rememberSaveable { mutableIntStateOf(0) }
    val more = { open = FilmPanel.MORE }
    // Out here, so that the trailer's panel (where nothing can open it) stays while the panels change.
    val openTmdb = rememberTrailerOpener()
    val trailerScreen = { id: Long -> Screen.VodPlayer(screen.playlistId, movie.streamId, trailer = id) }
    val resumable = progress?.takeUnless { it.finished }
    val play: (Boolean) -> Unit = { fromStart -> nav.push(Screen.VodPlayer(screen.playlistId, movie.streamId, fromStart = fromStart)) }
    val openPerson: (CastMember) -> Unit = { person ->
        personScreen(screen.playlistId, person, movie.title, Tab.MOVIES, acting = true)?.let(nav::push)
    }
    val playTrailer = trailerButton(vm.details?.trailer, trailerScreen, vm.trailers.tmdbTrailer, openTmdb)
    // A phone or an unfolded foldable (the owner, 2026-11-25): its own layout. The panels below are the same.
    if (LocalFormFactor.current.isTv) {
        FilmPage(movie, vm.details, resumable, play, more, openPerson, playTrailer)
    } else {
        PhoneFilmPage(movie, vm.details, resumable, play, more, openPerson, playTrailer, vm.art)
    }
    val openCrew: (Int, CastMember) -> Unit = { i, person ->
        castFocus = i
        val acting = i < vm.details?.cast.orEmpty().size
        personScreen(screen.playlistId, person, movie.title, Tab.MOVIES, acting)?.let(nav::push)
    }
    // Cast and crew opens on its first person. Back from a person's page, it opens on that person.
    val show = { panel: FilmPanel ->
        if (panel == FilmPanel.CAST) castFocus = 0
        open = panel
    }
    FilmPanels(vm, movie, progress?.finished == true, open, castFocus, openCrew, show, openTmdb, trailerScreen)
}

/** The panel [open] over the film page ([show] changes it): its own composable, so the page does not recompose with it. */
@Composable
@Suppress("LongParameterList") // the page's state, passed down rather than read again
private fun FilmPanels(
    vm: MovieDetailsViewModel,
    movie: MovieEntity,
    watched: Boolean,
    open: FilmPanel,
    castFocus: Int,
    openPerson: (Int, CastMember) -> Unit,
    show: (FilmPanel) -> Unit,
    playTrailer: (String) -> Unit,
    trailerScreen: (Long) -> Screen
) {
    val d = vm.details
    val used = vm.moreUsed
    val close = {
        used.value = null
        show(FilmPanel.NONE)
    }
    // Back from a panel opened from More… goes back to it (the owner, 2026-11-26).
    val back = { show(FilmPanel.MORE) }
    when (open) {
        FilmPanel.NONE -> Unit
        FilmPanel.MORE -> {
            val favourite by vm.favourite.collectAsState()
            val canDelete by produceState(false) { value = vm.canDelete() }
            val tmdbOn by vm.tmdbOn.collectAsState()
            val details = titleActions(
                d,
                tmdbOn,
                LocalContext.current.container.askForTmdbKey,
                trailerAction(d?.trailer, trailerScreen, vm.trailers.tmdbTrailer, playTrailer, film = true),
                otherTrailers = { show(FilmPanel.TRAILERS) }.takeIf { vm.trailers.more },
                similar = { id -> Screen.MoreLike(movie.playlistId, id, series = false, movie.title, Tab.MOVIES) },
                showCast = { show(FilmPanel.CAST) },
                showTech = { show(FilmPanel.TECH) }
            )
            val actions = filmOwnActions(
                movie.title,
                watched,
                { vm.setWatched(it) },
                favourite,
                { vm.toggleFavourite() },
                details,
                delete = if (canDelete) ({ vm.delete() }) else null
            )
            BoardActionsPanel(movie.title, panelLine(movie.year ?: d?.year, d?.genres.orEmpty()), actions, close, used = used)
        }
        FilmPanel.CAST -> {
            val crew = remember(d) { castAndCrew(d) }
            CastPanel(movie.title, crew, stringResource(R.string.vod_cast_crew), castFocus, { openPerson(it, crew[it]) }, back)
        }
        FilmPanel.TECH -> TechnicalInfoPanel(d, back, vm::loadDetails)
        FilmPanel.TRAILERS -> OtherTrailersPanel(movie.title, vm.trailers, trailerScreen, back, close)
    }
}

/**
 * The film page (board "PlexFilm"): the backdrop, the poster, then the title, the facts and age rating, the scores,
 * the plot, who directed and wrote it, the picture and sound labels and the buttons; the cast along the bottom (OK on
 * one opens their page, [openPerson]). A line with no data is left out. The remote's Menu button opens [more] from
 * anywhere on it.
 */
@Composable
@Suppress("LongParameterList") // the page's state, passed down rather than read again
fun FilmPage(
    movie: MovieEntity,
    d: VodDetails?,
    resumable: WatchProgressEntity?,
    play: (fromStart: Boolean) -> Unit,
    more: () -> Unit,
    openPerson: (CastMember) -> Unit,
    playTrailer: (() -> Unit)?
) {
    Box(Modifier.fillMaxSize().onOptionsKey(more)) {
        Backdrop(d?.backdropUrl)
        Row(
            Modifier.padding(start = 56.bd, end = 56.bd, top = LocalTopBarInset.current),
            horizontalArrangement = Arrangement.spacedBy(32.bd)
        ) {
            Poster(movie.posterUrl ?: d?.posterUrl, movie.title, 180.bd, radius = 10.bd)
            Column(Modifier.widthIn(max = 640.bd), verticalArrangement = Arrangement.spacedBy(8.bd)) {
                Text(
                    movie.title,
                    style = FilmTitle.current,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.boardLineBox(32, 1.1f)
                )
                FilmFacts(movie, d)
                val original = d?.let { originalTitle(movie.title, it) }
                original?.let {
                    Text(
                        stringResource(R.string.vod_original_title_is, it),
                        style = SmallMuted.current,
                        color = Palette.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                d?.scores?.let { ScoresRow(it) }
                // One line fewer under the original title's line, so that the buttons stay above the cast, and one fewer
                // in large text when the file's labels take a row (MyTVPlayer 1.67.3).
                val withCast = d?.cast?.isNotEmpty() == true
                val tight = withCast && d.media?.badges?.isNotEmpty() == true && LocalLargeText.current
                val lines = 3 - (if (original != null && withCast) 1 else 0) - (if (tight) 1 else 0)
                d?.plot?.let { PlotWithMore(movie.title, it, FilmPlot.current, maxLines = lines) }
                d?.let {
                    people(it.directors, it.writers)
                }?.let { Text(it, style = SmallMuted.current, color = Palette.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                // 12 above the labels (with the column's 8) and 18 below them, as the board has them.
                d?.media?.badges?.takeIf { it.isNotEmpty() }?.let { LabelRow(it, Modifier.padding(top = 4.bd)) }
                Row(Modifier.padding(top = 10.bd), horizontalArrangement = Arrangement.spacedBy(10.bd)) {
                    FilmButtons(resumable, play, more, playTrailer)
                }
            }
        }
        d?.cast?.takeIf { it.isNotEmpty() }?.let { cast ->
            CastStrip(
                cast,
                openPerson,
                Modifier.align(Alignment.BottomStart).padding(start = 56.bd, end = 40.bd, bottom = 14.bd - CARD_PAD)
            )
        }
    }
}

/**
 * "15 Sept 2021 · 1 h 52 min · Drama, Mystery", then the age rating in its box. The release date, when the server has
 * it, in place of the year (MyTVPlayer 1.35.4, the owner, 2026-11-24).
 */
@Composable
private fun FilmFacts(movie: MovieEntity, d: VodDetails?) {
    val facts = filmFacts(movie, d)
    val rating = d?.contentRating
    if (facts.isEmpty() && rating == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.bd), verticalAlignment = Alignment.CenterVertically) {
        if (facts.isNotEmpty()) {
            Text(
                facts,
                style = FactsText.current,
                color = Palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        rating?.let { BoardAgeBadge(it) }
    }
}

/**
 * A film's facts, for a TV's page and a phone's: "15 Sept 2021 · 1 h 52 min · Drama, Mystery · ★ 8.1". The release
 * date, when the server has it, in place of the year.
 */
@Composable
internal fun filmFacts(movie: MovieEntity, d: VodDetails?): String = listOfNotNull(
    d?.released?.let(::airDateOf)?.let(::formatDate) ?: (movie.year ?: d?.year)?.toString(),
    runtimeOf(d?.durationSec),
    genresOf(d?.genres.orEmpty()),
    ratingText(d?.rating)
).joinToString(" · ")

/** This progress if some of the film was played: a film to resume. Else null. */
internal fun WatchProgressEntity?.resumePoint(): WatchProgressEntity? = this?.takeIf { it.positionMs > 0 }

/**
 * A film's main button, for a TV's page and a phone's: "Resume · 38 min left" for one [started] ("Resume from
 * 1:14:02" when its length is not known), else "Play".
 */
@Composable
internal fun resumeLabel(started: WatchProgressEntity?): String {
    val timed = started?.takeIf { it.durationMs > 0 }
    return when {
        timed != null -> stringResource(R.string.vod_resume_left, timeLeft(timed))
        started != null -> stringResource(R.string.vod_resume_from, formatDuration(started.positionMs))
        else -> stringResource(R.string.common_play)
    }
}

/**
 * With progress: "Resume · 38 min left" (the progress along its bottom; "Resume from 1:14:02" when the length is not
 * known), Restart, Trailer, More…. Without: Play, Trailer, More…. Trailer only when there is one ([playTrailer]).
 * Holding OK on any of them opens [more] too.
 */
@Composable
private fun FilmButtons(resumable: WatchProgressEntity?, play: (Boolean) -> Unit, more: () -> Unit, playTrailer: (() -> Unit)?) {
    val started = resumable.resumePoint()
    // With its length known: the time left, and the progress along the button. Without: where it stopped.
    val timed = started?.takeIf { it.durationMs > 0 }
    // One button either way, so the focus it has stays when the progress loads after the page.
    DetailButton(
        resumeLabel(started),
        { play(false) },
        rememberFirstFocus(),
        strong = true,
        progress = timed?.fraction,
        // The board's 12 below: room for the progress bar.
        bottom = if (timed != null) 12.bd else 10.bd,
        onLongClick = more
    )
    if (started != null) DetailButton(stringResource(R.string.vod_restart), { play(true) }, onLongClick = more)
    playTrailer?.let { DetailButton(stringResource(R.string.vod_trailer), it, onLongClick = more) }
    DetailButton(stringResource(R.string.vod_more), more, onLongClick = more)
}

/**
 * The cast along the bottom of the page: "Cast", then each one's photo (92 square), name and part, 20 apart. OK on one
 * opens their page ([open]). Cast and crew is in More…. Focus fills the card with the accent colour, with no ring.
 */
@Composable
private fun CastStrip(cast: List<CastMember>, open: (CastMember) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.bd)) {
        Text(stringResource(R.string.vod_cast_title), style = CastHeading.current, color = Palette.textMuted)
        // Each card keeps CARD_PAD round it for its focus, taken back from the gap and the row's start.
        LazyRow(
            Modifier.offset(x = -CARD_PAD),
            horizontalArrangement = Arrangement.spacedBy(20.bd - CARD_PAD * 2),
            contentPadding = PaddingValues(end = CARD_PAD)
        ) {
            items(cast) { person -> CastCard(person) { open(person) } }
        }
    }
}

@Composable
private fun CastCard(person: CastMember, onClick: () -> Unit) {
    // Back from their page, the card has the remote again (as every TvCard does).
    AccentFillSurface(onClick, CardShape) {
        Column(Modifier.padding(CARD_PAD).width(92.bd), verticalArrangement = Arrangement.spacedBy(4.bd)) {
            CirclePhoto(person.photoUrl, person.name, 92.bd, shape = PhotoShape)
            // The surface's content colour: the text's, or the accent's while it has focus; the part is muted without.
            val content = LocalContentColor.current
            Text(person.name, style = CastName.current, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            person.role?.let {
                val muted = if (content == Palette.text) Palette.textDim else content
                Text(it, style = CastRole.current, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private val CardShape = RoundedCornerShape(12.bd)
private val PhotoShape = RoundedCornerShape(10.bd)
private val CARD_PAD = 4.bd

/** A film's original title, from the server, when it is not the [title] shown (case aside). */
fun originalTitle(title: String, d: VodDetails): String? =
    d.originalTitle?.takeUnless { it.isBlank() || it.equals(title, ignoreCase = true) }

/** "Directed by Ana Ruiz · Written by Ana Ruiz, Paul Okafor", where known (also on a TMDB title's page). */
internal fun people(directors: List<CastMember>, writers: List<CastMember>): String? = listOfNotNull(
    directors.takeIf { it.isNotEmpty() }?.let { appString(R.string.vod_directed_by, it.joinToString(", ") { p -> p.name }) },
    writers.takeIf { it.isNotEmpty() }?.let { appString(R.string.vod_written_by, it.joinToString(", ") { p -> p.name }) }
).joinToString(" · ").ifEmpty { null }

/** Under More…'s title: "2021 · Drama, Mystery". */
private fun panelLine(year: Int?, genres: List<String>): String? =
    listOfNotNull(year?.toString(), genresOf(genres)).joinToString(" · ").ifEmpty { null }

// The film page's text (the board's sizes).
private val FilmTitle = BoardStyle(32, EXTRA_BOLD, 1.1f)
private val FactsText = BoardStyle(15, BOLD)
private val FilmPlot = BoardStyle(15, MEDIUM, 1.4f)

/** Directed and written by: 14, muted. */
private val SmallMuted = BoardStyle(14, MEDIUM)
private val CastHeading = BoardStyle(14, EXTRA_BOLD)
private val CastName = BoardStyle(13, EXTRA_BOLD, 1.2f)
private val CastRole = BoardStyle(12, MEDIUM, 1.2f)
