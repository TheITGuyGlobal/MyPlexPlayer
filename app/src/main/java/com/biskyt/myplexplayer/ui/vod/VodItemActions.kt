package com.biskyt.myplexplayer.ui.vod

import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.favouriteAction
import com.biskyt.myplexplayer.ui.common.favouriteLabel
import com.biskyt.myplexplayer.ui.common.markWatched
import com.biskyt.myplexplayer.ui.player.DescribedEpisode
import com.biskyt.myplexplayer.ui.player.episodeDescriptionAction
import com.biskyt.myplexplayer.ui.player.episodeName

// What a film's and an episode's own options are, wherever they are offered: the title's page and a Continue watching
// card on Home (MyTVPlayer 1.39.0, the owner, 2026-11-25). Both places use these functions, so they offer the same.
// Every option is there from the start (the owner, 2026-12-10: the options must not move once the panel shows). One
// whose data has not come yet, or that is not available, is greyed out in its place ([greyedOption]).

/** An option that cannot be used now (its data has not come yet, or it is not available): greyed out in its place. */
fun greyedOption(label: String, help: String? = null): ItemAction.Run = ItemAction.Run(label, help, enabled = false) {}

/**
 * Delete (a [series]' Delete the series), greyed out ([greyedOption]) while the server's answer is not known, or when the
 * server does not allow it.
 */
fun greyedDelete(series: Boolean = false): ItemAction =
    greyedOption(appString(if (series) R.string.vod_delete_series else R.string.vod_delete))

/** "Episode description" for [d] ([open] opens it), greyed out when there is nothing to show yet. */
fun episodeDescriptionOption(d: DescribedEpisode, open: () -> Unit): ItemAction =
    episodeDescriptionAction(d, open) ?: greyedOption(appString(R.string.player_description))

/** The favourite option of a title ([favourite]; null until read: greyed out in its place). */
fun favouriteOption(favourite: Boolean?, setFavourite: (Boolean) -> Unit): ItemAction =
    favourite?.let { favouriteAction(it, setFavourite) } ?: greyedOption(favouriteLabel(false))

/**
 * A film's own options, as its page's More… has them: Watched or Not watched ([watched]; [setWatched]), favourites
 * ([favourite]; null until read: greyed out), then the server's details' options ([titleActions]), then Delete the film
 * called [title] ([delete]; null while not known or when the server does not allow it: greyed out).
 */
@Suppress("LongParameterList") // one for each option
fun filmOwnActions(
    title: String,
    watched: Boolean,
    setWatched: (Boolean) -> Unit,
    favourite: Boolean?,
    setFavourite: (Boolean) -> Unit,
    titleActions: List<ItemAction>,
    delete: (() -> Unit)?
): List<ItemAction> = listOf(
    markWatched(watched, setWatched),
    favouriteOption(favourite, setFavourite),
) + titleActions + (delete?.let { deleteAction(title, it) } ?: greyedDelete())

/**
 * An episode's own options, as its series page's More… has them: its description ([described]; [describe] opens it),
 * its own cast and crew ([showCast]), Watched, unless [finished], or Not watched, if [started] ([setWatched]), and
 * Delete ([delete]; null while not known or when the server does not allow it: greyed out). The description and the
 * cast and crew are greyed out while they are not known.
 */
@Suppress("LongParameterList") // one for each option
fun episodeOwnActions(
    described: DescribedEpisode,
    finished: Boolean,
    started: Boolean,
    describe: () -> Unit,
    showCast: () -> Unit,
    setWatched: (Boolean) -> Unit,
    delete: (() -> Unit)?
): List<ItemAction> = listOfNotNull(
    episodeDescriptionOption(described, describe),
    episodeCastAction(described.extras?.credits, showCast),
    if (!finished) markWatched(false, setWatched) else null,
    if (started) markWatched(true, setWatched) else null,
    delete?.let { deleteAction(episodeName(described.episode), it) } ?: greyedDelete(),
)
