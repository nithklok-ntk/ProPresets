package com.propresets.camera

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.os.Build
import androidx.core.content.edit

data class AuthorizedCameraLaunch(val packageName: String, val versionName: String, val intent: Intent)

/** The selected app is written only after the user explicitly opens its camera from Pro Presets. */
object AuthorizedCameraStore {
    private const val PREFS = "authorized_camera"
    private const val PACKAGE_KEY = "package_name"
    private const val VERSION_KEY = "version_name"

    fun packageName(context: Context): String? = preferences(context).getString(PACKAGE_KEY, null)

    fun versionName(context: Context): String? = preferences(context).getString(VERSION_KEY, null)

    fun authorize(context: Context, packageName: String, versionName: String) {
        require(packageName.isNotBlank() && packageName != context.packageName)
        preferences(context).edit {
            putString(PACKAGE_KEY, packageName)
            putString(VERSION_KEY, versionName)
        }
    }

    fun detectVersion(context: Context, packageName: String? = packageName(context)): String? {
        if (packageName.isNullOrBlank()) {
            return XiaomiCamera.installedVersion(context).takeIf {
                isXiaomiFamily(Build.MANUFACTURER, Build.BRAND)
            }
        }
        return runCatching {
            @Suppress("DEPRECATION")
            val info = context.packageManager.getPackageInfo(packageName, 0)
            info.versionName ?: info.longVersionCode.toString()
        }.getOrNull()
    }

    fun resolveDefaultCamera(context: Context): AuthorizedCameraLaunch? {
        val base = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        val resolved = context.packageManager.resolveActivity(base, PackageManager.MATCH_DEFAULT_ONLY) ?: return null
        val activityName = resolved.activityInfo?.name.orEmpty()
        if (activityName.contains("ResolverActivity", ignoreCase = true) ||
            activityName.contains("ChooserActivity", ignoreCase = true)
        ) return null
        val targetPackage = resolved.activityInfo?.packageName?.takeIf { it.isNotBlank() && it != context.packageName } ?: return null
        val version = detectVersion(context, targetPackage) ?: return null
        return AuthorizedCameraLaunch(targetPackage, version, base.setPackage(targetPackage))
    }

    private fun preferences(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
