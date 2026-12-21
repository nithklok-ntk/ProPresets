package com.propresets.camera.profiles.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileLibraryOrderingTest {
    @Test
    fun recentProfilesComeFirstAndUnvisitedKeepCatalogOrder() {
        val ordered = orderProfilesByRecency(
            items = listOf("factory-a", "custom-b", "factory-c", "custom-d"),
            idOf = { it },
            recentIds = listOf("custom-d", "factory-a"),
        )

        assertEquals(listOf("custom-d", "factory-a", "custom-b", "factory-c"), ordered)
    }

    @Test
    fun duplicateOrMissingRecentIdsDoNotDuplicateProfiles() {
        val ordered = orderProfilesByRecency(
            items = listOf("a", "b", "c"),
            idOf = { it },
            recentIds = listOf("b", "b", "missing"),
        )

        assertEquals(listOf("b", "a", "c"), ordered)
    }

    @Test
    fun viewingAgainMovesProfileToFrontAndBoundsStoredHistory() {
        assertEquals(listOf("c", "a", "b"), updateRecentProfileIds(listOf("a", "b", "c"), "c"))
        assertEquals(210, updateRecentProfileIds((0..210).map(Int::toString), "new").size)
    }
}
