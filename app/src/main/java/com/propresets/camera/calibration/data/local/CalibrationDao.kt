package com.propresets.camera.calibration.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.propresets.camera.calibration.CalibrationVerificationEvidence
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CalibrationDao {
    @Query("SELECT * FROM camera_calibrations ORDER BY updated_at_epoch_millis DESC")
    abstract fun observeAll(): Flow<List<CameraCalibrationEntity>>

    @Transaction
    @Query("SELECT * FROM camera_calibrations WHERE id = :id LIMIT 1")
    abstract suspend fun getRecord(id: String): CameraCalibrationRecordEntity?

    @Query("SELECT * FROM camera_calibrations WHERE compatibility_key = :scopeKey AND function_id = :functionId AND screen_state = :screenState AND validation = 'VERIFIED' ORDER BY last_validated_at_epoch_millis DESC")
    abstract fun observeVerified(scopeKey: String, functionId: String, screenState: String): Flow<List<CameraCalibrationEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertCalibration(calibration: CameraCalibrationEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertRouteSteps(steps: List<CalibrationRouteStepEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertValues(values: List<CalibratedValueEntity>)

    @Update
    protected abstract suspend fun updateCalibration(calibration: CameraCalibrationEntity): Int

    @Query("DELETE FROM camera_calibrations WHERE id = :id")
    protected abstract suspend fun deleteCalibration(id: String): Int

    @Query("DELETE FROM calibration_route_steps WHERE calibration_id = :id")
    protected abstract suspend fun deleteRouteSteps(id: String)

    @Query("DELETE FROM calibration_values WHERE calibration_id = :id")
    protected abstract suspend fun deleteValues(id: String)

    @Query("SELECT COUNT(*) FROM calibration_route_steps WHERE calibration_id = :id AND verified = 0")
    protected abstract suspend fun countUnverifiedSteps(id: String): Int

    @Transaction
    open suspend fun saveDraft(record: CameraCalibrationRecordEntity) {
        require(record.calibration.validation == "DRAFT")
        require(record.route.all { it.calibrationId == record.calibration.id })
        require(record.values.all { it.calibrationId == record.calibration.id })
        require(record.route.map(CalibrationRouteStepEntity::position).distinct().size == record.route.size)
        require(record.values.map(CalibratedValueEntity::position).distinct().size == record.values.size)
        insertCalibration(record.calibration)
        if (record.route.isNotEmpty()) insertRouteSteps(record.route)
        if (record.values.isNotEmpty()) insertValues(record.values)
    }

    @Transaction
    open suspend fun saveDraftIfAbsent(record: CameraCalibrationRecordEntity): Boolean {
        require(record.calibration.validation == "DRAFT")
        require(record.route.all { it.calibrationId == record.calibration.id })
        require(record.values.all { it.calibrationId == record.calibration.id })
        require(record.route.map(CalibrationRouteStepEntity::position).distinct().size == record.route.size)
        require(record.values.map(CalibratedValueEntity::position).distinct().size == record.values.size)
        if (getRecord(record.calibration.id) != null) return false
        insertCalibration(record.calibration)
        if (record.route.isNotEmpty()) insertRouteSteps(record.route)
        if (record.values.isNotEmpty()) insertValues(record.values)
        return true
    }

    @Transaction
    open suspend fun updateDraft(record: CameraCalibrationRecordEntity): Boolean {
        require(record.calibration.validation == "DRAFT")
        require(record.route.all { it.calibrationId == record.calibration.id })
        require(record.values.all { it.calibrationId == record.calibration.id })
        require(record.route.map(CalibrationRouteStepEntity::position).distinct().size == record.route.size)
        require(record.values.map(CalibratedValueEntity::position).distinct().size == record.values.size)
        val existing = getRecord(record.calibration.id)?.calibration ?: return false
        if (existing.validation !in setOf("DRAFT", "STALE")) return false
        deleteRouteSteps(record.calibration.id)
        deleteValues(record.calibration.id)
        check(updateCalibration(record.calibration) == 1)
        if (record.route.isNotEmpty()) insertRouteSteps(record.route)
        if (record.values.isNotEmpty()) insertValues(record.values)
        return true
    }

    @Transaction
    open suspend fun markStale(id: String, updatedAtEpochMillis: Long): Boolean {
        val row = getRecord(id)?.calibration ?: return false
        if (row.validation == "STALE") return true
        return updateCalibration(row.copy(validation = "STALE", updatedAtEpochMillis = updatedAtEpochMillis)) == 1
    }

    @Transaction
    open suspend fun promoteVerified(id: String, evidence: CalibrationVerificationEvidence): Boolean {
        val row = getRecord(id)?.calibration ?: return false
        if (row.validation !in setOf("DRAFT", "STALE") || countUnverifiedSteps(id) != 0) return false
        return updateCalibration(
            row.copy(
                validation = "VERIFIED",
                lastValidatedAtEpochMillis = evidence.observedAtEpochMillis,
                verificationActionId = evidence.actionId,
                verificationReadbackId = evidence.readbackId,
                verificationValue = evidence.observedVisibleValue,
                updatedAtEpochMillis = evidence.observedAtEpochMillis,
            ),
        ) == 1
    }

    @Transaction
    open suspend fun delete(id: String): Boolean = deleteCalibration(id) == 1
}

data class CameraCalibrationRecordEntity(
    @androidx.room.Embedded val calibration: CameraCalibrationEntity,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "calibration_id")
    val route: List<CalibrationRouteStepEntity>,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "calibration_id")
    val values: List<CalibratedValueEntity>,
)
