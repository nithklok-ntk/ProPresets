package com.propresets.camera.profiles.model

/** Keeps the stable identity and user-owned metadata when a custom profile is edited. */
fun preserveCustomProfileIdentity(
    original: PhotoProfile,
    edited: PhotoProfile,
    updatedAtEpochMillis: Long,
): PhotoProfile {
    require(!original.isFactory) { "Factory profiles cannot be edited." }
    require(updatedAtEpochMillis >= 0) { "The update timestamp must be non-negative." }
    return edited.copy(
        id = original.id,
        isFactory = false,
        factoryVersion = null,
        derivedFromFactoryId = original.derivedFromFactoryId,
        isFavorite = original.isFavorite,
        sortOrder = original.sortOrder,
        createdAtEpochMillis = original.createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
}
