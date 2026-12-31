package com.biskyt.myplexplayer.ui.vod

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.VodCard
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.markWatched
import com.biskyt.myplexplayer.ui.common.vodDetails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext

/** A film or series of the server whose options are open, as [VodOptions] needs it (a series' [episodes], if known). */
data class PickedTitle(val type: String, val id: Long, val title: String, val episodes: Int? = null)

/** This card's title, for its options. */
fun VodCard.picked(type: String) = PickedTitle(type, id, title, episodes)

/**
 * The options of a film's or series' card, the same everywhere (the owner, 2026-12-30, MyTVPlayer 1.72.0): Home's
 * favourites and recently added rows, the Movies and TV Shows grids, Search, More like this, a person's page and the
 * TV's home screen. They are: open its page, watched, its favourite, [move] (only for a card in a list of
 * favourites), what its page's More… offers ([titleExtraActions]), a series' "Delete watched episodes", and Delete.
 *
 * They show once the app's own data is read (the favourite, watched), and what the server answers is greyed out until
 * then, so that the options do not move (the owner, 2026-12-10). The work runs on the app's scope, so the options can
 * close as it starts. A place says what it does after a change of the favourite ([onFavourite]), and once the server
 * took a watched mark ([onWatched], after [onDismiss]).
 */
@Composable
@Suppress("LongParameterList") // the card, and what its place does with it
fun VodOptions(
    playlistId: Long,
    card: PickedTitle,
    onDismiss: () -> Unit,
    move: ItemAction? = null,
    onFavourite: (Boolean) -> Unit = {},
    onWatched: () -> Unit = {}
) {
    val c = LocalContext.current.container
    val (type, id, title) = card
    val film = type == CAT_MOVIE
    val favourite = rememberVodFavourite(c, playlistId, type, id)
    // Null until read; read, it holds null when it is not known (a series not counted yet).
    val watched by produceState<List<Boolean?>?>(null, playlistId, type, id) { value = listOf(c.vod.watched(playlistId, type, id)) }
    val canDelete by produceState<Boolean?>(null, playlistId) { value = c.vod.canDelete(playlistId) }
    // On the app's scope: a choice made just before the options close is saved.
    val autoDelete = remember(playlistId, type, id) {
        if (film) null else AutoDeleteChoice(c.appScope + Dispatchers.Main, c.vod, playlistId, id)
    }
    val read = rememberTitleExtras(c, playlistId, type, id)
    val page = ItemAction.Open(
        stringResource(if (film) R.string.search_open_movie else R.string.search_open_series),
        vodDetails(playlistId, type, id)
    )
    val setWatched = { now: Boolean ->
        onDismiss()
        c.answer({ vod.setWatched(playlistId, id, series = id.takeUnless { film }, now) }) { if (it) onWatched() }
    }
    val setFavourite = { now: Boolean ->
        c.appScope.launch { c.vod.setFavourite(playlistId, type, id, now) }
        onFavourite(now)
    }
    val delete = {
        c.answer({ if (film) vod.deleteMovie(playlistId, id) else vod.deleteSeries(playlistId, id) }) {}
    }.takeIf { canDelete == true }
    val ready = favourite != null && watched != null
    TitleOptions(playlistId, id, film, title, read.extras, listOf(page), onDismiss, ready) { open ->
        val details = listOfNotNull(move.takeIf { favourite == true }) +
            titleExtraActions(c, playlistId, id, film, title, read.extras, open, read.reading)
        if (film) {
            filmOwnActions(title, watched?.single() == true, setWatched, favourite, setFavourite, details, delete)
        } else {
            listOf(
                watched?.single()?.let { markWatched(it, setWatched) } ?: greyedOption(appString(R.string.common_mark_watched)),
                favouriteOption(favourite, setFavourite)
            ) + details + listOfNotNull(
                autoDelete?.action(),
                delete?.let { deleteSeriesAction(title, read.extras?.episodes?.size ?: card.episodes, it) }
                    ?: greyedDelete(series = true)
            )
        }
    }
}

/**
 * Runs [work] in the app's scope, which outlives the options (in the app or over the launcher), and gives its answer to
 * [done] on the main thread. The server's refusal or no answer posts a notice (see VodRepository).
 */
internal fun AppContainer.answer(work: suspend AppContainer.() -> Boolean, done: (Boolean) -> Unit) {
    appScope.launch {
        val ok = work()
        withContext(Dispatchers.Main) { done(ok) }
    }
}

/** Whether film or series [id] ([type] CAT_MOVIE or CAT_SERIES) on [playlistId] is a favourite: null until read. */
@Composable
internal fun rememberVodFavourite(c: AppContainer, playlistId: Long, type: String, id: Long): Boolean? {
    val favourite by remember(playlistId, type, id) { c.vod.observeFavourite(playlistId, type, id) }.collectAsState(initial = null)
    return favourite
}
