package com.propresets.camera.profiles.data

import com.propresets.camera.profiles.ProfileFilter
import com.propresets.camera.profiles.ProfileRepository
import com.propresets.camera.profiles.catalog.FactoryProfileCatalog
import com.propresets.camera.profiles.catalog.ManualCatalogV2Data
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import com.propresets.camera.profiles.data.local.ProfileDao
import com.propresets.camera.profiles.data.local.PhotoProfileRecord
import com.propresets.camera.profiles.data.local.ProfileVersionEntity
import com.propresets.camera.profiles.data.local.toDomain
import com.propresets.camera.profiles.model.PhotoProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RoomProfileRepository(
    private val profileDao: ProfileDao,
    private val manualCatalogProvider: suspend () -> ManualCatalogV2Data? = { null },
) : ProfileRepository {
    @Volatile private var factoryCatalogSeeded = false
    private val factorySeedMutex = Mutex()

    override fun observeProfiles(filter: ProfileFilter): Flow<List<PhotoProfile>> =
        profileDao.observeProfiles(filter.categoryId, filter.favoritesOnly).map { records ->
            records.map(PhotoProfileRecord::toDomain)
        }.flowOn(Dispatchers.IO)

    override suspend fun getProfile(id: String): PhotoProfile? =
        profileDao.getProfile(id)?.toDomain()

    override fun observeProfileVersions(profileId: String) =
        profileDao.observeProfileVersions(profileId).map { versions -> versions.map(ProfileVersionEntity::toDomain) }

    override suspend fun restoreProfileVersion(profileId: String, versionId: Long) =
        profileDao.restoreProfileVersion(profileId, versionId, System.currentTimeMillis())

    override suspend fun ensureFactoryProfiles(): Int = factorySeedMutex.withLock {
        if (factoryCatalogSeeded) return@withLock 0
        val manualCatalog = manualCatalogProvider()
        val profiles = manualCatalog?.profiles ?: FactoryProfileCatalog.profiles
        val inserted = if (manualCatalog != null) {
            profileDao.updateFactoryCatalog(profiles, manualCatalog.revision, manualCatalog.digest)
        } else {
            profileDao.seedFactoryProfiles(profiles)
        }
        manualCatalog?.let(ManualGuideV2Store::publish)
        factoryCatalogSeeded = true
        inserted
    }

    override suspend fun saveCustomProfile(profile: PhotoProfile) =
        profileDao.saveCustomProfile(profile)

    override suspend fun importCustomProfiles(profiles: List<PhotoProfile>) =
        profileDao.importCustomProfiles(profiles)

    override suspend fun deleteCustomProfile(id: String): Boolean =
        profileDao.deleteCustomProfile(id)

    override suspend fun setFavorite(id: String, favorite: Boolean): Boolean =
        profileDao.setFavorite(id, favorite)

}
