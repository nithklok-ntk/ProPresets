package com.propresets.camera.profiles.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.content.res.Resources
import android.net.Uri
import android.annotation.SuppressLint
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.propresets.camera.R
import com.propresets.camera.profiles.catalog.ManualGuideV2Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.ByteArrayInputStream
import java.util.UUID

/**
 * Loads only bundled, profile-specific artwork. Resource names follow
 * `profile_<sanitized profile id>`; absent assets are labeled as pending and
 * never replaced by an unrelated or synthetic photograph.
 */
@Composable
@SuppressLint("DiscouragedApi")
internal fun ProfileArtwork(
    profileId: String,
    profileName: String,
    modifier: Modifier = Modifier,
    forceAspectRatio: Boolean = true,
    fillWidth: Boolean = true,
    customArtworkKey: String? = null,
    fallbackFactoryArtworkId: String? = null,
    artworkScale: Float = 1f,
    artworkOffsetX: Float = 0f,
    artworkOffsetY: Float = 0f,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val illustrativeIds = ManualGuideV2Store.illustrativeImageIds.collectAsState().value
    val pendingDescription = stringResource(R.string.profile_artwork_pending, profileName)
    val bundledArtworkId = remember(resources, context.packageName, profileId, fallbackFactoryArtworkId) {
        sequenceOf(profileId, fallbackFactoryArtworkId)
            .filterNotNull()
            .firstOrNull { candidate ->
                resources.getIdentifier(profileArtworkResourceName(candidate), "drawable", context.packageName) != 0
            }
    }
    val resourceId = remember(resources, context.packageName, bundledArtworkId) {
        bundledArtworkId?.let { resources.getIdentifier(profileArtworkResourceName(it), "drawable", context.packageName) } ?: 0
    }
    val customBitmap = if (customArtworkKey == null) null else key(context, customArtworkKey) {
        produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                customArtworkKey?.let { key ->
                    ProfileArtworkFiles.fileFor(context, key)?.let(ProfileArtworkFiles::loadCached)
                }
            }
        }.value
    }
    val shape = RoundedCornerShape(16.dp)
    val sizedModifier = when {
        forceAspectRatio -> modifier.fillMaxWidth().aspectRatio(4f / 3f)
        fillWidth -> modifier.fillMaxWidth()
        else -> modifier
    }
    val artworkModifier = sizedModifier.clip(shape)
    val bundledBitmap = if (resourceId == 0) null else key(resources, resourceId) {
        produceState<Bitmap?>(BundledProfileArtworkCache.peek(resourceId)) {
            value = if (resourceId == 0) null else withContext(Dispatchers.IO) {
                BundledProfileArtworkCache.load(resources, resourceId)
            }
        }.value
    }

    if (customBitmap != null) {
        Box(artworkModifier.clipToBounds()) {
            Image(
                bitmap = customBitmap!!.asImageBitmap(),
                contentDescription = stringResource(R.string.profile_artwork_description, profileName),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().graphicsLayer {
                    scaleX = artworkScale.coerceIn(1f, 2.5f)
                    scaleY = artworkScale.coerceIn(1f, 2.5f)
                    translationX = size.width * artworkOffsetX.coerceIn(-0.45f, 0.45f)
                    translationY = size.height * artworkOffsetY.coerceIn(-0.45f, 0.45f)
                },
            )
        }
    } else if (resourceId != 0 && bundledBitmap != null) {
        Box(artworkModifier) {
            Image(
                bitmap = bundledBitmap!!.asImageBitmap(),
                contentDescription = stringResource(R.string.profile_artwork_description, profileName),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            if (bundledArtworkId in illustrativeIds) {
                Text(
                    text = stringResource(R.string.profile_artwork_illustrative),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    } else if (resourceId != 0) {
        Box(artworkModifier.background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        Box(
            modifier = artworkModifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ),
                )
                .semantics {
                    contentDescription = pendingDescription
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = pendingDescription,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

/** Bounded shared cache; decoding bundled JPEGs never blocks scrolling or the overlay UI thread. */
private object BundledProfileArtworkCache {
    private val cache = object : LruCache<Int, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
    }
    fun peek(id: Int): Bitmap? = if (id == 0) null else cache.get(id)
    fun load(resources: Resources, id: Int): Bitmap? = synchronized(this) {
        cache.get(id) ?: runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resources, id)) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                if (width > 960) decoder.setTargetSize(960, (height * 960f / width).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()?.also { cache.put(id, it) }
    }
}

internal fun profileArtworkResourceName(profileId: String): String =
    "profile_" + profileId.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

/** Private, bounded, content-validated copies of user-selected artwork. */
internal object ProfileArtworkFiles {
    private const val MAX_SOURCE_BYTES = 15 * 1024 * 1024
    private const val MAX_OUTPUT_BYTES = 2 * 1024 * 1024
    private const val MAX_PIXELS = 80_000_000L
    private val keyPattern = Regex("^[0-9a-fA-F-]{36}\\.jpg$")
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun importFromUri(context: Context, uri: Uri): String = requireNotNull(context.contentResolver.openInputStream(uri)) {
        "No se pudo leer la imagen seleccionada."
    }.use { importFromStream(context, it) }

    fun importBytes(context: Context, bytes: ByteArray): String {
        require(bytes.size <= MAX_SOURCE_BYTES) { "La imagen importada supera el límite permitido." }
        return ByteArrayInputStream(bytes).use { importFromStream(context, it) }
    }

    private fun importFromStream(context: Context, input: InputStream): String {
        val directory = File(context.filesDir, "profile-artwork").apply { mkdirs() }
        val source = File.createTempFile("incoming-", ".tmp", directory)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            input.use { stream ->
                FileOutputStream(source).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_SOURCE_BYTES) { "La imagen seleccionada supera el límite permitido." }
                        output.write(buffer, 0, count)
                    }
                }
            }
            BitmapFactory.decodeFile(source.absolutePath, options)
            require(options.outWidth > 0 && options.outHeight > 0) { "El archivo no contiene una imagen válida." }
            require(options.outWidth.toLong() * options.outHeight <= MAX_PIXELS) { "La resolución de la imagen es demasiado alta." }
            require(options.outMimeType in setOf("image/jpeg", "image/png", "image/webp")) { "Solo se admiten JPG, PNG y WebP." }
            val sample = calculateSampleSize(options.outWidth, options.outHeight, 1600, 1200)
            val bitmap = BitmapFactory.decodeFile(source.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: error("No se pudo procesar la imagen seleccionada.")
            val key = "${UUID.randomUUID()}.jpg"
            val destination = File(directory, key)
            try {
                FileOutputStream(destination).use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) { "No se pudo guardar la imagen." }
                }
            } catch (error: Exception) {
                destination.delete()
                throw error
            } finally {
                bitmap.recycle()
            }
            if (destination.length() > MAX_OUTPUT_BYTES) {
                destination.delete()
                error("La imagen optimizada supera el límite permitido.")
            }
            return key
        } finally {
            source.delete()
        }
    }

    fun fileFor(context: Context, key: String): File? {
        if (!keyPattern.matches(key)) return null
        return File(File(context.filesDir, "profile-artwork"), key).takeIf(File::isFile)
    }

    fun discardDraft(context: Context, key: String?) {
        if (key.isNullOrBlank()) return
        cache.remove(key)
        fileFor(context, key)?.delete()
    }

    fun deleteIfUnreferenced(context: Context, key: String?, profiles: List<com.propresets.camera.profiles.model.PhotoProfile>, excludingId: String) {
        if (key.isNullOrBlank() || profiles.any { it.id != excludingId && it.customArtworkKey == key }) return
        cache.remove(key)
        fileFor(context, key)?.delete()
    }

    fun invalidate(key: String?) { if (key != null) cache.remove(key) }

    fun loadCached(file: File): Bitmap? = synchronized(cache) {
        cache.get(file.name) ?: run {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@synchronized null
            val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, 720, 540)
            }) ?: return@synchronized null
            cache.put(file.name, decoded)
            decoded
        }
    }

    private fun calculateSampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
        var sample = 1
        while (maxOf(width / (sample * 2), height / (sample * 2)) >= maxOf(targetWidth, targetHeight)) sample *= 2
        return sample
    }
}
