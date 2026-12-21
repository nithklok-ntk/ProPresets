package com.propresets.camera.profiles

import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileVersion
import kotlinx.coroutines.flow.Flow

data class ProfileFilter(
    val categoryId: String? = null,
    val favoritesOnly: Boolean = false,
)

interface ProfileRepository {
    fun observeProfiles(filter: ProfileFilter = ProfileFilter()): Flow<List<PhotoProfile>>

    suspend fun getProfile(id: String): PhotoProfile?

    fun observeProfileVersions(profileId: String): Flow<List<ProfileVersion>>

    suspend fun restoreProfileVersion(profileId: String, versionId: Long): Boolean

    suspend fun ensureFactoryProfiles(): Int

    suspend fun saveCustomProfile(profile: PhotoProfile)

    suspend fun importCustomProfiles(profiles: List<PhotoProfile>) {
        profiles.forEach { saveCustomProfile(it) }
    }

    suspend fun deleteCustomProfile(id: String): Boolean

    suspend fun setFavorite(id: String, favorite: Boolean): Boolean
}
