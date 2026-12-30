package com.biskyt.myplexplayer.ui.player

import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import com.biskyt.myplexplayer.R
import kotlin.math.roundToInt

/** How the picture fills the screen. The fixed shapes fix channels whose picture is flagged with the wrong one. */
enum class PictureMode(@param:StringRes val label: Int, private val shape: Float?) {
    FIT(R.string.player_picture_fit, null),
    ZOOM(R.string.player_picture_zoom, null),
    STRETCH(R.string.player_picture_stretch, null),
    WIDE(R.string.player_picture_wide, 16f / 9),
    STANDARD(R.string.player_picture_standard, 4f / 3);

    val next: PictureMode get() = entries[(ordinal + 1) % entries.size]

    /**
     * The picture's size on a [width] × [height] screen, for a video of [videoAspect] (width over height, null while
     * unknown). Zoom may be larger than the screen (the overflow is cut off).
     */
    fun size(width: Int, height: Int, videoAspect: Float?): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return width.coerceAtLeast(0) to height.coerceAtLeast(0)
        val screen = width.toFloat() / height
        val aspect = shape ?: videoAspect?.takeIf { it > 0f && it.isFinite() } ?: screen
        return when {
            this == STRETCH -> width to height
            // Zoom: cover the screen; the rest: fit inside it.
            (aspect > screen) == (this == ZOOM) -> (height * aspect).roundToInt() to height
            else -> width to (width / aspect).roundToInt()
        }
    }
}

/**
 * Sizes this (the video) to the picture's size for [mode], centred on the screen, or with [top], against its top edge
 * when it is lower than the screen (see PicturePlace; read as it is laid out). [onScreen] keeps it to the part that's
 * on the screen (for what's drawn over a zoomed picture, such as subtitles). With [below], a picture at the top gets
 * room under it too, in the black space, for the subtitles' lines ([LINES_BELOW]).
 */
fun Modifier.picture(
    mode: PictureMode,
    videoSize: Size?,
    onScreen: Boolean = false,
    below: Boolean = false,
    top: () -> Boolean = { false }
): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val aspect = videoSize?.takeIf { it.height > 0f }?.let { it.width / it.height }
    val (fullW, fullH) = mode.size(width, height, aspect)
    val w = if (onScreen) fullW.coerceAtMost(width) else fullW
    val h = if (onScreen) fullH.coerceAtMost(height) else fullH
    val free = height - h
    val atTop = free > 0 && top()
    val room = if (atTop && below) (h * LINES_BELOW).roundToInt().coerceAtMost(free) else 0
    val placeable = measurable.measure(Constraints.fixed(w, h + room))
    layout(width, height) { placeable.place((width - w) / 2, if (atTop) 0 else free / 2) }
}

/**
 * The room for subtitles under a picture at the top, as a part of its height: two lines of the usual size and the space
 * under them. Not all of the black space: the text's size follows its area's height, and it must stay near the picture.
 */
private const val LINES_BELOW = 0.27f

/**
 * Subtitles that can go under the picture: text at the bottom of it, where a stream that chooses no place has it. The
 * formats say this in their own ways: no line (SRT), the last lines counted from the bottom (WebVTT), or a part of the
 * height (0.95 for SSA, 0.85 for the text in MP4 files). Pictures, and text put higher, belong to a place in the picture.
 */
@OptIn(UnstableApi::class)
internal fun canGoBelow(cues: List<Cue>) = cues.all {
    it.bitmap == null &&
        when {
            it.line == Cue.DIMEN_UNSET -> true
            it.lineType == Cue.LINE_TYPE_NUMBER -> it.line < 0 && it.line >= -cues.size
            else -> it.line >= BOTTOM_LINE
        }
}

/** From this part of the picture's height down, text is at its bottom (see [canGoBelow]). */
private const val BOTTOM_LINE = 0.8f

/**
 * The player's subtitles, drawn by Media3's own subtitle view (every format, placed as the stream says, in the TV's
 * caption style): the Compose video surface draws only the video. [modifier] gets whether they can go under the picture
 * (see [canGoBelow]).
 */
@OptIn(UnstableApi::class)
@Composable
fun Subtitles(player: Player, modifier: (below: Boolean) -> Modifier = { Modifier }) = key(player) {
    var below by remember { mutableStateOf(canGoBelow(player.currentCues.cues)) }
    AndroidView(
        factory = { context ->
            val view = SubtitleView(context).apply {
                setUserDefaultStyle()
                setUserDefaultTextSize()
                setCues(player.currentCues.cues)
            }
            // Listening from the start, so no subtitle is missed while the screen settles.
            val listener = object : Player.Listener {
                override fun onCues(cueGroup: CueGroup) {
                    // (With no subtitle, the area stays: the next one is mostly of the same kind.)
                    if (cueGroup.cues.isNotEmpty()) below = canGoBelow(cueGroup.cues)
                    view.setCues(cueGroup.cues)
                }
            }
            player.addListener(listener)
            view.tag = listener
            view
        },
        modifier = modifier(below),
        onRelease = { player.removeListener(it.tag as Player.Listener) }
    )
}
