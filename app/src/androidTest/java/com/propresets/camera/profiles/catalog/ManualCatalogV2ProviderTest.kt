package com.propresets.camera.profiles.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import com.propresets.camera.profiles.data.local.ProfileDatabase
import com.propresets.camera.profiles.data.local.toDomain
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.model.duplicateAsCustom
import com.propresets.camera.profiles.data.transfer.ProfileTransferCodec
import com.propresets.camera.profiles.ui.indexCatalogProfiles
import com.propresets.camera.profiles.ui.filterIndexedCatalog
import com.propresets.camera.profiles.ui.catalogSearchScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import android.util.Log
import kotlin.system.measureNanoTime
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ManualCatalogV2ProviderTest {
    @Test
    fun catalogSearchReportsComparableLegacyAndRankedSearchTimings() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = ManualCatalogV2Provider.load(context)
        val startedLegacyIndex = System.nanoTime()
        val legacyIndex = catalog.profiles.map { profile ->
            listOf(
                profile.name, profile.description, profile.categoryId, profile.modality.name,
                profile.captureType.name, profile.intent, catalog.subcategoryIds[profile.id].orEmpty(),
                profile.lensRecommendation.orEmpty(),
                profile.accessories.flatMap { listOf(it.name, it.brand, it.model, it.recommendedPhoneLens, it.observations) }.joinToString(" "),
                profile.tags.joinToString(" "), profile.recommendedConditions.joinToString(" "),
            ).joinToString(" ").lowercase(Locale.ROOT)
        }
        val legacyIndexNanos = System.nanoTime() - startedLegacyIndex
        val newIndexStarted = System.nanoTime()
        val newIndex = indexCatalogProfiles(catalog.profiles, catalog.subcategoryIds)
        val newIndexNanos = System.nanoTime() - newIndexStarted
        val queries = listOf("luna llena", "mascotas", "retrato", "video", "macro")
        fun legacy(query: String) = legacyIndex.filter { it.contains(query.lowercase(Locale.ROOT)) }
        fun current(query: String) = filterIndexedCatalog(newIndex, query, "all", "all")
        queries.forEach { query ->
            assertTrue("Current search should execute for '$query'", current(query).isNotEmpty())
        }
        repeat(10) { queries.forEach { legacy(it); current(it) } } // warm-up
        val oldSamples = mutableListOf<Long>()
        val newSamples = mutableListOf<Long>()
        repeat(60) {
            val query = queries[it % queries.size]
            oldSamples += measureNanoTime { legacy(query) }
            newSamples += measureNanoTime { current(query) }
        }
        fun summary(samples: List<Long>): String {
            val ordered = samples.sorted()
            val medianNanos = (ordered[ordered.size / 2 - 1] + ordered[ordered.size / 2]) / 2
            val p95Nanos = ordered[(ordered.size * 0.95).toInt().coerceAtMost(ordered.lastIndex)]
            return "medianMs=${medianNanos / 1_000_000.0},p95Ms=${p95Nanos / 1_000_000.0},maxMs=${ordered.last() / 1_000_000.0}"
        }
        Log.i(
            "CatalogSearchPerf",
            "profiles=${catalog.profiles.size},queries=${queries.size},samples=${oldSamples.size},legacyIndexMs=${legacyIndexNanos / 1_000_000.0},rankedIndexMs=${newIndexNanos / 1_000_000.0},legacy=${summary(oldSamples)},ranked=${summary(newSamples)}",
        )
        Unit
    }

    @Test
    fun catalogSearchNormalizesAccentsRanksNamesAndAvoidsBroadPeopleCategoryMatches() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = ManualCatalogV2Provider.load(context)
        assertEquals(348, catalog.profiles.size)
        val index = indexCatalogProfiles(catalog.profiles, catalog.subcategoryIds)
        fun search(query: String, category: String = "all", include: (com.propresets.camera.profiles.model.PhotoProfile) -> Boolean = { true }) =
            filterIndexedCatalog(index, query, category, "all", include)

        assertEquals(348, search("").size)
        assertEquals(search("mascotas").map { it.id }, search("MASCOTAS").map { it.id })
        val pets = search("mascotas")
        assertTrue(pets.any { it.id == "factory.pets" })
        assertTrue(pets.any { it.id == "factory.video-pets" })
        assertTrue("Generic selfie profiles must not match only because the broad category contains Mascotas", pets.none {
            it.name.startsWith("Selfie", ignoreCase = true) && !it.name.contains("mascota", ignoreCase = true)
        })
        val petsAndVideo = search("video mascotas")
        assertTrue(petsAndVideo.any { it.id == "factory.video-pets" })
        assertTrue("The broad people category must not make unrelated video selfies match a pet query", petsAndVideo.none {
            it.name.startsWith("Selfie", ignoreCase = true) && !it.name.contains("mascota", ignoreCase = true)
        })
        assertEquals(search("libelula").map { it.id }, search("LIBÉLULA").map { it.id })
        assertEquals(search("via lactea").map { it.id }, search("VÍA LÁCTEA").map { it.id })
        assertTrue(search("libelula").any { it.id == "factory.v1f-libelula-en-vuelo" })
        val globalScope = catalogSearchScope("libelula", "astronomy", "luna")
        assertEquals("all", globalScope.categoryId)
        assertEquals("all", globalScope.subcategoryId)
        assertTrue(filterIndexedCatalog(index, "libelula", globalScope.categoryId, globalScope.subcategoryId)
            .any { it.id == "factory.v1f-libelula-en-vuelo" })
        val browseScope = catalogSearchScope("   ", "astronomy", "luna")
        assertEquals("astronomy", browseScope.categoryId)
        assertEquals("luna", browseScope.subcategoryId)
        assertTrue(search("via lactea").any { it.id == "factory.milky-way" })
        assertTrue(search("vía láctea").any { it.id == "factory.tl-milky-way" })
        assertTrue(search("luna llena").any { it.id == "factory.full-moon" })
        assertTrue(search("camara lenta").isNotEmpty())
        assertTrue(search("camara lenta").all { it.captureType.name == "SLOW_MOTION" })
        assertTrue(search("motocicleta").any { it.id == "factory.motorcycle-photography" })
        assertTrue(search("retrato nocturno").any { it.id == "factory.night-portrait" })
        assertTrue(search("nieve     ").any { it.id == "factory.video-snow" })
        assertTrue(search("esto no existe 123").isEmpty())
        assertTrue(search("luna llena").all { it.name.contains("luna", ignoreCase = true) })
        assertTrue(search("mascotas", include = { it.isFavorite }).isEmpty())
        assertTrue(search("mascotas", category = "vehicles-travel").isEmpty())
        val favoritePet = catalog.profiles.single { it.id == "factory.pets" }.copy(isFavorite = true)
        val withFavoritePet = indexCatalogProfiles(
            catalog.profiles.map { if (it.id == favoritePet.id) favoritePet else it },
            catalog.subcategoryIds,
        )
        val favoriteResults = filterIndexedCatalog(withFavoritePet, "mascotas", "all", "all") { it.isFavorite }
        assertEquals(listOf(favoritePet.id), favoriteResults.map { it.id })

        val source = catalog.profiles.single { it.id == "factory.full-moon" }
        val custom = source.duplicateAsCustom("custom.search-import", "Mascota importada", 100L)
        val imported = ProfileTransferCodec.decode(ProfileTransferCodec.encode(listOf(custom))).single()
        val withCustom = indexCatalogProfiles(catalog.profiles + imported, catalog.subcategoryIds)
        assertTrue(filterIndexedCatalog(withCustom, "mascota importada", "all", "all").any { it.id == imported.id })
        val edited = imported.copy(name = "Libélula editada")
        val afterEdit = indexCatalogProfiles(catalog.profiles + edited, catalog.subcategoryIds)
        assertTrue(filterIndexedCatalog(afterEdit, "libelula editada", "all", "all").any { it.id == edited.id })
        val afterDelete = indexCatalogProfiles(catalog.profiles, catalog.subcategoryIds)
        assertTrue(filterIndexedCatalog(afterDelete, "libelula editada", "all", "all").isEmpty())
    }

    @Test
    fun manualAssetLoadsAllStableProfilesGuidesAndImageReferences() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = ManualCatalogV2Provider.load(context)
        val ids = catalog.profiles.map { it.id }

        val assetRoot = JSONObject(context.assets.open("manual-catalog-v2.json").bufferedReader().use { it.readText() })
        assertEquals(3, assetRoot.getInt("schemaVersion"))
        assertEquals(1, assetRoot.getInt("photographicKnowledgeContractVersion"))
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
        assertTrue(catalog.profiles.all { it.factoryVersion == 3 && it.parameters.size >= 7 })
        assertEquals(47, catalog.profiles.count { profile -> profile.parameters.any { it.key == "time_lapse.speed" } })
        assertTrue((0 until profileRows.length()).all { index ->
            val row = profileRows.getJSONObject(index)
            val parameterKeys = catalog.profiles[index].parameters.map { it.key }.toSet()
            val knowledge = row.getJSONObject("photographicKnowledge")
            knowledge.getInt("contractVersion") == 1 &&
                knowledge.getJSONObject("context").getString("basis") == "EDITORIAL_PROFILE_TARGET_NOT_MEASURED_CAPTURE_CONTEXT" &&
                knowledge.getJSONArray("parameters").length() == parameterKeys.size &&
                knowledge.getJSONArray("rules").length() >= parameterKeys.size &&
                (0 until knowledge.getJSONArray("parameters").length()).all { parameterIndex ->
                    val item = knowledge.getJSONArray("parameters").getJSONObject(parameterIndex)
                    item.getString("parameterKey") in parameterKeys && item.getString("operation") == "DISPLAY_ONLY"
                }
        })
        assertTrue(catalog.profiles.all {
            it.name.isNotBlank() && it.intent.isNotBlank() &&
                it.intent != "Usar como referencia y adaptar manualmente a la escena, el equipo y el modo seleccionado."
        })
        val solarEclipse = catalog.profiles.single { it.id == "factory.v1f-eclipse-solar-filtrado" }
        assertTrue(solarEclipse.warnings.any { it.contains("filtro", ignoreCase = true) && it.contains("certificado", ignoreCase = true) })
        val moon = catalog.profiles.single { it.id == "factory.full-moon" }
        assertEquals(0.001, (moon.parameters.single { it.key == "exposure.shutter_speed" }.value as com.propresets.camera.profiles.model.ParameterValue.Numeric).value, 0.000001)
        assertEquals("1/1000 s", catalog.guides.getValue(moon.id).primary.single { it.key == "shutter" }.recommendation)
        assertTrue(catalog.guides.getValue(moon.id).adjustment.contains("fase", ignoreCase = true))
        assertTrue("night" in catalog.profiles.single { it.id == "factory.v1f-ave-nocturna-reposo" }.tags)
        assertTrue("insect" !in catalog.profiles.single { it.id == "factory.v1f-rana-bosque-humedo" }.tags)
        assertTrue("amphibian" in catalog.profiles.single { it.id == "factory.v1f-rana-bosque-humedo" }.tags)
        assertTrue("subject-moving" in catalog.profiles.single { it.id == "factory.v1f-flor-con-viento" }.tags)
        assertTrue("day" in solarEclipse.tags && "night" !in solarEclipse.tags)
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
            assertEquals(3, upgraded.factoryVersion)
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
