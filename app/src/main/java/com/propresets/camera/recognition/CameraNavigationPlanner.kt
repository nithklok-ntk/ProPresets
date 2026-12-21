package com.propresets.camera.recognition

enum class NavigationActionType {
    OPEN_MODE_MENU, SELECT_MODE, OPEN_CONTROL, SELECT_OPTION, GO_BACK, WAIT_FOR_STATE,
}

data class CameraRouteTransition(
    val id: String,
    val from: CameraScreenState,
    val to: CameraScreenState,
    val action: NavigationActionType,
    val target: CameraFunctionId? = null,
    val verified: Boolean,
    val timeoutMillis: Long = 2_000,
    val maxRetries: Int = 0,
) {
    init {
        require(id.isNotBlank())
        require(from != CameraScreenState.UNKNOWN && to != CameraScreenState.UNKNOWN)
        require(timeoutMillis in 100..10_000)
        require(maxRetries in 0..2)
        require(action !in setOf(NavigationActionType.SELECT_MODE, NavigationActionType.OPEN_CONTROL, NavigationActionType.SELECT_OPTION) || target != null)
    }
}

data class NavigationEnvironment(
    val authorizedCameraActive: Boolean,
    val accessibilityConnected: Boolean,
    val deviceUnlocked: Boolean,
    val recordingState: RecordingState,
)

enum class RecordingState { IDLE, ACTIVE, UNKNOWN }

enum class NavigationPlanStatus {
    READY, ALREADY_THERE, STATE_UNKNOWN, CAMERA_NOT_AUTHORIZED, SERVICE_DISCONNECTED,
    DEVICE_LOCKED, RECORDING_ACTIVE, RECORDING_UNKNOWN, NO_VERIFIED_ROUTE, AMBIGUOUS_ROUTE,
}

data class CameraNavigationPlan(
    val status: NavigationPlanStatus,
    val transitions: List<CameraRouteTransition> = emptyList(),
)

/** Plans only from verified transitions; it never performs UI actions. */
object CameraNavigationPlanner {
    private const val MAX_ROUTE_STEPS = 12

    fun plan(
        current: CameraScreenState,
        target: CameraScreenState,
        environment: NavigationEnvironment,
        transitions: List<CameraRouteTransition>,
    ): CameraNavigationPlan {
        val blocked = when {
            current == CameraScreenState.UNKNOWN || target == CameraScreenState.UNKNOWN -> NavigationPlanStatus.STATE_UNKNOWN
            !environment.authorizedCameraActive -> NavigationPlanStatus.CAMERA_NOT_AUTHORIZED
            !environment.accessibilityConnected -> NavigationPlanStatus.SERVICE_DISCONNECTED
            !environment.deviceUnlocked -> NavigationPlanStatus.DEVICE_LOCKED
            environment.recordingState == RecordingState.ACTIVE -> NavigationPlanStatus.RECORDING_ACTIVE
            environment.recordingState == RecordingState.UNKNOWN -> NavigationPlanStatus.RECORDING_UNKNOWN
            current == target -> NavigationPlanStatus.ALREADY_THERE
            else -> null
        }
        if (blocked != null) return CameraNavigationPlan(blocked)

        val edges = transitions.asSequence()
            .filter(CameraRouteTransition::verified)
            .groupBy(CameraRouteTransition::from)
        val paths = mutableListOf<List<CameraRouteTransition>>()
        val queue = ArrayDeque<List<CameraRouteTransition>>()
        queue.addLast(emptyList())
        while (queue.isNotEmpty()) {
            val path = queue.removeFirst()
            if (path.size > MAX_ROUTE_STEPS) continue
            val state = path.lastOrNull()?.to ?: current
            if (state == target) {
                paths += path
                if (paths.size > 1) break
                continue
            }
            edges[state].orEmpty()
                .filterNot { edge -> path.any { it.id == edge.id } }
                .forEach { edge -> queue.addLast(path + edge) }
        }
        return when (paths.size) {
            0 -> CameraNavigationPlan(NavigationPlanStatus.NO_VERIFIED_ROUTE)
            1 -> CameraNavigationPlan(NavigationPlanStatus.READY, paths.single())
            else -> {
                val shortest = paths.filter { it.size == paths.minOf(List<CameraRouteTransition>::size) }
                if (shortest.size == 1) CameraNavigationPlan(NavigationPlanStatus.READY, shortest.single())
                else CameraNavigationPlan(NavigationPlanStatus.AMBIGUOUS_ROUTE)
            }
        }
    }
}
