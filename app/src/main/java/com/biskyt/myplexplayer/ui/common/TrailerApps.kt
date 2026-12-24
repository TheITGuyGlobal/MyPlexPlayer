package com.biskyt.myplexplayer.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.biskyt.myplexplayer.core.tmdb.TmdbVideo
import com.biskyt.myplexplayer.data.TrailerApp

/** The YouTube app on a TV, on a Fire TV and on a phone, and SmartTube's two versions. */
private const val YOUTUBE_TV = "com.google.android.youtube.tv"
private const val YOUTUBE_FIRE_TV = "com.amazon.firetv.youtube"
private const val YOUTUBE_PHONE = "com.google.android.youtube"
private const val SMARTTUBE = "org.smarttube.stable"
private const val SMARTTUBE_BETA = "org.smarttube.beta"

/**
 * The ways to play the trailer at [url] in the app chosen in Settings ([app]), in the order to try them: none for the
 * system's own choice, which [openTrailer] tries after these. Only a YouTube trailer goes to a named app.
 *
 * SmartTube plays it incognito (the owner, 2026-12-23: "always, if the app supports it"), so it is not in the YouTube
 * history, and closes at its end. Both extras must be Booleans with these exact names. "&t=1s" starts it from its
 * beginning: SmartTube otherwise goes on from its saved place, and ignores a time of 0. The YouTube app has no such
 * extra, so a trailer played there is in the history.
 */
internal fun trailerIntents(url: String, app: TrailerApp): List<Intent> {
    fun view(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    fun smartTube(packageName: String) = view("$url&t=1s").setPackage(packageName)
        .putExtra("INCOGNITO_INTENT", true)
        .putExtra("finish_on_ended", true)
    if (!url.startsWith(TmdbVideo.youTubePage(""))) return emptyList()
    return when (app) {
        TrailerApp.SYSTEM -> emptyList()
        TrailerApp.YOUTUBE -> listOf(YOUTUBE_TV, YOUTUBE_FIRE_TV, YOUTUBE_PHONE).map { view(url).setPackage(it) }
        // The version chosen, then the other one: it also plays incognito, which the system's way does not.
        TrailerApp.SMARTTUBE -> listOf(smartTube(SMARTTUBE), smartTube(SMARTTUBE_BETA))
        TrailerApp.SMARTTUBE_BETA -> listOf(smartTube(SMARTTUBE_BETA), smartTube(SMARTTUBE))
    }
}

/**
 * Plays the trailer at [url] with [app], else as the system does (the app is not installed). What went wrong, for the
 * user, if nothing could open it (see [openLink]).
 */
fun openTrailer(context: Context, url: String, app: TrailerApp, start: (Intent) -> Unit = context::startActivity): String? {
    for (way in trailerIntents(url, app)) {
        try {
            start(way)
            return null
        } catch (_: ActivityNotFoundException) {
            // Not installed: the next way.
        } catch (_: SecurityException) {
            // Its player is not open to other apps (an old version): the next way.
        }
    }
    return openLink(context, url, start)
}
