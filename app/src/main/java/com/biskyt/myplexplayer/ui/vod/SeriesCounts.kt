package com.biskyt.myplexplayer.ui.vod

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.core.tmdb.SeriesStatus
import com.biskyt.myplexplayer.ui.theme.BOLD
import com.biskyt.myplexplayer.ui.theme.BoardStyle
import com.biskyt.myplexplayer.ui.theme.EXTRA_BOLD
import com.biskyt.myplexplayer.ui.theme.LocalAccent
import com.biskyt.myplexplayer.ui.theme.Palette
import com.biskyt.myplexplayer.ui.theme.bd

// A series' counts as labels (the owner, 2026-12-26): the whole show's in the page's left column, a season's over its
// episodes, and the episodes not watched over the poster. This file draws them from plain numbers, and MyPlexPlayer
// has it as it is: each app counts in its own way (here SeriesStatusLines.kt, from the playlist and TMDB; MyPlexPlayer
// from the counts that its server gives).

/**
 * The whole show on its library page, as labels and not a sentence: its [status] ("Continuing"), then its [seasons]
 * and its [episodes]. A count is "6 seasons", or "3 / 6 seasons" when the app has fewer than the show has (see
 * [counted]). [stacked] (a phone's narrow header): the status over the counts.
 */
@Composable
fun ShowCounts(status: SeriesStatus?, seasons: Counted?, episodes: Counted?, modifier: Modifier = Modifier, stacked: Boolean = false) {
    val parts = listOfNotNull(seasons?.let { it to SEASONS }, episodes?.let { it to EPISODES })
    if (status == null && parts.isEmpty()) return
    val figures = @Composable { parts.forEach { (count, words) -> CountFigure(count, words) } }
    if (stacked) {
        Column(modifier.testTag("show-counts"), verticalArrangement = Arrangement.spacedBy(8.bd)) {
            status?.let { StatusLabel(it) }
            if (parts.isNotEmpty()) WrapRow(8.bd, figures)
        }
    } else {
        Box(modifier.testTag("show-counts")) {
            WrapRow(8.bd) {
                status?.let { StatusLabel(it) }
                figures()
            }
        }
    }
}

/**
 * A season's labels over its episodes: the [year] that it was first shown, its [episodes] ("4 / 6 episodes" when the
 * app has fewer than the season has). How many are not watched is in the season's button ([UnwatchedDot]).
 */
@Composable
fun SeasonCounts(year: Int?, episodes: Counted?, modifier: Modifier = Modifier) {
    if (year == null && episodes == null) return
    Row(
        modifier.testTag("season-counts"),
        horizontalArrangement = Arrangement.spacedBy(8.bd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        year?.let { Text("$it", Modifier.label(), style = FigureText.current) }
        episodes?.let { CountFigure(it, EPISODES) }
    }
}

/** How many the app [has] of the [total] that there are; [total] is null when all are there, or not known. */
data class Counted(val has: Int, val total: Int?)

/**
 * What the app [has] beside the [total], when it has fewer. Its own count alone when the total is not known, or is
 * lower (a source can number its episodes in another way). The total alone while the app's count is not read yet.
 */
fun counted(has: Int?, total: Int?): Counted? {
    val had = has?.takeIf { it > 0 }
    return when {
        had != null && total != null && had < total -> Counted(had, total)
        else -> (had ?: total)?.let { Counted(it, null) }
    }
}

/** The words of a count: its name for one and for more ("season", "seasons"), and what a screen reader says of it. */
private class CountWords(
    @param:StringRes val one: Int,
    @param:StringRes val more: Int,
    @param:PluralsRes val count: Int,
    @param:PluralsRes val of: Int
)

private val SEASONS = CountWords(R.string.vod_season_word, R.string.vod_seasons_word, R.plurals.vod_season_count, R.plurals.vod_seasons_of)
private val EPISODES =
    CountWords(R.string.vod_episode_word, R.string.vod_episodes_word, R.plurals.vod_episode_count, R.plurals.vod_episodes_of)

/** "6 seasons", or "3 / 6 seasons", in a label of its own. One text for a screen reader: "3 of 6 seasons". */
@Composable
private fun CountFigure(c: Counted, words: CountWords) {
    val said = if (c.total != null) {
        pluralStringResource(words.of, c.total, c.has, c.total)
    } else {
        pluralStringResource(words.count, c.has, c.has)
    }
    Row(Modifier.label().clearAndSetSemantics { contentDescription = said }, horizontalArrangement = Arrangement.spacedBy(4.bd)) {
        Text("${c.has}", style = FigureText.current, modifier = Modifier.alignByBaseline())
        c.total?.let { Text("/ $it", style = FigureText.current, color = Palette.textDim, modifier = Modifier.alignByBaseline()) }
        Text(
            stringResource(if ((c.total ?: c.has) == 1) words.one else words.more),
            style = FigureName.current,
            color = Palette.textMuted,
            modifier = Modifier.alignByBaseline()
        )
    }
}

/**
 * How many episodes of a season are [unwatched], inside its button after its name: the number in the button's own
 * text [color], on a dot that is a little darker than the button (low contrast, the owner, 2026-12-26). So it reads on
 * a button of any fill, and is not taken for the season's number. Nothing when all are watched.
 */
@Composable
fun UnwatchedDot(unwatched: Int, color: Color, modifier: Modifier = Modifier) {
    if (unwatched <= 0) return
    val said = pluralStringResource(R.plurals.vod_unwatched_count, unwatched, unwatched)
    Text(
        "$unwatched",
        style = FigureText.current,
        color = color,
        maxLines = 1,
        modifier = modifier.clip(CircleShape).background(DotShade).padding(horizontal = 6.bd, vertical = 1.bd)
            .clearAndSetSemantics { contentDescription = said }
    )
}

private val DotShade = Color.Black.copy(alpha = 0.18f)

/**
 * How many of a show's episodes are [unwatched], over a corner of its poster, as Plex shows it (the owner,
 * 2026-12-26). Nothing when all are watched.
 */
@Composable
fun BoxScope.UnwatchedBadge(unwatched: Int) {
    if (unwatched <= 0) return
    val said = pluralStringResource(R.plurals.vod_unwatched_count, unwatched, unwatched)
    Text(
        "$unwatched",
        style = BadgeText.current,
        color = LocalAccent.current.onAccent,
        modifier = Modifier.align(Alignment.TopEnd).padding(6.bd).clip(RoundedCornerShape(7.bd)).background(LocalAccent.current.color)
            .padding(horizontal = 7.bd, vertical = 1.bd).testTag("unwatched-badge").clearAndSetSemantics { contentDescription = said }
    )
}

/** The shape and fill of a label on these rows. */
@Composable
private fun Modifier.label() = clip(RoundedCornerShape(5.bd)).background(Palette.surfaceHigh).padding(horizontal = 8.bd, vertical = 2.bd)

/** The status in a label, with a dot: in the accent while the series goes on or is to come, dim when it is over. */
@Composable
private fun StatusLabel(status: SeriesStatus) {
    val over = status == SeriesStatus.ENDED || status == SeriesStatus.CANCELLED
    val dot = if (over) Palette.textDim else LocalAccent.current.color
    Row(
        Modifier.label(),
        horizontalArrangement = Arrangement.spacedBy(6.bd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.bd).clip(CircleShape).background(dot))
        Text(stringResource(statusName(status)), style = StatusText.current, maxLines = 1)
    }
}

private val FigureText = BoardStyle(12, EXTRA_BOLD)
private val FigureName = BoardStyle(12, BOLD)
private val BadgeText = BoardStyle(13, EXTRA_BOLD)
private val StatusText = BoardStyle(12, EXTRA_BOLD)
