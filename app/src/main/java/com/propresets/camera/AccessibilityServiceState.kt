package com.propresets.camera


enum class AccessibilityServiceState {
    ENABLED_CONNECTED,
    ENABLED_CONNECTING,
    ENABLED_DISCONNECTED,
    DISABLED,
    MANUAL_MODE,
}

internal enum class AccessibilityLifecycleEvent(val errorCode: String?) {
    INTERRUPTED("SERVICE_INTERRUPTED"),
    INITIALIZATION_FAILED("INITIALIZATION_FAILED"),
    EVENT_HANDLER_FAILED("EVENT_HANDLER_FAILED"),
    ANDROID_UNBOUND(null),
    SERVICE_DESTROYED(null),
}

internal fun lifecycleErrorCode(event: AccessibilityLifecycleEvent): String? = event.errorCode

internal fun resolveAccessibilityServiceState(
    authorized: Boolean,
    connected: Boolean,
    connecting: Boolean,
    manualMode: Boolean,
): AccessibilityServiceState = when {
    manualMode -> AccessibilityServiceState.MANUAL_MODE
    !authorized -> AccessibilityServiceState.DISABLED
    connected -> AccessibilityServiceState.ENABLED_CONNECTED
    connecting -> AccessibilityServiceState.ENABLED_CONNECTING
    else -> AccessibilityServiceState.ENABLED_DISCONNECTED
}

/** Authorization is derived from Android's secure settings, never from the connection cache. */
internal fun isExactAccessibilityComponentEnabled(
    flattenedComponents: String?,
    expectedPackage: String,
    expectedClass: String,
): Boolean = flattenedComponents.orEmpty().split(':').any { flattened ->
    val separator = flattened.indexOf('/')
    if (separator <= 0 || separator == flattened.lastIndex) return@any false
    val packageName = flattened.substring(0, separator)
    val className = flattened.substring(separator + 1).let { short ->
        if (short.startsWith('.')) packageName + short else short
    }
    packageName == expectedPackage && className == expectedClass
}

internal fun isXiaomiFamily(manufacturer: String?, brand: String?): Boolean {
    val names = listOfNotNull(manufacturer, brand).map { it.trim().lowercase() }
    return names.any { name ->
        name == "xiaomi" || name == "redmi" || name == "poco" ||
            name.startsWith("xiaomi ") || name.startsWith("redmi ") || name.startsWith("poco ")
    }
}
