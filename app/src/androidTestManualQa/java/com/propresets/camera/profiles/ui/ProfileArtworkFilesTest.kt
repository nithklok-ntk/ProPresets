package com.propresets.camera.profiles.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileArtworkFilesTest {
    @Test
    fun importCopiesAndOptimizesSupportedImageAndRejectsInvalidContent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        val sourceBytes = ByteArrayOutputStream().also { source.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        source.recycle()
        val key = ProfileArtworkFiles.importBytes(context, sourceBytes)
        try {
            val managed = ProfileArtworkFiles.fileFor(context, key)
            assertNotNull(managed)
            assertTrue(managed!!.isFile)
            assertTrue(managed.length() <= 2 * 1024 * 1024)
            val imageBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(managed.absolutePath, imageBounds)
            assertEquals("image/jpeg", imageBounds.outMimeType)
            assertNull(ProfileArtworkFiles.fileFor(context, "../../outside.jpg"))
            assertTrue(runCatching { ProfileArtworkFiles.importBytes(context, byteArrayOf(1, 2, 3)) }.isFailure)
        } finally {
            ProfileArtworkFiles.invalidate(key)
            ProfileArtworkFiles.fileFor(context, key)?.delete()
        }
    }
}
