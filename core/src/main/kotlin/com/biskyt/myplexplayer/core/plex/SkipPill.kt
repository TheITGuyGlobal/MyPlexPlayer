package com.biskyt.myplexplayer.core.plex

/**
 * The Skip pill for [marker]: counting down to an automatic skip ([countdownSec] whole seconds left), or waiting to be
 * pressed (null). [due]: the automatic skip's time has come (no pill: it skips now).
 */
data class SkipPill(val marker: PlexMarker, val countdownSec: Int? = null, val due: Boolean = false)

/**
 * Where playback at [ms] stands with [markers]' intros and credits, having been at [fromMs] a moment before (null: just
 * started). [delaySec] gives each marker's automatic skip delay (null: none, as for a marker already skipped or
 * cancelled). An automatic skip always comes [waitSec] after the marker's start, whatever the delay (markers can be a
 * little early). Its pill shows the delay before that, counting down. It's due only when playback has played on to that
 * moment: one sought into the marker after it gets the pill to press, as without a delay. So does a marker that ends
 * within the wait.
 */
fun skipPill(markers: List<PlexMarker>, ms: Long, fromMs: Long?, waitSec: Int, delaySec: (PlexMarker) -> Int?): SkipPill? =
    markers.firstNotNullOfOrNull { m -> if (m.type in PlexMarker.SKIPPABLE) pillFor(m, ms, fromMs, waitSec, delaySec(m)) else null }

private fun pillFor(m: PlexMarker, ms: Long, fromMs: Long?, waitSec: Int, delaySec: Int?): SkipPill? {
    val skipAt = m.startMs + waitSec * 1000L
    if (delaySec == null || skipAt >= m.endMs) return if (ms >= m.startMs && ms < m.endMs) SkipPill(m) else null
    val pillFrom = skipAt - delaySec * 1000L
    // From skipAt itself too: with no wait, a marker at 0:00 is due once the title that starts there plays.
    val playedOn = fromMs != null && fromMs >= pillFrom - PLAYED_ON_MS && fromMs <= skipAt
    return when {
        ms < pillFrom || ms >= m.endMs -> null
        ms < skipAt -> SkipPill(m, countdownSec = ((skipAt - ms + 999) / 1000).toInt())
        else -> SkipPill(m, due = playedOn)
    }
}

/** How far back the last look may be for playback to count as having played on (the player looks twice a second). */
private const val PLAYED_ON_MS = 1_000L
