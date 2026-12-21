package com.propresets.camera.calibration.data

import com.propresets.camera.calibration.CalibrationRepository
import com.propresets.camera.calibration.CameraCalibrationRecord
import com.propresets.camera.calibration.CalibrationVerificationEvidence
import com.propresets.camera.calibration.data.local.CalibrationDao
import com.propresets.camera.calibration.data.local.toDomain
import com.propresets.camera.calibration.data.local.toEntity
import kotlinx.coroutines.flow.map

class RoomCalibrationRepository(private val dao: CalibrationDao) : CalibrationRepository {
    override fun observeAll() = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(id: String): CameraCalibrationRecord? = dao.getRecord(id)?.let { record ->
        CameraCalibrationRecord(
            calibration = record.calibration.toDomain(),
            route = record.route.sortedBy { it.position }.map { it.toDomain() },
            values = record.values.sortedBy { it.position }.map { it.toDomain() },
        )
    }

    override suspend fun saveDraft(record: CameraCalibrationRecord) {
        require(record.calibration.validation == com.propresets.camera.calibration.CalibrationValidation.DRAFT)
        dao.saveDraft(
            com.propresets.camera.calibration.data.local.CameraCalibrationRecordEntity(
                calibration = record.calibration.toEntity(),
                route = record.route.map { it.toEntity() },
                values = record.values.map { it.toEntity() },
            ),
        )
    }

    override suspend fun saveDraftIfAbsent(record: CameraCalibrationRecord): Boolean {
        require(record.calibration.validation == com.propresets.camera.calibration.CalibrationValidation.DRAFT)
        return dao.saveDraftIfAbsent(
            com.propresets.camera.calibration.data.local.CameraCalibrationRecordEntity(
                calibration = record.calibration.toEntity(),
                route = record.route.map { it.toEntity() },
                values = record.values.map { it.toEntity() },
            ),
        )
    }

    override suspend fun updateDraft(record: CameraCalibrationRecord): Boolean {
        require(record.calibration.validation == com.propresets.camera.calibration.CalibrationValidation.DRAFT)
        return dao.updateDraft(
            com.propresets.camera.calibration.data.local.CameraCalibrationRecordEntity(
                calibration = record.calibration.toEntity(),
                route = record.route.map { it.toEntity() },
                values = record.values.map { it.toEntity() },
            ),
        )
    }

    override suspend fun promoteVerified(id: String, evidence: CalibrationVerificationEvidence): Boolean {
        val record = dao.getRecord(id) ?: return false
        if (record.calibration.selectorLabel.isBlank()) return false
        return dao.promoteVerified(id, evidence)
    }

    override suspend fun markStale(id: String, updatedAtEpochMillis: Long) = dao.markStale(id, updatedAtEpochMillis)
    override suspend fun delete(id: String) = dao.delete(id)
}
