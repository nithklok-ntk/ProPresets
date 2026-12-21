package com.propresets.camera.profiles

/** Filter values that affect whether the selected profile is visible in the floating catalog. */
data class ProfileFilterSnapshot(
    val query: String = "",
    val scopeId: String = "all",
    val cameraFacingId: String = "ALL",
    val lensId: String = "all",
    val alphabetical: Boolean = false,
    val favoritesOnly: Boolean = false,
)

/** Navigation snapshot captured when the user requests the native camera. */
data class CameraLaunchContext(
    val requestId: String,
    val modeId: String,
    val categoryId: String,
    val subcategoryId: String,
    val profileId: String?,
    val filters: ProfileFilterSnapshot = ProfileFilterSnapshot(),
)

/** Current main-catalog state; unlike CameraLaunchContext, this is not a camera request. */
data class CatalogNavigationSnapshot(
    val modeId: String = "PHOTO",
    val categoryId: String = "all",
    val subcategoryId: String = "all",
    val profileId: String? = null,
    val filters: ProfileFilterSnapshot = ProfileFilterSnapshot(),
)

internal fun createCameraLaunchContext(
    requestId: String,
    catalog: CatalogNavigationSnapshot,
    explicitProfileId: String?,
    selectedProfileId: String?,
    savedProfileId: String?,
): CameraLaunchContext = CameraLaunchContext(
    requestId = requestId,
    modeId = catalog.modeId,
    categoryId = catalog.categoryId,
    subcategoryId = catalog.subcategoryId,
    profileId = explicitProfileId ?: catalog.profileId ?: selectedProfileId ?: savedProfileId,
    filters = catalog.filters,
)
