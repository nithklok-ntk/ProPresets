package com.propresets.camera.profiles.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.testing.MigrationTestHelper
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogRevisionMigrationTest {
    @get:Rule val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), ProfileDatabase::class.java,
    )

    @Test fun fullRoomSchemaMigratesFromVersion7() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "catalog-full-migration-${UUID.randomUUID()}"
        try {
            migrationHelper.createDatabase(name, 7).use { db ->
                db.execSQL("""INSERT INTO photo_profiles
                    (id, name, category_id, description, intent, is_factory, is_favorite,
                    sort_order, created_at_epoch_millis, updated_at_epoch_millis)
                    VALUES ('custom.keep', 'Mi perfil', 'general', 'Descripción', 'Objetivo', 0, 1, 3, 10, 20)""")
                db.execSQL("INSERT INTO profile_annotations (profile_id, kind, position, text) VALUES ('custom.keep', 'tag', 0, 'personal')")
            }
            migrationHelper.runMigrationsAndValidate(name, 8, true, ProfileDatabase.MIGRATION_7_8).use { db ->
                db.query("SELECT name, is_favorite, created_at_epoch_millis FROM photo_profiles WHERE id='custom.keep'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("Mi perfil", it.getString(0))
                    assertEquals(1, it.getInt(1))
                    assertEquals(10L, it.getLong(2))
                }
                db.query("SELECT text FROM profile_annotations WHERE profile_id='custom.keep'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("personal", it.getString(0))
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun migration7To8AddsRevisionWithoutChangingExistingRows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "catalog-revision-migration-${UUID.randomUUID()}"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE photo_profiles (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, is_favorite INTEGER NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build(),
        )
        try {
            val db = helper.writableDatabase
            db.execSQL("INSERT INTO photo_profiles VALUES ('custom.keep', 'Mi perfil', 1)")
            ProfileDatabase.MIGRATION_7_8.migrate(db)
            db.query("SELECT id, name, is_favorite FROM photo_profiles").use {
                assertTrue(it.moveToFirst())
                assertEquals("custom.keep", it.getString(0))
                assertEquals("Mi perfil", it.getString(1))
                assertEquals(1, it.getInt(2))
            }
            db.query("SELECT COUNT(*) FROM catalog_revision").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }
}
