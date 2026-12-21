package com.propresets.camera.recognition

/** Allows a bounded retry only after a fresh window transition from the authorized camera. */
object ProModeEntryRetryPolicy {
    fun shouldRetryOnCameraWindowChange(
        cameraSessionActive: Boolean,
        entryFinished: Boolean,
        attempts: Int,
        maxAttempts: Int,
    ): Boolean = cameraSessionActive && !entryFinished &&
        maxAttempts > 0 && attempts in 0 until maxAttempts
}
