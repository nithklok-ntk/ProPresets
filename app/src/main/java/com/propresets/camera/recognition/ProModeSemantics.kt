package com.propresets.camera.recognition

/** Semantic labels used to locate and confirm Pro without OEM-specific coordinates or IDs. */
object ProModeSemantics {
    enum class Action { ALREADY_PRO, SELECT_PRO, OPEN_MODE_MENU, AMBIGUOUS, UNAVAILABLE }

    private val proOptions = setOf(
        "pro",
        "pro photo",
        "photo pro",
        "professional",
        "professional photo",
        "professional photography",
        "professional mode",
        "pro photography",
        "pro photo mode",
        "fotografia profesional",
        "fotografia pro",
        "modo fotografia profesional",
        "modo fotografia pro",
        "foto pro",
        "modo pro",
        "modo profesional",
        "pro mode",
        "pro camera",
        "professional mode photo",
        "professional camera",
        "photo professionnelle",
        "mode professionnel photo",
        "foto profissional",
        "fotografia profissional",
        "modo profissional",
        "fotografia professionale",
        "modalita professionale",
        "profi foto",
        "professionelle fotografie",
        "professioneller fotomodus",
        "profesyonel fotograf",
        "profesyonel fotografcilik",
        "profesyonel fotoğraf",
        "profesyonel fotoğrafçılık",
        "プロ写真",
        "プロ撮影",
        "专业照片",
        "专业摄影",
        "프로 사진",
        "프로 촬영",
        "профессиональная фотография",
        "профессиональный режим",
        "प्रो फोटो",
        "पेशेवर फोटोग्राफी",
        "chuyên nghiệp",
        "chụp ảnh chuyên nghiệp",
        "الوضع الاحترافي",
        "تصوير احترافي",
    )
    private val modeMenus = setOf(
        "mode",
        "modes",
        "camera mode",
        "camera modes",
        "shooting mode",
        "shooting modes",
        "change mode",
        "switch mode",
        "select mode",
        "choose mode",
        "more modes",
        "modo",
        "modos",
        "cambiar modo",
        "seleccionar modo",
        "elegir modo",
        "mas modos",
        "modo de camara",
        "modos de camara",
        "modo de disparo",
        "modos de disparo",
        "mode de prise de vue",
        "modes de prise de vue",
        "modalita di scatto",
        "modalita fotocamera",
        "aufnahmemodus",
        "aufnahmemodi",
        "拍摄模式",
        "拍攝模式",
        "撮影モード",
        "촬영 모드",
        "режим камеры",
        "режимы съемки",
        "сменить режим",
        "कैमरा मोड",
        "मोड बदलें",
        "chế độ máy ảnh",
        "đổi chế độ",
        "وضع الكاميرا",
        "تغيير الوضع",
    )
    private val normalizedProOptions = proOptions.map(::normalize).toSet()
    private val normalizedModeMenus = modeMenus.map(::normalize).toSet()
    private val explicitProVideoLabels = setOf(
        "pro video", "video pro", "professional video", "video profesional",
        "pro video mode", "professional video mode", "modo video profesional",
    ).map(::normalize).toSet()
    private val currentNonProModes = setOf(
        "photo", "photography", "foto", "fotografia", "video", "video mode", "modo video",
        "portrait", "retrato", "night", "night mode", "modo noche", "nocturno", "panorama",
        "slow motion", "slowmo", "camara lenta", "time lapse", "timelapse", "lapso de tiempo",
        "document", "documents", "document mode", "document scan", "document scanner",
        "documento", "documentos", "modo documento", "escaneo de documentos", "escanear documentos",
        "documenti", "modalita documento", "dokument", "dokumente", "dokumentenmodus",
        "documents mode", "mode document", "scanner de documents", "modo documentos",
        "ドキュメント", "文書", "書類", "文档", "문서", "документы", "сканирование документов",
    ).map(::normalize).toSet()

    fun isProOption(label: String): Boolean = normalize(label) in normalizedProOptions

    /** Generic `Pro` is ambiguous; only explicit video-qualified labels indicate Pro video. */
    fun isExplicitProVideoLabel(label: String): Boolean = normalize(label) in explicitProVideoLabels

    fun isModeMenu(label: String): Boolean = normalize(label) in normalizedModeMenus

    /** A scrollable control may be treated as a mode carousel only when it names one known non-Pro mode. */
    fun isCurrentNonProModeLabel(label: String): Boolean {
        val normalized = normalize(label)
        return normalized in currentNonProModes && !isProOption(normalized)
    }

    /** A scrollable mode selector's exact accessible label describes its current mode. */
    fun isConfirmedCurrentProIndicator(isScrollable: Boolean, labels: List<String>): Boolean =
        isScrollable && labels.map(::normalize).filter(String::isNotBlank).distinct()
            .singleOrNull()?.let(::isProOption) == true

    /** Strong mode evidence for cameras that expose the Pro control surface but omit selected state. */
    fun hasProPhotoControlCluster(functions: Set<CameraFunctionId>): Boolean {
        val core = setOf(
            CameraFunctionId.ISO,
            CameraFunctionId.WHITE_BALANCE,
            CameraFunctionId.SHUTTER_SPEED,
            CameraFunctionId.FOCUS,
            CameraFunctionId.EXPOSURE_COMPENSATION,
        )
        return functions.intersect(core).size >= 3
    }

    fun confirmsProPhoto(
        selectedProVideo: Boolean,
        selectedProLabel: Boolean,
        controlFunctions: Set<CameraFunctionId>,
    ): Boolean = !selectedProVideo &&
        (selectedProLabel || hasProPhotoControlCluster(controlFunctions))

    /** Validates the known Xiaomi camera mode-selector range before trusting its current value. */
    fun isConfirmedProModeRange(supportedType: Boolean, minimum: Float, maximum: Float): Boolean =
        supportedType && minimum == -1f && maximum == 7f

    /** The private selector range is valid only for the exact camera build it was calibrated against. */
    fun mayTrustKnownXiaomiModeRange(cameraPackage: String?, cameraVersion: String?): Boolean =
        cameraPackage == "com.android.camera" && cameraVersion == "6.4.000500.1"

    fun decide(labels: List<ModeLabel>, allowOpeningModeMenu: Boolean = true): Action {
        if (isConfirmedPro(labels)) return Action.ALREADY_PRO
        val proControls = labels.filter { it.actionable && isProOption(it.text) }.map(ModeLabel::identity).distinct()
        if (proControls.size > 1) return Action.AMBIGUOUS
        if (proControls.size == 1) return Action.SELECT_PRO
        if (!allowOpeningModeMenu) return Action.UNAVAILABLE
        val menuControls = labels.filter { it.actionable && isModeMenu(it.text) }.map(ModeLabel::identity).distinct()
        return when (menuControls.size) {
            0 -> Action.UNAVAILABLE
            1 -> Action.OPEN_MODE_MENU
            else -> Action.AMBIGUOUS
        }
    }

    /**
     * Allows a single semantic click attempt when an exact Pro label is nested in a
     * scrollable mode selector but the OEM tree omits CLICK from the node and ancestors.
     * The caller must still verify the resulting mode before treating it as selected.
     */
    fun canAttemptUnadvertisedProSelection(
        proLabelCount: Int,
        hasScrollableModeSelectorAncestor: Boolean,
        proNodeClickable: Boolean,
        proNodeAdvertisesClick: Boolean,
        clickOwnerCount: Int,
    ): Boolean = proLabelCount == 1 && hasScrollableModeSelectorAncestor &&
        !proNodeClickable && !proNodeAdvertisesClick && clickOwnerCount == 0

    /**
     * A bounded gesture may be used only for the unique exact Pro label in a
     * recognized mode list when the accessibility tree exposes no click action.
     * The caller must derive bounds from that live node and verify Pro afterward.
     */
    fun canGestureSelectPro(
        proLabelCount: Int,
        modeOptionCount: Int,
        proNodeClickable: Boolean,
        proNodeAdvertisesClick: Boolean,
        clickOwnerCount: Int,
        hasVisibleBounds: Boolean,
    ): Boolean = proLabelCount == 1 && modeOptionCount >= 1 &&
        !proNodeClickable && !proNodeAdvertisesClick && clickOwnerCount == 0 && hasVisibleBounds

    fun isConfirmedPro(labels: List<ModeLabel>): Boolean = labels.any { label ->
        val normalized = normalize(label.text)
        if (normalized.contains("not selected") || normalized.contains("no seleccionado")) return@any false
        label.selected && isProOption(label.text) || normalized in normalizedConfirmedProLabels
    }

    private val confirmedProLabels = setOf(
        "pro selected",
        "selected pro",
        "pro current",
        "current pro",
        "pro active",
        "active pro",
        "pro mode selected",
        "professional mode selected",
        "professional photo selected",
        "pro photo selected",
        "modo pro seleccionado",
        "pro seleccionado",
        "modo profesional seleccionado",
        "fotografia profesional seleccionada",
    )
    private val normalizedConfirmedProLabels = confirmedProLabels.map(::normalize).toSet()

    private fun normalize(value: String): String =
        UniversalCameraControlRecognizer.normalize(value)

    data class ModeLabel(
        val text: String,
        val selected: Boolean,
        val actionable: Boolean = false,
        val identity: Int = text.hashCode(),
    )
}
