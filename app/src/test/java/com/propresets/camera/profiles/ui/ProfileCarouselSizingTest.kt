package com.propresets.camera.profiles.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileCarouselSizingTest {
    @Test
    fun emptyAndShortListsAreNotRepeated() {
        assertEquals(0, profileCarouselItemCount(0))
        assertEquals(1, profileCarouselItemCount(1))
        assertEquals(2, profileCarouselItemCount(2))
        assertEquals(0, profileCarouselInitialIndex(1))
        assertEquals(0, profileCarouselInitialIndex(2))
    }

    @Test
    fun listsOfThreeOrMoreHaveEnoughItemsForSeamlessCycling() {
        assertEquals(15, profileCarouselItemCount(3))
        assertEquals(25, profileCarouselItemCount(5))
        assertEquals(6, profileCarouselInitialIndex(3))
        assertEquals(10, profileCarouselInitialIndex(5))
    }
}
