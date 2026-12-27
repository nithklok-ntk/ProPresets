package com.propresets.camera.profiles.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.model.preserveCustomProfileIdentity
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomProfileEditingTest {
    @Test
    fun editKeepsCustomIdentityFavoriteAndCreationTimeAndFactoryRemainsProtected() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "custom-edit-${UUID.randomUUID()}"
        val database = Room.databaseBuilder(context, ProfileDatabase::class.java, databaseName).build()
        try {
            val factory = FactoryProfileCatalog.profiles.first()
            database.profileDao().seedFactoryProfiles(listOf(factory))
            val custom = factory.duplicateAsCustom("custom-${UUID.randomUUID()}", "Editable copy", 100L)
                .copy(isFavorite = true)
            database.profileDao().saveCustomProfile(custom)

            val edited = preserveCustomProfileIdentity(
                original = custom,
                edited = custom.copy(name = "Edited copy", description = "Updated description", isFavorite = false),
                updatedAtEpochMillis = 200L,
            )
            database.profileDao().saveCustomProfile(edited)

            val persisted = requireNotNull(database.profileDao().getProfile(custom.id)).toDomain()
            assertEquals(custom.id, persisted.id)
            assertEquals("Edited copy", persisted.name)
            assertEquals("Updated description", persisted.description)
            assertTrue(persisted.isFavorite)
            assertEquals(100L, persisted.createdAtEpochMillis)
            assertEquals(200L, persisted.updatedAtEpochMillis)

            assertFalse(runCatching {
                factory.copy(isFactory = false, factoryVersion = null, name = "Changed factory")
            }.isSuccess)
            val factoryAttempt = factory.copy(name = "Changed factory")
            assertFalse(runCatching { database.profileDao().saveCustomProfile(factoryAttempt) }.isSuccess)
            assertEquals(factory.name, requireNotNull(database.profileDao().getProfile(factory.id)).toDomain().name)

            val duplicate = custom.duplicateAsCustom("custom-${UUID.randomUUID()}", "Independent copy", 300L)
            assertNotEquals(custom.id, duplicate.id)
            assertFalse(duplicate.isFavorite)
            database.profileDao().saveCustomProfile(duplicate)
            assertEquals(custom.id, requireNotNull(database.profileDao().getProfile(custom.id)).toDomain().id)
            assertEquals(duplicate.name, requireNotNull(database.profileDao().getProfile(duplicate.id)).toDomain().name)
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }
}
