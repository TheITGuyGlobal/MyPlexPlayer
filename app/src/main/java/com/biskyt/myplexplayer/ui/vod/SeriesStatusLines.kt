package com.biskyt.myplexplayer.ui.vod

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.core.plex.DiscoverTitle
import com.biskyt.myplexplayer.core.tmdb.SeriesStatus
import com.biskyt.myplexplayer.core.tmdb.TmdbEpisode
import com.biskyt.myplexplayer.core.tmdb.TmdbTitle
import com.biskyt.myplexplayer.core.vod.SeriesDetails
import com.biskyt.myplexplayer.ui.common.formatDate
import java.time.LocalDate

// What Plex's Discover service and TMDB say of a series as a whole, for its library page and its TMDB page. As
// MyTVPlayer's SeriesStatusLines.kt, which reads TMDB only: here Discover comes first (the owner, 2026-11-17).

/**
 * A series as a whole: whether new episodes come ([status]), its seasons (specials not counted) and episodes so far,
 * and when the next episode is first shown ([nextDate], with TMDB's [next] episode where known). Null: not known.
 */
data class SeriesStatusInfo(
    val status: SeriesStatus? = null,
    val seasonCount: Int? = null,
    val episodeCount: Int? = null,
    val nextDate: LocalDate? = null,
    val next: TmdbEpisode? = null,
)

/**
 * What [discover] and [tmdb] (null without a TMDB key) say of a series. Discover's word comes first. TMDB's status is
 * finer (Cancelled, In production…), so it is used where TMDB gives one. The next episode's code comes from TMDB only:
 * Discover gives only its date, and TMDB's code goes with it only when TMDB gives the same date (else the two can be
 * about different episodes). There is no next episode for a series that has ended or was cancelled, nor one before
 * [today] (a service not yet updated). Null when neither says anything.
 */
fun seriesStatusOf(discover: DiscoverTitle?, tmdb: TmdbTitle?, today: LocalDate = LocalDate.now()): SeriesStatusInfo? {
    val status = tmdb?.status ?: discover?.continuing?.let { if (it) SeriesStatus.CONTINUING else SeriesStatus.ENDED }
    val over = status == SeriesStatus.ENDED || status == SeriesStatus.CANCELLED
    val date = (discover?.nextEpisode ?: tmdb?.nextEpisode?.airDate)?.takeIf { !over && !it.isBefore(today) }
    val info = SeriesStatusInfo(
        status = status,
        seasonCount = discover?.seasonCount ?: tmdb?.seasonCount,
        episodeCount = discover?.episodeCount ?: tmdb?.episodeCount,
        nextDate = date,
        next = tmdb?.nextEpisode?.takeIf { date != null && it.airDate == date },
    )
    return info.takeIf { it != SeriesStatusInfo() }
}

/**
 * "Continuing · 2 seasons · 18 episodes": [s]'s status and counts, on a TMDB title's page; null when none of them is
 * known. A series' own page shows them as labels ([ShowCounts]).
 */
@Composable
fun seriesStatusLine(s: SeriesStatusInfo?): String? {
    if (s == null) return null
    return listOfNotNull(
        s.status?.let { stringResource(statusName(it)) },
        s.seasonCount?.let { pluralStringResource(R.plurals.vod_season_count, it, it) },
        s.episodeCount?.let { pluralStringResource(R.plurals.vod_episode_count, it, it) },
    ).joinToString(" · ").ifEmpty { null }
}

/** "Next episode: 4 Dec 2026 · S2E9", or without the code when only the date is known; null without a date. */
@Composable
fun nextEpisodeLine(s: SeriesStatusInfo?): String? {
    val date = s?.nextDate ?: return null
    val code = s.next?.let { stringResource(R.string.home_episode_code, it.season, it.number) }
    return stringResource(R.string.vod_next_episode, listOfNotNull(formatDate(date), code).joinToString(" · "))
}

/**
 * The whole show's figures on its library page (see SeriesCounts.kt's [ShowCounts]; the owner, 2026-12-27, in place of
 * "6 seasons (3 available)"): its status, and the server's seasons and episodes beside the whole show's totals, which
 * are Discover's, then TMDB's ([s]). Specials (season 0) are not counted, as the totals do not count them. With no
 * totals, the server's own counts, and none for a show of one season: its season's figures say it.
 */
@Composable
fun ShowCounts(s: SeriesStatusInfo?, d: SeriesDetails?, modifier: Modifier = Modifier, stacked: Boolean = false) {
    val seasons = d?.seasons?.count { it.number > 0 }
    val episodes = d?.episodes?.count { it.season > 0 }
    // No figures for a show of one season with no totals (its season's figures say it), nor for one whose only season
    // on the server is its specials: the totals alone would say that the server has them all.
    val none = s?.seasonCount == null && (seasons ?: 0) <= 1 || seasons == 0
    ShowCounts(
        s?.status,
        counted(seasons, s?.seasonCount).takeIf { !none },
        counted(episodes, s?.episodeCount).takeIf { !none },
        modifier,
        stacked
    )
}

/**
 * [season]'s figures over its episodes (see SeriesCounts.kt's [SeasonCounts]): the year that the server gives it
 * (else TMDB's), and the server's episodes beside TMDB's count for the season ([tmdb], null without a key: Discover
 * counts no season's episodes).
 */
@Composable
fun SeasonCounts(tmdb: TmdbTitle?, d: SeriesDetails, season: Int?, modifier: Modifier = Modifier) {
    val own = d.episodes.count { season == null || it.season == season }
    val onTmdb = tmdb?.seasons?.firstOrNull { it.number == season }
    val year = d.seasons.firstOrNull { it.number == season }?.year ?: onTmdb?.airDate?.year
    SeasonCounts(year, counted(own, onTmdb?.episodeCount), modifier)
}

internal fun statusName(s: SeriesStatus) = when (s) {
    SeriesStatus.CONTINUING -> R.string.vod_status_continuing
    SeriesStatus.ENDED -> R.string.vod_status_ended
    SeriesStatus.CANCELLED -> R.string.vod_status_cancelled
    SeriesStatus.IN_PRODUCTION -> R.string.vod_status_in_production
    SeriesStatus.PLANNED -> R.string.vod_status_planned
    SeriesStatus.PILOT -> R.string.vod_status_pilot
}
