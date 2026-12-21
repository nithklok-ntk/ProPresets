package com.propresets.camera.calibration

import kotlinx.coroutines.flow.Flow

data class CameraCalibrationRecord(
    val calibration: CameraCalibration,
    val route: List<CalibrationRouteStep>,
    val values: List<CalibratedValue>,
)

interface CalibrationRepository {
    fun observeAll(): Flow<List<CameraCalibration>>
    suspend fun get(id: String): CameraCalibrationRecord?
    suspend fun saveDraft(record: CameraCalibrationRecord)
    /** Inserts an automatically observed draft once without replacing concurrent or verified data. */
    suspend fun saveDraftIfAbsent(record: CameraCalibrationRecord): Boolean
    suspend fun updateDraft(record: CameraCalibrationRecord): Boolean
    suspend fun promoteVerified(id: String, evidence: CalibrationVerificationEvidence): Boolean
    suspend fun markStale(id: String, updatedAtEpochMillis: Long): Boolean
    suspend fun delete(id: String): Boolean
}
