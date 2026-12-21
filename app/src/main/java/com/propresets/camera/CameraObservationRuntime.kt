package com.propresets.camera

import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraScreenState
import com.propresets.camera.recognition.RecognitionConfidence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer
import java.util.UUID

enum class ObservedCameraFacing { FRONT, REAR, EXTERNAL, UNKNOWN, AMBIGUOUS }

data class ObservedCameraControl(
    val resourceId: String?,
    val label: String?,
    val function: CameraFunctionId?,
    val confidence: RecognitionConfidence,
    val possibleFunctions: Set<CameraFunctionId>,
    val value: String?,
    val valueIsRangePosition: Boolean,
    val rangeMinimum: Float?,
    val rangeMaximum: Float?,
    val rangeCurrent: Float?,
    val actions: Set<Int>,
    val details: String,
)

data class ObservedCameraLabel(
    val text: String,
    val selected: Boolean,
    val resourceId: String?,
    val actionable: Boolean = false,
)

data class CameraObservationSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val packageName: String,
    val cameraVersion: String?,
    val observedAtEpochMillis: Long,
    val screen: CameraScreenState,
    val nodesVisited: Int,
    val sceneLabels: List<ObservedCameraLabel> = emptyList(),
    val controls: List<ObservedCameraControl>,
    val truncated: Boolean,
    val activeCameraFacing: ObservedCameraFacing = ObservedCameraFacing.UNKNOWN,
    val activeLensUiIdentity: String? = null,
)

/** Resolves facing only from a uniquely selected, explicit accessibility label. */
internal fun resolveExplicitCameraFacing(labels: List<ObservedCameraLabel>): ObservedCameraFacing {
    val selected = labels.asSequence().filter(ObservedCameraLabel::selected)
        .map { label ->
            Normalizer.normalize(label.text, Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .lowercase(java.util.Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
        }
    val frontLabels = setOf(
        "front", "front camera", "front facing camera", "selfie camera",
        "frontal", "camara frontal", "camara delantera", "camara selfie",
    )
    val rearLabels = setOf(
        "rear", "back", "rear camera", "back camera", "rear facing camera",
        "trasera", "posterior", "camara trasera", "camara posterior",
    )
    val externalLabels = setOf("external", "external camera", "camara externa")
    val matches = selected.mapNotNull { text ->
        when (text) {
            in frontLabels -> ObservedCameraFacing.FRONT
            in rearLabels -> ObservedCameraFacing.REAR
            in externalLabels -> ObservedCameraFacing.EXTERNAL
            else -> null
        }
    }.toSet()
    return when (matches.size) {
        0 -> ObservedCameraFacing.UNKNOWN
        1 -> matches.single()
        else -> ObservedCameraFacing.AMBIGUOUS
    }
}

/** Namespaces the currently selected, user-visible lens label; it is not a Camera2 camera ID. */
internal fun resolveExplicitLensUiIdentity(labels: List<ObservedCameraLabel>): String? {
    val selected = labels.asSequence().filter(ObservedCameraLabel::selected).mapNotNull { label ->
        val normalized = Normalizer.normalize(label.text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(java.util.Locale.ROOT)
            .replace(Regex("[^a-z0-9.]+"), " ")
            .trim()
            .removePrefix("lentes ")
            .removePrefix("lens ")
            .replace(Regex("\\s+panel.*$"), "")
            .trim()
        val identity = normalized.takeIf {
            it in setOf("wide", "ultra wide", "ultrawide", "tele", "telephoto", "macro", "main", "standard") ||
                it.matches(Regex("(?:0?\\.[0-9]+|[0-9]+(?:\\.[0-9]+)?)x"))
        } ?: return@mapNotNull null
        "ui:$identity"
    }.distinct().toList()
    return selected.singleOrNull()
}

data class CameraObservationState(
    val learning: Boolean = false,
    val activeCameraPackage: String? = null,
    val latest: CameraObservationSnapshot? = null,
    val history: List<CameraObservationSnapshot> = emptyList(),
)

/** In-memory bridge between the explicitly opened camera and the guided calibration UI. */
object CameraObservationRuntime {
    private val mutableState = MutableStateFlow(CameraObservationState())
    val state: StateFlow<CameraObservationState> = mutableState.asStateFlow()

    val isLearning: Boolean get() = mutableState.value.learning

    fun beginLearning() {
        mutableState.value = CameraObservationState(learning = true)
    }

    fun endLearning() {
        mutableState.value = mutableState.value.copy(learning = false)
    }

    fun clearLatest() {
        mutableState.value = mutableState.value.copy(latest = null)
    }

    fun updateActiveCameraPackage(packageName: String?) {
        mutableState.value = mutableState.value.copy(activeCameraPackage = packageName)
    }

    fun publish(snapshot: CameraObservationSnapshot) {
        val current = mutableState.value
        if (!current.learning) return
        mutableState.value = current.copy(
            latest = snapshot.takeIf { shouldPromoteObservation(current.latest, it) } ?: current.latest,
            history = (current.history + snapshot).takeLast(MAX_HISTORY),
        )
    }

    private const val MAX_HISTORY = 24
}

internal fun shouldPromoteObservation(
    current: CameraObservationSnapshot?,
    incoming: CameraObservationSnapshot,
): Boolean {
    if (current == null || current.packageName != incoming.packageName || current.cameraVersion != incoming.cameraVersion) {
        return true
    }
    if (current.truncated && !incoming.truncated) return true
    if (!current.truncated && incoming.truncated) return false
    if (incoming.screen != CameraScreenState.UNKNOWN && incoming.screen != current.screen) return true
    if (current.screen != CameraScreenState.UNKNOWN && incoming.screen == CameraScreenState.UNKNOWN) return false
    if (incoming.activeCameraFacing != current.activeCameraFacing) return true
    if (incoming.activeLensUiIdentity != current.activeLensUiIdentity) return true
    return observationQuality(incoming) >= observationQuality(current)
}

private fun observationQuality(snapshot: CameraObservationSnapshot): Int =
    snapshot.nodesVisited.coerceAtMost(80) +
        snapshot.controls.count { it.function != null && it.confidence != RecognitionConfidence.NOT_FOUND } * 18 +
        snapshot.controls.count { it.value != null && !it.valueIsRangePosition } * 12 +
        snapshot.sceneLabels.count { it.selected }.coerceAtMost(8) * 2 +
        if (snapshot.screen == CameraScreenState.UNKNOWN) 0 else 24 - if (snapshot.truncated) 20 else 0
