package com.propresets.camera

internal object ShutterBoundaryPolicy {
    private const val FASTEST_MANUAL_SHUTTER = "1/8000"
    private const val FASTEST_MANUAL_PROGRESS = 0f

    fun shouldProtectStep(directionIsBackward: Boolean, currentValue: String, progress: Float): Boolean =
        directionIsBackward && currentValue == FASTEST_MANUAL_SHUTTER && progress == FASTEST_MANUAL_PROGRESS
}
