package com.propresets.camera

import android.view.accessibility.AccessibilityNodeInfo
import android.graphics.Rect
import com.propresets.camera.recognition.CameraControlEvidence
import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraScreenState
import com.propresets.camera.recognition.CameraValueSemantics
import com.propresets.camera.recognition.ProModeSemantics
import com.propresets.camera.recognition.RecognitionConfidence
import com.propresets.camera.recognition.UniversalCameraControlRecognizer
import java.util.Locale

@Suppress("DEPRECATION") // Node pooling still applies on API 31 and 32.
internal object CameraTreeProbe {
    private const val MAX_NODES = 300
    // Candidate overflow made ordinary Pro screens unusable for readback even when
    // the complete accessibility tree fit within MAX_NODES. Keep headroom for
    // screens with many actionable controls while retaining a strict memory bound.
    private const val MAX_CANDIDATES = 80
    private const val MANUAL_ITEM = "${XiaomiCamera.PACKAGE}:id/manually_item_layout"
    private const val MANUAL_KEY = "${XiaomiCamera.PACKAGE}:id/manually_item_key"
    private const val MANUAL_VALUE = "${XiaomiCamera.PACKAGE}:id/manually_item_value"
    private const val ISO_SLIDER = "${XiaomiCamera.PACKAGE}:id/combine_slide_view"
    private const val MANUAL_SLIDER_CONTAINER = "${XiaomiCamera.PACKAGE}:id/manually_extra_combineslideview"
    private const val MODE_SELECTOR = "${XiaomiCamera.PACKAGE}:id/mode_select_view"
    private const val TESTED_CAMERA_VERSION = "6.4.000500.1"
    private const val SHUTTER_SLIDER_MIN = -1f
    private const val SHUTTER_SLIDER_MAX = 55f
    private const val MODE_PHOTO_PROGRESS = 3f
    private const val MODE_PRO_PROGRESS = 1f
    private val labels = mapOf(
        "PRO" to setOf("pro", "professional", "profesional", "modo pro", "pro mode"),
        "ISO" to setOf("iso"),
        "SHUTTER" to setOf("s", "ss", "shutter", "shutter speed", "exposure time", "obturación"),
        "WB" to setOf("wb", "white balance", "balance de blancos"),
    )
    private val idTokens = Regex("[_-]+|(?<=[a-z])(?=[A-Z])")
    private val cameraId = Regex("${Regex.escape(XiaomiCamera.PACKAGE)}:id/[A-Za-z0-9_]{1,100}")
    private val labelWithValue = Regex("^(.+)[ :|]+(.+)$")
    private val manualShutterSpeed = Regex("[0-9]{1,5}/[0-9]{1,5}")

    data class Candidate(
        val label: Int?,
        val value: String?,
        val details: String,
        val resourceId: String?,
        val visibleLabel: String?,
        val visibleLabels: List<String>,
        val containerLabels: List<String>,
        val function: CameraFunctionId?,
        val confidence: RecognitionConfidence,
        val possibleFunctions: Set<CameraFunctionId>,
        val valueIsRangePosition: Boolean,
        val rangeMinimum: Float?,
        val rangeMaximum: Float?,
        val rangeCurrent: Float?,
        val actions: Set<Int>,
    )
    data class Report(
        val visited: Int,
        val candidates: List<Candidate>,
        val diagnostics: List<String>,
        val truncated: Boolean,
        val screenState: CameraScreenState = CameraScreenState.UNKNOWN,
        val sceneLabels: List<ObservedCameraLabel> = emptyList(),
    )

    enum class ControlSelectorState {
        OPEN_REQUESTED,
        PACKAGE_MISMATCH,
        PRO_NOT_CONFIRMED,
        RECORDING_ACTIVE,
        TREE_TRUNCATED,
        CONTROL_NOT_FOUND,
        CONTROL_AMBIGUOUS,
        CONTROL_NOT_ACTIONABLE,
        ACTION_REJECTED,
    }

    enum class ControlOptionState {
        SELECTION_REQUESTED,
        ALREADY_SELECTED,
        PACKAGE_MISMATCH,
        PRO_NOT_CONFIRMED,
        RECORDING_ACTIVE,
        TREE_TRUNCATED,
        SELECTOR_NOT_CONFIRMED,
        TARGET_NOT_FOUND,
        TARGET_AMBIGUOUS,
        TARGET_NOT_ACTIONABLE,
        ACTION_REJECTED,
    }

    data class ControlOptionResult(
        val state: ControlOptionState,
        val cameraPackage: String? = null,
        val cameraVersion: String? = null,
        val function: CameraFunctionId,
        val targetValue: String,
        val currentValue: String? = null,
        val evidence: List<String> = emptyList(),
    )

    data class ControlSelectorResult(
        val state: ControlSelectorState,
        val cameraPackage: String? = null,
        val cameraVersion: String? = null,
        val function: CameraFunctionId,
        val controlLabel: String? = null,
        val evidence: List<String> = emptyList(),
    )

    data class SelectorOption(
        val label: String,
        val normalizedValue: String?,
        val selected: Boolean,
        val resourceId: String?,
        val actionable: Boolean,
    )

    enum class IsoApplyState {
        REQUESTED,
        SELECTOR_OPENED,
        ALREADY_SET,
        UNSUPPORTED_CAMERA,
        ISO_UNAVAILABLE,
        ISO_VALUE_MISMATCH,
        SELECTOR_CLOSED,
        SELECTOR_MISMATCH,
        ACTION_REJECTED,
    }

    data class IsoApplyResult(
        val state: IsoApplyState,
        val before: String? = null,
        val progress: Float? = null,
    )

    enum class WhiteBalanceStepState {
        REQUESTED,
        ALREADY_AT_TARGET,
        UNSUPPORTED_CAMERA,
        VALUE_UNAVAILABLE,
        VALUE_MISMATCH,
        SELECTOR_CLOSED,
        SELECTOR_MISMATCH,
        ACTION_REJECTED,
    }

    data class WhiteBalanceStepResult(
        val state: WhiteBalanceStepState,
        val before: String? = null,
        val progress: Float? = null,
    )

    enum class ShutterStepState {
        REQUESTED,
        UNSUPPORTED_CAMERA,
        VALUE_UNAVAILABLE,
        VALUE_MISMATCH,
        SELECTOR_CLOSED,
        SELECTOR_MISMATCH,
        PROTECTED_BOUNDARY,
        ACTION_REJECTED,
    }

    enum class ShutterStepDirection(val actionId: Int, val progressDelta: Float) {
        FORWARD(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, 1f),
        BACKWARD(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, -1f),
    }

    data class ShutterStepResult(
        val state: ShutterStepState,
        val before: String? = null,
        val progress: Float? = null,
        val direction: ShutterStepDirection = ShutterStepDirection.FORWARD,
    )

    enum class ProModeState {
        REQUESTED, GESTURE_REQUIRED, MENU_OPENED, MENU_SCROLLED, ALREADY_PRO, UNSUPPORTED_CAMERA,
        MODE_UNAVAILABLE, TARGET_NOT_ACTIONABLE, MODE_MISMATCH, ACTION_REJECTED,
    }

    data class ProModeResult(
        val state: ProModeState,
        val before: Float? = null,
        val recognizedModeLabels: List<String> = emptyList(),
        val scrollableNodeCount: Int = 0,
        val actionableProCount: Int = 0,
        val proLabelCount: Int = 0,
        val proNodeClickableCount: Int = 0,
        val proNodeClickActionCount: Int = 0,
        val proClickOwnerCount: Int = 0,
        val proUnadvertisedClickAttempted: Boolean = false,
        val proAncestorEvidence: List<String> = emptyList(),
        val proGestureBounds: Rect? = null,
    )

    // The caller hands off ownership of an already package-checked root.
    fun inspect(root: AccessibilityNodeInfo, cameraPackage: String = XiaomiCamera.PACKAGE): Report {
        if (cameraPackage.isBlank() || root.packageName?.toString() != cameraPackage) {
            return Report(visited = 0, candidates = emptyList(), diagnostics = emptyList(), truncated = false)
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        val evidenceNodes = mutableListOf<AccessibilityNodeInfo>()
        val candidates = mutableListOf<Candidate>()
        val diagnostics = mutableListOf<String>()
        val sceneLabels = mutableListOf<ObservedCameraLabel>()
        var visited = 0
        var truncated = false

        try {
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node.packageName?.toString() != cameraPackage) continue
                    if (node.isVisibleToUser) {
                        accessibleLabels(node).forEach { label ->
                            label.toString().trim().takeIf { it.isNotEmpty() && it.length <= 80 }?.let {
                                sceneLabels += ObservedCameraLabel(
                                    text = it,
                                    selected = node.isSelected || node.isChecked,
                                    resourceId = node.viewIdResourceName?.takeIf { id -> id.length <= 160 },
                                    actionable = node.isClickable && node.actionList.any {
                                        it.id == AccessibilityNodeInfo.ACTION_CLICK
                                    },
                                )
                            }
                        }
                        evidenceNodes += AccessibilityNodeInfo.obtain(node)
                        if (cameraPackage == XiaomiCamera.PACKAGE) collectDiagnostics(node, diagnostics)
                    }
                    val childCount = node.childCount
                    val childrenToRead = minOf(childCount, MAX_NODES - visited - queue.size)
                    if (childrenToRead < childCount) truncated = true
                    repeat(childrenToRead) { index -> node.getChild(index)?.let(queue::addLast) }
                } finally {
                    node.recycle()
                }
            }
        } finally {
            queue.forEach { it.recycle() }
        }
        val boundedSceneLabels = sceneLabels.distinctBy { listOf(it.text, it.selected, it.resourceId, it.actionable) }
            .take(MAX_SCENE_LABELS)
        val screenState = detectScreenState(boundedSceneLabels)
        try {
            evidenceNodes.forEach { node ->
                candidate(node, cameraPackage, screenState)?.let {
                    if (candidates.size < MAX_CANDIDATES) candidates.add(it)
                    else truncated = true
                    if (cameraPackage != XiaomiCamera.PACKAGE && diagnostics.size < MAX_CANDIDATES) {
                        diagnostics += it.details
                    }
                }
            }
        } finally {
            evidenceNodes.forEach { it.recycle() }
        }
        val unresolvedRangeCount = candidates.count { it.valueIsRangePosition && it.function == null }
        val selectedLabels = boundedSceneLabels.filter { it.selected }.map { it.text }.distinct()
        val uniqueRecognizedCounts = candidates.mapNotNull(Candidate::function).groupingBy { it }.eachCount()
        val rangeContext = UniversalCameraControlRecognizer.recognizeSingleRangeContext(
            screen = screenState,
            rangeCandidateCount = unresolvedRangeCount,
            sceneLabels = boundedSceneLabels.map { it.text },
            selectedLabels = selectedLabels,
        )
        val contextCandidates = candidates.map { candidate ->
            if (candidate.valueIsRangePosition && candidate.function == null && rangeContext.function != null) {
                val selectedValue = UniversalCameraControlRecognizer.selectedValueFor(rangeContext.function, selectedLabels)
                return@map candidate.copy(
                    function = rangeContext.function,
                    confidence = rangeContext.confidence,
                    possibleFunctions = rangeContext.candidates,
                    value = selectedValue ?: candidate.value,
                    valueIsRangePosition = selectedValue == null,
                    details = candidate.details + " sceneMatch=${rangeContext.function}/${rangeContext.confidence}" +
                        (selectedValue?.let { " selectedValue=$it" } ?: ""),
                )
            }
            if (screenState == CameraScreenState.TIME_LAPSE &&
                candidate.function in setOf(CameraFunctionId.TIME_LAPSE_SPEED, CameraFunctionId.TIME_LAPSE_DURATION) &&
                uniqueRecognizedCounts[candidate.function] == 1 && candidate.value == null
            ) {
                val selectedValue = UniversalCameraControlRecognizer.selectedValueFor(candidate.function!!, selectedLabels)
                if (selectedValue != null) return@map candidate.copy(
                    value = selectedValue,
                    details = candidate.details + " selectedValue=$selectedValue",
                )
            }
            val match = UniversalCameraControlRecognizer.recognize(
                CameraControlEvidence(
                    resourceId = candidate.resourceId,
                    visibleLabels = candidate.visibleLabels,
                    containerLabels = candidate.containerLabels,
                    screen = screenState,
                ),
            )
            when {
                match.confidence == RecognitionConfidence.AMBIGUOUS -> candidate.copy(
                    function = null,
                    confidence = RecognitionConfidence.AMBIGUOUS,
                    possibleFunctions = match.candidates,
                )
                match.function != null -> candidate.copy(
                    function = match.function,
                    confidence = match.confidence,
                    possibleFunctions = setOf(match.function),
                )
                else -> candidate
            }
        }
        return Report(visited, contextCandidates, diagnostics, truncated, screenState, boundedSceneLabels)
    }

    /** Opens only the uniquely recognized control in a freshly confirmed Pro photo screen. */
    fun requestControlSelector(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        function: CameraFunctionId,
    ): ControlSelectorResult {
        val cameraPackage = root.packageName?.toString()?.takeIf(String::isNotBlank)
            ?: return ControlSelectorResult(ControlSelectorState.PACKAGE_MISMATCH, function = function)
        fun result(state: ControlSelectorState, label: String? = null, evidence: List<String> = emptyList()) =
            ControlSelectorResult(state, cameraPackage, cameraVersion, function, label, evidence.take(8))

        val report = inspectCopy(root, cameraPackage)
        if (report.screenState == CameraScreenState.RECORDING) return result(ControlSelectorState.RECORDING_ACTIVE)
        if (report.screenState != CameraScreenState.PRO_PHOTO || !isProPhotoSelected(root, cameraVersion)) {
            return result(ControlSelectorState.PRO_NOT_CONFIRMED, evidence = report.sceneLabels.map(ObservedCameraLabel::text))
        }
        if (report.truncated) return result(ControlSelectorState.TREE_TRUNCATED)

        val matches = report.candidates.filter { candidate ->
            candidate.function == function && candidate.confidence in setOf(
                RecognitionConfidence.VERIFIED,
                RecognitionConfidence.PROBABLE,
            ) && candidate.possibleFunctions.all { it == function }
        }
        val actionable = matches.filter { AccessibilityNodeInfo.ACTION_CLICK in it.actions }
        val control = actionable.singleOrNull()
            ?: return result(
                when {
                    matches.isEmpty() -> ControlSelectorState.CONTROL_NOT_FOUND
                    actionable.isEmpty() -> ControlSelectorState.CONTROL_NOT_ACTIONABLE
                    else -> ControlSelectorState.CONTROL_AMBIGUOUS
                },
                evidence = matches.map(Candidate::details),
            )

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(AccessibilityNodeInfo.obtain(root))
        val targets = mutableListOf<AccessibilityNodeInfo>()
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node.packageName?.toString() != cameraPackage || !node.isVisibleToUser) continue
                    val observed = candidate(node, cameraPackage, CameraScreenState.PRO_PHOTO)
                    if (node.isClickable && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK } &&
                        observed?.function == function && observed.confidence in setOf(
                            RecognitionConfidence.VERIFIED,
                            RecognitionConfidence.PROBABLE,
                        ) && observed.possibleFunctions.all { it == function } &&
                        observed.visibleLabels == control.visibleLabels && observed.resourceId == control.resourceId &&
                        observed.details == control.details
                    ) {
                        targets += AccessibilityNodeInfo.obtain(node)
                    }
                    repeat(node.childCount) { index ->
                        if (visited + queue.size < MAX_NODES) node.getChild(index)?.let(queue::addLast)
                    }
                } finally {
                    node.recycle()
                }
            }
        } finally {
            queue.forEach { it.recycle() }
        }
        val target = targets.singleOrNull()
            ?: return result(
                if (targets.isEmpty()) ControlSelectorState.CONTROL_NOT_ACTIONABLE else ControlSelectorState.CONTROL_AMBIGUOUS,
                control.visibleLabel,
                listOf(control.details, "liveTargets=${targets.size}"),
            ).also { targets.forEach(AccessibilityNodeInfo::recycle) }
        return try {
            if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                result(ControlSelectorState.OPEN_REQUESTED, control.visibleLabel, listOf(control.details))
            } else result(ControlSelectorState.ACTION_REJECTED, control.visibleLabel, listOf(control.details))
        } finally {
            targets.forEach(AccessibilityNodeInfo::recycle)
        }
    }

    /** Reads semantic option labels from the current tree; it never activates an option. */
    fun readControlSelectorOptions(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        function: CameraFunctionId,
    ): List<SelectorOption> {
        val cameraPackage = root.packageName?.toString()?.takeIf(String::isNotBlank) ?: return emptyList()
        val report = inspectCopy(root, cameraPackage)
        if (report.truncated || report.screenState == CameraScreenState.RECORDING ||
            report.screenState != CameraScreenState.PRO_PHOTO || !isProPhotoSelected(root, cameraVersion)
        ) return emptyList()
        val recognized = report.sceneLabels.mapNotNull { label ->
            val semantic = CameraValueSemantics.interpret(function, label.text) ?: return@mapNotNull null
            val normalized = semantic.normalizedValue ?: when (semantic.autoState) {
                com.propresets.camera.recognition.ObservedAutoState.AUTO -> "auto"
                com.propresets.camera.recognition.ObservedAutoState.MANUAL -> "manual"
                else -> null
            }
            SelectorOption(label.text, normalized, label.selected, label.resourceId, label.actionable)
        }.distinctBy { listOf(it.normalizedValue, it.label.lowercase(Locale.ROOT), it.resourceId, it.actionable) }
        val choices = recognized.filter(SelectorOption::actionable)
        if (choices.mapNotNull(SelectorOption::normalizedValue).distinct().size < 2 ||
            choices.count(SelectorOption::selected) != 1
        ) return emptyList()
        return choices
    }

    /** Selects a uniquely exposed semantic option; the caller must perform an independent fresh readback. */
    fun requestControlOption(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        function: CameraFunctionId,
        targetValue: String,
    ): ControlOptionResult {
        val cameraPackage = root.packageName?.toString()?.takeIf(String::isNotBlank)
            ?: return ControlOptionResult(ControlOptionState.PACKAGE_MISMATCH, function = function, targetValue = targetValue)
        fun result(state: ControlOptionState, current: String? = null, evidence: List<String> = emptyList()) =
            ControlOptionResult(state, cameraPackage, cameraVersion, function, targetValue, current, evidence.take(8))

        val report = inspectCopy(root, cameraPackage)
        if (report.screenState == CameraScreenState.RECORDING) return result(ControlOptionState.RECORDING_ACTIVE)
        if (report.screenState != CameraScreenState.PRO_PHOTO || !isProPhotoSelected(root, cameraVersion)) {
            return result(ControlOptionState.PRO_NOT_CONFIRMED)
        }
        if (report.truncated) return result(ControlOptionState.TREE_TRUNCATED)
        val options = readControlSelectorOptions(root, cameraVersion, function)
        if (options.isEmpty()) return result(ControlOptionState.SELECTOR_NOT_CONFIRMED)

        val requested = CameraValueSemantics.interpret(function, targetValue)
            ?: return result(ControlOptionState.TARGET_NOT_FOUND, evidence = listOf("target_uninterpretable"))
        val targetState = requested.autoState.takeIf {
            it != com.propresets.camera.recognition.ObservedAutoState.UNKNOWN
        }?.name?.lowercase(Locale.ROOT)
        val targetNormalized = requested.normalizedValue ?: targetState
        val matches = options.filter { option -> option.normalizedValue == targetNormalized }
        val option = matches.singleOrNull()
            ?: return result(
                if (matches.isEmpty()) ControlOptionState.TARGET_NOT_FOUND else ControlOptionState.TARGET_AMBIGUOUS,
                evidence = matches.map(SelectorOption::label),
            )
        if (option.selected) return result(ControlOptionState.ALREADY_SELECTED, option.label)
        if (!option.actionable) return result(ControlOptionState.TARGET_NOT_ACTIONABLE, option.label)

        val targetNodes = findActionableExactLabelNodes(root, cameraPackage, option.label)
        val target = targetNodes.singleOrNull()
            ?: return result(
                if (targetNodes.isEmpty()) ControlOptionState.TARGET_NOT_ACTIONABLE else ControlOptionState.TARGET_AMBIGUOUS,
                option.label,
            ).also { targetNodes.forEach(AccessibilityNodeInfo::recycle) }
        return try {
            if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                result(ControlOptionState.SELECTION_REQUESTED, option.label, listOf("selected=${option.label}"))
            } else result(ControlOptionState.ACTION_REJECTED, option.label)
        } finally {
            targetNodes.forEach(AccessibilityNodeInfo::recycle)
        }
    }

    private fun findActionableExactLabelNodes(
        root: AccessibilityNodeInfo,
        cameraPackage: String,
        exactLabel: String,
    ): List<AccessibilityNodeInfo> {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(AccessibilityNodeInfo.obtain(root))
        val matches = mutableListOf<AccessibilityNodeInfo>()
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node.packageName?.toString() != cameraPackage || !node.isVisibleToUser) continue
                    val labels = accessibleLabels(node).map { it.toString().trim() }
                    if (node.isClickable && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK } &&
                        labels.any { it.equals(exactLabel, ignoreCase = true) }
                    ) matches += AccessibilityNodeInfo.obtain(node)
                    repeat(node.childCount) { index ->
                        if (visited + queue.size < MAX_NODES) node.getChild(index)?.let(queue::addLast)
                    }
                } finally {
                    node.recycle()
                }
            }
        } finally {
            queue.forEach { it.recycle() }
        }
        return matches
    }

    /** Runs the consuming tree walk on a clone so callers can still act on their live root. */
    private fun inspectCopy(root: AccessibilityNodeInfo, cameraPackage: String): Report =
        inspect(AccessibilityNodeInfo.obtain(root), cameraPackage)

    fun readIsoValue(root: AccessibilityNodeInfo): String? {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE) return null
        val keys = root.findAccessibilityNodeInfosByViewId(MANUAL_KEY)
        return try {
            keys.asSequence()
                .filter { it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE && isIsoKey(it) }
                .mapNotNull(::readManualValue)
                .distinct()
                .singleOrNull()
        } finally {
            keys.forEach { it.recycle() }
        }
    }

    fun requestIso100(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        expectedValue: String,
        expectedProgress: Float,
        openSelectorIfNeeded: Boolean = false,
    ): IsoApplyResult {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE || cameraVersion != TESTED_CAMERA_VERSION) {
            return IsoApplyResult(IsoApplyState.UNSUPPORTED_CAMERA)
        }
        val current = readIsoValue(root) ?: return IsoApplyResult(IsoApplyState.ISO_UNAVAILABLE)
        if (current == "100") return IsoApplyResult(IsoApplyState.ALREADY_SET, current)
        if (current != expectedValue || expectedProgress !in 0f..2f) {
            return IsoApplyResult(IsoApplyState.ISO_VALUE_MISMATCH, current)
        }

        val sliders = root.findAccessibilityNodeInfosByViewId(ISO_SLIDER)
        return try {
            val visibleSliders = sliders.filter {
                it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE
            }
            if (visibleSliders.isEmpty() && openSelectorIfNeeded) {
                return if (openIsoRow(root)) {
                IsoApplyResult(IsoApplyState.SELECTOR_OPENED, current, expectedProgress)
                } else {
                    IsoApplyResult(IsoApplyState.SELECTOR_CLOSED, current)
                }
            }
            val slider = visibleSliders.singleOrNull()
                ?: return IsoApplyResult(IsoApplyState.SELECTOR_CLOSED, current, expectedProgress)
            val range = slider.rangeInfo ?: return IsoApplyResult(IsoApplyState.SELECTOR_MISMATCH, current, expectedProgress)
            val supportedRangeType = range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT ||
                range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT
            val scrollForwardId = AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            val exposesScrollForward = slider.actionList.any { it.id == scrollForwardId }
            if (!supportedRangeType || !exposesScrollForward ||
                range.min != -1f || range.max != 23f || range.current != expectedProgress
            ) {
                return IsoApplyResult(IsoApplyState.SELECTOR_MISMATCH, current, range.current)
            }
            if (slider.performAction(scrollForwardId)) {
                IsoApplyResult(IsoApplyState.REQUESTED, current, range.current)
            } else {
                IsoApplyResult(IsoApplyState.ACTION_REJECTED, current, range.current)
            }
        } finally {
            sliders.forEach { it.recycle() }
        }
    }

    fun readIsoProgress(root: AccessibilityNodeInfo): Float? {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE) return null
        val sliders = root.findAccessibilityNodeInfosByViewId(ISO_SLIDER)
        return try {
            sliders.filter {
                it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE
            }.mapNotNull { it.rangeInfo?.takeIf { range -> range.min == -1f && range.max == 23f }?.current }
                .distinct()
                .singleOrNull()
        } finally {
            sliders.forEach { it.recycle() }
        }
    }

    fun readWhiteBalanceValue(root: AccessibilityNodeInfo): String? {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE) return null
        val keys = root.findAccessibilityNodeInfosByViewId(MANUAL_KEY)
        return try {
            keys.asSequence()
                .filter { it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE && isWhiteBalanceKey(it) }
                .mapNotNull(::readWhiteBalanceKeyValue)
                .distinct()
                .singleOrNull()
        } finally {
            keys.forEach { it.recycle() }
        }
    }

    fun readShutterValue(root: AccessibilityNodeInfo): String? {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE) return null
        val keys = root.findAccessibilityNodeInfosByViewId(MANUAL_KEY)
        return try {
            keys.asSequence()
                .filter {
                    it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE &&
                        isShutterKey(it)
                }
                .mapNotNull(::readManualValue)
                .distinct()
                .singleOrNull()
        } finally {
            keys.forEach { it.recycle() }
        }
    }

    fun readShutterProgress(root: AccessibilityNodeInfo): Float? {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE) return null
        val sliders = root.findAccessibilityNodeInfosByViewId(ISO_SLIDER)
        return try {
            sliders.filter {
                it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE &&
                    isInsideManualSliderContainer(it)
            }.mapNotNull { slider ->
                slider.rangeInfo?.takeIf { it.min == SHUTTER_SLIDER_MIN && it.max == SHUTTER_SLIDER_MAX }?.current
            }.distinct().singleOrNull()
        } finally {
            sliders.forEach { it.recycle() }
        }
    }

    fun requestShutterOneStep(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        direction: ShutterStepDirection = ShutterStepDirection.FORWARD,
        expectedValue: String? = null,
        expectedProgress: Float? = null,
    ): ShutterStepResult {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE || cameraVersion != TESTED_CAMERA_VERSION) {
            return ShutterStepResult(ShutterStepState.UNSUPPORTED_CAMERA)
        }
        val current = readShutterValue(root)
            ?: return ShutterStepResult(ShutterStepState.VALUE_UNAVAILABLE)
        if (!manualShutterSpeed.matches(current) || (expectedValue != null && current != expectedValue)) {
            return ShutterStepResult(ShutterStepState.VALUE_MISMATCH, current)
        }
        val sliders = root.findAccessibilityNodeInfosByViewId(ISO_SLIDER)
        return try {
            val candidates = sliders.filter {
                it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE &&
                    isInsideManualSliderContainer(it)
            }
            val slider = candidates.singleOrNull()
                ?: return ShutterStepResult(ShutterStepState.SELECTOR_CLOSED, current)
            val range = slider.rangeInfo
                ?: return ShutterStepResult(ShutterStepState.SELECTOR_MISMATCH, current)
            val supportedRangeType = range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT ||
                range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT
            val atBoundary = when (direction) {
                ShutterStepDirection.FORWARD -> range.current >= range.max
                ShutterStepDirection.BACKWARD -> range.current <= range.min
            }
            val calibratedRange = supportedRangeType && range.min == SHUTTER_SLIDER_MIN &&
                range.max == SHUTTER_SLIDER_MAX && range.current >= range.min && range.current <= range.max &&
                range.current % 1f == 0f
            if (!calibratedRange) {
                return ShutterStepResult(ShutterStepState.SELECTOR_MISMATCH, current, range.current)
            }
            if (ShutterBoundaryPolicy.shouldProtectStep(
                    directionIsBackward = direction == ShutterStepDirection.BACKWARD,
                    currentValue = current,
                    progress = range.current,
                )
            ) {
                return ShutterStepResult(ShutterStepState.PROTECTED_BOUNDARY, current, range.current, direction)
            }
            if (atBoundary || (expectedProgress != null && range.current != expectedProgress) ||
                slider.actionList.none { it.id == direction.actionId }
            ) {
                return ShutterStepResult(ShutterStepState.SELECTOR_MISMATCH, current, range.current)
            }
            if (slider.performAction(direction.actionId)) {
                ShutterStepResult(ShutterStepState.REQUESTED, current, range.current, direction)
            } else {
                ShutterStepResult(ShutterStepState.ACTION_REJECTED, current, range.current, direction)
            }
        } finally {
            sliders.forEach { it.recycle() }
        }
    }

    fun requestWhiteBalance4400(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        expectedValue: String = "4200K",
        expectedProgress: Float = 11f,
    ): WhiteBalanceStepResult {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE || cameraVersion != TESTED_CAMERA_VERSION) {
            return WhiteBalanceStepResult(WhiteBalanceStepState.UNSUPPORTED_CAMERA)
        }
        val current = readWhiteBalanceValue(root)
            ?: return WhiteBalanceStepResult(WhiteBalanceStepState.VALUE_UNAVAILABLE)
        if (current == "4400K") return WhiteBalanceStepResult(WhiteBalanceStepState.ALREADY_AT_TARGET, current)
        if (current != expectedValue) return WhiteBalanceStepResult(WhiteBalanceStepState.VALUE_MISMATCH, current)

        val sliders = root.findAccessibilityNodeInfosByViewId(ISO_SLIDER)
        return try {
            val candidates = sliders.filter {
            it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE &&
                    isInsideManualSliderContainer(it)
            }
            val slider = candidates.singleOrNull()
                ?: return WhiteBalanceStepResult(WhiteBalanceStepState.SELECTOR_CLOSED, current)
            val range = slider.rangeInfo
                ?: return WhiteBalanceStepResult(WhiteBalanceStepState.SELECTOR_MISMATCH, current)
            val supportedRangeType = range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT ||
                range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT
            val scrollForwardId = AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            if (!supportedRangeType || range.min != -1f || range.max != 25f || range.current != expectedProgress ||
                slider.actionList.none { it.id == scrollForwardId }
            ) {
                return WhiteBalanceStepResult(WhiteBalanceStepState.SELECTOR_MISMATCH, current, range.current)
            }
            if (slider.performAction(scrollForwardId)) {
                WhiteBalanceStepResult(WhiteBalanceStepState.REQUESTED, current, range.current)
            } else {
                WhiteBalanceStepResult(WhiteBalanceStepState.ACTION_REJECTED, current, range.current)
            }
        } finally {
            sliders.forEach { it.recycle() }
        }
    }

    fun requestProMode(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        expectedCurrent: Float = MODE_PHOTO_PROGRESS,
        allowOpeningModeMenu: Boolean = true,
        allowModeMenuScroll: Boolean = false,
    ): ProModeResult {
        if (root.packageName?.toString() != XiaomiCamera.PACKAGE || cameraVersion != TESTED_CAMERA_VERSION) {
            return requestSemanticProMode(root, allowOpeningModeMenu, allowModeMenuScroll)
        }
        val selectors = root.findAccessibilityNodeInfosByViewId(MODE_SELECTOR)
        return try {
            val selector = selectors.filter {
                it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE
            }.singleOrNull() ?: return ProModeResult(ProModeState.MODE_UNAVAILABLE)
            val range = selector.rangeInfo ?: return ProModeResult(ProModeState.MODE_UNAVAILABLE)
            val supportedRangeType = range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT ||
                range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT
            if (!supportedRangeType || range.min != -1f || range.max != 7f) {
                return ProModeResult(ProModeState.MODE_MISMATCH, range.current)
            }
            if (range.current == MODE_PRO_PROGRESS) return ProModeResult(ProModeState.ALREADY_PRO, range.current)
            if (range.current != expectedCurrent || expectedCurrent !in 2f..MODE_PHOTO_PROGRESS) {
                return ProModeResult(ProModeState.MODE_MISMATCH, range.current)
            }
            val actionId = AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (selector.actionList.none { it.id == actionId }) {
                return ProModeResult(ProModeState.MODE_MISMATCH, range.current)
            }
            if (selector.performAction(actionId)) {
                ProModeResult(ProModeState.REQUESTED, range.current)
            } else {
                ProModeResult(ProModeState.ACTION_REJECTED, range.current)
            }
        } finally {
            selectors.forEach { it.recycle() }
        }
    }

    private fun requestSemanticProMode(
        root: AccessibilityNodeInfo,
        allowOpeningModeMenu: Boolean,
        allowModeMenuScroll: Boolean,
    ): ProModeResult {
        val cameraPackage = root.packageName?.toString()?.takeIf(String::isNotBlank)
            ?: return ProModeResult(ProModeState.UNSUPPORTED_CAMERA)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(AccessibilityNodeInfo.obtain(root))
        val proOptionNodes = mutableListOf<AccessibilityNodeInfo>()
        val proTargets = mutableListOf<AccessibilityNodeInfo>()
        val menuTargets = mutableListOf<AccessibilityNodeInfo>()
        val scrollTargets = mutableListOf<AccessibilityNodeInfo>()
        val modeCarouselTargets = mutableListOf<AccessibilityNodeInfo>()
        val labels = mutableListOf<ProModeSemantics.ModeLabel>()
        var proLabelCount = 0
        var proNodeClickableCount = 0
        var proNodeClickActionCount = 0
        var proClickOwnerCount = 0
        var unadvertisedProClickAttempted = false
        val proAncestorEvidence = mutableListOf<String>()
        var proGestureBounds: Rect? = null
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < MAX_NODES) {
                val node = queue.removeFirst()
                try {
                    visited++
                    if (node.packageName?.toString() != cameraPackage || !node.isVisibleToUser) continue
                    val nodeLabels = accessibleLabels(node)
                        .map { it.toString().trim() }.filter(String::isNotEmpty)
                    if (node.isScrollable && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD }) {
                        scrollTargets += AccessibilityNodeInfo.obtain(node)
                        if (nodeLabels.count(ProModeSemantics::isCurrentNonProModeLabel) == 1) {
                            modeCarouselTargets += AccessibilityNodeInfo.obtain(node)
                        }
                    }
                    val text = nodeLabels
                    val selected = node.isSelected || node.isChecked || hasSelectedModeAncestor(node, cameraPackage) ||
                        ProModeSemantics.isConfirmedCurrentProIndicator(node.isScrollable, nodeLabels)
                    val proOwner = if (text.any(ProModeSemantics::isProOption)) clickableModeOwner(node, cameraPackage) else null
                    if (text.any(ProModeSemantics::isProOption)) {
                        proLabelCount++
                        proOptionNodes += AccessibilityNodeInfo.obtain(node)
                        if (node.isClickable) proNodeClickableCount++
                        if (node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK }) proNodeClickActionCount++
                        if (proOwner != null) proClickOwnerCount++
                        if (proAncestorEvidence.size < 3) {
                            proAncestorEvidence += proNodeAccessibilityPath(node, cameraPackage)
                        }
                    }
                    val menuOwner = if (text.any(ProModeSemantics::isModeMenu)) clickableModeOwner(node, cameraPackage) else null
                    proOwner?.let(proTargets::add)
                    menuOwner?.let(menuTargets::add)
                    text.forEach { label ->
                        labels += ProModeSemantics.ModeLabel(
                            text = label,
                            selected = selected,
                            actionable = ProModeSemantics.isProOption(label) && proOwner != null ||
                                ProModeSemantics.isModeMenu(label) && menuOwner != null,
                            identity = visited,
                        )
                    }
                    repeat(node.childCount) { index ->
                        if (visited + queue.size < MAX_NODES) node.getChild(index)?.let(queue::addLast)
                    }
                } finally {
                    node.recycle()
                }
            }
            fun result(state: ProModeState): ProModeResult = ProModeResult(
                state = state,
                recognizedModeLabels = labels.asSequence()
                    .map { UniversalCameraControlRecognizer.normalize(it.text) }
                    .filter { label ->
                        isModeSelectorOptionLabel(label) || ProModeSemantics.isProOption(label) ||
                            ProModeSemantics.isModeMenu(label)
                    }
                    .distinct()
                    .take(12)
                    .toList(),
                scrollableNodeCount = scrollTargets.size,
                actionableProCount = proTargets.distinctBy { it.hashCode() }.size,
                proLabelCount = proLabelCount,
                proNodeClickableCount = proNodeClickableCount,
                proNodeClickActionCount = proNodeClickActionCount,
                proClickOwnerCount = proClickOwnerCount,
                proUnadvertisedClickAttempted = unadvertisedProClickAttempted,
                proAncestorEvidence = proAncestorEvidence,
                proGestureBounds = proGestureBounds?.let(::Rect),
            )
            when (ProModeSemantics.decide(labels, allowOpeningModeMenu)) {
                ProModeSemantics.Action.ALREADY_PRO -> return result(ProModeState.ALREADY_PRO)
                ProModeSemantics.Action.SELECT_PRO -> if (proTargets.size == 1) {
                val target = proTargets.single()
                val scrollRequested = if (allowModeMenuScroll) requestScrollToRevealTarget(target, cameraPackage) else null
                if (scrollRequested != null) {
                    return if (scrollRequested) result(ProModeState.MENU_SCROLLED)
                    else result(ProModeState.ACTION_REJECTED)
                }
                return if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    result(ProModeState.REQUESTED)
                } else result(ProModeState.ACTION_REJECTED)
                } else return result(ProModeState.MODE_MISMATCH)
                ProModeSemantics.Action.OPEN_MODE_MENU -> if (menuTargets.size == 1) {
                    val target = menuTargets.single()
                    return if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        result(ProModeState.MENU_OPENED)
                    } else result(ProModeState.ACTION_REJECTED)
                } else return result(ProModeState.MODE_MISMATCH)
                ProModeSemantics.Action.AMBIGUOUS -> return result(ProModeState.MODE_MISMATCH)
                ProModeSemantics.Action.UNAVAILABLE -> {
                    // A visible Pro label with no node action can be tried only once on
                    // the exact label inside a scrollable mode selector. Otherwise it is
                    // a hard stop; scrolling first could move the target out of view.
                    if (labels.any { ProModeSemantics.isProOption(it.text) }) {
                        val target = proOptionNodes.singleOrNull()
                        val hasScrollableModeAncestor = target?.let {
                            hasScrollableModeSelectorAncestor(it, cameraPackage)
                        } == true
                        if (target != null && ProModeSemantics.canAttemptUnadvertisedProSelection(
                                proLabelCount = proLabelCount,
                                hasScrollableModeSelectorAncestor = hasScrollableModeAncestor,
                                proNodeClickable = target.isClickable,
                                proNodeAdvertisesClick = target.actionList.any {
                                    it.id == AccessibilityNodeInfo.ACTION_CLICK
                                },
                                clickOwnerCount = proClickOwnerCount,
                            )
                        ) {
                            // Try once through the exact semantic node. No coordinates or
                            // UI Automator actions are used; a fresh Pro readback is required.
                            unadvertisedProClickAttempted = true
                            return if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                                result(ProModeState.REQUESTED)
                            } else {
                                val bounds = visibleNodeBounds(target, root)
                                val modeOptionCount = labels.asSequence().map(ProModeSemantics.ModeLabel::text)
                                    .map(UniversalCameraControlRecognizer::normalize).distinct()
                                    .count(::isModeSelectorOptionLabel)
                                if (ProModeSemantics.canGestureSelectPro(
                                        proLabelCount, modeOptionCount, target.isClickable,
                                        target.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK },
                                        proClickOwnerCount, bounds != null,
                                    )
                                ) {
                                    proGestureBounds = bounds
                                    result(ProModeState.GESTURE_REQUIRED)
                                } else result(ProModeState.ACTION_REJECTED)
                            }
                        }
                        val bounds = target?.let { visibleNodeBounds(it, root) }
                        val modeOptionCount = labels.asSequence().map(ProModeSemantics.ModeLabel::text)
                            .map(UniversalCameraControlRecognizer::normalize).distinct()
                            .count(::isModeSelectorOptionLabel)
                        if (target != null && ProModeSemantics.canGestureSelectPro(
                                proLabelCount, modeOptionCount, target.isClickable,
                                target.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK },
                                proClickOwnerCount, bounds != null,
                            )
                        ) {
                            proGestureBounds = bounds
                            return result(ProModeState.GESTURE_REQUIRED)
                        }
                        return result(ProModeState.TARGET_NOT_ACTIONABLE)
                    }
                    val visibleModeOptions = labels.asSequence().map(ProModeSemantics.ModeLabel::text)
                        .map(UniversalCameraControlRecognizer::normalize).distinct()
                        .count(::isModeSelectorOptionLabel)
                    val canAdvanceModeCarousel = (allowOpeningModeMenu || allowModeMenuScroll) &&
                        modeCarouselTargets.size == 1 && scrollTargets.size == 1
                    if ((allowModeMenuScroll && visibleModeOptions >= 2 || canAdvanceModeCarousel) && scrollTargets.size == 1) {
                        val target = if (canAdvanceModeCarousel) modeCarouselTargets.single() else scrollTargets.single()
                        return if (target.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                            result(ProModeState.MENU_SCROLLED)
                        } else result(ProModeState.ACTION_REJECTED)
                    }
                    return result(ProModeState.MODE_UNAVAILABLE)
                }
            }
        } finally {
            queue.forEach { it.recycle() }
            proTargets.forEach { it.recycle() }
            proOptionNodes.forEach { it.recycle() }
            menuTargets.forEach { it.recycle() }
            scrollTargets.forEach { it.recycle() }
            modeCarouselTargets.forEach { it.recycle() }
        }
    }

    private fun visibleNodeBounds(target: AccessibilityNodeInfo, root: AccessibilityNodeInfo): Rect? {
        if (!target.isVisibleToUser || target.packageName != root.packageName) return null
        val bounds = Rect()
        val rootBounds = Rect()
        target.getBoundsInScreen(bounds)
        root.getBoundsInScreen(rootBounds)
        if (bounds.isEmpty || rootBounds.isEmpty || !Rect.intersects(bounds, rootBounds)) return null
        return Rect(bounds).apply { intersect(rootBounds) }.takeUnless(Rect::isEmpty)
    }

    private fun hasScrollableModeSelectorAncestor(
        target: AccessibilityNodeInfo,
        cameraPackage: String,
    ): Boolean {
        var current: AccessibilityNodeInfo? = target.parent
        try {
            repeat(6) {
                val node = current ?: return false
                if (node.packageName?.toString() != cameraPackage) return false
                if (node.isScrollable && node.actionList.any {
                        it.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ||
                            it.id == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                    }
                ) return true
                val parent = node.parent
                node.recycle()
                current = parent
            }
            return false
        } finally {
            current?.recycle()
        }
    }

    /** Captures bounded structure only; never records the labels or values of ancestor nodes. */
    private fun proNodeAccessibilityPath(node: AccessibilityNodeInfo, cameraPackage: String): String {
        val path = mutableListOf<String>()
        var current: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(node)
        try {
            repeat(5) {
                val candidate = current ?: return path.joinToString(">")
                if (candidate.packageName?.toString() != cameraPackage) return path.joinToString(">")
                val type = candidate.className?.toString()?.substringAfterLast('.')?.take(32) ?: "unknown"
                val clickAction = candidate.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK }
                path += "$type(v=${candidate.isVisibleToUser},s=${candidate.isSelected || candidate.isChecked},c=${candidate.isClickable},a=$clickAction)"
                val parent = candidate.parent
                candidate.recycle()
                current = parent
            }
            return path.joinToString(">")
        } finally {
            current?.recycle()
        }
    }

    /** Scrolls only when the semantic Pro option is outside a scrollable ancestor's viewport. */
    private fun requestScrollToRevealTarget(
        target: AccessibilityNodeInfo,
        cameraPackage: String,
    ): Boolean? {
        val targetBounds = Rect().also(target::getBoundsInScreen)
        var ancestor = target.parent
        try {
            repeat(MAX_NODES) {
                val current = ancestor ?: return null
                if (current.packageName?.toString() != cameraPackage) return null
                if (current.isScrollable) {
                    val viewport = Rect().also(current::getBoundsInScreen)
                    if (!viewport.isEmpty && !targetBounds.intersect(viewport)) {
                        val direction = when {
                            targetBounds.top >= viewport.bottom -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                            targetBounds.bottom <= viewport.top -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                            targetBounds.left >= viewport.right -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                            targetBounds.right <= viewport.left -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                            else -> null
                        }
                        if (direction != null && current.actionList.any { it.id == direction }) {
                            return current.performAction(direction)
                        }
                    }
                }
                val next = current.parent
                current.recycle()
                ancestor = next
            }
            return null
        } finally {
            ancestor?.recycle()
        }
    }

    fun isSemanticProSelected(root: AccessibilityNodeInfo): Boolean {
        val cameraPackage = root.packageName?.toString()?.takeIf(String::isNotBlank) ?: return false
        val report = inspectCopy(root, cameraPackage)
        if (report.truncated) return false
        // The screen classifier is the single source of truth for an explicit selected Pro photo
        // label. Re-running a separate label walk can disagree on composite OEM accessibility nodes.
        if (report.screenState == CameraScreenState.PRO_PHOTO) return true
        if (report.screenState != CameraScreenState.UNKNOWN) return false
        val selectedProVideo = report.sceneLabels.any { it.selected && ProModeSemantics.isExplicitProVideoLabel(it.text) }
        val selectedProLabel = ProModeSemantics.isConfirmedPro(
            report.sceneLabels.map { ProModeSemantics.ModeLabel(it.text, it.selected) },
        )
        val proControlFunctions = report.candidates.mapNotNull(Candidate::function).toSet()
        return ProModeSemantics.confirmsProPhoto(
            selectedProVideo = selectedProVideo,
            selectedProLabel = selectedProLabel,
            controlFunctions = proControlFunctions,
        )
    }

    /** Rechecks the current screen before every read; session-level confirmation alone may be stale. */
    fun isProPhotoSelected(
        root: AccessibilityNodeInfo,
        cameraVersion: String?,
        observedModeProgress: Float? = null,
    ): Boolean {
        if (root.packageName?.toString() == XiaomiCamera.PACKAGE) {
            val progress = if (ProModeSemantics.mayTrustKnownXiaomiModeRange(
                    root.packageName?.toString(), cameraVersion,
                )
            ) observedModeProgress ?: readModeProgress(root, cameraVersion) else null
            if (progress != null) return progress == MODE_PRO_PROGRESS
            if (cameraVersion == TESTED_CAMERA_VERSION) return false
        }
        return isSemanticProSelected(root)
    }

    private fun clickableModeOwner(node: AccessibilityNodeInfo, cameraPackage: String): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(node)
        repeat(3) {
            val candidate = current ?: return null
            if (candidate.packageName?.toString() == cameraPackage && candidate.isVisibleToUser && candidate.isClickable) {
                return candidate
            }
            val parent = candidate.parent
            candidate.recycle()
            current = parent
        }
        current?.recycle()
        return null
    }

    private fun hasSelectedModeAncestor(node: AccessibilityNodeInfo, cameraPackage: String): Boolean {
        var current = node.parent
        try {
            repeat(2) {
                val parent = current ?: return false
                if (parent.packageName?.toString() != cameraPackage) return false
                if (parent.isSelected || parent.isChecked) return true
                val next = parent.parent
                parent.recycle()
                current = next
            }
            return false
        } finally {
            current?.recycle()
        }
    }

    fun readModeProgress(root: AccessibilityNodeInfo, cameraVersion: String?): Float? {
        if (!ProModeSemantics.mayTrustKnownXiaomiModeRange(root.packageName?.toString(), cameraVersion)) return null
        val selectors = root.findAccessibilityNodeInfosByViewId(MODE_SELECTOR)
        return try {
            selectors.filter {
                it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE
            }.mapNotNull { selector ->
                val range = selector.rangeInfo ?: return@mapNotNull null
                val supported = range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT ||
                    range.type == AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT
                range.current.takeIf {
                    ProModeSemantics.isConfirmedProModeRange(supported, range.min, range.max)
                }
            }.distinct().singleOrNull()
        } finally {
            selectors.forEach { it.recycle() }
        }
    }

    private fun isIsoKey(node: AccessibilityNodeInfo): Boolean =
        accessibleLabels(node).any {
            it.toString().trim().contains("ISO", ignoreCase = true)
        }

    private fun isWhiteBalanceKey(node: AccessibilityNodeInfo): Boolean =
        accessibleLabels(node).any {
            ManualControlLabels.classify(it.toString()) == ManualControlLabels.WHITE_BALANCE
        }

    private fun isShutterKey(node: AccessibilityNodeInfo): Boolean =
        accessibleLabels(node).any {
            ManualControlLabels.classify(it.toString()) == ManualControlLabels.SHUTTER
        }

    private fun readWhiteBalanceKeyValue(key: AccessibilityNodeInfo): String? {
        val inline = listOfNotNull(key.text, key.contentDescription).mapNotNull { raw ->
            val text = raw.toString().trim()
            ManualControlLabels.valueFromLabel(text, ManualControlLabels.WHITE_BALANCE)
                ?: text.takeIf(ManualControlLabels::isValue)?.let(::normalizeWhiteBalanceValue)
        }.distinct().singleOrNull()
        return inline ?: readManualValue(key)?.let(::normalizeWhiteBalanceValue)
    }

    private fun normalizeWhiteBalanceValue(value: String): String = when (value.lowercase(Locale.ROOT)) {
        "auto", "automático" -> "Auto"
        else -> value.uppercase(Locale.ROOT)
    }

    private fun isInsideManualSliderContainer(node: AccessibilityNodeInfo): Boolean {
        var current = node.parent
        try {
            repeat(4) {
                val parent = current ?: return false
                if (parent.viewIdResourceName == MANUAL_SLIDER_CONTAINER) return true
                val next = parent.parent
                parent.recycle()
                current = next
            }
            return false
        } finally {
            current?.recycle()
        }
    }

    private fun openIsoRow(root: AccessibilityNodeInfo): Boolean {
        val rows = root.findAccessibilityNodeInfosByViewId(MANUAL_ITEM)
        return try {
            val isoRows = rows.filter { row ->
                row.isVisibleToUser && row.packageName?.toString() == XiaomiCamera.PACKAGE &&
                    hasIsoKey(row)
            }
            val row = isoRows.singleOrNull() ?: return false
            if (row.actionList.none { it.id == AccessibilityNodeInfo.ACTION_CLICK }) return false
            row.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } finally {
            rows.forEach { it.recycle() }
        }
    }

    private fun hasIsoKey(row: AccessibilityNodeInfo): Boolean {
        val keys = row.findAccessibilityNodeInfosByViewId(MANUAL_KEY)
        return try {
            keys.any { it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE && isIsoKey(it) }
        } finally {
            keys.forEach { it.recycle() }
        }
    }

    private fun collectDiagnostics(node: AccessibilityNodeInfo, output: MutableList<String>) {
        if (output.size >= 60 || node.packageName?.toString() != XiaomiCamera.PACKAGE) return
        val id = node.viewIdResourceName?.takeIf(cameraId::matches)
        if (id == "${XiaomiCamera.PACKAGE}:id/shutter_button") return
        val label = accessibleLabels(node)
            .map { it.toString().trim().take(40) }
            .filter(String::isNotEmpty)
            .distinct()
        val actions = node.actionList.map { action ->
            val title = action.label?.toString()?.trim()?.take(24).orEmpty()
            if (title.isEmpty()) action.id.toString() else "${action.id}:$title"
        }
        val manualRow = id == MANUAL_ITEM
        val rowControl = if (manualRow) manualControlForRow(node) else null
        val keyControl = if (id == MANUAL_KEY) label.mapNotNull(ManualControlLabels::classify).distinct().singleOrNull() else null
        val selectorOption = (node.isClickable || node.isSelected || actions.isNotEmpty()) &&
            (label.any { it.matches(Regex("(?i)(auto|automático|[0-9]{1,5}([/.,][0-9]{1,5})?k?)")) } ||
                id?.contains("iso", ignoreCase = true) == true)
        if (manualRow && rowControl == null) return
        if (!manualRow && keyControl == null && !selectorOption) return

        val kind = when {
            manualRow -> "manual-row"
            keyControl != null -> "manual-key"
            else -> "selector-option"
        }
        val control = rowControl ?: keyControl ?: "unmatched"
        output += "$kind control=$control id=${id ?: "-"} class=${node.className ?: "-"} text=${label.joinToString("|").ifEmpty { "-" }} selected=${node.isSelected} clickable=${node.isClickable} actions=$actions${if (selectorOption) " ancestors=${ancestorPath(node)}" else ""}"
        if (manualRow && rowControl != null) collectRowActions(node, rowControl, output)
    }

    private fun manualControlForRow(row: AccessibilityNodeInfo): String? {
        val keys = row.findAccessibilityNodeInfosByViewId(MANUAL_KEY)
        return try {
            keys.asSequence()
                .filter { it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE }
                .flatMap { key -> sequenceOf(key.text, key.contentDescription).filterNotNull() }
                .mapNotNull { text -> ManualControlLabels.classify(text.toString()) }
                .distinct()
                .singleOrNull()
        } finally {
            keys.forEach { it.recycle() }
        }
    }

    private fun collectRowActions(row: AccessibilityNodeInfo, control: String, output: MutableList<String>) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        repeat(minOf(row.childCount, 12)) { row.getChild(it)?.let(queue::addLast) }
        try {
            while (queue.isNotEmpty() && output.size < 60) {
                val child = queue.removeFirst()
                try {
                    if (child.packageName?.toString() != XiaomiCamera.PACKAGE) continue
                    val id = child.viewIdResourceName?.takeIf(cameraId::matches)
                    if (id == "${XiaomiCamera.PACKAGE}:id/shutter_button") continue
                    val actions = child.actionList.map { it.id }
                    if (child.isClickable || child.isSelected || actions.isNotEmpty()) {
                        val text = listOfNotNull(child.text, child.contentDescription)
                            .map { it.toString().trim().take(40) }
                            .filter(String::isNotEmpty)
                            .distinct()
                            .joinToString("|")
                        output += "manual-row-child control=$control id=${id ?: "-"} class=${child.className ?: "-"} text=${text.ifEmpty { "-" }} selected=${child.isSelected} clickable=${child.isClickable} actions=$actions"
                    }
                    repeat(minOf(child.childCount, 12)) { index -> child.getChild(index)?.let(queue::addLast) }
                } finally {
                    child.recycle()
                }
            }
        } finally {
            queue.forEach { it.recycle() }
        }
    }

    private fun candidate(
        node: AccessibilityNodeInfo,
        cameraPackage: String,
        screen: CameraScreenState = CameraScreenState.UNKNOWN,
    ): Candidate? {
        val idPattern = Regex("${Regex.escape(cameraPackage)}:id/[A-Za-z0-9_]{1,100}")
        val id = node.viewIdResourceName?.takeIf(idPattern::matches)
        if (id == "$cameraPackage:id/shutter_button") return null
        val tokens = id?.substringAfter('/')?.split(idTokens).orEmpty()
            .map { it.lowercase(Locale.ROOT) }
        val range = node.rangeInfo

        val visibleLabels = listOf(node.text, node.contentDescription, node.stateDescription)
            .mapNotNull { it?.toString()?.takeIf { value -> value.length <= 60 } }
            .map(String::trim)
        if (screen == CameraScreenState.MODE_SELECTOR && visibleLabels.any {
                isModeSelectorOptionLabel(UniversalCameraControlRecognizer.normalize(it))
            }) return null
        val matchedLabels = visibleLabels.associateWith { label ->
            labelWithValue.matchEntire(label)?.takeIf { match ->
                ManualControlLabels.isLabeledValue(label) ||
                    semanticLabeledValue(match.groupValues[1], match.groupValues[2], screen)
            }
        }
        val idWords = tokens.joinToString(" ")
        val legacyRecognized = labels.entries.firstOrNull { (_, aliases) ->
            matchedLabels.any { (label, match) ->
                label.lowercase(Locale.ROOT) in aliases || match?.groupValues?.get(1)?.lowercase(Locale.ROOT) in aliases
            } ||
                aliases.any { alias -> alias.length > 1 && (alias in tokens || alias == idWords) }
        }
        val semanticLabels = visibleLabels.map { label ->
            val manualValue = matchedLabels[label]
            val pair = labelWithValue.matchEntire(label)
            val pairedFunction = pair?.let {
                UniversalCameraControlRecognizer.recognize(
                    CameraControlEvidence(visibleLabels = listOf(it.groupValues[1]), screen = screen),
                ).function
            }
            when {
                manualValue != null -> ManualControlLabels.semanticLabelForLabeledValue(label) ?: manualValue.groupValues[1]
                pair != null && pairedFunction != null && CameraValueSemantics.interpret(pairedFunction, pair.groupValues[2]) != null -> pair.groupValues[1]
                else -> label
            }
        }
        val universal = UniversalCameraControlRecognizer.recognize(
            CameraControlEvidence(
                resourceId = id,
                visibleLabels = semanticLabels,
                containerLabels = ancestorPath(node).split('<').map(String::trim).filter(String::isNotEmpty),
                screen = screen,
            ),
        )
        val universalKind = universal.function?.name
        val actionIds = node.actionList.map { it.id }.filter {
            it == AccessibilityNodeInfo.ACTION_CLICK ||
                it == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ||
                it == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ||
                it == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id
        }
        if (isCaptureControl(tokens, visibleLabels)) return null
        val kind = legacyRecognized?.key ?: universalKind ?: if (range != null) "RANGE" else null
        if (kind == null && actionIds.isEmpty()) return null
        val actualKind = kind ?: "UNCLASSIFIED"
        val function = universal.function ?: if (universal.confidence == RecognitionConfidence.AMBIGUOUS) null else when (kind) {
            "PRO" -> CameraFunctionId.PRO_PHOTO
            "ISO" -> CameraFunctionId.ISO
            "SHUTTER" -> CameraFunctionId.SHUTTER_SPEED
            "WB" -> CameraFunctionId.WHITE_BALANCE
            else -> null
        }
        val inlineValue = visibleLabels.firstNotNullOfOrNull { label ->
            val pair = labelWithValue.matchEntire(label) ?: return@firstNotNullOfOrNull null
            val semanticLabel = ManualControlLabels.semanticLabelForLabeledValue(label) ?: pair.groupValues[1]
            val pairedFunction = UniversalCameraControlRecognizer.recognize(
                CameraControlEvidence(visibleLabels = listOf(semanticLabel), screen = screen),
            ).function
            if (pairedFunction != universal.function) return@firstNotNullOfOrNull null
            val manualCode = ManualControlLabels.classify(pair.groupValues[1])
                ?: ManualControlLabels.classify(label)
            manualCode?.let { ManualControlLabels.valueFromLabel(label, it) }
                ?: pair.groupValues[2].takeIf { CameraValueSemantics.interpret(universal.function, it) != null }
        }
        val explicitStateValue = visibleLabels.firstOrNull { CameraValueSemantics.isExplicitStateText(function, it) }
        val value = when {
            explicitStateValue != null -> explicitStateValue
            actualKind == "RANGE" && range != null -> "${range.current} (${range.min}–${range.max})"
            inlineValue != null -> inlineValue
            id == MANUAL_KEY && kind in setOf("ISO", "SHUTTER", "WB") -> readManualValue(node)
            else -> null
        }
        val actions = actionIds
        val label = when (actualKind) {
            "PRO" -> R.string.inspect_control_pro
            "ISO" -> R.string.inspect_control_iso
            "SHUTTER" -> R.string.inspect_control_shutter
            "WB" -> R.string.inspect_control_wb
            "RANGE" -> R.string.inspect_control_range
            else -> null
        }
        val details = buildString {
            append("control=$actualKind id=${id ?: "-"} selected=${node.isSelected} actions=$actions")
            if (universal.function != null) append(" recognition=${universal.confidence}/${universal.method}")
            if (value != null) append(" value=$value")
            if (range != null) append(" rangeType=${range.type} range=${range.min}..${range.max} current=${range.current}")
            if (range != null) append(" ancestors=${ancestorPath(node)}")
        }
        return Candidate(
            label = label,
            value = value,
            details = details,
            resourceId = id,
            visibleLabel = visibleLabels.distinct().singleOrNull(),
            visibleLabels = visibleLabels,
            containerLabels = ancestorPath(node).split('<').map(String::trim).filter(String::isNotEmpty),
            function = function,
            confidence = when {
                universal.confidence == RecognitionConfidence.AMBIGUOUS -> RecognitionConfidence.AMBIGUOUS
                function == null -> RecognitionConfidence.NOT_FOUND
                universal.function != null -> universal.confidence
                else -> RecognitionConfidence.PROBABLE
            },
            possibleFunctions = universal.candidates.ifEmpty { setOfNotNull(function) },
            valueIsRangePosition = actualKind == "RANGE" && range != null,
            rangeMinimum = range?.min,
            rangeMaximum = range?.max,
            rangeCurrent = range?.current,
            actions = actions.toSet(),
        )
    }

    internal fun detectScreenState(sceneLabels: List<ObservedCameraLabel>): CameraScreenState {
        val normalized = sceneLabels.map { UniversalCameraControlRecognizer.normalize(it.text) }
            .filter(String::isNotBlank).toSet()
        val selected = sceneLabels.asSequence().filter(ObservedCameraLabel::selected)
            .map { UniversalCameraControlRecognizer.normalize(it.text) }
            .filter(String::isNotBlank).toSet()
        if (normalized.any {
                it in setOf(
                    "stop recording", "stop video", "detener grabacion", "detener video",
                    "aufnahme stoppen", "aufnahme beenden", "enregistrement arreter", "arreter l enregistrement",
                )
            }) {
            return CameraScreenState.RECORDING
        }
        val visibleModeOptions = normalized.count(::isModeSelectorOptionLabel)
        if (normalized.any(ProModeSemantics::isModeMenu) && visibleModeOptions >= 2) {
            return CameraScreenState.MODE_SELECTOR
        }
        val selectedModeStates = buildSet {
            if (selected.any(UniversalCameraControlRecognizer::isTimeLapseModeLabel)) add(CameraScreenState.TIME_LAPSE)
            if (selected.any { it in setOf("video pro", "pro video", "professional video", "video profesional") }) add(CameraScreenState.PRO_VIDEO)
            if (selected.any { it in setOf("pro", "modo pro", "pro mode", "fotografia profesional", "professional photo") }) add(CameraScreenState.PRO_PHOTO)
            if (selected.any { it in setOf("photo", "foto", "fotografia", "modo foto") }) add(CameraScreenState.PHOTO)
            if (selected.any { it in setOf("video", "modo video", "video mode") }) add(CameraScreenState.VIDEO)
        }
        // Some camera apps expose the currently selected mode as an unselected
        // carousel label, even after the Pro panel is open. Require the Pro option
        // plus a fresh cluster of distinct manual controls before treating that
        // carousel as Pro; a visible Pro option by itself remains insufficient.
        val manualControls = sceneLabels.mapNotNull { ManualControlLabels.classify(it.text) }.toSet()
        val hasStrongProPanel = normalized.any(ProModeSemantics::isProOption) &&
            manualControls.count { it in setOf(
                ManualControlLabels.ISO,
                ManualControlLabels.SHUTTER,
                ManualControlLabels.WHITE_BALANCE,
                ManualControlLabels.FOCUS,
            ) } >= 3
        if (selectedModeStates.isEmpty() && hasStrongProPanel) return CameraScreenState.PRO_PHOTO
        if (selectedModeStates.isEmpty() && visibleModeOptions >= 2) return CameraScreenState.MODE_SELECTOR
        selectedModeStates.singleOrNull()?.let { return it }
        if (selectedModeStates.size > 1) return CameraScreenState.UNKNOWN
        val matches = buildSet {
            if (normalized.any {
                    it in setOf(
                        "stop recording", "stop video", "detener grabacion", "detener video",
                        "aufnahme stoppen", "aufnahme beenden", "enregistrement arreter", "arreter l enregistrement",
                    )
                }) {
                add(CameraScreenState.RECORDING)
            }
            if (selected.any(UniversalCameraControlRecognizer::isTimeLapseModeLabel)) {
                add(CameraScreenState.TIME_LAPSE)
            }
            if (normalized.containsAll(setOf("velocidad", "duracion"))) add(CameraScreenState.TIME_LAPSE)
            if (normalized.any { it in setOf("slow motion", "slowmo", "camara lenta") }) add(CameraScreenState.SLOW_MOTION)
            if (normalized.any { it in setOf("video", "modo video", "video mode") }) add(CameraScreenState.VIDEO)
            if (normalized.any { it in setOf("photo", "foto", "fotografia", "modo foto") }) add(CameraScreenState.PHOTO)
            if (normalized.any { it in setOf("resolucion", "resolution") }) add(CameraScreenState.RESOLUTION_SELECTOR)
            if (normalized.any { it in setOf("fps", "frame rate", "fotogramas por segundo") }) add(CameraScreenState.FRAME_RATE_SELECTOR)
            if (normalized.any { it in setOf("parametros", "parameters", "ajustes manuales", "manual controls") }) add(CameraScreenState.PARAMETER_PANEL)
        }
        if (CameraScreenState.RECORDING in matches) return CameraScreenState.RECORDING
        if (CameraScreenState.TIME_LAPSE in matches) return CameraScreenState.TIME_LAPSE
        if (CameraScreenState.SLOW_MOTION in matches) return CameraScreenState.SLOW_MOTION
        if (CameraScreenState.PRO_VIDEO in matches) return CameraScreenState.PRO_VIDEO
        if (CameraScreenState.PRO_PHOTO in matches) return CameraScreenState.PRO_PHOTO
        return matches.singleOrNull() ?: CameraScreenState.UNKNOWN
    }

    private fun isModeSelectorOptionLabel(normalizedLabel: String): Boolean =
        UniversalCameraControlRecognizer.isTimeLapseModeLabel(normalizedLabel) ||
            normalizedLabel in setOf(
                "photo", "foto", "photography", "fotografia", "video", "modo video", "video mode",
                "pro", "pro mode", "modo pro", "pro video", "video pro", "professional video",
                "video profesional", "professional photo", "fotografia profesional", "portrait", "retrato",
                "slow motion", "slowmo", "camara lenta", "night", "night mode", "modo noche", "nocturno",
                "document", "documents", "document mode", "document scan", "document scanner",
                "documento", "documentos", "modo documento", "escaneo de documentos", "escanear documentos",
                "documenti", "modalita documento", "dokument", "dokumente", "dokumentenmodus",
                "documents mode", "mode document", "scanner de documents", "modo documentos",
                "ドキュメント", "文書", "書類", "文档", "문서", "документы", "сканирование документов",
            )

    internal fun isCaptureControl(resourceIdTokens: List<String>, visibleLabels: List<String>): Boolean {
        val captureIds = setOf("capture", "record", "recording", "takepicture", "takephoto")
        val shutterButtonId = "shutter" in resourceIdTokens &&
            resourceIdTokens.any { it in setOf("button", "btn", "capture") }
        val captureLabels = setOf(
            "shutter", "shutter button", "camera shutter", "photo shutter", "capture button",
            "take photo", "take picture", "capture photo", "capture image",
            "record video", "start video recording", "stop recording", "stop video",
            "obturador", "boton obturador", "boton del obturador", "disparador",
            "tomar foto", "capturar foto", "capturar imagen", "grabar video", "detener grabacion",
        )
        return resourceIdTokens.any { it in captureIds } || shutterButtonId || visibleLabels.any { label ->
            UniversalCameraControlRecognizer.normalize(label) in captureLabels
        }
    }

    private fun semanticLabeledValue(label: String, value: String, screen: CameraScreenState): Boolean {
        val function = UniversalCameraControlRecognizer.recognize(
            CameraControlEvidence(visibleLabels = listOf(label), screen = screen),
        ).function ?: return false
        val interpreted = CameraValueSemantics.interpret(function, value) ?: return false
        return interpreted.normalizedValue != null || interpreted.autoState != com.propresets.camera.recognition.ObservedAutoState.UNKNOWN
    }

    private fun ancestorPath(node: AccessibilityNodeInfo): String {
        val path = mutableListOf<String>()
        var current = node.parent
        try {
            repeat(4) {
                val parent = current ?: return path.joinToString("<")
                val id = parent.viewIdResourceName?.substringAfter(":id/") ?: "-"
                val type = parent.className?.toString()?.substringAfterLast('.') ?: "-"
                path += "$type#$id"
                val next = parent.parent
                parent.recycle()
                current = next
            }
            return path.joinToString("<")
        } finally {
            current?.recycle()
        }
    }

    private fun accessibleLabels(node: AccessibilityNodeInfo): List<CharSequence> =
        listOfNotNull(node.text, node.contentDescription, node.stateDescription)

    private const val MAX_SCENE_LABELS = 80

    private fun readManualValue(key: AccessibilityNodeInfo): String? {
        var ancestor = key.parent
        try {
            repeat(3) {
                val current = ancestor ?: return null
                if (current.packageName?.toString() != XiaomiCamera.PACKAGE) return null
                if (current.viewIdResourceName == MANUAL_ITEM) {
                    val values = current.findAccessibilityNodeInfosByViewId(MANUAL_VALUE)
                    return try {
                        values.filter { it.isVisibleToUser && it.packageName?.toString() == XiaomiCamera.PACKAGE }
                            .mapNotNull { it.text?.toString()?.trim()?.takeIf(ManualControlLabels::isValue) }
                            .distinct()
                            .singleOrNull()
                    } finally {
                        values.forEach { it.recycle() }
                    }
                }
                ancestor = current.parent
                current.recycle()
            }
            return null
        } finally {
            ancestor?.recycle()
        }
    }
}
