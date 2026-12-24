package com.biskyt.myplexplayer.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrollBarTest {
    @Test
    fun `a list that fits has no bar`() {
        assertNull(scrollThumb(total = 5, shown = 8f, first = 0f, atStart = true, atEnd = true))
        assertNull(scrollThumb(total = 0, shown = 8f, first = 0f, atStart = true, atEnd = true))
    }

    @Test
    fun `the thumb's length is the part of the list in view, and it reaches each end only there`() {
        // 10 of 40 in view, at the start.
        assertEquals(ScrollThumb(0f, 0.25f), scrollThumb(40, 10f, 0f, atStart = true, atEnd = false))
        // Half-way: 15 of the 30 that can be scrolled past.
        assertEquals(ScrollThumb(0.375f, 0.25f), scrollThumb(40, 10f, 15f, atStart = false, atEnd = false))
        // At the end, also when the items' sizes made the count of those in view a little wrong.
        assertEquals(ScrollThumb(0.75f, 0.25f), scrollThumb(40, 10f, 29.2f, atStart = false, atEnd = true))
    }

    @Test
    fun `a very long list keeps a thumb that can be seen`() {
        val thumb = scrollThumb(2_000, 10f, 995f, atStart = false, atEnd = false)!!
        assertEquals(0.08f, thumb.length, 0f)
        assertEquals(0.46f, thumb.start, 0.01f)
    }
}
