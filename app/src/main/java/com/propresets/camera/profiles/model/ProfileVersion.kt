package com.propresets.camera.profiles.model

data class ProfileVersion(
    val id: Long,
    val profileId: String,
    val versionNumber: Int,
    val createdAtEpochMillis: Long,
    val changedKeys: List<String>,
    val snapshot: PhotoProfile,
)
