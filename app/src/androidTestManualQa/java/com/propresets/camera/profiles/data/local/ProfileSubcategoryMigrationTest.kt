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
class ProfileSubcategoryMigrationTest {
    @Test
    fun migration6To7AddsOptionalSubcategoryAndPreservesExistingRows() {
        val name = "profile-subcategory-6-7-${UUID.randomUUID()}"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE photo_profiles (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        try {
            val db = helper.writableDatabase
            db.execSQL("INSERT INTO photo_profiles (id, name) VALUES ('custom.keep', 'Keep this profile')")
            ProfileDatabase.MIGRATION_6_7.migrate(db)
            db.query("SELECT id, name, subcategory_id FROM photo_profiles WHERE id='custom.keep'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("custom.keep", cursor.getString(0))
                assertEquals("Keep this profile", cursor.getString(1))
                assertNull(cursor.getString(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }
}
