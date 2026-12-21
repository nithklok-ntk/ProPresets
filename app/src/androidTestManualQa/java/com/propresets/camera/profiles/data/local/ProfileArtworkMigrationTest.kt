package com.propresets.camera.profiles.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileArtworkMigrationTest {
    @Test
    fun migration5To6AddsOptionalArtworkAndCropDefaultsWithoutChangingProfiles() {
        val name = "artwork-5-6-${UUID.randomUUID()}"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """CREATE TABLE IF NOT EXISTS `photo_profiles` (
                            `id` TEXT NOT NULL, `name` TEXT NOT NULL, `category_id` TEXT NOT NULL,
                            `description` TEXT NOT NULL, `intent` TEXT NOT NULL,
                            `tripod_recommendation` TEXT, `lens_recommendation` TEXT,
                            `is_factory` INTEGER NOT NULL, `factory_version` INTEGER,
                            `derived_from_factory_id` TEXT, `is_favorite` INTEGER NOT NULL,
                            `sort_order` INTEGER NOT NULL, `created_at_epoch_millis` INTEGER NOT NULL,
                            `updated_at_epoch_millis` INTEGER NOT NULL,
                            `modality` TEXT NOT NULL DEFAULT 'PHOTO',
                            `capture_type` TEXT NOT NULL DEFAULT 'STILL', PRIMARY KEY(`id`))""",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val openHelper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = openHelper.writableDatabase
            db.execSQL(
                """INSERT INTO photo_profiles (
                        id, name, category_id, description, intent, is_factory, is_favorite,
                        sort_order, created_at_epoch_millis, updated_at_epoch_millis, modality, capture_type
                    ) VALUES ('custom.keep', 'Keep me', 'general', 'Description', 'Intent', 0, 1, 4, 10, 20, 'PHOTO', 'STILL')""",
            )
            ProfileDatabase.MIGRATION_5_6.migrate(db)
            db.query("SELECT name, is_favorite, custom_artwork_key, artwork_scale, artwork_offset_x, artwork_offset_y FROM photo_profiles WHERE id='custom.keep'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Keep me", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
                assertNull(cursor.getString(2))
                assertEquals(1.0, cursor.getDouble(3), 0.0)
                assertEquals(0.0, cursor.getDouble(4), 0.0)
                assertEquals(0.0, cursor.getDouble(5), 0.0)
            }
        } finally {
            openHelper.close()
            context.deleteDatabase(name)
            context.getDatabasePath("$name.lck").delete()
        }
    }
}
