package com.propresets.camera.profiles.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileVersion
import kotlinx.coroutines.flow.Flow
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "catalog_revision")
data class CatalogRevisionEntity(@PrimaryKey val id: Int = 1, val revision: Int, val digest: String)

@Dao
abstract class ProfileDao {
    @Query("SELECT * FROM catalog_revision WHERE id = 1")
    abstract suspend fun catalogRevision(): CatalogRevisionEntity?

    @Upsert
    protected abstract suspend fun writeCatalogRevision(revision: CatalogRevisionEntity)

    @Transaction
    open suspend fun updateFactoryCatalog(profiles: List<PhotoProfile>, revision: Int, digest: String): Int {
        val previous = catalogRevision()
        check(previous == null || revision >= previous.revision) { "Catalog downgrade is not supported." }
        check(previous == null || revision != previous.revision || previous.digest == digest) {
            "Catalog content changed without an editorial revision increment."
        }
        if (previous?.revision == revision && previous.digest == digest) return 0
        profiles.forEach { profile ->
            val existing = getProfileEntity(profile.id)
            check(existing == null || existing.isFactory) { "Factory ID conflicts with a custom profile." }
            check(existing == null || (existing.factoryVersion ?: 1) <= (profile.factoryVersion ?: 1)) {
                "Factory profile revision would decrease."
            }
        }
        val count = seedFactoryProfiles(profiles)
        writeCatalogRevision(CatalogRevisionEntity(revision = revision, digest = digest))
        return count
    }
    @Transaction
    @Query(
        """SELECT * FROM photo_profiles
            WHERE (:categoryId IS NULL OR category_id = :categoryId)
              AND (:favoritesOnly = 0 OR is_favorite = 1)
            ORDER BY is_favorite DESC, sort_order ASC, name COLLATE NOCASE ASC""",
    )
    abstract fun observeProfiles(categoryId: String?, favoritesOnly: Boolean): Flow<List<PhotoProfileRecord>>

    @Transaction
    @Query("SELECT * FROM photo_profiles WHERE id = :id")
    abstract suspend fun getProfile(id: String): PhotoProfileRecord?

    @Query("SELECT COUNT(*) FROM photo_profiles")
    abstract suspend fun countProfiles(): Int

    @Query("SELECT COUNT(*) FROM photo_profiles WHERE is_factory = 1")
    abstract suspend fun countFactoryProfiles(): Int

    @Query("SELECT * FROM photo_profiles WHERE id = :id")
    protected abstract suspend fun getProfileEntity(id: String): PhotoProfileEntity?

    @Query("SELECT COALESCE(MAX(version_number), 0) FROM profile_versions WHERE profile_id = :profileId")
    protected abstract suspend fun latestVersionNumber(profileId: String): Int

    @Query("SELECT * FROM profile_versions WHERE profile_id = :profileId ORDER BY version_number DESC")
    abstract fun observeProfileVersions(profileId: String): Flow<List<ProfileVersionEntity>>

    @Query("SELECT * FROM profile_versions WHERE id = :versionId AND profile_id = :profileId LIMIT 1")
    protected abstract suspend fun getProfileVersion(profileId: String, versionId: Long): ProfileVersionEntity?

    @Upsert
    protected abstract suspend fun upsertProfileEntity(profile: PhotoProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertFactoryProfileIfAbsent(profile: PhotoProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertParameters(parameters: List<ProfileParameterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertAnnotations(annotations: List<ProfileAnnotationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun replaceFactoryCameraScope(annotation: ProfileAnnotationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertFactoryTagsIfAbsent(tags: List<ProfileAnnotationEntity>)

    @Insert
    protected abstract suspend fun insertProfileVersion(version: ProfileVersionEntity)

    @Query(
        """DELETE FROM profile_versions
            WHERE profile_id = :profileId AND id NOT IN (
                SELECT id FROM profile_versions
                WHERE profile_id = :profileId
                ORDER BY version_number DESC LIMIT :retainedCount
            )""",
    )
    protected abstract suspend fun pruneProfileVersions(profileId: String, retainedCount: Int)

    @Transaction
    open suspend fun seedFactoryProfiles(profiles: List<com.propresets.camera.profiles.model.PhotoProfile>): Int {
        require(profiles.all(com.propresets.camera.profiles.model.PhotoProfile::isFactory)) {
            "Only factory profiles can be seeded."
        }
        require(profiles.map(com.propresets.camera.profiles.model.PhotoProfile::id).distinct().size == profiles.size) {
            "Factory profile ids must be unique."
        }

        var insertedCount = 0
        profiles.forEach { profile ->
            val inserted = insertFactoryProfileIfAbsent(profile.toEntity()) != -1L
            if (inserted) {
                if (profile.parameters.isNotEmpty()) insertParameters(profile.toParameterEntities())
                val annotations = profile.toAnnotationEntities()
                if (annotations.isNotEmpty()) insertAnnotations(annotations)
                insertedCount += 1
            } else {
                val existing = getProfileEntity(profile.id)
                if (existing?.isFactory == true) {
                    val incomingVersion = profile.factoryVersion ?: 1
                    val storedVersion = existing.factoryVersion ?: 1
                    when {
                        incomingVersion > storedVersion -> {
                            // Factory catalog upgrades replace editorial fields while retaining user state and history.
                            upsertProfileEntity(
                                profile.toEntity().copy(
                                    isFavorite = existing.isFavorite,
                                    sortOrder = existing.sortOrder,
                                    createdAtEpochMillis = existing.createdAtEpochMillis,
                                    updatedAtEpochMillis = existing.updatedAtEpochMillis,
                                ),
                            )
                            deleteParameters(profile.id)
                            deleteAnnotations(profile.id)
                            if (profile.parameters.isNotEmpty()) insertParameters(profile.toParameterEntities())
                            val annotations = profile.toAnnotationEntities()
                            if (annotations.isNotEmpty()) insertAnnotations(annotations)
                        }
                        incomingVersion == storedVersion -> {
                            // Repair only the factory-owned camera scope annotation on equal catalog versions.
                            replaceFactoryCameraScope(profile.toCameraScopeAnnotationEntity())
                        }
                    }
                }
            }
            if (profile.tags.isNotEmpty()) {
                insertFactoryTagsIfAbsent(
                    profile.tags.mapIndexed { position, tag ->
                        ProfileAnnotationEntity(profile.id, FACTORY_TAG_ANNOTATION, position, tag)
                    },
                )
            }
        }
        return insertedCount
    }

    @Query("DELETE FROM profile_parameters WHERE profile_id = :profileId")
    protected abstract suspend fun deleteParameters(profileId: String)

    @Query("DELETE FROM profile_annotations WHERE profile_id = :profileId")
    protected abstract suspend fun deleteAnnotations(profileId: String)

    @Query("DELETE FROM photo_profiles WHERE id = :id AND is_factory = 0")
    protected abstract suspend fun deleteCustomProfileRow(id: String): Int

    @Query("UPDATE photo_profiles SET is_favorite = :favorite WHERE id = :id")
    protected abstract suspend fun updateFavorite(id: String, favorite: Boolean): Int

    @Transaction
    open suspend fun saveCustomProfile(profile: com.propresets.camera.profiles.model.PhotoProfile) {
        require(!profile.isFactory) { "Factory profiles are immutable." }
        val currentRecord = getProfile(profile.id)
        val current = currentRecord?.toDomain()
        check(currentRecord?.profile?.isFactory != true) { "A custom profile cannot replace a factory profile." }
        val previousVersionNumber = latestVersionNumber(profile.id)
        if (current != null && previousVersionNumber == 0) {
            insertProfileVersion(current.toVersionEntity(versionNumber = 1, changedKeys = emptyList()))
        }

        upsertProfileEntity(profile.toEntity())
        deleteParameters(profile.id)
        deleteAnnotations(profile.id)
        if (profile.parameters.isNotEmpty()) insertParameters(profile.toParameterEntities())
        val annotations = profile.toAnnotationEntities()
        if (annotations.isNotEmpty()) insertAnnotations(annotations)

        when {
            current == null -> insertProfileVersion(profile.toVersionEntity(versionNumber = 1, changedKeys = emptyList()))
            else -> changedProfileKeys(current, profile).takeIf(List<String>::isNotEmpty)?.let { changedKeys ->
                insertProfileVersion(
                    profile.toVersionEntity(
                        versionNumber = maxOf(previousVersionNumber, 1) + 1,
                        changedKeys = changedKeys,
                    ),
                )
            }
        }
        pruneProfileVersions(profile.id, MAX_PROFILE_VERSIONS)
    }

    @Transaction
    open suspend fun importCustomProfiles(profiles: List<com.propresets.camera.profiles.model.PhotoProfile>) {
        require(profiles.all { !it.isFactory }) { "Factory profiles are immutable." }
        require(profiles.map { it.id }.distinct().size == profiles.size) { "Imported profile IDs must be unique." }
        profiles.forEach { profile ->
            require(getProfileEntity(profile.id) == null) { "Imported profiles cannot replace existing entries." }
            saveCustomProfile(profile)
        }
    }

    @Transaction
    open suspend fun restoreProfileVersion(profileId: String, versionId: Long, nowEpochMillis: Long): Boolean {
        val current = getProfile(profileId)?.toDomain() ?: return false
        check(!current.isFactory) { "Factory profiles are immutable." }
        val historical = getProfileVersion(profileId, versionId)?.toDomain() ?: return false
        val restored = historical.snapshot.copy(
            isFactory = false,
            factoryVersion = null,
            derivedFromFactoryId = current.derivedFromFactoryId,
            isFavorite = current.isFavorite,
            sortOrder = current.sortOrder,
            createdAtEpochMillis = current.createdAtEpochMillis,
            updatedAtEpochMillis = nowEpochMillis,
        )
        saveCustomProfile(restored)
        return true
    }

    @Transaction
    open suspend fun deleteCustomProfile(id: String): Boolean {
        val current = getProfileEntity(id) ?: return false
        check(!current.isFactory) { "Factory profiles are immutable." }
        return deleteCustomProfileRow(id) > 0
    }

    open suspend fun setFavorite(id: String, favorite: Boolean): Boolean =
        updateFavorite(id, favorite) > 0

    private fun changedProfileKeys(previous: PhotoProfile, next: PhotoProfile): List<String> = buildSet {
        val oldParameters = previous.parameters.associateBy { it.key }
        val newParameters = next.parameters.associateBy { it.key }
        (oldParameters.keys + newParameters.keys).forEach { key ->
            if (oldParameters[key] != newParameters[key]) add(key)
        }
        if (previous.name != next.name || previous.categoryId != next.categoryId ||
            previous.description != next.description || previous.intent != next.intent ||
            previous.recommendedConditions != next.recommendedConditions || previous.warnings != next.warnings ||
            previous.tripodRecommendation != next.tripodRecommendation || previous.lensRecommendation != next.lensRecommendation ||
            previous.adaptationRules != next.adaptationRules || previous.modality != next.modality ||
            previous.captureType != next.captureType || previous.tags != next.tags || previous.accessories != next.accessories ||
            previous.variants != next.variants || previous.subcategoryId != next.subcategoryId ||
            previous.preferredCameraFacing != next.preferredCameraFacing || previous.requiredCameraFacing != next.requiredCameraFacing ||
            previous.compatibleCameraFacings != next.compatibleCameraFacings
        ) add(PROFILE_DETAILS_CHANGED)
    }.sorted()

    private companion object {
        const val PROFILE_DETAILS_CHANGED = "profile.details"
        const val MAX_PROFILE_VERSIONS = 50
        const val FACTORY_TAG_ANNOTATION = "tag"
    }
}
