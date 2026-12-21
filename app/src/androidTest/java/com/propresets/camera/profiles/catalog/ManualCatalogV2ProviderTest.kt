package com.propresets.camera.profiles.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.data.local.toDomain
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.model.duplicateAsCustom
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class ManualCatalogV2ProviderTest {
    @Test
    fun manualAssetLoadsAllStableProfilesGuidesAndImageReferences() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = ManualCatalogV2Provider.load(context)
        val ids = catalog.profiles.map { it.id }

        val assetRoot = JSONObject(context.assets.open("manual-catalog-v2.json").bufferedReader().use { it.readText() })
        assertEquals(assetRoot.getInt("profileCount"), catalog.profiles.size)
        assertEquals(catalog.profiles.size, ids.distinct().size)
        val priorIds = FactoryProfileCatalog.profiles.map { it.id }.toSet()
        assertTrue(ids.toSet().containsAll(priorIds))
        assertEquals(138, ids.toSet().subtract(priorIds).size)
        assertEquals(16, ids.count { it.startsWith("factory.v1f-") })
        assertEquals(ids.toSet(), catalog.guides.keys)
        assertEquals(ids.toSet(), catalog.subcategoryIds.keys)
        val profileRows = assetRoot.getJSONArray("profiles")
        assertTrue((0 until profileRows.length()).all { index ->
            val row = profileRows.getJSONObject(index)
            val decoded = catalog.profiles[index]
            row.getString("id") == decoded.id &&
                row.getString("name") == decoded.name &&
                row.getString("intent") == decoded.intent &&
                row.getString("description") == decoded.description &&
                row.getJSONArray("initialParameters").length() == decoded.parameters.size
        })
        assertTrue(catalog.subcategoryIds.values.all(String::isNotBlank))
        assertEquals(setOf("astronomia", "naturaleza-paisajes", "ciudad-arquitectura", "personas-mascotas", "vehiculos-viajes", "macro-detalles", "creatividad-efectos", "cotidiano-profesional"), catalog.profiles.map { it.categoryId }.toSet())
        assertEquals(15, catalog.profiles.count { it.captureType.name == "SLOW_MOTION" })
        assertEquals(47, catalog.profiles.count { it.captureType.name == "TIME_LAPSE" })
        assertTrue(catalog.profiles.all { it.factoryVersion == 2 && it.parameters.size >= 7 })
        assertTrue(catalog.profiles.all {
            it.name.isNotBlank() && it.intent.isNotBlank() &&
                it.intent != "Usar como referencia y adaptar manualmente a la escena, el equipo y el modo seleccionado."
        })
        val solarEclipse = catalog.profiles.single { it.id == "factory.v1f-eclipse-solar-filtrado" }
        assertTrue(solarEclipse.warnings.any { it.contains("filtro", ignoreCase = true) && it.contains("certificado", ignoreCase = true) })
        assertTrue(catalog.guides.values.all { it.informationalOnly && it.primary.isNotEmpty() })

        assertTrue((0 until profileRows.length()).all { index ->
            profileRows.getJSONObject(index).getJSONObject("image").getString("expectedResourceName").isNotBlank()
        })
    }

    @Test
    fun catalogUpgradeAddsNewProfilesAndPreservesFavoritesCustomHistoryAndIds() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, ProfileDatabase::class.java).build()
        try {
            val dao = database.profileDao()
            val oldCatalog = FactoryProfileCatalog.profiles
            val selectedId = "factory.full-moon"
            val previous = oldCatalog.single { it.id == selectedId }
            dao.seedFactoryProfiles(oldCatalog)
            dao.setFavorite(selectedId, true)

            val custom = previous.duplicateAsCustom("custom.catalog-upgrade", "Mi luna", 10L)
            dao.saveCustomProfile(custom)
            dao.saveCustomProfile(custom.copy(name = "Mi luna editada", updatedAtEpochMillis = 20L))
            val customHistoryBefore = dao.observeProfileVersions(custom.id).first().size

            val update = ManualCatalogV2Provider.load(context).profiles
            dao.seedFactoryProfiles(update)

            val upgraded = requireNotNull(dao.getProfile(selectedId)).toDomain()
            assertEquals(update.size, dao.countProfiles() - 1)
            assertEquals(2, upgraded.factoryVersion)
            assertEquals(true, upgraded.isFavorite)
            assertEquals(update.single { it.id == selectedId }.categoryId, upgraded.categoryId)
            assertEquals(update.single { it.id == selectedId }.parameters, upgraded.parameters)
            assertEquals("Mi luna editada", requireNotNull(dao.getProfile(custom.id)).toDomain().name)
            assertEquals(customHistoryBefore, dao.observeProfileVersions(custom.id).first().size)
        } finally {
            database.close()
        }
    }
}
