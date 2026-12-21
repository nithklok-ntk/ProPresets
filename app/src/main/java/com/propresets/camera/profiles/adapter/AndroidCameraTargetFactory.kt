package com.propresets.camera.profiles.adapter

import android.content.Context
import android.os.Build
import com.propresets.camera.AuthorizedCameraStore
import com.propresets.camera.XiaomiCamera

object AndroidCameraTargetFactory {
    fun detect(context: Context, cameraVersion: String?): CameraTarget? {
        val cameraPackage = AuthorizedCameraStore.packageName(context)
            ?: XiaomiCamera.PACKAGE.takeIf { Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) }
            ?: return null
        val detectedVersion = AuthorizedCameraStore.detectVersion(context, cameraPackage) ?: cameraVersion ?: return null
        val deviceModel = Build.MODEL.takeIf(String::isNotBlank) ?: return null
        val manufacturer = Build.MANUFACTURER.takeIf(String::isNotBlank) ?: return null
        return CameraTarget(
            manufacturer = manufacturer,
            deviceModelCode = deviceModel,
            androidApiLevel = Build.VERSION.SDK_INT,
            systemBuild = Build.VERSION.INCREMENTAL,
            cameraPackage = cameraPackage,
            cameraVersion = detectedVersion,
        )
    }
}
