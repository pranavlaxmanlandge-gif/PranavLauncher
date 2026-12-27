package com.pranav.launcher.data

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

@Immutable
data class WidgetPickerEntry(
    val info: AppWidgetProviderInfo,
    val appLabel: String,
    val appPackage: String,
    val widgetLabel: String,
    val description: String?,
    val gridCols: Int,
    val gridRows: Int,
    val defaultHeightDp: Int,
    val defaultWidthDp: Int,
    val hasPreviewLayout: Boolean
) {
    val key: String = "${info.provider.packageName}/${info.provider.className}"
    val gridLabel: String = "$gridCols × $gridRows"
    val normalizedSearch: String = "$appLabel $widgetLabel ${description.orEmpty()}".lowercase()
}

@Immutable
data class WidgetAppGroup(
    val packageName: String,
    val appLabel: String,
    val widgets: List<WidgetPickerEntry>
)

/**
 * Queries installed Android AppWidget providers on Dispatchers.IO, calculates crisp
 * column × row grid sizes, and caches preview/icon ImageBitmaps for zero-jank scrolling.
 */
class WidgetRepository(private val context: Context) {

    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val packageManager: PackageManager = context.packageManager

    private val previewCache = LruCache<String, ImageBitmap>(120)
    private val iconCache = LruCache<String, ImageBitmap>(120)

    suspend fun loadGroupedWidgets(): List<WidgetAppGroup> = withContext(Dispatchers.IO) {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val providers: List<AppWidgetProviderInfo> = runCatching {
            appWidgetManager.getInstalledProvidersForProfile(Process.myUserHandle())
        }.getOrElse {
            runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())
        }

        val appLabelCache = HashMap<String, String>(64)

        val entries = providers.mapNotNull { info ->
            val pkg = info.provider?.packageName ?: return@mapNotNull null
            val appLabel = appLabelCache.getOrPut(pkg) {
                runCatching {
                    val ai = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        packageManager.getApplicationInfo(pkg, 0)
                    }
                    packageManager.getApplicationLabel(ai).toString().trim().ifEmpty { pkg }
                }.getOrDefault(pkg)
            }
            val widgetLabel = runCatching {
                info.loadLabel(packageManager)?.toString()?.trim()
            }.getOrNull().takeUnless { it.isNullOrEmpty() } ?: appLabel

            val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { info.loadDescription(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() } }
                    .getOrNull()
            } else {
                null
            }

            // Compute accurate grid cells (standard Android launcher cell formula: 70 * n - 30 dp)
            val widthDp = (info.minWidth / density).coerceAtLeast(40f)
            val heightDp = (info.minHeight / density).coerceAtLeast(40f)
            val cols = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
                info.targetCellWidth.coerceIn(1, 5)
            } else {
                ceil((widthDp + 30f) / 70f).toInt().coerceIn(1, 5)
            }
            val rows = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
                info.targetCellHeight.coerceIn(1, 6)
            } else {
                ceil((heightDp + 30f) / 70f).toInt().coerceIn(1, 6)
            }

            val hasPreviewLayout = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.previewLayout != 0

            WidgetPickerEntry(
                info = info,
                appLabel = appLabel,
                appPackage = pkg,
                widgetLabel = widgetLabel,
                description = description,
                gridCols = cols,
                gridRows = rows,
                defaultHeightDp = heightDp.toInt().coerceIn(96, 360),
                defaultWidthDp = widthDp.toInt().coerceIn(120, 420),
                hasPreviewLayout = hasPreviewLayout
            )
        }

        entries
            .groupBy { it.appPackage }
            .map { (pkg, list) ->
                WidgetAppGroup(
                    packageName = pkg,
                    appLabel = list.first().appLabel,
                    widgets = list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.widgetLabel })
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.appLabel })
    }

    fun getCachedPreview(key: String): ImageBitmap? = previewCache.get(key)
    fun getCachedIcon(key: String): ImageBitmap? = iconCache.get(key)

    suspend fun loadPreviewImage(entry: WidgetPickerEntry): ImageBitmap? = withContext(Dispatchers.IO) {
        previewCache.get(entry.key)?.let { return@withContext it }
        if (entry.info.previewImage == 0) return@withContext null
        runCatching {
            val densityDpi = context.resources.displayMetrics.densityDpi
            val drawable = entry.info.loadPreviewImage(context, densityDpi) ?: return@withContext null
            val img = drawableToCappedImageBitmap(drawable, maxWidthPx = 640, maxHeightPx = 320)
            previewCache.put(entry.key, img)
            img
        }.getOrNull()
    }

    suspend fun loadFallbackIcon(entry: WidgetPickerEntry): ImageBitmap? = withContext(Dispatchers.IO) {
        iconCache.get(entry.key)?.let { return@withContext it }
        runCatching {
            val densityDpi = context.resources.displayMetrics.densityDpi
            val drawable = entry.info.loadIcon(context, densityDpi) ?: return@withContext null
            val img = drawableToCappedImageBitmap(drawable, maxWidthPx = 128, maxHeightPx = 128)
            iconCache.put(entry.key, img)
            img
        }.getOrNull()
    }

    private fun drawableToCappedImageBitmap(
        drawable: Drawable,
        maxWidthPx: Int,
        maxHeightPx: Int
    ): ImageBitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= maxWidthPx && src.height <= maxHeightPx && src.width > 0 && src.height > 0) {
                return src.asImageBitmap()
            }
            val scale = minOf(maxWidthPx.toFloat() / src.width.coerceAtLeast(1), maxHeightPx.toFloat() / src.height.coerceAtLeast(1))
            val w = (src.width * scale).toInt().coerceAtLeast(1)
            val h = (src.height * scale).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(src, w, h, true).asImageBitmap()
        }
        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxWidthPx
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxHeightPx
        val scale = minOf(maxWidthPx.toFloat() / intrinsicW, maxHeightPx.toFloat() / intrinsicH, 1f)
        val w = (intrinsicW * scale).toInt().coerceAtLeast(48)
        val h = (intrinsicH * scale).toInt().coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp.asImageBitmap()
    }
}
