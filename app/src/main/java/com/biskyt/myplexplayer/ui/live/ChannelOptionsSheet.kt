package com.biskyt.myplexplayer.ui.live

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.data.db.CAT_LIVE
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.ChannelProgramme
import com.biskyt.myplexplayer.data.programmeTitle
import com.biskyt.myplexplayer.ui.common.BoardOption
import com.biskyt.myplexplayer.ui.common.BoardPanel
import com.biskyt.myplexplayer.ui.common.BoardPanelSubtitle
import com.biskyt.myplexplayer.ui.common.BoardPanelTitle
import com.biskyt.myplexplayer.ui.common.ChannelLogo
import com.biskyt.myplexplayer.ui.common.ProgrammeAbout
import com.biskyt.myplexplayer.ui.common.ScheduleList
import com.biskyt.myplexplayer.ui.common.favouriteIcon
import com.biskyt.myplexplayer.ui.common.favouriteLabel
import com.biskyt.myplexplayer.ui.common.formatTime
import com.biskyt.myplexplayer.ui.common.numberLabel
import com.biskyt.myplexplayer.ui.common.rememberDetails
import com.biskyt.myplexplayer.ui.common.rememberFirstFocus
import com.biskyt.myplexplayer.ui.common.rememberSchedule
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.bd

/** Live TV's options for a channel (agreed "LiveMenu" design): [ChannelOptionsPanel], with Live TV's own options. */
@Composable
fun ChannelOptionsSheet(ch: ChannelEntity, vm: LiveViewModel, play: (ChannelEntity) -> Unit) {
    val favourites by vm.favouriteIds.collectAsState()
    val close = vm::closeOptions
    val programme = vm.optionsProgramme
    ChannelOptionsPanel(
        ch,
        favourites?.let { ch.streamId in it },
        { vm.setFavourite(ch, it) },
        { play(ch) },
        close,
        programme,
        // From the channel list, what's on now can be recorded.
        record = programme ?: vm.nowNext.entries[ch.streamId]?.now
    ) {
        BoardOption(
            stringResource(if (vm.guideMode) R.string.live_option_switch_to_list else R.string.live_option_switch_to_grid),
            stringResource(R.string.live_option_switch_help)
        ) {
            close()
            vm.showGuide(!vm.guideMode, moveFocus = true)
        }
        // A touch layout has no way to move it (a TV moves it with the arrows).
        if (vm.canMoveFavourite && LocalFormFactor.current.isTv) {
            BoardOption(stringResource(R.string.common_move)) {
                close()
                vm.mover.start(CAT_LIVE, ch.streamId)
            }
        }
        BoardOption(stringResource(R.string.live_option_hide_channel), stringResource(R.string.live_option_hide_channel_help)) {
            vm.hide(ch)
        }
    }
}

/**
 * The options of channel [ch], and of a [programme] on it with what the guide says about it: the TV guide's and
 * Search's (MyTVPlayer 1.72.0). [record]: the programme that can be recorded. [favourite] is null until read. [more]:
 * the options that only the place that opens it has, last.
 */
@Composable
@Suppress("LongParameterList") // the channel, and what each option does
internal fun ChannelOptionsPanel(
    ch: ChannelEntity,
    favourite: Boolean?,
    setFavourite: (Boolean) -> Unit,
    play: () -> Unit,
    close: () -> Unit,
    programme: ChannelProgramme?,
    record: ChannelProgramme? = programme,
    more: @Composable () -> Unit = {}
) {
    var showGuide by remember { mutableStateOf(false) }
    val details by rememberDetails(ch.playlistId, programme)
    // Shown once the favourites and what the guide says are read (the app's own database), so that nothing moves the
    // options once they show (the owner, 2026-12-10).
    if (favourite == null || programme != null && details == null) return
    // The channel's guide is a list of its own, which does not go in a scrolling column.
    BoardPanel(onDismiss = { if (showGuide) showGuide = false else close() }, scroll = !showGuide) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.bd)) {
            ChannelLogo(ch.logoUrl, ch.name, 72.dp, 44.dp)
            Column(Modifier.padding(start = 14.dp)) {
                BoardPanelTitle(ch.name)
                BoardPanelSubtitle(ch.numberLabel)
            }
        }
        if (programme != null) {
            BoardPanelTitle(programmeTitle(programme.title), small = true)
            BoardPanelSubtitle("${formatTime(programme.startMs)} – ${formatTime(programme.stopMs)}", Modifier.padding(bottom = 4.bd))
            // What the guide says about it, in full (as far as the panel has room, above its options).
            details?.let { ProgrammeAbout(it, maxLines = 5, Modifier.padding(bottom = 4.bd)) }
        }
        if (showGuide) {
            ScheduleList(rememberSchedule(ch.playlistId, ch.streamId), onSelect = {
                close()
                play()
            })
        } else {
            BoardOption(stringResource(R.string.common_watch), modifier = rememberFirstFocus()) {
                close()
                play()
            }
            // MyPlexPlayer's own: recording it with Plex's DVR.
            record?.let { RecordOptions(ch.playlistId, it, close) }
            // As the guide has it: a programme found by Search does not say what kind it is.
            details?.let { FindOption(ch.playlistId, it, close) }
            BoardOption(favouriteLabel(favourite), icon = favouriteIcon(favourite)) { setFavourite(!favourite) }
            BoardOption(stringResource(R.string.live_option_channel_guide), stringResource(R.string.live_option_channel_guide_help)) {
                showGuide = true
            }
            more()
        }
    }
}
