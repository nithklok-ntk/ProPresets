package com.propresets.camera.profiles.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.propresets.camera.calibration.data.local.CalibrationDao
import com.propresets.camera.calibration.data.local.CalibratedValueEntity
import com.propresets.camera.calibration.data.local.CalibrationRouteStepEntity
import com.propresets.camera.calibration.data.local.CameraCalibrationEntity

@Database(
    entities = [
        PhotoProfileEntity::class,
        ProfileParameterEntity::class,
        ProfileAnnotationEntity::class,
        ProfileVersionEntity::class,
        CameraCalibrationEntity::class,
        CalibrationRouteStepEntity::class,
        CalibratedValueEntity::class,
        CatalogRevisionEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class ProfileDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun calibrationDao(): CalibrationDao

    companion object {
        @Volatile
        private var instance: ProfileDatabase? = null

        fun getInstance(context: Context): ProfileDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ProfileDatabase::class.java,
                "pro-presets.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8).build().also { instance = it }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS catalog_revision (id INTEGER NOT NULL PRIMARY KEY, revision INTEGER NOT NULL, digest TEXT NOT NULL)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `subcategory_id` TEXT")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `profile_versions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `profile_id` TEXT NOT NULL,
                        `version_number` INTEGER NOT NULL,
                        `created_at_epoch_millis` INTEGER NOT NULL,
                        `changed_keys_json` TEXT NOT NULL,
                        `snapshot_json` TEXT NOT NULL,
                        FOREIGN KEY(`profile_id`) REFERENCES `photo_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )""".trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_profile_versions_profile_id` ON `profile_versions` (`profile_id`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_profile_versions_profile_id_version_number` ON `profile_versions` (`profile_id`, `version_number`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `modality` TEXT NOT NULL DEFAULT 'PHOTO'")
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `capture_type` TEXT NOT NULL DEFAULT 'STILL'")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE `photo_profiles` SET `category_id` = 'macro' WHERE `id` = 'factory.macro' AND `is_factory` = 1")
                db.execSQL("DELETE FROM `profile_annotations` WHERE `profile_id` = 'factory.macro' AND `kind` = 'tag'")
                db.execSQL(
                    """INSERT OR IGNORE INTO `profile_annotations` (`profile_id`, `kind`, `position`, `text`)
                        SELECT `id`, 'tag', 0, 'macro' FROM `photo_profiles` WHERE `id` = 'factory.macro' AND `is_factory` = 1""".trimIndent(),
                )
                db.execSQL(
                    """INSERT OR IGNORE INTO `profile_annotations` (`profile_id`, `kind`, `position`, `text`)
                        SELECT `id`, 'tag', 1, 'detail' FROM `photo_profiles` WHERE `id` = 'factory.macro' AND `is_factory` = 1""".trimIndent(),
                )
                db.execSQL(
                    """INSERT OR IGNORE INTO `profile_annotations` (`profile_id`, `kind`, `position`, `text`)
                        SELECT `id`, 'adaptation_rule', 2,
                        'Referencia macro: ISO 50–200, obturación 1/125 s y WB AUTO.'
                        FROM `photo_profiles` WHERE `id` = 'factory.macro' AND `is_factory` = 1""".trimIndent(),
                )
                db.execSQL(
                    """INSERT OR IGNORE INTO `profile_annotations` (`profile_id`, `kind`, `position`, `text`)
                        SELECT `id`, 'adaptation_rule', 3,
                        'Usa enfoque cercano de precisión si está disponible; no fuerces la distancia mínima ni confundas recorte digital con aumento óptico.'
                        FROM `photo_profiles` WHERE `id` = 'factory.macro' AND `is_factory` = 1""".trimIndent(),
                )
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `camera_calibrations` (
                        `id` TEXT NOT NULL,
                        `compatibility_key` TEXT NOT NULL,
                        `manufacturer` TEXT NOT NULL,
                        `model_code` TEXT NOT NULL,
                        `android_api_level` INTEGER NOT NULL,
                        `system_build` TEXT,
                        `camera_package` TEXT NOT NULL,
                        `camera_version` TEXT,
                        `locale_tag` TEXT NOT NULL,
                        `window_width_px` INTEGER NOT NULL,
                        `window_height_px` INTEGER NOT NULL,
                        `density_dpi` INTEGER NOT NULL,
                        `orientation` TEXT NOT NULL,
                        `camera_facing` TEXT,
                        `lens_id` TEXT,
                        `screen_state` TEXT NOT NULL,
                        `function_id` TEXT NOT NULL,
                        `selector_resource_id` TEXT,
                        `selector_label` TEXT NOT NULL,
                        `unit_code` TEXT,
                        `visible_value` TEXT,
                        `normalized_value` TEXT,
                        `range_minimum` REAL,
                        `range_maximum` REAL,
                        `range_step` REAL,
                        `auto_state` TEXT NOT NULL,
                        `validation` TEXT NOT NULL,
                        `last_validated_at_epoch_millis` INTEGER,
                        `verification_action_id` TEXT,
                        `verification_readback_id` TEXT,
                        `verification_value` TEXT,
                        `updated_at_epoch_millis` INTEGER NOT NULL,
                        `schema_version` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )""".trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_camera_calibrations_compatibility_key` ON `camera_calibrations` (`compatibility_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_camera_calibrations_compatibility_key_function_id_screen_state` ON `camera_calibrations` (`compatibility_key`, `function_id`, `screen_state`)")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `calibration_route_steps` (
                        `calibration_id` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `from_state` TEXT NOT NULL,
                        `to_state` TEXT NOT NULL,
                        `action_type` TEXT NOT NULL,
                        `target_function` TEXT,
                        `selector_resource_id` TEXT,
                        `expected_label` TEXT,
                        `timeout_millis` INTEGER NOT NULL,
                        `max_retries` INTEGER NOT NULL,
                        `verified` INTEGER NOT NULL,
                        PRIMARY KEY(`calibration_id`, `position`),
                        FOREIGN KEY(`calibration_id`) REFERENCES `camera_calibrations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )""".trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_route_steps_calibration_id` ON `calibration_route_steps` (`calibration_id`)")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `calibration_values` (
                        `calibration_id` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `visible_value` TEXT NOT NULL,
                        `unit_code` TEXT,
                        `normalized_value` TEXT,
                        PRIMARY KEY(`calibration_id`, `position`),
                        FOREIGN KEY(`calibration_id`) REFERENCES `camera_calibrations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )""".trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_values_calibration_id` ON `calibration_values` (`calibration_id`)")
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `custom_artwork_key` TEXT")
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `artwork_scale` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `artwork_offset_x` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `photo_profiles` ADD COLUMN `artwork_offset_y` REAL NOT NULL DEFAULT 0.0")
            }
        }
    }
}
