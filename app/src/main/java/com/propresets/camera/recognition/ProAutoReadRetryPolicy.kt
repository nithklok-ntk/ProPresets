package com.propresets.camera.recognition

/** Allows only a small, explicit retry budget when the authorized Pro window is not ready yet. */
object ProAutoReadRetryPolicy {
    fun shouldRetry(readCompleted: Boolean, retriesUsed: Int, maxRetries: Int = 1): Boolean =
        !readCompleted && maxRetries > 0 && retriesUsed in 0 until maxRetries
}
