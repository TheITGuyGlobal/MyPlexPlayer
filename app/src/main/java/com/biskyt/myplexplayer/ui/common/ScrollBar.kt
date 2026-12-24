package com.biskyt.myplexplayer.ui.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.biskyt.myplexplayer.ui.theme.Palette

/** Where a scroll bar's thumb is, as parts of the bar's length: its [start] and its [length], each from 0 to 1. */
internal data class ScrollThumb(val start: Float, val length: Float)

/**
 * The thumb for a list of [total] items of which about [shown] fit, scrolled to [first] (the first item in view, with
 * the part of it that is above the view). Null when everything fits: no bar then.
 */
internal fun scrollThumb(total: Int, shown: Float, first: Float, atStart: Boolean, atEnd: Boolean): ScrollThumb? {
    if (total <= 0 || shown <= 0f || (atStart && atEnd)) return null
    val length = (shown / total).coerceIn(MIN_THUMB, 1f)
    // The ends are exact, whatever the items' sizes: the thumb touches an end only when the list is at it.
    val scrolled = when {
        atStart -> 0f
        atEnd -> 1f
        else -> (first / (total - shown).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }
    return ScrollThumb(scrolled * (1f - length), length)
}

/**
 * A scroll bar down the right edge of a list (the owner, 2026-12-23: it shows how long the list is). It is always
 * there while the list does not fit, takes no focus, and is drawn over the list's right edge: leave room for it.
 */
fun Modifier.scrollBar(state: LazyListState): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return@drawWithContent
    // The items in view, with the gaps between them: how many fit is the view's length over one item's.
    val span = (visible.last().offset + visible.last().size - visible.first().offset).toFloat() / visible.size
    val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val first = visible.first()
    val above = ((info.viewportStartOffset - first.offset) / first.size.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val thumb = scrollThumb(
        info.totalItemsCount,
        if (span > 0f) viewport / span else 0f,
        first.index + above,
        atStart = !state.canScrollBackward,
        atEnd = !state.canScrollForward
    ) ?: return@drawWithContent
    val width = BAR_WIDTH.toPx()
    val x = size.width - width - BAR_INSET.toPx()
    val radius = CornerRadius(width / 2)
    drawRoundRect(Palette.textDim.copy(alpha = TRACK_ALPHA), Offset(x, 0f), Size(width, size.height), radius)
    drawRoundRect(Palette.textDim, Offset(x, thumb.start * size.height), Size(width, thumb.length * size.height), radius)
}

/** The room to leave at a list's right edge for its [scrollBar]. */
val SCROLL_BAR_ROOM = 12.dp

private val BAR_WIDTH = 4.dp
private val BAR_INSET = 2.dp
private const val TRACK_ALPHA = 0.25f

/** The shortest thumb, as a part of the bar: it stays easy to see in a very long list. */
private const val MIN_THUMB = 0.08f
