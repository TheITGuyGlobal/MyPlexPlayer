package com.biskyt.myplexplayer.ui.common

import com.biskyt.myplexplayer.testutil.PlainApp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every menu's favourite option has the heart, filled for a favourite (the owner, 2026-11-22; MyTVPlayer 1.30.0). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PlainApp::class)
class FavouriteActionTest {
    @Test
    fun `the option has the heart, filled for a favourite`() {
        assertEquals(AppIcons.HeartOutline, favouriteAction(favourite = false) {}.icon)
        assertEquals(AppIcons.Heart, favouriteAction(favourite = true) {}.icon)
    }

    @Test
    fun `the option says what it does, and does it`() {
        var set: Boolean? = null
        val remove = favouriteAction(favourite = true) { set = it }
        assertEquals("Remove from favourites", remove.label)
        remove.run()
        assertEquals(false, set)
    }
}
