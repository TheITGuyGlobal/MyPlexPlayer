package com.biskyt.myplexplayer.data

import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.VodCard
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.ui.common.ratingText
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The server's default rating on posters (MyTVPlayer 1.61.0, the owner, 2026-12-13): read with each card, from the
 * title's own rating, not one of its scores by source.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class)
class PosterRatingTest {
    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var pid = 0L

    /** [title] with the server's own ratings: [audience] and [critic], out of 10. */
    private fun rated(title: JsonObject, audience: Double?, critic: Double?) = JsonObject(
        title + listOfNotNull(audience?.let { "audienceRating" to JsonPrimitive(it) }, critic?.let { "rating" to JsonPrimitive(it) })
    )

    @Before
    fun setUp() = runBlocking<Unit> {
        plex.movies = listOf(
            rated(FakePlex.film("51", "Dune", 2021), audience = 8.1, critic = 8.3),
            // Only a critic's rating: that one.
            rated(FakePlex.film("52", "Paddington 2", 2017), audience = null, critic = 9.9),
            FakePlex.film("53", "Unrated", 2020)
        )
        plex.shows = listOf(rated(FakePlex.show("77", "Line of Duty"), audience = 8.7, critic = null))
        plex.episodes = listOf(FakePlex.episode("77", "Line of Duty", "771", 1, 1, "Episode 1"))
        pid = app.container.addSyncedHomePlex(plex)
    }

    @After
    fun tearDown() = plex.close()

    private suspend fun search(q: String, series: Boolean = false): VodCard =
        (if (series) app.container.db.vod().searchSeries(pid, q, 10) else app.container.db.vod().searchMovies(pid, q, 10)).single()

    @Test
    fun `a film's card has the server's default rating, the audience's first, in search and favourites too`() = runBlocking {
        assertEquals(8.1, search("Dune").rating)
        assertEquals(9.9, search("Paddington").rating)
        assertNull(search("Unrated").rating)
        app.container.vod.setFavourite(pid, CAT_MOVIE, 51, true)
        assertEquals(8.1, app.container.vod.favouriteCard(pid, CAT_MOVIE, 51)?.rating)
    }

    @Test
    fun `a series' card has its rating too`() = runBlocking {
        assertEquals(8.7, search("Line of Duty", series = true).rating)
        app.container.vod.setFavourite(pid, CAT_SERIES, 77, true)
        assertEquals(8.7, app.container.vod.favouriteCard(pid, CAT_SERIES, 77)?.rating)
    }

    @Test
    fun `the badge shows a rating out of 10, with one decimal`() {
        assertEquals("★ 8.1", ratingText(8.1))
        assertEquals("★ 7.0", ratingText(7.0))
        // None for no rating, 0, or a value that is not out of 10.
        listOf(null, 0.0, 2025.0).forEach { assertNull("$it", ratingText(it)) }
    }
}
