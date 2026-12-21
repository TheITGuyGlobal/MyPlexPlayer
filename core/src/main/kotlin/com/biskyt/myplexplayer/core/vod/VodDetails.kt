package com.biskyt.myplexplayer.core.vod

import com.biskyt.myplexplayer.core.plex.PlexMediaInfo
import com.biskyt.myplexplayer.core.plex.PlexTrailer
import com.biskyt.myplexplayer.core.plex.Score
import com.biskyt.myplexplayer.core.plex.TitleLink
import java.time.LocalDate

/** What a details page shows for a movie or series. Any field may be missing: servers fill them unevenly. */
data class VodDetails(
    val plot: String?,
    val year: Int?,
    val durationSec: Int?,
    val backdropUrl: String?,
    val posterUrl: String?,
    /** Out of 10. */
    val rating: Double?,
    /** As shown ("15"), without Plex's country ([com.biskyt.myplexplayer.core.plex.ageRating]). */
    val contentRating: String? = null,
    /** Review scores by source, in the order shown. */
    val scores: List<Score> = emptyList(),
    val genres: List<String> = emptyList(),
    /** Who directed and wrote it, with no [CastMember.role] (the app names their job). */
    val directors: List<CastMember> = emptyList(),
    val writers: List<CastMember> = emptyList(),
    val producers: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val collections: List<String> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val studio: String? = null,
    val originalTitle: String? = null,
    /** "2019-03-14". */
    val released: String? = null,
    /** When it came to the server, in seconds since 1970. */
    val addedAt: Long? = null,
    val links: List<TitleLink> = emptyList(),
    /** A film's file; null for a series (each episode has its own). */
    val media: PlexMediaInfo? = null,
    /** The id of its trailer on the server, if it has one. */
    val trailer: Long? = null,
    /** Its trailers and teasers on the server, [trailer] first (for Other trailers). */
    val trailers: List<PlexTrailer> = emptyList(),
    /** Its id on TMDB, from the server's `tmdb://` guid; null when the server gives none. */
    val tmdbId: Int? = null,
    /** Its id on Plex's Discover service: the end of its `plex://` guid. Null when the server gives none. */
    val discoverId: String? = null,
)

/**
 * An actor and the part played, or someone of the crew. [photoUrl] is loaded only where the cast is shown. [id] is the
 * person's id on the server and [tagKey] on Plex's Discover service: their page needs [id]. If [id] is null, the page does not open.
 */
data class CastMember(val name: String, val role: String?, val photoUrl: String?, val id: Long? = null, val tagKey: String? = null)

/**
 * A season; [name] is the server's, null when it gives none (the app then names it by [number]). [key] is its
 * ratingKey on the server (marking it watched marks all its episodes), null when the server gave none.
 */
data class SeasonInfo(val number: Int, val name: String?, val year: Int? = null, val posterUrl: String? = null, val key: Long? = null)

data class EpisodeInfo(
    val id: Long,
    val season: Int,
    val number: Int,
    /** The server's title; blank when it gave none (the app then names it, see episodeTitle). */
    val title: String,
    val extension: String,
    val plot: String?,
    val durationSec: Int?,
    val imageUrl: String?,
    /** What its file is ("1080p", "Dolby Digital 5.1"), shown while it has focus. */
    val badges: List<String> = emptyList(),
    /** When it was first shown, if the server says. */
    val airDate: LocalDate? = null,
)

data class SeriesDetails(val info: VodDetails, val seasons: List<SeasonInfo>, val episodes: List<EpisodeInfo>)
