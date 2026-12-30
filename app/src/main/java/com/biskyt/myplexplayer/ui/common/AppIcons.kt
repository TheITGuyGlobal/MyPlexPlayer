package com.biskyt.myplexplayer.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The handful of icons the app needs, drawn as vectors (a full icon library would bloat the APK). */
object AppIcons {
    /** An icon, filled ([fill]) or drawn with a line; [round] gives a line round corners (the touch layouts' icons). */
    private fun icon(name: String, fill: Boolean, round: Boolean = false, block: PathBuilder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (fill) {
                path(fill = SolidColor(Color.White), pathBuilder = block)
            } else {
                path(
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = 2.2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = if (round) StrokeJoin.Round else StrokeJoin.Miter,
                    pathBuilder = block
                )
            }
        }.build()

    /** The phone's tab bar (the owner, 2026-11-25): a house. */
    val Home = icon("home", false) {
        moveTo(4f, 11f)
        lineTo(12f, 4f)
        lineTo(20f, 11f)
        moveTo(6f, 9.5f)
        verticalLineTo(20f)
        horizontalLineTo(18f)
        verticalLineTo(9.5f)
    }

    /** The phone's tab bar: a TV set. */
    val Tv = icon("tv", false) {
        moveTo(3f, 7f)
        horizontalLineTo(21f)
        verticalLineTo(19f)
        horizontalLineTo(3f)
        close()
        moveTo(8f, 3f)
        lineTo(12f, 7f)
        lineTo(16f, 3f)
    }

    /** The phone's tab bar: a film strip. */
    val Film = icon("film", false) {
        moveTo(4f, 4f)
        horizontalLineTo(20f)
        verticalLineTo(20f)
        horizontalLineTo(4f)
        close()
        moveTo(8f, 4f)
        verticalLineTo(20f)
        moveTo(16f, 4f)
        verticalLineTo(20f)
        moveTo(4f, 12f)
        horizontalLineTo(8f)
        moveTo(16f, 12f)
        horizontalLineTo(20f)
    }

    /** The phone's tab bar: a recording's dot in a ring, for DVR. */
    val Record = icon("record", false) {
        moveTo(21f, 12f)
        arcTo(9f, 9f, 0f, true, true, 3f, 12f)
        arcTo(9f, 9f, 0f, true, true, 21f, 12f)
        moveTo(15f, 12f)
        arcTo(3f, 3f, 0f, true, true, 9f, 12f)
        arcTo(3f, 3f, 0f, true, true, 15f, 12f)
    }

    /** The phone's tab bar: a stack of screens, for series. */
    val Stack = icon("stack", false) {
        moveTo(3f, 8f)
        horizontalLineTo(21f)
        verticalLineTo(20f)
        horizontalLineTo(3f)
        close()
        moveTo(6f, 4f)
        horizontalLineTo(18f)
    }

    val Shield = icon("shield", false) {
        moveTo(12f, 3f)
        lineTo(19f, 6f)
        verticalLineTo(11f)
        curveTo(19f, 15.5f, 16f, 19f, 12f, 21f)
        curveTo(8f, 19f, 5f, 15.5f, 5f, 11f)
        verticalLineTo(6f)
        close()
    }
    val Play = icon("play", true) {
        moveTo(7f, 5f)
        lineTo(19f, 12f)
        lineTo(7f, 19f)
        close()
    }
    val Pause =
        icon("pause", true) {
            moveTo(6f, 5f)
            horizontalLineTo(10f)
            verticalLineTo(19f)
            horizontalLineTo(6f)
            close()
            moveTo(14f, 5f)
            horizontalLineTo(18f)
            verticalLineTo(19f)
            horizontalLineTo(14f)
            close()
        }
    val Stop = icon("stop", true) {
        moveTo(6f, 6f)
        horizontalLineTo(18f)
        verticalLineTo(18f)
        horizontalLineTo(6f)
        close()
    }
    val Rewind =
        icon("rewind", true) {
            moveTo(11f, 6f)
            lineTo(4f, 12f)
            lineTo(11f, 18f)
            close()
            moveTo(20f, 6f)
            lineTo(13f, 12f)
            lineTo(20f, 18f)
            close()
        }
    val Forward =
        icon("forward", true) {
            moveTo(13f, 6f)
            lineTo(20f, 12f)
            lineTo(13f, 18f)
            close()
            moveTo(4f, 6f)
            lineTo(11f, 12f)
            lineTo(4f, 18f)
            close()
        }
    val Back = icon("back", false) {
        moveTo(19f, 12f)
        horizontalLineTo(5f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
    }
    val Search = icon("search", false) {
        moveTo(18f, 11f)
        arcTo(7f, 7f, 0f, true, true, 4f, 11f)
        arcTo(7f, 7f, 0f, true, true, 18f, 11f)
        moveTo(16f, 16f)
        lineTo(20f, 20f)
    }
    private val heart: PathBuilder.() -> Unit = {
        moveTo(12f, 20f)
        curveTo(12f, 20f, 4f, 15f, 4f, 9.5f)
        curveTo(4f, 7f, 6f, 5f, 8.5f, 5f)
        curveTo(10f, 5f, 11.3f, 5.8f, 12f, 7f)
        curveTo(12.7f, 5.8f, 14f, 5f, 15.5f, 5f)
        curveTo(18f, 5f, 20f, 7f, 20f, 9.5f)
        curveTo(20f, 15f, 12f, 20f, 12f, 20f)
        close()
    }
    val Heart = icon("heart", true, block = heart)

    /** The heart's outline: not a favourite (yet). */
    val HeartOutline = icon("heart-outline", false, block = heart)

    /** A tick: done. */
    val Tick = icon("tick", false) {
        moveTo(20f, 6f)
        lineTo(9f, 17f)
        lineTo(4f, 12f)
    }

    /** A cup of coffee (Ko-fi's "buy me a coffee"). */
    val Cup = icon("cup", false) {
        moveTo(4f, 9f)
        horizontalLineTo(16f)
        verticalLineTo(14f)
        curveTo(16f, 17.3f, 13.3f, 20f, 10f, 20f)
        curveTo(6.7f, 20f, 4f, 17.3f, 4f, 14f)
        close()
        moveTo(16f, 10.5f)
        horizontalLineTo(17.5f)
        curveTo(19f, 10.5f, 20.2f, 11.7f, 20.2f, 13.2f)
        curveTo(20.2f, 14.7f, 19f, 15.9f, 17.5f, 15.9f)
        horizontalLineTo(16f)
        moveTo(8f, 3.5f)
        verticalLineTo(5.5f)
        moveTo(12f, 3.5f)
        verticalLineTo(5.5f)
    }

    val Guide =
        icon("guide", false) {
            moveTo(4f, 6f)
            horizontalLineTo(20f)
            moveTo(4f, 12f)
            horizontalLineTo(20f)
            moveTo(4f, 18f)
            horizontalLineTo(14f)
        }
    val Filter =
        icon("filter", false) {
            moveTo(4f, 6f)
            horizontalLineTo(20f)
            moveTo(7f, 12f)
            horizontalLineTo(17f)
            moveTo(10f, 18f)
            horizontalLineTo(14f)
        }

    /** A cog: eight teeth around a ring, with a hole in the middle. */
    val Settings = icon("settings", false) {
        val teeth = 8
        val step = 2 * PI / teeth
        fun point(angle: Double, r: Float) = (12 + r * cos(angle)).toFloat() to (12 + r * sin(angle)).toFloat()
        for (i in 0 until teeth) {
            val a = i * step
            // Root, up the tooth's side, across its top, down the other side.
            val corners = listOf(a - step * 0.32 to 7.2f, a - step * 0.18 to 9.6f, a + step * 0.18 to 9.6f, a + step * 0.32 to 7.2f)
            corners.forEachIndexed { k, (angle, r) ->
                val (x, y) = point(angle, r)
                if (i == 0 && k == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        close()
        moveTo(15f, 12f)
        arcTo(3f, 3f, 0f, true, true, 9f, 12f)
        arcTo(3f, 3f, 0f, true, true, 15f, 12f)
    }

    // The touch layouts' icons (the owner, 2026-11-25), as the mock-up draws them.

    /** An arrow turning back round a circle: skip back in the player, and Restart on the film page. */
    val SkipBack = icon("skip_back", false, round = true) {
        moveTo(3f, 12f)
        arcToRelative(9f, 9f, 0f, true, false, 3f, -6.7f)
        lineTo(3f, 8f)
        moveTo(3f, 3f)
        verticalLineToRelative(5f)
        horizontalLineToRelative(5f)
    }

    /** An arrow turning forward round a circle. */
    val SkipForward = icon("skip_forward", false, round = true) {
        moveTo(21f, 12f)
        arcToRelative(9f, 9f, 0f, true, true, -3f, -6.7f)
        lineTo(21f, 8f)
        moveTo(21f, 3f)
        verticalLineToRelative(5f)
        horizontalLineToRelative(-5f)
    }

    /** A chevron up: the channel before. */
    val ChannelUp = icon("channel_up", false, round = true) {
        moveTo(6f, 15f)
        lineTo(12f, 9f)
        lineTo(18f, 15f)
    }

    /** A chevron down: the next channel. */
    val ChannelDown = icon("channel_down", false, round = true) {
        moveTo(6f, 9f)
        lineTo(12f, 15f)
        lineTo(18f, 9f)
    }

    /** A screen with a play mark in it. */
    val Trailer = icon("trailer", false, round = true) {
        moveTo(3f, 5f)
        horizontalLineTo(21f)
        verticalLineTo(19f)
        horizontalLineTo(3f)
        close()
        moveTo(10f, 9f)
        lineTo(15f, 12f)
        lineTo(10f, 15f)
        close()
    }

    /** Three dots. */
    val More = icon("more", true) {
        for (x in listOf(5f, 12f, 19f)) {
            moveTo(x + 2f, 12f)
            arcTo(2f, 2f, 0f, true, true, x - 2f, 12f)
            arcTo(2f, 2f, 0f, true, true, x + 2f, 12f)
        }
    }
}
