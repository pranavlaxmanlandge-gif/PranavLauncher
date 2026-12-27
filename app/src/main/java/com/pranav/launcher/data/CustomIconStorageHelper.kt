package com.pranav.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object CustomIconStorageHelper {

    private const val ICONS_DIR = "icons"
    private const val ICON_SIZE_PX = 192

    private fun iconsDir(context: Context): File =
        File(context.filesDir, ICONS_DIR).apply { if (!exists()) mkdirs() }

    private fun safeFileName(packageName: String): String =
        packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".png"

    /**
     * Copies a chosen gallery image into app private storage (filesDir/icons/<packageName>.png),
     * center-cropped and resized cleanly to 192x192 PNG so it loads instantly and survives gallery deletion.
     */
    suspend fun saveCustomIcon(
        context: Context,
        packageName: String,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            } ?: throw IllegalStateException("Cannot open selected image")

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > ICON_SIZE_PX * 3 &&
                bounds.outHeight / sampleSize > ICON_SIZE_PX * 3
            ) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: throw IllegalStateException("Failed to decode selected icon")

            val side = minOf(raw.width, raw.height).coerceAtLeast(1)
            val left = (raw.width - side) / 2
            val top = (raw.height - side) / 2
            val dest = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(dest)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(raw, Rect(left, top, left + side, top + side), Rect(0, 0, ICON_SIZE_PX, ICON_SIZE_PX), paint)
            raw.recycle()

            val file = File(iconsDir(context), safeFileName(packageName))
            FileOutputStream(file).use { out ->
                dest.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            dest.recycle()
            file.absolutePath
        }
    }

    suspend fun deleteCustomIcon(path: String?) = withContext(Dispatchers.IO) {
        if (!path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
    }
}
