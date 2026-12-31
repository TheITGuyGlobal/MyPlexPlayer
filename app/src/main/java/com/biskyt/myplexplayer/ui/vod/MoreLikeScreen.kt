package com.biskyt.myplexplayer.ui.vod

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.data.SimilarPage
import com.biskyt.myplexplayer.data.SimilarTitle
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.ErrorRetry
import com.biskyt.myplexplayer.ui.common.Muted
import com.biskyt.myplexplayer.ui.common.vodDetails
import com.biskyt.myplexplayer.ui.phone.PhoneMoreLike
import com.biskyt.myplexplayer.ui.theme.BoardStyle
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.SEMI_BOLD
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// "More like this" (the owner, 2026-11-17): the films or series that TMDB suggests for a title, made from the parts of a
// person's page. As MyTVPlayer's, with "library" for its "playlist": Plex's own suggestions are Plex's streaming
// catalogue, which the owner never wants shown.

/** The page, read once for the screen (and kept while it is on the back stack). */
class MoreLikeViewModel(private val c: AppContainer, private val screen: Screen.MoreLike) : ViewModel() {
    var page by mutableStateOf<SimilarPage?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        load()
        // A title deleted from its options, or on its page: the suggestions are matched to the server's titles again, as it
        // can have another copy (TMDB's answer is kept, so nothing is asked again).
        viewModelScope.launch { c.vod.deletedTitles.collect { (pid, _) -> if (pid == screen.playlistId) load() } }
    }

    fun load() = viewModelScope.launch {
        error = null
        try {
            page = c.similar.page(screen.playlistId, screen.series, screen.tmdbId)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // Any failure (the database too) shows Retry: the page must never crash the app. Only TMDB's own message is shown.
            error = (e as? IOException)?.message ?: appString(R.string.vod_similar_failed)
        }
    }
}

/**
 * "More like Dune", then the suggestions in TMDB's order. OK on one that is on the server opens its page there, and
 * holding OK its options. On another, OK opens its TMDB page (with "Find in your library"). With no suggestions at all, a line says so.
 */
@Composable
fun MoreLikeScreen(screen: Screen.MoreLike) {
    val vm = appViewModel { MoreLikeViewModel(it, screen) }
    if (!LocalFormFactor.current.isTv) return PhoneMoreLike(screen, vm)
    val nav = LocalNavigator.current
    val page = vm.page
    var options by remember { mutableStateOf<PickedTitle?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Text(
                stringResource(R.string.vod_similar_title, screen.title),
                style = TitleText.current,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = SIDE)
            )
        }
        val error = vm.error
        val below = Modifier.padding(start = SIDE, top = FIRST_GAP)
        when {
            error != null -> item { Box(below) { ErrorRetry(error) { vm.load() } } }
            page == null -> item { Muted(stringResource(R.string.common_loading), below) }
            page.titles.isEmpty() -> item { Muted(stringResource(R.string.vod_similar_none), below) }
            else -> item { Suggestions(screen, page.titles, { options = it }) { nav.push(similarScreen(screen, it)) } }
        }
    }
    options?.let { VodOptions(screen.playlistId, it, { options = null }) }
}

/** The suggestions in one row, which has the remote. One on the server says so under its card, and has its options. */
@Composable
private fun Suggestions(
    screen: Screen.MoreLike,
    titles: List<SimilarTitle>,
    showOptions: (PickedTitle) -> Unit,
    open: (SimilarTitle) -> Unit
) {
    PosterRow(stringResource(R.string.vod_similar_suggested), titles, focus = true, top = FIRST_GAP) { t, modifier ->
        val s = t.suggestion
        val card = t.card
        TitleCard(
            card?.title ?: s.title,
            card?.imageUrl ?: s.posterUrl,
            similarLine(card?.year ?: s.year, s.score, card != null),
            modifier,
            onLongClick = t.picked(screen)?.let { { showOptions(it) } }
        ) {
            open(t)
        }
    }
}

/** The server's title for a suggestion of [screen], for its options. Null when the server does not have it. */
internal fun SimilarTitle.picked(screen: Screen.MoreLike): PickedTitle? = card?.picked(if (screen.series) CAT_SERIES else CAT_MOVIE)

/** A suggestion's page: the server's, where it has the title; else TMDB's. */
internal fun similarScreen(screen: Screen.MoreLike, t: SimilarTitle): Screen {
    val id = screen.playlistId
    val picked = t.picked(screen)
        ?: return Screen.TmdbTitle(id, t.suggestion.id, screen.series, t.suggestion.title, t.suggestion.posterUrl, screen.tab)
    return vodDetails(id, picked.type, picked.id)
}

/** Under a card: "2019 · TMDB 78%", or "2019 · In your library" ([inLibrary]). A part not known is left out. */
@Composable
internal fun similarLine(year: Int?, score: Double?, inLibrary: Boolean): String? = listOfNotNull(
    year?.toString(),
    if (inLibrary) {
        stringResource(R.string.vod_similar_in_library)
    } else {
        score?.let {
            stringResource(R.string.vod_score_tmdb_value, percentOf(it))
        }
    },
).joinToString(" · ").ifEmpty { null }

/** Between the title and the first row. */
private val FIRST_GAP = 32.dp

private val TitleText = BoardStyle(32, SEMI_BOLD, 1.1f)
