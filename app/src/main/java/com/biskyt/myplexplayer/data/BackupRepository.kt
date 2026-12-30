package com.biskyt.myplexplayer.data

import android.database.SQLException
import android.util.Log
import androidx.room.withTransaction
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.data.db.AppDatabase
import com.biskyt.myplexplayer.data.db.CAT_LIVE
import com.biskyt.myplexplayer.data.db.CategoryEntity
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.FavouriteEntity
import com.biskyt.myplexplayer.data.db.KIND_PLEX
import com.biskyt.myplexplayer.data.db.PlaylistEntity
import com.biskyt.myplexplayer.data.db.VodFavouriteEntity
import com.biskyt.myplexplayer.data.db.WatchProgressEntity
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive

/** A file that can't be restored, with a message for the user. */
class BackupException(message: String) : Exception(message)

/**
 * The user's set-up as one JSON document: settings, the Plex sign-in, sources (with their tokens), category and channel
 * choices, favourites, and how far into movies and episodes they got. Downloaded data (channel, movie and series lists, guides)
 * is left out: it is fetched again after a restore.
 */
@Serializable
@Suppress("LongParameterList") // a document: one field per part
class Backup(
    /** Always [APP]: tells a MyPlexPlayer backup from any other JSON file. */
    val app: String,
    val version: Int,
    val createdAt: Long,
    val settings: Settings,
    val playlists: List<PlaylistEntity>,
    val categories: List<CategoryEntity>,
    val channels: List<ChannelEntity>,
    val favourites: List<FavouriteEntity>,
    val vodFavourites: List<VodFavouriteEntity>,
    val progress: List<WatchProgressEntity>,
    /** Null in a backup from 1.23.0 or before. */
    val plexToken: String? = null
) {
    companion object {
        const val APP = "MyPlexPlayer"
        const val VERSION = 1
    }
}

/**
 * Writes and restores backups. Restoring replaces the database's contents in one transaction (a bad file changes
 * nothing), then downloads every playlist and guide again.
 */
@OptIn(ExperimentalSerializationApi::class) // stream encoding and decoding
class BackupRepository(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val sync: SyncManager,
    private val epg: EpgRepository,
    /** After a restore: the restored servers' addresses are checked again (PlexSources.forgetAddressChecks). */
    private val onRestored: () -> Unit = {}
) {
    private val dao = db.backup()
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /** The backup as a file's bytes (small: a few hundred KB even with thousands of hidden channels). */
    suspend fun export(): ByteArray {
        val current = settings.current()
        val backup = db.withTransaction {
            Backup(
                app = Backup.APP,
                version = Backup.VERSION,
                createdAt = System.currentTimeMillis(),
                settings = current,
                playlists = db.playlists().all(),
                categories = dao.categories(),
                channels = dao.channelChoices(),
                favourites = dao.favourites(),
                vodFavourites = dao.vodFavourites(),
                progress = dao.progress(),
                plexToken = settings.plexToken()
            )
        }
        return ByteArrayOutputStream().also { json.encodeToStream(backup, it) }.toByteArray()
    }

    /** Replaces everything from a backup and starts downloading it all again. Returns whether it has any playlists. */
    suspend fun restore(input: InputStream): Boolean {
        val backup = read(input)
        val hasPlaylists = sync.whileIdle {
            apply(backup).also {
                onRestored()
                // The old lists and guides are gone: give their space back before downloading again (optional, so
                // a failure here mustn't fail the restore).
                try {
                    db.compactIfWorthwhile()
                } catch (e: SQLException) {
                    Log.w("Backup", "Couldn't compact the database", e)
                }
            }
        }
        sync.refreshAll()
        return hasPlaylists
    }

    /**
     * Reads and checks a backup file. The header is checked before the rest, so a file from a newer version is
     * reported as such even if its contents have changed shape.
     */
    fun read(input: InputStream): Backup {
        val tree = notABackupUnless { json.decodeFromStream<JsonObject>(input) }
        if (notABackupUnless { tree["app"]?.jsonPrimitive?.content } != Backup.APP) throw BackupException(NOT_A_BACKUP)
        if (notABackupUnless { tree["version"]?.jsonPrimitive?.int ?: 0 } > Backup.VERSION) throw BackupException(NEWER)
        return notABackupUnless { json.decodeFromJsonElement<Backup>(tree) }
    }

    /** SerializationException (not JSON, fields missing or of the wrong type) is an IllegalArgumentException. */
    private inline fun <T> notABackupUnless(block: () -> T): T = try {
        block()
    } catch (e: IllegalArgumentException) {
        throw BackupException(NOT_A_BACKUP).apply { initCause(e) }
    }

    /**
     * The database and settings part of [restore], in one transaction. Returns whether there are any playlists. A
     * source of a kind the app no longer has (an M3U playlist from 0.2.1 or earlier, an Xtream account from 0.5.2 or
     * earlier) is left out, with all it had.
     */
    suspend fun apply(backup: Backup): Boolean {
        val playlists = backup.playlists.filter { it.kind == KIND_PLEX }
        val ids = playlists.mapTo(HashSet()) { it.id }
        db.withTransaction {
            db.clearEveryTable()
            dao.insert(
                // Never downloaded on this TV: zero times make everything refresh straight away.
                playlists.map { it.copy(lastSyncAt = 0) },
                // A backup has no films or series: their categories count none until they are loaded here.
                backup.categories.filter { it.playlistId in ids }.map { if (it.type == CAT_LIVE) it else it.copy(channelCount = 0) },
                backup.channels.filter { it.playlistId in ids },
                backup.favourites.filter { it.playlistId in ids },
                backup.vodFavourites.filter { it.playlistId in ids },
                backup.progress.filter { it.playlistId in ids }
            )
        }
        val active = backup.settings.activePlaylistId.takeIf { it in ids } ?: playlists.firstOrNull()?.id ?: 0
        // Whether this TV shows its cards on its home screen stays (a phone has none, and it is off unless turned on here),
        // and so do this device's layout (a backup from a TV must not give a phone the TV's layout), whether it is full
        // screen, where a phone's picture goes, and the app that plays trailers here (another device has other apps).
        settings.update {
            backup.settings.copy(
                activePlaylistId = active,
                launcherRows = it.launcherRows,
                layout = it.layout,
                picturePlace = it.picturePlace,
                fullScreen = it.fullScreen,
                trailerApp = it.trailerApp
            )
        }
        // This device's own sign-in stays: plex.tv lists a token under the device that made it.
        if (settings.plexToken() == null) backup.plexToken?.let { settings.setPlexToken(it) }
        // The guide went with the rest: open guides read it again.
        epg.reload()
        return ids.isNotEmpty()
    }

    private companion object {
        val NOT_A_BACKUP get() = appString(R.string.settings_backup_not_a_backup)
        val NEWER get() = appString(R.string.settings_backup_newer)
    }
}
