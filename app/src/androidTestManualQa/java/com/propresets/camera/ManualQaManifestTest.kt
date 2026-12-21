package com.propresets.camera

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Guards the manual QA variant against accidentally regaining F6V-only permissions or services. */
@RunWith(AndroidJUnit4::class)
class ManualQaManifestTest {
    @Test
    fun packageRemainsIsolatedFromCameraAndAccessibilityPermissions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.propresets.camera.qa", context.packageName)

        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES
        val info = context.packageManager.packageInfoFor(context.packageName, flags)
        val forbiddenPermissions = setOf(
            android.Manifest.permission.CAMERA,
            android.Manifest.permission.RECORD_AUDIO,
            android.Manifest.permission.INTERNET,
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
        )
        val requested = info.requestedPermissions.orEmpty().toSet()
        assertFalse("Manual QA must not request sensitive camera/service permissions: $requested", requested.any(forbiddenPermissions::contains))
        assertFalse(
            "Manual QA must not register CameraProbeService",
            info.services.orEmpty().any { service ->
                service.name.endsWith("CameraProbeService") ||
                    service.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE"
            },
        )
    }

    @Test
    fun f6vServiceAndCalibrationScreenImplementationsAreNotPackaged() {
        val loader = InstrumentationRegistry.getInstrumentation().targetContext.classLoader
        val experimentalOnlyClasses = setOf(
            "com.propresets.camera.CameraProbeService",
            "com.propresets.camera.profiles.ui.CalibrationScreenKt",
        )
        experimentalOnlyClasses.forEach { className ->
            val present = runCatching { loader.loadClass(className) }.isSuccess
            assertFalse("Manual QA must not package experimental class $className", present)
        }
    }
}

@Suppress("DEPRECATION")
private fun PackageManager.packageInfoFor(packageName: String, flags: Int): PackageInfo =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
    } else {
        getPackageInfo(packageName, flags)
    }
