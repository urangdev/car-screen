package dev.caraalink.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File

/**
 * Manages the launcher background photo.
 *
 * Photos chosen from the gallery arrive as `content://` URIs whose
 * permission grant lasts only for the current session. To survive app
 * restarts, we copy the image into the app's private files directory
 * (`files/launcher_wallpaper.jpg`) the moment the user picks it.
 * [AppSettings.launcherWallpaperPath] stores the absolute path of that copy.
 *
 * The copy is JPEG-recompressed at 85 % quality and downscaled to at most
 * 1920 × 1080 px before saving — the head unit display is 1920 × 720, so
 * anything larger is wasted memory and encoding time.
 */
object CarWallpaper {

    private const val FILE_NAME = "launcher_wallpaper.jpg"
    private const val MAX_WIDTH = 1920
    private const val MAX_HEIGHT = 1080
    private const val JPEG_QUALITY = 85

    /**
     * Copies the image at [uri] into app-private storage and updates
     * [AppSettings]. Returns the saved file path on success, null on failure.
     * Safe to call on a background thread.
     */
    fun saveFromUri(context: Context, uri: Uri): String? = runCatching {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val original = BitmapFactory.decodeStream(stream)
        stream.close()
        if (original == null) return null

        // Read EXIF rotation before scaling
        val rotated = context.contentResolver.openInputStream(uri)?.use { exifStream ->
            val exif = ExifInterface(exifStream)
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90  -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
            } else original
        } ?: original

        val scaled = scaledDown(rotated)
        val dest = File(context.filesDir, FILE_NAME)
        dest.outputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        if (scaled !== rotated) scaled.recycle()
        if (rotated !== original) rotated.recycle()
        original.recycle()

        AppSettings.setLauncherWallpaperPath(context, dest.absolutePath)
        dest.absolutePath
    }.getOrNull()

    /**
     * Deletes the saved wallpaper file and clears the preference.
     */
    fun clear(context: Context) {
        File(context.filesDir, FILE_NAME).delete()
        AppSettings.setLauncherWallpaperPath(context, null)
    }

    /**
     * Loads the saved wallpaper as a [Bitmap], or returns null if none is set
     * or the file no longer exists.
     */
    fun load(context: Context): Bitmap? {
        val path = AppSettings.launcherWallpaperPath(context) ?: return null
        val file = File(path)
        if (!file.exists()) {
            // File was deleted externally — clean up the stale pref.
            AppSettings.setLauncherWallpaperPath(context, null)
            return null
        }
        return runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
    }

    // ── private ───────────────────────────────────────────────────────────────

    private fun scaledDown(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= MAX_WIDTH && h <= MAX_HEIGHT) return src
        val scale = minOf(MAX_WIDTH.toFloat() / w, MAX_HEIGHT.toFloat() / h)
        return Bitmap.createScaledBitmap(src, (w * scale).toInt(), (h * scale).toInt(), true)
    }
}
