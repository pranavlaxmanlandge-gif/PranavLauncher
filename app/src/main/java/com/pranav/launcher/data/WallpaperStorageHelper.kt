package com.pranav.launcher.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WallpaperStorageHelper {

    private const val WALLPAPER_FILENAME = "wallpaper.jpg"

    fun wallpaperFile(context: Context): File = File(context.filesDir, WALLPAPER_FILENAME)

    fun hasCustomWallpaper(context: Context): Boolean = wallpaperFile(context).exists()

    suspend fun saveLauncherWallpaper(context: Context, sourceUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeSampledBitmap(context, sourceUri, maxWidth = 1440, maxHeight = 3200)
                    ?: throw IllegalStateException("Could not decode selected image")
                val dest = wallpaperFile(context)
                FileOutputStream(dest).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                bitmap.recycle()
                System.currentTimeMillis()
            }
        }

    suspend fun setSystemHomeWallpaper(context: Context, sourceUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeSampledBitmap(context, sourceUri, maxWidth = 1440, maxHeight = 3200)
                    ?: throw IllegalStateException("Could not decode selected image")
                val wm = WallpaperManager.getInstance(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                } else {
                    wm.setBitmap(bitmap)
                }
                bitmap.recycle()
            }
        }

    suspend fun applySavedWallpaperAsSystem(context: Context): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = wallpaperFile(context)
                if (!file.exists()) throw IllegalStateException("No custom wallpaper saved")
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                    ?: throw IllegalStateException("Could not load saved wallpaper")
                val wm = WallpaperManager.getInstance(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                } else {
                    wm.setBitmap(bitmap)
                }
                bitmap.recycle()
            }
        }

    suspend fun loadCustomWallpaperBitmap(context: Context): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val file = wallpaperFile(context)
            if (!file.exists()) return@withContext null
            runCatching {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            }.getOrNull()
        }

    suspend fun clearCustomWallpaper(context: Context) = withContext(Dispatchers.IO) {
        runCatching { wallpaperFile(context).delete() }
    }

    private fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxWidth * 1.5 ||
            bounds.outHeight / sampleSize > maxHeight * 1.5
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }
}
