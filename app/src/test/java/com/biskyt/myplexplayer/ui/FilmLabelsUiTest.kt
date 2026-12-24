package com.biskyt.myplexplayer.ui

import androidx.compose.runtime.remember
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.testutil.BoardTitles
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.OnAppBackground
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The TV film page with everything on it, in large text: the buttons stay above the cast (MyTVPlayer 1.67.3, whose
 * FilmLabelsUiTest found that they ended 11 dp below the cast's heading).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class FilmLabelsUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()

    @After
    fun tearDown() = plex.close()

    @Test
    fun `with large text, the buttons stay above the cast`() {
        // The fullest page: a title of two lines, the original title, the scores, a plot that is cut, who made it, the
        // file's labels and the cast.
        val title = "The Long Harbour and the Winter Storms Across the Northern Islands of the Old Fishing Ports"
        plex.movies = listOf(JsonObject(BoardTitles.film(title) + ("summary" to JsonPrimitive("A story. ".repeat(60)))))
        val source = runBlocking { app.container.addSyncedHomePlex(plex) }
        val navigator = navigators.new(Screen.MovieDetails(source, BoardTitles.FILM.toLong()))
        compose.setContent {
            MyPlexTheme(largeText = true) { OnAppBackground { NavHost(remember { navigator }) { ScreenContent(it) } } }
        }
        compose.waitForText("Original title", stepMs = 50)
        compose.waitAdvancingClock(stepMs = 50) {
            compose.onAllNodes(hasText("Cast")).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasTestTag("labels"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val name = compose.onNodeWithText("The Long Harbour and", substring = true).getUnclippedBoundsInRoot()
        assertTrue("the title has two lines", name.bottom - name.top > 80.dp)
        val buttons = compose.onNode(hasText("More…") and hasClickAction()).getUnclippedBoundsInRoot().bottom
        val cast = compose.onNodeWithText("Cast").getUnclippedBoundsInRoot().top
        assertTrue("the buttons end at $buttons, the cast starts at $cast", buttons <= cast)
    }
}
