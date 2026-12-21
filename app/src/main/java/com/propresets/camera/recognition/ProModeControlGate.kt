package com.propresets.camera.recognition

/** Access parameter controls only on the authorized camera after current Pro-photo verification. */
object ProModeControlGate {
    fun allowsAccess(
        authorizedCameraPackage: String?,
        observedPackage: String?,
        currentProPhotoVerified: Boolean,
    ): Boolean = !authorizedCameraPackage.isNullOrBlank() &&
        observedPackage == authorizedCameraPackage &&
        currentProPhotoVerified
}
