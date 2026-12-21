package com.propresets.camera

import android.content.Context

/** Manual-variant placeholder: no AccessibilityService runtime is packaged here. */
@Suppress("UNUSED_PARAMETER")
internal object AccessibilityServiceRuntime {
    val connected: Boolean = false

    fun addListener(listener: () -> Unit) = Unit
    fun removeListener(listener: () -> Unit) = Unit
    fun manualMode(context: Context): Boolean = true
    fun setManualMode(context: Context, enabled: Boolean) = Unit
    fun lastConnectedAt(context: Context): Long = 0L
    fun lastError(context: Context): String? = null
}
