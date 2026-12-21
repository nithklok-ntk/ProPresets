package com.propresets.camera.calibration.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.propresets.camera.calibration.CalibratedAutoState
import com.propresets.camera.calibration.CalibratedValue
import com.propresets.camera.calibration.CalibrationDeviceScope
import com.propresets.camera.calibration.CalibrationRouteStep
import com.propresets.camera.calibration.CalibrationValidation
import com.propresets.camera.calibration.CameraCalibration
import com.propresets.camera.recognition.CameraFunctionId
import com.propresets.camera.recognition.CameraScreenState
import com.propresets.camera.recognition.NavigationActionType

@Entity(
    tableName = "camera_calibrations",
    indices = [
        Index(value = ["compatibility_key"]),
        Index(value = ["compatibility_key", "function_id", "screen_state"]),
    ],
)
data class CameraCalibrationEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "compatibility_key") val compatibilityKey: String,
    @ColumnInfo(name = "manufacturer") val manufacturer: String,
    @ColumnInfo(name = "model_code") val modelCode: String,
    @ColumnInfo(name = "android_api_level") val androidApiLevel: Int,
    @ColumnInfo(name = "system_build") val systemBuild: String?,
    @ColumnInfo(name = "camera_package") val cameraPackage: String,
    @ColumnInfo(name = "camera_version") val cameraVersion: String?,
    @ColumnInfo(name = "locale_tag") val localeTag: String,
    @ColumnInfo(name = "window_width_px") val windowWidthPx: Int,
    @ColumnInfo(name = "window_height_px") val windowHeightPx: Int,
    @ColumnInfo(name = "density_dpi") val densityDpi: Int,
    @ColumnInfo(name = "orientation") val orientation: String,
    @ColumnInfo(name = "camera_facing") val cameraFacing: String?,
    @ColumnInfo(name = "lens_id") val lensId: String?,
    @ColumnInfo(name = "screen_state") val screenState: String,
    @ColumnInfo(name = "function_id") val functionId: String,
    @ColumnInfo(name = "selector_resource_id") val selectorResourceId: String?,
    @ColumnInfo(name = "selector_label") val selectorLabel: String,
    @ColumnInfo(name = "unit_code") val unitCode: String?,
    @ColumnInfo(name = "visible_value") val visibleValue: String?,
    @ColumnInfo(name = "normalized_value") val normalizedValue: String?,
    @ColumnInfo(name = "range_minimum") val rangeMinimum: Double?,
    @ColumnInfo(name = "range_maximum") val rangeMaximum: Double?,
    @ColumnInfo(name = "range_step") val rangeStep: Double?,
    @ColumnInfo(name = "auto_state") val autoState: String,
    @ColumnInfo(name = "validation") val validation: String,
    @ColumnInfo(name = "last_validated_at_epoch_millis") val lastValidatedAtEpochMillis: Long?,
    @ColumnInfo(name = "verification_action_id") val verificationActionId: String?,
    @ColumnInfo(name = "verification_readback_id") val verificationReadbackId: String?,
    @ColumnInfo(name = "verification_value") val verificationValue: String?,
    @ColumnInfo(name = "updated_at_epoch_millis") val updatedAtEpochMillis: Long,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int,
)

@Entity(
    tableName = "calibration_route_steps",
    primaryKeys = ["calibration_id", "position"],
    foreignKeys = [ForeignKey(
        entity = CameraCalibrationEntity::class,
        parentColumns = ["id"], childColumns = ["calibration_id"], onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["calibration_id"])],
)
data class CalibrationRouteStepEntity(
    @ColumnInfo(name = "calibration_id") val calibrationId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "from_state") val fromState: String,
    @ColumnInfo(name = "to_state") val toState: String,
    @ColumnInfo(name = "action_type") val actionType: String,
    @ColumnInfo(name = "target_function") val targetFunction: String?,
    @ColumnInfo(name = "selector_resource_id") val selectorResourceId: String?,
    @ColumnInfo(name = "expected_label") val expectedLabel: String?,
    @ColumnInfo(name = "timeout_millis") val timeoutMillis: Long,
    @ColumnInfo(name = "max_retries") val maxRetries: Int,
    @ColumnInfo(name = "verified") val verified: Boolean,
)

@Entity(
    tableName = "calibration_values",
    primaryKeys = ["calibration_id", "position"],
    foreignKeys = [ForeignKey(
        entity = CameraCalibrationEntity::class,
        parentColumns = ["id"], childColumns = ["calibration_id"], onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["calibration_id"])],
)
data class CalibratedValueEntity(
    @ColumnInfo(name = "calibration_id") val calibrationId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "visible_value") val visibleValue: String,
    @ColumnInfo(name = "unit_code") val unitCode: String?,
    @ColumnInfo(name = "normalized_value") val normalizedValue: String?,
)

internal fun CameraCalibration.toEntity() = CameraCalibrationEntity(
    id = id,
    compatibilityKey = scope.compatibilityKey,
    manufacturer = scope.manufacturer,
    modelCode = scope.modelCode,
    androidApiLevel = scope.androidApiLevel,
    systemBuild = scope.systemBuild,
    cameraPackage = scope.cameraPackage,
    cameraVersion = scope.cameraVersion,
    localeTag = scope.localeTag,
    windowWidthPx = scope.windowWidthPx,
    windowHeightPx = scope.windowHeightPx,
    densityDpi = scope.densityDpi,
    orientation = scope.orientation,
    cameraFacing = scope.cameraFacing,
    lensId = scope.lensId,
    screenState = screen.name,
    functionId = function.name,
    selectorResourceId = selectorResourceId,
    selectorLabel = selectorLabel,
    unitCode = unitCode,
    visibleValue = visibleValue,
    normalizedValue = normalizedValue,
    rangeMinimum = rangeMinimum,
    rangeMaximum = rangeMaximum,
    rangeStep = rangeStep,
    autoState = autoState.name,
    validation = validation.name,
    lastValidatedAtEpochMillis = lastValidatedAtEpochMillis,
    verificationActionId = verificationActionId,
    verificationReadbackId = verificationReadbackId,
    verificationValue = verificationValue,
    updatedAtEpochMillis = updatedAtEpochMillis,
    schemaVersion = schemaVersion,
)

internal fun CameraCalibrationEntity.toDomain() = CameraCalibration(
    id = id,
    scope = CalibrationDeviceScope(
        manufacturer, modelCode, androidApiLevel, systemBuild, cameraPackage, cameraVersion,
        localeTag, windowWidthPx, windowHeightPx, densityDpi, orientation, cameraFacing, lensId,
    ),
    screen = CameraScreenState.valueOf(screenState),
    function = CameraFunctionId.valueOf(functionId),
    selectorResourceId = selectorResourceId,
    selectorLabel = selectorLabel,
    unitCode = unitCode,
    visibleValue = visibleValue,
    normalizedValue = normalizedValue,
    rangeMinimum = rangeMinimum,
    rangeMaximum = rangeMaximum,
    rangeStep = rangeStep,
    autoState = CalibratedAutoState.valueOf(autoState),
    validation = CalibrationValidation.valueOf(validation),
    lastValidatedAtEpochMillis = lastValidatedAtEpochMillis,
    verificationActionId = verificationActionId,
    verificationReadbackId = verificationReadbackId,
    verificationValue = verificationValue,
    updatedAtEpochMillis = updatedAtEpochMillis,
    schemaVersion = schemaVersion,
)

internal fun CalibrationRouteStep.toEntity() = CalibrationRouteStepEntity(
    calibrationId, position, from.name, to.name, action.name, target?.name,
    selectorResourceId, expectedLabel, timeoutMillis, maxRetries, verified,
)

internal fun CalibrationRouteStepEntity.toDomain() = CalibrationRouteStep(
    calibrationId, position, CameraScreenState.valueOf(fromState), CameraScreenState.valueOf(toState),
    NavigationActionType.valueOf(actionType), targetFunction?.let(CameraFunctionId::valueOf),
    selectorResourceId, expectedLabel, timeoutMillis, maxRetries, verified,
)

internal fun CalibratedValue.toEntity() = CalibratedValueEntity(
    calibrationId, position, visibleValue, unitCode, normalizedValue,
)

internal fun CalibratedValueEntity.toDomain() = CalibratedValue(
    calibrationId, position, visibleValue, unitCode, normalizedValue,
)
