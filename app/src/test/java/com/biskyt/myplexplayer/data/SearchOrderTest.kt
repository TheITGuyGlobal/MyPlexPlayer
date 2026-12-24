package com.biskyt.myplexplayer.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.AppDatabase
import com.biskyt.myplexplayer.data.db.ChannelEntity
import com.biskyt.myplexplayer.data.db.MovieEntity
import com.biskyt.myplexplayer.data.db.SeriesEntity
import com.biskyt.myplexplayer.testutil.PlainApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Search shows the closest matches first, 30 of a kind, and more of a kind when asked (as MyTVPlayer 1.65.0). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PlainApp::class)
class SearchOrderTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries().build()
    private val search = SearchRepository(db)

    @After
    fun tearDown() = db.close()

    private fun series(id: Long, title: String) = SeriesEntity(1, id, title, null, "1", null, null, 0, position = id.toInt(), syncStamp = 0)

    private fun movie(id: Long, title: String) =
        MovieEntity(1, id, title, null, "1", null, null, 0, "mkv", position = id.toInt(), syncStamp = 0)

    @Test
    fun `the whole title comes first, then titles that start with the text, then words, then the rest`() = runBlocking {
        // In the server's order, the closest is last.
        db.vod().insertSeries(
            listOf(
                series(1, "Uncisive"),
                series(2, "Agents of NCIS"),
                series(3, "NCIS: Sydney"),
                series(4, "NCIS New Orleans"),
                series(5, "ncis"),
                series(6, "NCIS"),
            )
        )
        db.vod().insertMovies(listOf(movie(1, "The Batman"), movie(2, "Batman"), movie(3, "Batman Begins")))
        val found = search.search(1, "ncis")!!
        assertEquals(
            // Equal matches are in the order of their titles.
            listOf("NCIS", "ncis", "NCIS New Orleans", "NCIS: Sydney", "Agents of NCIS", "Uncisive"),
            found.series.map { it.title }
        )
        assertEquals(listOf("Batman", "Batman Begins", "The Batman"), search.search(1, "batman")!!.movies.map { it.title })
    }

    @Test
    fun `channels are ranked by name, with the channel of a typed number first`() = runBlocking {
        fun channel(id: Long, number: Int, name: String) = ChannelEntity(1, id, number, name, "1", null, null)
        db.channels().upsert(
            listOf(
                channel(1, 1, "Sky Sports News"),
                channel(2, 2, "BBC News"),
                channel(3, 3, "News"),
                channel(4, 4, "News 24"),
                channel(5, 240, "Film 4"),
                channel(6, 24, "Cartoons"),
            )
        )
        // Equal matches stay in the channel list's order.
        assertEquals(listOf("News", "News 24", "Sky Sports News", "BBC News"), search.search(1, "news")!!.channels.map { it.name })
        // Words in the order typed, with a word between them.
        db.channels().upsert(listOf(channel(7, 7, "Sky Sports Tennis"), channel(8, 8, "Tennis Sky")))
        assertEquals(listOf("Sky Sports Tennis"), search.search(1, "sky tennis")!!.channels.map { it.name })
        // The channel numbered 24, then the name with 24 in it, then the number that starts with 24.
        assertEquals(listOf("Cartoons", "News 24", "Film 4"), search.search(1, "24")!!.channels.map { it.name })
    }

    @Test
    fun `each word must be in the name, in the order typed, with anything between them`() = runBlocking {
        db.vod().insertSeries(
            listOf(
                series(1, "Romesh and Rob"),
                series(2, "Rob and Romesh Vs"),
                series(3, "Rob & Romesh"),
                series(4, "Robbie Romeshing"),
                series(5, "Rob")
            )
        )
        // "Rob & Romesh" is the whole text with something between the words; "Robbie Romeshing" only has them inside.
        assertEquals(
            listOf("Rob & Romesh", "Rob and Romesh Vs", "Robbie Romeshing"),
            search.search(1, "rob  romesh")!!.series.map { it.title }
        )
        // A "%" or "_" typed is itself, not "anything".
        assertEquals(emptyList<String>(), search.search(1, "r%b")!!.series.map { it.title })
    }

    @Test
    fun `the limits count the longest word typed, not the words with the spaces between them`() = runBlocking {
        db.vod().insertSeries(listOf(series(1, "Robbie Romeshing")))
        // Words of one letter: too short to search, as "r" is (else nearly every title has an "r" and then another).
        assertEquals(null, search.search(1, "r r"))
        assertEquals(listOf("Robbie Romeshing"), search.search(1, "ro ro")!!.series.map { it.title })
    }

    @Test
    fun `a kind with more than 30 results says so, and More results reads 30 more of that kind only`() = runBlocking {
        db.vod().insertSeries((1L..70L).map { series(it, "Show ${it + 100}") } + series(71, "Other"))
        db.vod().insertMovies((1L..40L).map { movie(it, "Show film $it") })
        val first = search.search(1, "show")!!
        assertEquals(listOf(30, 30), listOf(first.series.size, first.movies.size))
        assertEquals(setOf(SearchKind.SERIES, SearchKind.MOVIES), first.more)

        var limits = SearchLimits().more(SearchKind.SERIES)
        val second = search.more(first, SearchKind.SERIES, SearchRepository.Asked(1, "show", limits))
        assertEquals((101..160).map { "Show $it" }, second.series.map { it.title })
        // The films are as they were, with their "more".
        assertEquals(first.movies, second.movies)
        assertEquals(setOf(SearchKind.SERIES, SearchKind.MOVIES), second.more)

        limits = limits.more(SearchKind.SERIES)
        val third = search.more(second, SearchKind.SERIES, SearchRepository.Asked(1, "show", limits))
        assertEquals(70, third.series.size)
        assertEquals(setOf(SearchKind.MOVIES), third.more)
    }
}
