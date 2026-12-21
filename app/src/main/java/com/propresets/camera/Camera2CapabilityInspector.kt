package com.propresets.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ColorSpace
import android.graphics.ImageFormat
import android.os.Build
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.ColorSpaceProfiles
import android.hardware.camera2.params.DynamicRangeProfiles
import android.util.Range
import android.util.Size

data class Camera2CameraSnapshot(
    val cameraId: String,
    val facing: String,
    val hardwareLevel: String,
    val logicalPhysicalIds: List<String>,
    val focalLengthsMm: List<Float>,
    val apertures: List<Float>,
    val isoRange: Range<Int>?,
    val exposureTimeRangeNs: Range<Long>?,
    val minimumFocusDistanceDiopters: Float?,
    val rawSupported: Boolean?,
    val jpegOutputSizes: List<Size>,
    val videoOutputSizes: List<Size> = emptyList(),
    val aeTargetFpsRanges: List<Range<Int>> = emptyList(),
    val autofocusModes: List<Int> = emptyList(),
    val opticalStabilizationModes: List<Int> = emptyList(),
    val videoStabilizationModes: List<Int> = emptyList(),
    val tenBitHdrSupported: Boolean? = null,
    val dynamicRangeProfileNames: List<String>? = null,
    val jpegColorSpacesByDynamicRange: List<Camera2DynamicRangeColorSpaceSupport>? = null,
    val ultraHdrJpegSizes: List<Size>? = null,
    val ultraHdrHeicSizes: List<Size>? = null,
    val error: String? = null,
)

data class Camera2DynamicRangeColorSpaceSupport(
    val dynamicRangeProfile: String,
    val jpegColorSpaces: List<String>,
)

data class Camera2InventorySnapshot(
    val cameraPermissionGranted: Boolean,
    val cameras: List<Camera2CameraSnapshot>,
    val error: String? = null,
) {
    fun toDisplayText(): String = buildString {
        appendLine("Camera2 · solo metadatos; no se abrió ningún sensor")
        appendLine("Permiso de cámara concedido: ${if (cameraPermissionGranted) "sí" else "no"}")
        if (error != null) {
            append(error)
            return@buildString
        }
        if (!cameraPermissionGranted) {
            appendLine("Android puede ocultar algunos campos sin ese permiso; la app no lo solicita.")
        }
        appendLine("Cámaras detectadas: ${cameras.size}")
        cameras.forEach { camera ->
            appendLine()
            appendLine("ID ${camera.cameraId} · ${camera.facing} · ${camera.hardwareLevel}")
            if (camera.error != null) {
                appendLine("  No se pudo leer: ${camera.error}")
                return@forEach
            }
            appendLine("  IDs físicos/lógicos: ${camera.logicalPhysicalIds.ifEmpty { listOf("—") }.joinToString()}")
            appendLine("  Distancias focales mm: ${camera.focalLengthsMm.formatFloats()}")
            appendLine("  Aperturas: ${camera.apertures.formatFloats()}")
            appendLine("  Rango ISO: ${camera.isoRange?.let { "${it.lower}–${it.upper}" } ?: "no expuesto"}")
            appendLine(
                "  Exposición ns: ${camera.exposureTimeRangeNs?.let { "${it.lower}–${it.upper}" } ?: "no expuesta"}",
            )
            appendLine(
                "  Enfoque mínimo D: ${camera.minimumFocusDistanceDiopters?.toString() ?: "no expuesto"}",
            )
            appendLine("  RAW: ${camera.rawSupported?.let { if (it) "sí" else "no" } ?: "no expuesto"}")
            appendLine("  Tamaños JPEG: ${camera.jpegOutputSizes.formatSizes()}")
            appendLine("  Tamaños de salida de vídeo Camera2: ${camera.videoOutputSizes.formatSizes()}")
            appendLine("  Rangos FPS AE: ${camera.aeTargetFpsRanges.formatRanges()}")
            appendLine("  Modos AF Camera2: ${camera.autofocusModes.formatInts()}")
            appendLine("  Estabilización óptica Camera2: ${camera.opticalStabilizationModes.formatInts()}")
            appendLine("  Estabilización de vídeo Camera2: ${camera.videoStabilizationModes.formatInts()}")
            appendLine("  Salida HDR de 10 bits Camera2: ${camera.tenBitHdrSupported?.let { if (it) "sí" else "no" } ?: "no expuesta"}")
            appendLine("  Perfiles de rango dinámico Camera2: ${camera.dynamicRangeProfileNames.formatNullableList()}")
            appendLine("  Espacios de color JPEG por rango dinámico Camera2: ${camera.jpegColorSpacesByDynamicRange.formatNullableColorSpaces()}")
            appendLine("  Tamaños Ultra HDR JPEG_R: ${camera.ultraHdrJpegSizes.formatNullableSizes()}")
            appendLine("  Tamaños Ultra HDR HEIC: ${camera.ultraHdrHeicSizes.formatNullableSizes()}")
        }
        appendLine()
        append("Estos datos Camera2 no implican que la cámara nativa muestre o permita automatizar esos controles.")
    }

    private fun List<Float>.formatFloats(): String =
        if (isEmpty()) "no expuesto" else joinToString { value -> "%.2f".format(value) }

    private fun List<Size>.formatSizes(): String =
        if (isEmpty()) "no expuesto" else joinToString { size -> "${size.width}×${size.height}" }

    private fun List<Range<Int>>.formatRanges(): String =
        if (isEmpty()) "no expuesto" else joinToString { range -> "${range.lower}–${range.upper}" }

    private fun List<Int>.formatInts(): String =
        if (isEmpty()) "no expuesto" else joinToString()

    private fun List<String>?.formatNullableList(): String = when {
        this == null -> "no expuestos en esta versión/API"
        isEmpty() -> "ninguno reportado"
        else -> joinToString()
    }

    private fun List<Size>?.formatNullableSizes(): String = when {
        this == null -> "API no disponible o formato no expuesto"
        isEmpty() -> "ningún tamaño reportado"
        else -> formatSizes()
    }

    private fun List<Camera2DynamicRangeColorSpaceSupport>?.formatNullableColorSpaces(): String = when {
        this == null -> "API no disponible o no expuestos"
        isEmpty() -> "ninguna combinación reportada"
        else -> joinToString("; ") { support ->
            "${support.dynamicRangeProfile}: ${support.jpegColorSpaces.ifEmpty { listOf("ninguno") }.joinToString() }"
        }
    }
}

class Camera2CapabilityInspector(context: Context) {
    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(CameraManager::class.java)

    fun inspect(): Camera2InventorySnapshot {
        val permissionGranted = appContext.checkSelfPermission(Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val cameraIds = try {
            cameraManager.cameraIdList
        } catch (error: CameraAccessException) {
            return Camera2InventorySnapshot(
                cameraPermissionGranted = permissionGranted,
                cameras = emptyList(),
                error = "No se pudo consultar la lista Camera2 (${error.reason}).",
            )
        } catch (_: SecurityException) {
            return Camera2InventorySnapshot(
                cameraPermissionGranted = permissionGranted,
                cameras = emptyList(),
                error = "Android no permitió consultar la lista Camera2.",
            )
        }
        return Camera2InventorySnapshot(
            cameraPermissionGranted = permissionGranted,
            cameras = cameraIds.map(::inspectCamera),
        )
    }

    private fun inspectCamera(cameraId: String): Camera2CameraSnapshot = try {
        val characteristics = cameraManager.getCameraCharacteristics(cameraId)
        val capabilities = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        val outputSizes = characteristics
            .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.JPEG)
            ?.sortedByDescending { it.width.toLong() * it.height }
            ?.take(MAX_DISPLAYED_JPEG_SIZES)
            .orEmpty()
            .toList()
        val streamMap = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val videoOutputSizes = streamMap
            ?.getOutputSizes(android.media.MediaRecorder::class.java)
            ?.sortedByDescending { it.width.toLong() * it.height }
            ?.take(MAX_DISPLAYED_VIDEO_SIZES)
            .orEmpty()
            .toList()
        val dynamicRangeProfiles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES)
                ?.supportedProfiles
                ?.map(::dynamicRangeProfileName)
                ?.sorted()
        } else {
            null
        }
        val jpegColorSpacesByDynamicRange = if (Build.VERSION.SDK_INT >= 34) {
            characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_COLOR_SPACE_PROFILES)
                ?.let { profiles ->
                    characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES)
                        ?.supportedProfiles
                        ?.sorted()
                        ?.map { profile ->
                            Camera2DynamicRangeColorSpaceSupport(
                                dynamicRangeProfile = dynamicRangeProfileName(profile),
                                jpegColorSpaces = profiles
                                    .getSupportedColorSpacesForDynamicRange(ImageFormat.JPEG, profile)
                                    .map(ColorSpace.Named::name)
                                    .sorted(),
                            )
                        }
                }
        } else {
            null
        }
        val ultraHdrJpegSizes = if (Build.VERSION.SDK_INT >= 34) {
            streamMap?.getOutputSizes(ImageFormat.JPEG_R)?.toList().orEmpty()
        } else {
            null
        }
        val ultraHdrHeicSizes = if (Build.VERSION.SDK_INT >= 36) {
            streamMap?.getOutputSizes(ImageFormat.HEIC_ULTRAHDR)?.toList().orEmpty()
        } else {
            null
        }
        Camera2CameraSnapshot(
            cameraId = cameraId,
            facing = facingName(characteristics.get(CameraCharacteristics.LENS_FACING)),
            hardwareLevel = hardwareLevelName(characteristics.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)),
            logicalPhysicalIds = characteristics.physicalCameraIds.sorted(),
            focalLengthsMm = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                ?.toList().orEmpty(),
            apertures = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                ?.toList().orEmpty(),
            isoRange = characteristics.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE),
            exposureTimeRangeNs = characteristics.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE),
            minimumFocusDistanceDiopters = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE),
            rawSupported = capabilities?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW),
            jpegOutputSizes = outputSizes,
            videoOutputSizes = videoOutputSizes,
            aeTargetFpsRanges = characteristics.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?.toList().orEmpty(),
            autofocusModes = characteristics.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                ?.toList().orEmpty(),
            opticalStabilizationModes = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                ?.toList().orEmpty(),
            videoStabilizationModes = characteristics.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                ?.toList().orEmpty(),
            tenBitHdrSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                capabilities?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DYNAMIC_RANGE_TEN_BIT)
            } else {
                null
            },
            dynamicRangeProfileNames = dynamicRangeProfiles,
            jpegColorSpacesByDynamicRange = jpegColorSpacesByDynamicRange,
            ultraHdrJpegSizes = ultraHdrJpegSizes,
            ultraHdrHeicSizes = ultraHdrHeicSizes,
        )
    } catch (error: CameraAccessException) {
        failedCamera(cameraId, "CameraAccessException ${error.reason}")
    } catch (_: SecurityException) {
        failedCamera(cameraId, "acceso restringido por Android")
    }

    private fun failedCamera(cameraId: String, reason: String) = Camera2CameraSnapshot(
        cameraId = cameraId,
        facing = "desconocida",
        hardwareLevel = "desconocido",
        logicalPhysicalIds = emptyList(),
        focalLengthsMm = emptyList(),
        apertures = emptyList(),
        isoRange = null,
        exposureTimeRangeNs = null,
        minimumFocusDistanceDiopters = null,
        rawSupported = null,
        jpegOutputSizes = emptyList(),
        videoOutputSizes = emptyList(),
        aeTargetFpsRanges = emptyList(),
        autofocusModes = emptyList(),
        opticalStabilizationModes = emptyList(),
        videoStabilizationModes = emptyList(),
        error = reason,
    )

    private fun facingName(value: Int?): String = when (value) {
        CameraCharacteristics.LENS_FACING_BACK -> "trasera"
        CameraCharacteristics.LENS_FACING_FRONT -> "frontal"
        CameraCharacteristics.LENS_FACING_EXTERNAL -> "externa"
        else -> "desconocida"
    }

    private fun hardwareLevelName(value: Int?): String = when (value) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
        else -> "desconocido"
    }

    private fun dynamicRangeProfileName(profile: Long): String = when (profile) {
        DynamicRangeProfiles.STANDARD -> "SDR estándar"
        DynamicRangeProfiles.HLG10 -> "HLG10"
        DynamicRangeProfiles.HDR10 -> "HDR10"
        DynamicRangeProfiles.HDR10_PLUS -> "HDR10+"
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_OEM -> "Dolby Vision 10-bit OEM"
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_OEM_PO -> "Dolby Vision 10-bit OEM optimizado"
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_REF -> "Dolby Vision 10-bit Reference"
        DynamicRangeProfiles.DOLBY_VISION_10B_HDR_REF_PO -> "Dolby Vision 10-bit Reference optimizado"
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_OEM -> "Dolby Vision 8-bit OEM"
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_OEM_PO -> "Dolby Vision 8-bit OEM optimizado"
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_REF -> "Dolby Vision 8-bit Reference"
        DynamicRangeProfiles.DOLBY_VISION_8B_HDR_REF_PO -> "Dolby Vision 8-bit Reference optimizado"
        else -> "Perfil dinámico no clasificado ($profile)"
    }

    private companion object {
        const val MAX_DISPLAYED_JPEG_SIZES = 4
        const val MAX_DISPLAYED_VIDEO_SIZES = 4
    }
}
