package com.biskyt.myplexplayer.data

import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.PlaylistEntity
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.plexChannel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A removed server goes at once, and its large tables go afterwards in pieces (MyTVPlayer 1.67.1: the page said
 * "Please wait" for a long time). See PlaylistRepository.remove and clearRemains.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class)
class DeletePlaylistTest {
    private val plex = FakePlex()
    private val otherPlex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val db get() = app.container.db
    private var home = 0L
    private var friend = 0L

    @Before
    fun setUp() = runBlocking {
        val c = app.container
        home = c.addSyncedHomePlex(plex)
        // A second server with its own lists and guide, which stay.
        friend = db.playlists().insert(
            PlaylistEntity(name = "Other Plex", server = otherPlex.url, password = FakePlex.SERVER_TOKEN, machineId = "other-plex")
        )
        c.playlists.syncChannels(friend)
        c.vod.sync(c.playlists.get(friend)!!)
        Unit
    }

    @After
    fun tearDown() {
        plex.close()
        otherPlex.close()
    }

    @Test
    fun `a removed server goes at once, and its lists and guide go afterwards in pieces`() = runBlocking {
        val c = app.container
        c.channels.setFavourite(home, plexChannel("1"), true)
        c.vod.setFavourite(home, CAT_MOVIE, 11, true)
        c.settings.update { it.copy(activePlaylistId = home) }
        val guide = db.epg().providerSource(home)!!.id
        val rows = suspend { rowsOf(home) }
        val filled = rows().filterValues { it > 0 }.keys
        assertTrue(rows().toString(), filled.containsAll(listOf("channel", "category", "movie", "series")))
        assertTrue(count("SELECT count(*) FROM programme WHERE sourceId = $guide") > 0)
        val friendsBefore = rowsOf(friend)
        val friendsGuide = db.epg().providerSource(friend)!!.id
        val friendsProgrammes = count("SELECT count(*) FROM programme WHERE sourceId = $friendsGuide")
        assertTrue(friendsBefore.toString(), friendsBefore.filterKeys { it in filled }.all { it.value > 0 } && friendsProgrammes > 0)

        c.playlists.remove(home)
        // The server, and what the user made in it, are gone. The other server is the one in use.
        assertEquals(listOf(friend), c.playlists.allIds())
        assertEquals(friend, c.settings.current().activePlaylistId)
        assertTrue(c.channels.observeFavouriteIds(home).first().isEmpty())
        assertEquals(0, count("SELECT count(*) FROM vod_favourite WHERE playlistId = $home"))
        // Its lists and its guide are still there, for the background.
        assertTrue(rows().filterKeys { it in filled }.all { it.value > 0 })
        assertEquals(listOf(home), db.playlists().deletedWithRows())
        assertEquals(listOf(guide), db.epg().sourcesOfDeleted())
        // A backup made now, and the list of guides, leave out what it left.
        assertTrue(db.backup().categories().none { it.playlistId == home })
        assertTrue(db.backup().channelChoices().none { it.playlistId == home })
        assertTrue(db.epg().observeSources().first().none { it.id == guide })

        // A piece deletes that many rows, and no more.
        val channelsBefore = rows().getValue("channel")
        assertEquals(1, db.playlists().deleteSomeChannels(home, 1))
        assertEquals(channelsBefore - 1, rows().getValue("channel"))

        c.playlists.clearRemains()
        assertTrue(rows().toString(), rows().all { it.value == 0 })
        assertTrue(db.playlists().deletedWithRows().isEmpty())
        assertTrue(db.epg().sourcesOfDeleted().isEmpty())
        assertEquals(null, db.epg().providerSource(home))
        assertEquals(0, count("SELECT count(*) FROM programme WHERE sourceId = $guide"))
        // The other server keeps all its rows and its guide's programmes.
        assertEquals(friendsBefore, rowsOf(friend))
        assertEquals(friendsProgrammes, count("SELECT count(*) FROM programme WHERE sourceId = $friendsGuide"))
    }

    @Test
    fun `a piece deletes nothing of a server that is there`() = runBlocking {
        // As after a backup restored while the rest of a removed server went: the same id, with its rows.
        val guide = db.epg().providerSource(home)!!.id
        val before = rowsOf(home)
        val programmes = count("SELECT count(*) FROM programme WHERE sourceId = $guide")
        assertEquals(0, db.playlists().deleteSomeChannels(home, 100))
        assertEquals(0, db.playlists().deleteSomeCategories(home, 100))
        assertEquals(0, db.playlists().deleteSomeMovies(home, 100))
        assertEquals(0, db.playlists().deleteSomeSeries(home, 100))
        assertEquals(0, db.epg().clearSomeProgrammes(guide, 100))
        app.container.playlists.clearRemains()
        assertEquals(before, rowsOf(home))
        assertEquals(programmes, count("SELECT count(*) FROM programme WHERE sourceId = $guide"))
    }

    private fun count(sql: String): Int = db.openHelper.readableDatabase.query(sql).use { c ->
        c.moveToFirst()
        c.getInt(0)
    }

    /** How many rows a server has in each of its large tables. */
    private fun rowsOf(id: Long) = listOf("channel", "category", "channel_epg_mapping", "movie", "series")
        .associateWith { count("SELECT count(*) FROM $it WHERE playlistId = $id") }
}
