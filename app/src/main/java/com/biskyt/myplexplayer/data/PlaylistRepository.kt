package com.biskyt.myplexplayer.data

import androidx.room.withTransaction
import com.biskyt.myplexplayer.core.plex.PlexException
import com.biskyt.myplexplayer.data.db.AppDatabase
import com.biskyt.myplexplayer.data.db.CAT_LIVE
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CategoryEntity
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.ChannelPrefs
import com.biskyt.myplexplayer.data.db.FavouriteEntity
import com.biskyt.myplexplayer.data.db.PlaylistEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield

/**
 * How many days ahead the TV guide goes: as far as Plex's own guide. MyPlexPlayer's own (MyTVPlayer's guide goes
 * three days), read by the guide's screen and its sync.
 */
const val GUIDE_DAYS = 8

/** Sources (Plex servers) and their channels. */
class PlaylistRepository(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val epg: EpgRepository,
    private val categoryStore: CategoryStore,
    private val plex: PlexSources
) {
    private val playlists = db.playlists()
    private val categories = db.categories()
    private val channels = db.channels()

    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlists.observeAll()

    suspend fun get(id: Long): PlaylistEntity? = playlists.get(id)

    suspend fun allIds(): List<Long> = playlists.all().map { it.id }

    /** [id]'s last update was stopped part way: it is due another, made when it is next in use. */
    suspend fun markDue(id: Long) = playlists.setLastSync(id, 0)

    /**
     * Hides a category, as unticking it in Settings › Languages & categories does: its channels (or titles) go now,
     * without downloading anything, and updates leave it out.
     */
    suspend fun hideCategory(cat: CategoryEntity) {
        val categories = db.categories()
        db.withTransaction {
            categories.setIncluded(cat.playlistId, cat.type, listOf(cat.categoryId), false)
            when (cat.type) {
                CAT_LIVE -> db.channels().deleteCategory(cat.playlistId, cat.categoryId)
                CAT_MOVIE -> db.vod().deleteMovieCategory(cat.playlistId, cat.categoryId)
                else -> db.vod().deleteSeriesCategory(cat.playlistId, cat.categoryId)
            }
            categories.refreshCounts(cat.playlistId, cat.type)
        }
    }

    /** Deletes a server and all its data, and waits for it: [remove], then [clearRemains]. */
    suspend fun delete(id: Long) {
        remove(id)
        clearRemains()
    }

    /**
     * Takes a server out of the app, at once (MyTVPlayer 1.67.1: its page said "Please wait" for a long time, while one
     * write deleted every channel, film, series and programme). Only the server itself and what the user made in it go
     * here, which are small. The rest goes in the background ([clearRemains]): the screens read it only with its
     * server, and a backup and the list of guides leave it out (HAS_PLAYLIST and SOURCES_OF_DELETED in Daos.kt).
     */
    suspend fun remove(id: Long) {
        db.withTransaction {
            playlists.deleteFavourites(id)
            playlists.deleteRecents(id)
            playlists.deleteProgress(id)
            playlists.deleteVodFavourites(id)
            playlists.delete(id)
        }
        val next = playlists.all().firstOrNull()?.id ?: 0
        if (settings.current().activePlaylistId == id) settings.update { it.copy(activePlaylistId = next) }
    }

    /** One at a time: a removal and the app's start can both ask. */
    private val clearing = Mutex()

    /**
     * Deletes what removed servers left: their channels, categories, guide matches, films and series, then their own
     * guides. The large tables go in pieces ([PIECE] rows), so that the app's other writes are not held up for long.
     * The app's start asks too: when the app closed before the end, or a sync wrote rows after its server went, the
     * rest goes then. A server's id is never used again (Room's `autoGenerate` is SQLite's AUTOINCREMENT), so a new
     * server cannot get these rows. With nothing left, it is one small read.
     */
    suspend fun clearRemains() = clearing.withLock {
        for (id in playlists.deletedWithRows()) {
            inPieces { playlists.deleteSomeChannels(id, it) }
            inPieces { playlists.deleteSomeMappings(id, it) }
            inPieces { playlists.deleteSomeMovies(id, it) }
            inPieces { playlists.deleteSomeSeries(id, it) }
            inPieces { playlists.deleteSomeCategories(id, it) }
        }
        for (source in db.epg().sourcesOfDeleted()) {
            // Before the guide itself goes in one write (see EpgRepository.removeSource), which is then short.
            inPieces { db.epg().clearSomeProgrammes(source, it) }
            // (Not a guide that a restored backup brought back with its server meanwhile.)
            if (source in db.epg().sourcesOfDeleted()) epg.removeSource(source)
        }
    }

    private suspend inline fun inPieces(delete: (Int) -> Int) {
        while (delete(PIECE) == PIECE) yield()
    }

    /**
     * Whether source [playlistId] has Live TV: its sync found its lineup, which it keeps as its Live TV category (see
     * [syncChannels]). A server without Live TV, or one that refuses it, has none. Before its first sync, not known:
     * true.
     */
    fun observeHasLiveTv(playlistId: Long): Flow<Boolean> =
        combine(db.categories().observeAny(playlistId, CAT_LIVE), db.playlists().observeLastSync(playlistId)) { live, synced ->
            live || (synced ?: 0L) == 0L
        }.distinctUntilChanged()

    /**
     * Downloads a Plex server's Live TV channels, in one list (Plex has no channel groups), then its guide for the next
     * two days: the channel count. A guide that can't be fetched leaves the last one (and says why with the server); a
     * server without Live TV (or that won't share it: a friend's, refusing), no channels and no guide. A
     * server failing for now (starting up, say) leaves the channels as they were; out of reach, the sync fails, as it
     * would for the films.
     */
    suspend fun syncChannels(playlistId: Long, onProgress: (Int) -> Unit = {}): Int {
        val p = playlists.get(playlistId) ?: return 0
        val lineup = try {
            plex.lineup(p)
        } catch (e: PlexException) {
            val refused = e.reason == PlexException.Reason.UNAUTHORIZED || e.code in HTTP_REFUSED
            if (e.reason == PlexException.Reason.UNREACHABLE) throw e
            if (!refused) return 0
            null
        }
        categoryStore.store(p.id, CAT_LIVE, listOfNotNull(lineup?.let { RemoteCategory(PLEX_CHANNELS, "") }))
        val out = ChannelWriter(p.id, onProgress)
        val keys = HashMap<Long, String>() // by stream id
        lineup?.channels.orEmpty().forEachIndexed { i, ch ->
            val key = ch.tuneKey ?: return@forEachIndexed
            val id = plexChannelId(key)
            keys[id] = key
            out.add(
                ChannelEntity(
                    playlistId = p.id, streamId = id, number = ch.number?.substringBefore('.')?.toIntOrNull() ?: (i + 1),
                    name = ch.name, categoryId = PLEX_CHANNELS, logoUrl = ch.thumb?.takeIf { it.startsWith("http") },
                    providerEpgId = key, hidden = out.hidden(id), sortOrder = out.sortOrder(id), syncStamp = out.stamp
                )
            )
        }
        val count = out.finish()
        if (lineup == null) {
            epg.removeGuide(p.id)
        } else {
            val now = System.currentTimeMillis()
            try {
                val guide = plex.guide(p, lineup.live, now - GUIDE_BEFORE_MS, now + GUIDE_AHEAD_MS)
                epg.savePlexGuide(p, keys, plexGuideRows(guide, lineup.channels))
            } catch (e: PlexException) {
                epg.plexGuideFailed(p, e)
            }
            syncFavourites(p)
        }
        return count
    }

    /**
     * The favourite channels are the account's in Plex (which every Plex app shares), in Plex's order: this
     * server's replace what was here (one missing from this sync's lineup keeps its place, shown again once it's
     * back). Unread (out of reach), nothing changes.
     */
    private suspend fun syncFavourites(p: PlaylistEntity) = plex.withFavourites {
        val ids = plex.favouriteChannelKeys(p)?.distinct()?.map(::plexChannelId) ?: return@withFavourites
        val favourites = db.favourites()
        db.withTransaction {
            val here = favourites.all(p.id).sortedBy { it.position }
            if (here.map { it.streamId } == ids) return@withTransaction // as Plex has them: nothing for the lists to redraw
            val added = here.associate { it.streamId to it.addedAt }
            val now = System.currentTimeMillis()
            favourites.clear(p.id)
            favourites.addAll(ids.mapIndexed { i, id -> FavouriteEntity(p.id, id, added[id] ?: now, i + 1L) })
        }
    }

    /**
     * Writes one sync's channels in batches (keeping the user's hidden/order choices), then removes channels the
     * provider no longer lists and updates category counts.
     */
    private inner class ChannelWriter(private val playlistId: Long, onProgress: (Int) -> Unit) {
        val stamp = System.currentTimeMillis()
        private var prefs: Map<Long, ChannelPrefs>? = null
        private val batch = Batch(BATCH, channels::upsert, onProgress)

        private suspend fun prefs() = prefs ?: channels.prefs(playlistId).associateBy { it.streamId }.also { prefs = it }

        suspend fun hidden(id: Long) = prefs()[id]?.hidden ?: false

        suspend fun sortOrder(id: Long) = prefs()[id]?.sortOrder

        suspend fun add(ch: ChannelEntity) = batch.add(ch)

        suspend fun finish(): Int {
            batch.flush()
            db.withTransaction {
                channels.deleteStale(playlistId, stamp)
                categories.refreshCounts(playlistId, CAT_LIVE)
            }
            playlists.setLastSync(playlistId, stamp)
            return batch.count
        }
    }

    companion object {
        private const val BATCH = 500

        /**
         * How many rows of a removed server one write deletes (see [clearRemains]). A larger piece holds the app's other
         * writes for longer. A smaller one tells the lists on screen more often that a table changed.
         */
        private const val PIECE = 5_000

        /** A server's answers that mean it won't give this user Live TV (as a friend's shared server does). */
        private val HTTP_REFUSED = 400..499

        /** A Plex server's one channel list (its category id). */
        const val PLEX_CHANNELS = "plex-live"

        /**
         * The Plex guide is kept from an hour back (what's on now) to as far ahead as the guide goes ([GUIDE_DAYS]),
         * and its last window of 2.5 hours (three hours more): 17 of PlexSources' requests.
         */
        private const val GUIDE_BEFORE_MS = 3_600_000L
        private const val GUIDE_AHEAD_MS = (GUIDE_DAYS * 24 + 3) * 3_600_000L
    }
}
