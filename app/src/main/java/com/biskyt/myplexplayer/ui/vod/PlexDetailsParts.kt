package com.biskyt.myplexplayer.ui.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.core.plex.PlexTrailer
import com.biskyt.myplexplayer.core.tmdb.TmdbCredits
import com.biskyt.myplexplayer.core.tmdb.TmdbVideo
import com.biskyt.myplexplayer.core.vod.CastMember
import com.biskyt.myplexplayer.core.vod.VodDetails
import com.biskyt.myplexplayer.data.db.PlaylistEntity
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.common.BoardActionsPanel
import com.biskyt.myplexplayer.ui.common.CastPanel
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.TrailersPanel
import com.biskyt.myplexplayer.ui.common.formatRuntime
import com.biskyt.myplexplayer.ui.common.perform
import com.biskyt.myplexplayer.ui.common.trailerActions
import com.biskyt.myplexplayer.ui.player.DescribedEpisode
import com.biskyt.myplexplayer.ui.theme.BoardStyle
import com.biskyt.myplexplayer.ui.theme.EXTRA_BOLD
import com.biskyt.myplexplayer.ui.theme.Palette
import com.biskyt.myplexplayer.ui.theme.bd
import java.io.IOException

// MyPlexPlayer's own parts of the film and series pages (the shared ones are in DetailsParts.kt, as in MyTVPlayer).

/**
 * "Play trailer": the server's own trailer [serverTrailer] (the screen [open] gives plays it), else TMDB's
 * [tmdbTrailer] (on YouTube or Vimeo: [openTmdb] opens its page, as the TMDB page does); null when there is neither. A film's
 * action has a help line under it ([film]), as its board draws it.
 */
fun trailerAction(
    serverTrailer: Long?,
    open: (Long) -> Screen,
    tmdbTrailer: TmdbVideo?,
    openTmdb: (String) -> Unit,
    film: Boolean
): ItemAction? {
    val label = appString(R.string.vod_play_trailer)
    val help = if (film) appString(R.string.vod_play_trailer_help) else null
    return serverTrailer?.let { ItemAction.Open(label, open(it), help) }
        ?: tmdbTrailer?.let { v -> ItemAction.Run(label, help) { openTmdb(v.url) } }
}

/**
 * What a page's Trailer button does (the owner, 2026-11-25: as in MyTVPlayer): as "Play trailer" ([trailerAction]), it
 * plays the server's trailer [serverTrailer] in the app (the screen [open] gives), else opens TMDB's best one
 * ([tmdbTrailer], with [openTmdb]). Null when there is neither: then the page has no Trailer button.
 */
@Composable
fun trailerButton(serverTrailer: Long?, open: (Long) -> Screen, tmdbTrailer: TmdbVideo?, openTmdb: (String) -> Unit): (() -> Unit)? {
    val nav = LocalNavigator.current
    // Kept between recompositions, so that the page can skip when a panel over it opens or closes.
    return remember(serverTrailer, open, tmdbTrailer, openTmdb, nav) {
        trailerAction(serverTrailer, open, tmdbTrailer, openTmdb, film = false)?.let { action -> { action.perform(nav, close = {}) } }
    }
}

/**
 * A title's trailers for "Other trailers": the server's own ([own], its trailers and teasers, the one "Play trailer"
 * plays first), then TMDB's ([tmdb], best first; none without a TMDB key).
 */
data class TitleTrailers(val own: List<PlexTrailer> = emptyList(), val tmdb: List<TmdbVideo> = emptyList()) {
    /** Whether "Other trailers" is offered: only when there is more than one trailer in all. */
    val more: Boolean get() = own.size + tmdb.size > 1

    /** TMDB's best trailer, as [com.biskyt.myplexplayer.core.tmdb.TmdbTitle.trailer] gives it. */
    val tmdbTrailer: TmdbVideo? get() = tmdb.firstOrNull()
}

/**
 * "Other trailers" for [title], in place of MyTVPlayer's [TrailersPanel]: the server's own trailers first, each played
 * in the app (the screen [open] gives), then TMDB's, each opened as [TrailersPanel] opens one.
 */
@Composable
fun OtherTrailersPanel(
    title: String,
    trailers: TitleTrailers,
    open: (Long) -> Screen,
    onDismiss: () -> Unit,
    /** Closes every panel as a trailer plays: back from it, the page shows with none (Back goes to [onDismiss]). */
    close: () -> Unit = onDismiss
) {
    val trailer = stringResource(R.string.vod_trailer)
    val teaser = stringResource(R.string.vod_teaser)
    val own = trailers.own.map { ItemAction.Open(it.label(trailer, teaser), open(it.id)) }
    BoardActionsPanel(title, stringResource(R.string.vod_other_trailers), own + trailerActions(trailers.tmdb), onDismiss, close = close)
}

/**
 * An option that needs TMDB's data (the owner, 2026-12-08, from MyTVPlayer 1.56.0): it is always shown, so that the menu
 * does not change when TMDB answers. It does [run] when it has one. Without a TMDB key, [noKey] asks for one
 * ([AppContainer.askForTmdbKey]); with a key [noKey] is null, and the option is greyed out until TMDB answers, or when TMDB has
 * nothing for it.
 */
fun tmdbOption(label: String, help: String?, noKey: (() -> Unit)?, run: (() -> Unit)?): ItemAction.Run = when {
    run != null -> ItemAction.Run(label, help, run = run)
    noKey != null -> ItemAction.Run(label, help, run = noKey)
    else -> greyedOption(label, help)
}

/**
 * What a film's or show's More… shares: its [trailer] (see [trailerAction]), Other trailers ([otherTrailers] opens
 * them, given only when there is more than one, see [TitleTrailers]), More like this ([similar] opens it with the
 * title's TMDB id: only with a TMDB key, [tmdbOn], and greyed out when the server gives no id), its cast and crew
 * ([showCast], where known), a show's About ([showAbout]; a film has none, the owner, 2026-11-24), a film's Technical
 * info ([showTech]: a film's page has one, a show not) and its links in one row. A [film]'s items have a help line under
 * them, as its board draws them.
 *
 * Every option is always there, so that the options never move once the panel shows (the owner, 2026-12-10). One
 * with nothing to show (no cast and crew, no links) is greyed out. The options that can need TMDB (Play trailer, Other
 * trailers and More like this) are each a [tmdbOption]. Without a key ([tmdbOn] false), it opens
 * the key panel ([askKey]). More like this for a title the server gives no TMDB id is greyed out even then: a key would
 * not help.
 * [trailers] false leaves out the two trailer options (the player).
 */
@Suppress("LongParameterList") // one action for each option
fun titleActions(
    details: VodDetails?,
    tmdbOn: Boolean?,
    askKey: () -> Unit,
    trailer: ItemAction?,
    otherTrailers: (() -> Unit)?,
    similar: ((Int) -> Screen)?,
    showCast: () -> Unit,
    showAbout: (() -> Unit)? = null,
    showTech: (() -> Unit)? = null,
    film: Boolean = showTech != null,
    trailers: Boolean = true,
    /** Whether [showCast] has people to show, when they come from elsewhere than [details] (the player's film). */
    castKnown: Boolean = false,
    /**
     * False: About and Technical info are greyed out, where their panels show only the details as read (Home's cards,
     * the player). The title pages' panels read the details themselves, with Try again.
     */
    detailsRead: Boolean = true
): List<ItemAction> {
    fun help(id: Int) = if (film) appString(id) else null
    val noKey = askKey.takeIf { tmdbOn == false }
    fun option(label: Int, help: Int, run: (() -> Unit)?) = tmdbOption(appString(label), help(help), noKey, run)
    val crew = castKnown || details != null && (details.cast.isNotEmpty() || details.directors.isNotEmpty() || details.writers.isNotEmpty())
    val similarScreen = details?.tmdbId?.takeIf { tmdbOn == true }?.let { id -> similar?.invoke(id) }
    return listOfNotNull(
        if (trailers) trailer ?: option(R.string.vod_play_trailer, R.string.vod_play_trailer_help, null) else null,
        if (trailers) option(R.string.vod_other_trailers, R.string.vod_other_trailers_help, otherTrailers) else null,
        similarScreen?.let { ItemAction.Open(appString(R.string.vod_similar), it, help(R.string.vod_similar_help)) }
            ?: if (details != null && details.tmdbId == null) {
                tmdbOption(appString(R.string.vod_similar), help(R.string.vod_similar_help), null, null)
            } else {
                option(R.string.vod_similar, R.string.vod_similar_help, null)
            },
        // Always there, greyed out when nobody is known, so that the options do not move (the owner, 2026-12-10).
        ItemAction.Run(appString(R.string.vod_cast_crew), help(R.string.vod_cast_crew_help), enabled = crew, run = showCast),
        // Their panels read the details when they are not read yet (with Try again).
        showAbout?.let { ItemAction.Run(appString(R.string.vod_about_this_show), enabled = detailsRead, run = it) },
        showTech?.let { ItemAction.Run(appString(R.string.vod_tech_info), help(R.string.vod_tech_help), enabled = detailsRead, run = it) },
        linksOption(details),
    )
}

/** The title's links in one row: with none (yet), the row is greyed out (see BoardLinksRow), so that nothing moves. */
private fun linksOption(details: VodDetails?): ItemAction = ItemAction.Links(appString(R.string.vod_links), details?.links.orEmpty())

/** The cast, then who directed and wrote it (named by their job): everyone Cast and crew lists. */
fun castAndCrew(d: VodDetails?): List<CastMember> = d?.let { it.cast + crewOf(it.directors, it.writers) }.orEmpty()

/** An episode's own cast and crew: its cast, its guest stars, then who directed and wrote it (named by their job). */
fun castAndCrew(c: TmdbCredits): List<CastMember> = c.cast + c.guestStars + crewOf(c.directors, c.writers)

/** How many of [castAndCrew]'s first act in it: their role is their part. */
fun TmdbCredits.acting() = cast.size + guestStars.size

/**
 * An episode's own Cast and crew in a side panel ([d]'s people; nothing while they are unknown). [focus] is the place
 * that has the remote as it opens. OK on a person calls [open] with their place, them, and whether their role is their
 * part.
 */
@Composable
fun EpisodeCastPanel(d: DescribedEpisode, focus: Int, open: (Int, CastMember, Boolean) -> Unit, onDismiss: () -> Unit) {
    val credits = d.extras?.credits ?: return
    val (crew, acting) = remember(credits) { castAndCrew(credits) to credits.acting() }
    CastPanel(episodeLabel(d.episode), crew, stringResource(R.string.vod_cast_crew), focus, { open(it, crew[it], it < acting) }, onDismiss)
}

/**
 * "Cast and crew" for an episode's own people ([open] opens them): greyed out while unknown, or when nobody is known,
 * so that the options do not move (the owner, 2026-12-10).
 */
fun episodeCastAction(credits: TmdbCredits?, open: () -> Unit): ItemAction =
    ItemAction.Run(appString(R.string.vod_cast_crew), enabled = credits?.isEmpty == false, run = open)

/**
 * An episode's options, then its show's, under "This episode" and "The show" (the series page and the player share
 * them: MyTVPlayer 1.35.0, the owner, 2026-11-24). When one of the two has none, the other's alone, with no headings.
 */
fun episodeAndShowActions(episode: List<ItemAction>, show: List<ItemAction>): List<ItemAction> = if (show.isEmpty() || episode.isEmpty()) {
    episode + show
} else {
    listOf(ItemAction.Heading(appString(R.string.vod_this_episode))) + episode +
        ItemAction.Heading(appString(R.string.vod_the_show)) + show
}

/** Who [directors] directed and [writers] wrote it, named by their job, as Cast and crew lists them after the cast. */
fun crewOf(directors: List<CastMember>, writers: List<CastMember>): List<CastMember> =
    directors.map { p -> p.copy(role = appString(R.string.vod_role_director)) } +
        writers.map { p -> p.copy(role = appString(R.string.vod_role_writer)) }

/** Two genres at most: "Drama, Mystery". */
fun genresOf(genres: List<String>): String? = genres.take(2).takeIf { it.isNotEmpty() }?.joinToString(", ")

/** "1 h 52 min", when the length is known. */
fun runtimeOf(seconds: Int?): String? = seconds?.takeIf { it > 0 }?.let(::formatRuntime)

/** The source [playlistId], or a failure to load (the server gone from the app meanwhile). */
suspend fun AppContainer.source(playlistId: Long): PlaylistEntity =
    playlists.get(playlistId) ?: throw IOException(appString(R.string.vod_episodes_failed))

/**
 * The picture and sound labels ("4K", "Dolby Vision", "Dolby Atmos 7.1"), 8 apart; [small] on the series page's open
 * episode, on the page's background. With [wrap] (a phone's narrow page), the labels that do not fit go on the next
 * line.
 */
@Composable
fun LabelRow(labels: List<String>, modifier: Modifier = Modifier, small: Boolean = false, wrap: Boolean = false) {
    val gap = if (small) 6.bd else 8.bd
    val each = @Composable {
        labels.forEach {
            Text(
                it,
                style = if (small) LabelSmall.current else LabelText.current,
                maxLines = 1,
                modifier = Modifier.clip(LabelShape).background(if (small) Palette.background else Palette.surfaceHigh)
                    .padding(horizontal = if (small) 7.bd else 8.bd, vertical = if (small) 1.bd else 2.bd)
            )
        }
    }
    if (wrap) {
        Box(modifier.testTag("labels")) { WrapRow(gap, each) }
    } else {
        Row(modifier.testTag("labels"), horizontalArrangement = Arrangement.spacedBy(gap)) { each() }
    }
}

private val LabelShape = RoundedCornerShape(5.bd)
private val LabelText = BoardStyle(12, EXTRA_BOLD)
private val LabelSmall = BoardStyle(11, EXTRA_BOLD)
