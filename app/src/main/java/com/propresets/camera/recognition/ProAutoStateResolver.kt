package com.propresets.camera.recognition

/** Resolves repeated observations conservatively; missing or conflicting evidence stays unknown. */
object ProAutoStateResolver {
    fun resolve(
        observations: Iterable<Pair<CameraFunctionId, ObservedAutoState>>,
    ): Map<CameraFunctionId, ObservedAutoState> {
        val grouped = observations.groupBy({ it.first }, { it.second })
        return ProAutoInitializationPlanner.functions.associateWith { function ->
            val states = grouped[function].orEmpty()
            val known = states.filterNot { it == ObservedAutoState.UNKNOWN }.distinct()
            if (known.size == 1) {
                known.single()
            } else {
                ObservedAutoState.UNKNOWN
            }
        }
    }
}
