package app.shutterproof.data

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Proof photos live only in the app's private storage (no storage permission, never in the
 * gallery). Bitmap.compress writes no EXIF, so no location or device data is stored.
 */
class PhotoStore(context: Context) {
    private val dir = File(context.filesDir, "proofs")

    fun fullFile(name: String): File = File(dir, "$name.jpg")
    fun thumbFile(name: String): File = File(dir, "$name.thumb.jpg")

    /** Saves a downscaled photo plus a thumbnail and returns the name to store in the database. */
    suspend fun save(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val name = UUID.randomUUID().toString()
        val full = bitmap.scaledToFit(FULL_MAX_PX)
        val thumb = full.scaledToFit(THUMB_MAX_PX)
        try {
            writeJpeg(full, fullFile(name), FULL_QUALITY)
            writeJpeg(thumb, thumbFile(name), THUMB_QUALITY)
        } catch (e: Exception) {
            delete(name)
            throw e
        } finally {
            if (thumb !== full) thumb.recycle()
            if (full !== bitmap) full.recycle()
        }
        name
    }

    fun delete(name: String) {
        fullFile(name).delete()
        thumbFile(name).delete()
    }

    /** Removes files no proof refers to, for example after a crash mid-capture. Skips recent files. */
    fun deleteUnreferenced(keep: Set<String>, olderThanMillis: Long) {
        val cutoff = System.currentTimeMillis() - olderThanMillis
        dir.listFiles()?.forEach { file ->
            if (file.name.substringBefore('.') !in keep && file.lastModified() < cutoff) file.delete()
        }
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun writeJpeg(bitmap: Bitmap, target: File, quality: Int) {
        val temp = File(dir, target.name + ".tmp")
        FileOutputStream(temp).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "JPEG encoding failed" }
            out.fd.sync()
        }
        if (!temp.renameTo(target)) {
            temp.delete()
            error("Could not move the photo into place")
        }
    }

    companion object {
        const val FULL_MAX_PX = 1600
        const val THUMB_MAX_PX = 360
        private const val FULL_QUALITY = 85
        private const val THUMB_QUALITY = 80
    }
}

/** Scales the bitmap down so its longest side is at most [maxPx]; returns itself if already small. */
fun Bitmap.scaledToFit(maxPx: Int): Bitmap {
    val longest = maxOf(width, height)
    if (longest <= maxPx) return this
    val factor = maxPx.toFloat() / longest
    return scale(
        (width * factor).roundToInt().coerceAtLeast(1),
        (height * factor).roundToInt().coerceAtLeast(1),
    )
}
