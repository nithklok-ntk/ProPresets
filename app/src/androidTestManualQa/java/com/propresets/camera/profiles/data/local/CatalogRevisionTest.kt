package com.propresets.camera.profiles.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.catalog.ManualCatalogV2Provider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CatalogRevisionTest {
    @Test fun fullCatalogRevisionPreservesUserDataAndStoresEveryVariant() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ProfileDatabase::class.java).build()
        try {
            val catalog = ManualCatalogV2Provider.load(context)
            val dao = db.profileDao()
            // Simulate the previous editorial revision without touching the installed database.
            val previous = catalog.profiles.map { it.copy(factoryVersion = 3, variants = emptyList()) }
            dao.seedFactoryProfiles(previous)
            val favorite = previous.first()
            dao.setFavorite(favorite.id, true)
            val custom = favorite.duplicateAsCustom("custom-migration-test", "Mi perfil", 100)
            dao.saveCustomProfile(custom)
            val storedCustom = requireNotNull(dao.getProfile(custom.id)).toDomain()
            val history = dao.observeProfileVersions(custom.id).first()
            dao.updateFactoryCatalog(catalog.profiles, catalog.revision, catalog.digest)
            val stored = dao.observeProfiles(null, false).first().map { it.toDomain() }.associateBy { it.id }
            assertEquals(349, stored.size)
            assertTrue(requireNotNull(stored[favorite.id]).isFavorite)
            assertEquals(storedCustom.variants, requireNotNull(stored[custom.id]).variants)
            assertEquals(history, dao.observeProfileVersions(custom.id).first())
            assertEquals(1570, catalog.profiles.sumOf { requireNotNull(stored[it.id]).variants.size })
            catalog.profiles.forEach { profile ->
                assertEquals(profile.id, profile.variants, requireNotNull(stored[profile.id]).variants)
            }
            assertEquals(0, dao.updateFactoryCatalog(catalog.profiles, catalog.revision, catalog.digest))
        } finally {
            db.close()
        }
    }

    @Test fun revisionUpdatesFactoryWithoutChangingUserDataAndIsIdempotent() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "catalog-revision-${UUID.randomUUID()}"
        val db = Room.databaseBuilder(context, ProfileDatabase::class.java, name).build()
        try {
            val dao = db.profileDao()
            val old = com.propresets.camera.profiles.catalog.FactoryProfileCatalog.profiles.first()
            dao.seedFactoryProfiles(listOf(old))
            dao.setFavorite(old.id, true)
            val custom = old.duplicateAsCustom("custom-${UUID.randomUUID()}", "Personal", 100)
                .copy(variants = listOf(CaptureVariant("mine", "Mi exposición", "", listOf(
                    ProfileParameter("exposure.iso", ParameterState.MANUAL, ParameterValue.Numeric(125.0, "1")),
                ))))
            dao.saveCustomProfile(custom)
            val updated = old.copy(factoryVersion = 5, name = "Nueva guía")
            dao.updateFactoryCatalog(listOf(updated), 5, "digest-5")
            val stored = requireNotNull(dao.getProfile(old.id)).toDomain()
            assertEquals("Nueva guía", stored.name)
            assertTrue(stored.isFavorite)
            assertEquals(custom.variants, requireNotNull(dao.getProfile(custom.id)).toDomain().variants)
            assertEquals(0, dao.updateFactoryCatalog(listOf(updated), 5, "digest-5"))
            assertTrue(runCatching { dao.updateFactoryCatalog(listOf(updated), 5, "different") }.isFailure)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
