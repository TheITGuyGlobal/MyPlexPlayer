package com.biskyt.myplexplayer.ui.common

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.programmeTitle

/**
 * A channel as a card (on Home and in Search): its logo and name, what's on now and until when, what's next, and how
 * far through it is ([now]: the minute clock). [loader] fetches what's on once the card is shown. With a [category]
 * (Search's cards), the card is wider, and its name stands out over the category (see [FoundName]).
 */
@Composable
fun ChannelCard(
    c: ChannelEntity,
    loader: NowNextLoader,
    now: Long,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    favourite: Boolean = false,
    category: String? = null,
    onClick: () -> Unit
) {
    LaunchedEffect(c.streamId) { loader.request(c.streamId) }
    val nn = loader.entries[c.streamId]
    val ambient = modifier.ambientSource(LocalAmbience.current, AmbientSource.logo(c.logoUrl))
    TvCard(onClick = onClick, onLongClick = onLongClick, modifier = ambient.width(if (category == null) 272.dp else 320.dp), glow = true) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(c.logoUrl, c.name, 64.dp, 38.dp, favourite)
                // Two lines fit beside the logo, so cards keep one height whatever their names.
                val beside = Modifier.padding(start = 10.dp).weight(1f, fill = false)
                if (category == null) Muted(c.name, beside, maxLines = 2) else FoundName(c.name, category, beside)
            }
            Text(
                nn?.now?.let { programmeTitle(it.title) } ?: " ",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Muted(nn?.let { nowLine(it, NowLine.UNTIL_THEN) } ?: stringResource(R.string.common_no_guide))
            ProgressLine(nn?.progress(now) ?: 0f, Modifier.fillMaxWidth())
        }
    }
}

/**
 * The name of a channel found, up to [NAME_LINES] lines of it, and its [category], smaller and dimmer, under it (the
 * owner, 2026-12-23, in MyTVPlayer 1.66.2: the full name must show). A longer name (an event's) scrolls while its card
 * has focus. It takes the height of all the lines whatever the name, so that the cards of a row keep one height. Here
 * a Plex server's one Live TV category has no name, so a blank [category] has no line.
 */
@Composable
private fun FoundName(name: String, category: String, modifier: Modifier) {
    val style = MaterialTheme.typography.titleSmall.let { it.copy(lineHeight = it.fontSize * LINE) }
    val small = MaterialTheme.typography.bodySmall.let { it.copy(lineHeight = it.fontSize * LINE) }
    val height = with(LocalDensity.current) {
        (style.lineHeight * NAME_LINES).toDp() + if (category.isBlank()) 0.dp else small.lineHeight.toDp()
    }
    var cut by remember(name) { mutableStateOf(false) }
    Column(modifier.heightIn(min = height), verticalArrangement = Arrangement.Center) {
        if (cut && LocalCardFocused.current) {
            // Without an end: at rest, the line would show less of the name than the three lines do.
            val scroll = Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = NAME_SPEED)
            Text(name, style = style, maxLines = 1, softWrap = false, modifier = scroll)
        } else {
            Text(
                name,
                style = style,
                maxLines = NAME_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { cut = it.hasVisualOverflow }
            )
        }
        if (category.isNotBlank()) Muted(category, plain = small)
    }
}

/** Enough for 9 of 10 channel names in MyTVPlayer's owner's lists (60 letters). */
private const val NAME_LINES = 3

/** A line's height, as a share of its text's size: the font needs 1.36, and with less, three lines are taller than their share. */
private const val LINE = 1.4f

/** How far a long name moves in a second: twice the usual speed, as an event's name can have over 100 letters. */
private val NAME_SPEED = 60.dp

/** How [nowLine] tells what is on. */
enum class NowLine {
    /** Until when it runs, and what comes then: "Until 21:00, then News" (Home's cards). */
    UNTIL_THEN,

    /** What comes next and when, else until when it runs: "Next 21:00 News" (the TV's channel list). */
    NEXT,

    /** Its title and until when it runs: "News · Until 21:00" (the touch layouts' channel cards). */
    TITLE_UNTIL
}

/** The line about what is on now from [nn], in the [style] given; "No guide" with nothing on now. */
@Composable
fun nowLine(nn: NowNext, style: NowLine): String {
    val on = nn.now ?: return stringResource(R.string.common_no_guide)
    val until = formatTime(on.stopMs)
    val next = nn.next
    return when (style) {
        NowLine.UNTIL_THEN -> next?.let { stringResource(R.string.home_until_then, until, programmeTitle(it.title)) }
            ?: stringResource(R.string.home_until, until)
        NowLine.NEXT -> next?.let { stringResource(R.string.live_next, formatTime(it.startMs), programmeTitle(it.title)) }
            ?: stringResource(R.string.live_until, until)
        NowLine.TITLE_UNTIL -> programmeTitle(on.title) + " · " + stringResource(R.string.live_until, until)
    }
}
