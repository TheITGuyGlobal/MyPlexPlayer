package com.biskyt.myplexplayer.ui.live

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.core.epg.ProgrammeKind
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.ChannelProgramme
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.common.BoardOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The option of a guide programme [p] (the TV guide's and Search's) that opens its series or film on server
 * [playlistId], or searches for its title. It closes the options ([close]) first. Nothing for news, sport and the like,
 * and with no title to look for.
 */
@Composable
internal fun FindOption(playlistId: Long, p: ChannelProgramme, close: () -> Unit) {
    if (p.kind == ProgrammeKind.OTHER || p.title.isBlank()) return
    val c = LocalContext.current.container
    val nav = LocalNavigator.current
    val label = when (p.kind) {
        ProgrammeKind.SERIES -> stringResource(R.string.live_option_find_series)
        ProgrammeKind.MOVIE -> stringResource(R.string.live_option_find_movie)
        else -> stringResource(R.string.live_option_search_for, p.title)
    }
    BoardOption(label, stringResource(R.string.live_option_find_help)) {
        close()
        // Only if the user is still here when the lookup finishes.
        val from = nav.current
        c.appScope.launch(Dispatchers.Main) {
            val screen = c.findProgramme(playlistId, p)
            if (nav.current === from) nav.push(screen)
        }
    }
}

/** The programme's series (at its episode) or film, or a search for its title when the server does not have it. */
private suspend fun AppContainer.findProgramme(playlistId: Long, p: ChannelProgramme): Screen = when (p.kind) {
    ProgrammeKind.SERIES -> vod.findTitle(playlistId, p.title, CAT_SERIES)?.let {
        Screen.SeriesDetails(playlistId, it, p.season, p.episode)
    }
    ProgrammeKind.MOVIE -> vod.findTitle(playlistId, p.title, CAT_MOVIE)?.let { Screen.MovieDetails(playlistId, it) }
    else -> null
} ?: Screen.Search(p.title)
