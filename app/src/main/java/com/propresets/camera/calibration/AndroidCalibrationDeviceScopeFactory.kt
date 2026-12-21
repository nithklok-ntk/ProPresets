package com.propresets.camera.calibration

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import java.util.Locale

/** Builds the device portion of a draft scope; unknown camera-facing/lens identity stays unknown. */
object AndroidCalibrationDeviceScopeFactory {
    fun create(
        context: Context,
        cameraPackage: String,
        cameraVersion: String?,
        cameraFacing: String? = null,
        lensUiIdentity: String? = null,
    ): CalibrationDeviceScope {
        val configuration = context.resources.configuration
        val metrics = context.resources.displayMetrics
        val orientation = when (configuration.orientation) {
            Configuration.ORIENTATION_PORTRAIT -> "PORTRAIT"
            Configuration.ORIENTATION_LANDSCAPE -> "LANDSCAPE"
            else -> "UNKNOWN"
        }
        val locale = configuration.locales[0] ?: Locale.getDefault()
        return CalibrationDeviceScope(
            manufacturer = Build.MANUFACTURER.ifBlank { "Unknown" },
            modelCode = Build.MODEL.ifBlank { Build.DEVICE.ifBlank { "Unknown" } },
            androidApiLevel = Build.VERSION.SDK_INT,
            systemBuild = Build.DISPLAY,
            cameraPackage = cameraPackage,
            cameraVersion = cameraVersion,
            localeTag = locale.toLanguageTag(),
            windowWidthPx = metrics.widthPixels.coerceAtLeast(1),
            windowHeightPx = metrics.heightPixels.coerceAtLeast(1),
            densityDpi = metrics.densityDpi.coerceAtLeast(1),
            orientation = orientation,
            cameraFacing = cameraFacing?.takeIf { it in setOf("FRONT", "REAR", "EXTERNAL") },
            lensId = lensUiIdentity?.takeIf { it.startsWith("ui:") },
        )
    }
}
