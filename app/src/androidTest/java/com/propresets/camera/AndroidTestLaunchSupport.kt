package com.propresets.camera

import android.os.ParcelFileDescriptor

/** Starts the currently instrumented app flavor without requiring a specific debug package name. */
internal fun launchMainActivity(instrumentation: android.app.Instrumentation) {
    val context = instrumentation.targetContext
    val launchIntent = requireNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)) {
        "No launchable Activity found for ${context.packageName}"
    }
    val component = requireNotNull(launchIntent.component) { "Launch intent has no explicit component" }
    require(context.packageName.matches(Regex("[A-Za-z0-9_.]+"))) { "Unexpected application package name" }
    // Launch through ActivityTaskManager's shell command. Some OEMs reject a background Activity
    // start from the instrumentation process; startActivitySync also waits for global idle and can
    // time out on the app's ongoing Compose animation. Test cases wait for their own UI assertions.
    val descriptor = instrumentation.uiAutomation.executeShellCommand(
        "am start -W -n ${component.flattenToShortString()}",
    )
    val result = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    check("Status: ok" in result) { "Could not start ${component.flattenToShortString()}: $result" }
}
