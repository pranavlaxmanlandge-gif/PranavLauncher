package com.pranav.launcher.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object CustomIconStorageHelper {

    private const val TAG = "CustomIconStorageHelper"
    private const val ICONS_DIR = "icons"
    private const val MAX_ICON_PX = 256

    private fun iconsDir(context: Context): File =
        File(context.filesDir, ICONS_DIR).apply { mkdirs() }

    private fun safeFileName(packageName: String): String =
        packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".png"

    /**
     * Copies and decodes a selected gallery image immediately into app private storage
     * (filesDir/icons/<packageName>.png), downscaled safely to max 256x256 PNG.
     *
     * Never calls takePersistableUriPermission so temporary PickVisualMedia / GET_CONTENT grants
     * on Vivo OriginOS 6 never throw SecurityException.
     */
    suspend fun saveCustomIcon(
        context: Context,
        packageName: String,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val decoded = decodeBitmapMultiStep(resolver, sourceUri, MAX_ICON_PX)
            val square = centerCropAndScaleToSquare(decoded, MAX_ICON_PX)
            if (square !== decoded) {
                decoded.recycle()
            }

            val dir = iconsDir(context)
            if (!dir.exists() && !dir.mkdirs()) {
                square.recycle()
                throw IllegalStateException("Could not create icon directory: ${dir.absolutePath}")
            }

            val file = File(dir, safeFileName(packageName))
            FileOutputStream(file).use { out ->
                val ok = square.compress(Bitmap.CompressFormat.PNG, 95, out)
                out.flush()
                if (!ok) {
                    throw IllegalStateException("Bitmap.compress returned false for ${file.name}")
                }
            }
            square.recycle()

            if (!file.exists() || file.length() == 0L) {
                throw IllegalStateException("Saved icon file is empty: ${file.absolutePath}")
            }
            Result.success(file.absolutePath)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to save custom icon for $packageName from $sourceUri", t)
            Result.failure(t)
        }
    }

    /**
     * Multi-step safe bitmap decoder:
     * 1) API 28+ ImageDecoder (handles JPEG, PNG, WebP, HEIC/HEIF, AVIF + EXIF orientation)
     * 2) ContentResolver.openInputStream -> BitmapFactory.decodeStream
     * 3) ContentResolver.openFileDescriptor("r") -> BitmapFactory.decodeFileDescriptor
     */
    private fun decodeBitmapMultiStep(
        resolver: ContentResolver,
        uri: Uri,
        maxDimPx: Int
    ): Bitmap {
        val errors = mutableListOf<String>()

        // Step 1: ImageDecoder on API 28+ (software allocator + mutable for safe Canvas drawing)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(resolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val w = info.size.width
                    val h = info.size.height
                    val largest = maxOf(w, h)
                    if (largest > maxDimPx * 2 && w > 0 && h > 0) {
                        val scale = (maxDimPx * 2).toFloat() / largest.toFloat()
                        val targetW = (w * scale).toInt().coerceAtLeast(1)
                        val targetH = (h * scale).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            } catch (t: Throwable) {
                val detail = "${t.javaClass.simpleName}: ${t.message ?: "no message"}"
                Log.w(TAG, "ImageDecoder failed for $uri -> $detail", t)
                errors.add("ImageDecoder[$detail]")
            }
        }

        // Step 2: openInputStream -> BitmapFactory.decodeStream (single-pass with OOM retry)
        for (sampleSize in intArrayOf(1, 2, 4, 8)) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val stream = resolver.openInputStream(uri)
                if (stream == null) {
                    errors.add("openInputStream[null]")
                    break
                }
                val bmp = stream.use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp != null) return bmp
                errors.add("decodeStream[null, sample=$sampleSize]")
                break
            } catch (oom: OutOfMemoryError) {
                errors.add("decodeStream[OOM, sample=$sampleSize]")
                Log.w(TAG, "OOM decoding stream with sampleSize=$sampleSize for $uri")
            } catch (t: Throwable) {
                val detail = "${t.javaClass.simpleName}: ${t.message ?: "no message"}"
                Log.w(TAG, "openInputStream failed for $uri -> $detail", t)
                errors.add("openInputStream[$detail]")
                break
            }
        }

        // Step 3: openFileDescriptor("r") -> BitmapFactory.decodeFileDescriptor
        for (sampleSize in intArrayOf(1, 2, 4, 8)) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val pfd = resolver.openFileDescriptor(uri, "r")
                if (pfd == null) {
                    errors.add("openFileDescriptor[null]")
                    break
                }
                val bmp = pfd.use {
                    BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, opts)
                }
                if (bmp != null) return bmp
                errors.add("decodeFileDescriptor[null, sample=$sampleSize]")
                break
            } catch (oom: OutOfMemoryError) {
                errors.add("decodeFileDescriptor[OOM, sample=$sampleSize]")
                Log.w(TAG, "OOM decoding fd with sampleSize=$sampleSize for $uri")
            } catch (t: Throwable) {
                val detail = "${t.javaClass.simpleName}: ${t.message ?: "no message"}"
                Log.w(TAG, "openFileDescriptor failed for $uri -> $detail", t)
                errors.add("openFileDescriptor[$detail]")
                break
            }
        }

        throw IllegalStateException("Could not decode image ($uri): ${errors.joinToString("; ")}")
    }

    private fun centerCropAndScaleToSquare(source: Bitmap, maxSizePx: Int): Bitmap {
        val side = minOf(source.width, source.height).coerceAtLeast(1)
        val outSize = minOf(maxSizePx, side).coerceAtLeast(1)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val dest = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            source,
            Rect(left, top, left + side, top + side),
            Rect(0, 0, outSize, outSize),
            paint
        )
        return dest
    }

    fun formatError(throwable: Throwable): String {
        val name = throwable.javaClass.simpleName.ifBlank { "Error" }
        val msg = throwable.message?.takeIf { it.isNotBlank() } ?: "unknown error"
        return "$name: $msg"
    }

    suspend fun deleteCustomIcon(path: String?) = withContext(Dispatchers.IO) {
        if (!path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
    }
}
