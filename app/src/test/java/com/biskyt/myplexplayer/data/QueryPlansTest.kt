package com.biskyt.myplexplayer.data

import androidx.paging.PagingConfig
import androidx.paging.testing.TestPager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.AppDatabase
import com.biskyt.myplexplayer.testutil.PlainApp
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * How SQLite reads the tables for queries that MyTVPlayer found slow on large playlists (1.64.5: 45,000 channels).
 * SQLite chooses the order and the index itself, and the choice changes with its version: Robolectric's SQLite (3.32)
 * reads the favourites first in any case, and SQLite 3.53 reads every channel first unless the query says the order.
 * So a favourites query must also be written as a CROSS JOIN from the favourites, which fixes the order on every version.
 * Programme search is not checked: each Plex channel has its own guide key, so the plan that reads each channel's
 * programmes from now reads each programme once.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PlainApp::class)
class QueryPlansTest {
    // Room runs a flow's or a page's query on its own threads.
    private val asked: MutableList<Pair<String, List<Any?>>> = CopyOnWriteArrayList()
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryCallback({ sql, args -> if (reads.containsMatchIn(sql)) asked += sql to args }, Runnable::run)
        .build()

    /** A query that reads: it starts with SELECT, or with WITH for one that names its parts first. */
    private val reads = Regex("""^\s*(SELECT|WITH)\b""")

    @After
    fun tearDown() = db.close()

    /** The last query that [block] runs with [table] in it (not Room's own, or a page's count), and its arguments. */
    private fun query(table: String, block: suspend () -> Unit): Pair<String, List<Any?>> {
        asked.clear()
        runBlocking { block() }
        return asked.last { table in it.first && "room_table_modification_log" !in it.first && "COUNT(*)" !in it.first }
    }

    /** The steps of SQLite's plan for [query], in order. */
    private fun plan(query: Pair<String, List<Any?>>): List<String> {
        val (sql, args) = query
        return db.openHelper.readableDatabase.query("EXPLAIN QUERY PLAN $sql", args.toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("detail"))) }
        }
    }

    @Test
    fun `favourite channels are read from the favourites, not from every channel`() {
        val queries = listOf(
            query("favourite") { db.channels().observeFavourites(1, 50).first() },
            query("favourite") { db.channels().idsFavourites(1) },
            query("favourite") { db.channels().launcherMayOpen(1, 2) },
            // The Favourites list.
            query("favourite") { page("") },
            query("favourite") { page("news") },
        )
        for (q in queries) {
            // The order is fixed on every SQLite version.
            assertTrue(q.first, "FROM favourite f CROSS JOIN channel c" in q.first)
            // The first table read is the favourites, then each one's channel by its key. A table read is SEARCH or
            // SCAN ("SEARCH TABLE channel AS c" or, in newer SQLite, "SEARCH c"), but not an EXISTS' "SCAN CONSTANT ROW".
            val steps = plan(q)
            val tables = steps.filter { it.startsWith("SEARCH") || it.startsWith("SCAN") && "CONSTANT ROW" !in it }
            assertTrue(steps.toString(), tables[0].contains(alias("f")))
            assertTrue(steps.toString(), tables[1].contains(alias("c")) && tables[1].contains("streamId=?"))
        }
    }

    /** The first page of the Favourites list, with the search text [q]. */
    private suspend fun page(q: String) = TestPager(PagingConfig(50), db.channels().pageFavourites(1, q)).refresh()

    @Test
    fun `a typed channel number uses the index on the number`() {
        val steps = plan(query("channel") { db.channels().byNumber(1, 101) })
        assertTrue(steps.toString(), steps.first().contains("index_channel_playlistId_number"))
    }

    @Test
    fun `the removed servers that left rows are found in each table's index, not in all its rows`() {
        val steps = plan(query("channel_ids") { db.playlists().deletedWithRows() })
        // Every read of a large table is a search in its index (the least id, then the next id over the last).
        for (table in listOf("channel", "category", "channel_epg_mapping", "movie", "series")) {
            val ofTable = steps.filter { Regex("""(SEARCH|SCAN)( TABLE)? $table\b""").containsMatchIn(it) }
            assertEquals(steps.toString(), 2, ofTable.size)
            assertTrue(steps.toString(), ofTable.all { it.startsWith("SEARCH") && it.contains("INDEX") })
        }
    }

    /** Table alias [name] in a plan step, as old ("TABLE favourite AS f ") and new ("SEARCH f ") SQLite write it. */
    private fun alias(name: String) = Regex("""(AS|SEARCH|SCAN) $name( |$)""")
}
