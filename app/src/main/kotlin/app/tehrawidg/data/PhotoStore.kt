package app.tehrawidg.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.util.UUID
import kotlin.math.max

/** Small private copies of the photos used as backgrounds. The originals are never changed or kept open. */
class PhotoStore(context: Context, private val clock: Clock) {
    private val folder = File(context.filesDir, "photos")
    private val resolver: ContentResolver = context.contentResolver

    /** Returns the name of the copy, or null if the picture can't be read. */
    suspend fun add(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val photo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decode(uri) else decodeOld(uri)
            photo?.let {
                folder.mkdirs()
                val name = "${UUID.randomUUID()}.jpg"
                File(folder, name).outputStream().use { out -> it.compress(Bitmap.CompressFormat.JPEG, 90, out) }
                name
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    fun load(name: String): Bitmap? = file(name)?.takeIf(File::exists)?.let { BitmapFactory.decodeFile(it.path) }

    /** Deletes copies no design uses. New ones stay for a day, because an unsaved design may be using them. */
    fun cleanUp(used: Set<String>) {
        val old = clock.millis() - Duration.ofDays(1).toMillis()
        folder.listFiles().orEmpty().filter { it.name !in used && it.lastModified() < old }.forEach(File::delete)
    }

    /** Only plain names, so a design can never point outside the folder. */
    private fun file(name: String) = name.takeIf { it.isNotEmpty() && File(it).name == it }?.let { File(folder, it) }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun decode(uri: Uri): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val shrink = max(1f, max(info.size.width, info.size.height) / MAX_SIDE.toFloat())
        decoder.setTargetSize((info.size.width / shrink).toInt().coerceAtLeast(1), (info.size.height / shrink).toInt().coerceAtLeast(1))
    }

    /** Android 8 has no ImageDecoder, so the turn a camera stores beside the picture is applied by hand. */
    private fun decodeOld(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val side = max(bounds.outWidth, bounds.outHeight)
        if (side <= 0) return null
        val options = BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit(max(1, side / MAX_SIDE)) }
        val picture = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val degrees = resolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val shrink = max(1f, max(picture.width, picture.height) / MAX_SIDE.toFloat())
        val small = picture.scale((picture.width / shrink).toInt().coerceAtLeast(1), (picture.height / shrink).toInt().coerceAtLeast(1))
        return if (degrees == 0f) small else Bitmap.createBitmap(small, 0, 0, small.width, small.height, Matrix().apply { postRotate(degrees) }, true)
    }

    private companion object {
        /** Enough for the smallest pixel size on a large tablet widget. */
        const val MAX_SIDE = 640
    }
}
