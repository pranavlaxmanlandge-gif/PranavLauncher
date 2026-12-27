package com.pranav.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AppRepository(
    private val context: Context,
    private val iconPackManager: IconPackManager
) {

    private val packageManager: PackageManager = context.packageManager
    private val ownPackage: String = context.packageName

    private val iconCache = LruCache<String, ImageBitmap>(320)

    private fun cacheKey(
        iconPackPkg: String?,
        customIconPath: String?,
        customPackDrawable: String?,
        appKey: String,
        sizePx: Int,
        cacheVersion: Int
    ): String = "${iconPackPkg.orEmpty()}|${customIconPath.orEmpty()}|${customPackDrawable.orEmpty()}|$appKey|$sizePx|$cacheVersion"

    suspend fun loadInstalledApps(
        customNames: Map<String, String>,
        customIconPaths: Map<String, String>
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        resolved
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val cls = info.activityInfo?.name ?: return@mapNotNull null
                if (pkg == ownPackage) return@mapNotNull null
                val rawLabel = info.loadLabel(packageManager)?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: pkg
                val key = "$pkg/$cls"
                AppEntry(
                    packageName = pkg,
                    activityName = cls,
                    rawLabel = rawLabel,
                    customLabel = customNames[key],
                    customIconPath = customIconPaths[key] ?: customIconPaths[pkg]
                )
            }
            .distinctBy { it.key }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
            .toList()
    }

    fun getCachedIcon(
        appKey: String,
        iconPackPackage: String?,
        customIconPath: String?,
        customPackDrawable: String?,
        targetSizePx: Int,
        cacheVersion: Int
    ): ImageBitmap? = iconCache.get(
        cacheKey(iconPackPackage, customIconPath, customPackDrawable, appKey, targetSizePx, cacheVersion)
    )

    suspend fun loadIconBitmap(
        entry: AppEntry,
        iconPackPackage: String?,
        customPackDrawable: String?,
        targetSizePx: Int,
        cacheVersion: Int
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val safeSize = targetSizePx.coerceIn(40, 224)
        val key = cacheKey(iconPackPackage, entry.customIconPath, customPackDrawable, entry.key, safeSize, cacheVersion)
        iconCache.get(key)?.let { return@withContext it }

        runCatching {
            // 1. Custom gallery image stored in app private filesDir/icons/
            val customPath = entry.customIconPath
            if (!customPath.isNullOrBlank()) {
                val file = File(customPath)
                if (file.exists()) {
                    val decoded = BitmapFactory.decodeFile(file.absolutePath)
                    if (decoded != null) {
                        val scaled = if (decoded.width == safeSize && decoded.height == safeSize) {
                            decoded
                        } else {
                            Bitmap.createScaledBitmap(decoded, safeSize, safeSize, true).also {
                                if (it !== decoded) decoded.recycle()
                            }
                        }
                        val img = scaled.asImageBitmap()
                        iconCache.put(key, img)
                        return@withContext img
                    }
                }
            }

            // 2. Explicit drawable chosen from an installed icon pack
            val component = ComponentName(entry.packageName, entry.activityName)
            if (!iconPackPackage.isNullOrBlank() && !customPackDrawable.isNullOrBlank()) {
                iconPackManager.ensureLoaded(iconPackPackage)
                val explicitDrawable = iconPackManager.loadDrawableByName(iconPackPackage, customPackDrawable)
                if (explicitDrawable != null) {
                    val img = drawableToExactBitmap(explicitDrawable, safeSize).asImageBitmap()
                    iconCache.put(key, img)
                    return@withContext img
                }
            }

            // 3. Global third-party Icon Pack mapping
            val packDrawable = if (!iconPackPackage.isNullOrBlank()) {
                iconPackManager.ensureLoaded(iconPackPackage)
                iconPackManager.loadIconDrawable(component, iconPackPackage)
            } else {
                null
            }

            // 4. System default adaptive/launcher icon fallback
            val drawable = packDrawable ?: packageManager.getActivityIcon(component)
            val imageBitmap = drawableToExactBitmap(drawable, safeSize).asImageBitmap()
            iconCache.put(key, imageBitmap)
            imageBitmap
        }.getOrNull()
    }

    suspend fun prewarmIcons(
        apps: List<AppEntry>,
        iconPackPackage: String?,
        customPackDrawables: Map<String, String>,
        targetSizePx: Int,
        cacheVersion: Int
    ) = withContext(Dispatchers.IO) {
        if (!iconPackPackage.isNullOrBlank()) {
            iconPackManager.ensureLoaded(iconPackPackage)
        }
        apps.forEach {
            loadIconBitmap(
                entry = it,
                iconPackPackage = iconPackPackage,
                customPackDrawable = customPackDrawables[it.key],
                targetSizePx = targetSizePx,
                cacheVersion = cacheVersion
            )
        }
    }

    fun clearIconCacheForPackage(packageName: String) {
        val keys = iconCache.snapshot().keys.filter { it.contains("|$packageName/") }
        keys.forEach { iconCache.remove(it) }
    }

    fun clearAllIcons() {
        iconCache.evictAll()
    }

    fun launchApp(entry: AppEntry): Boolean = runCatching {
        val component = ComponentName(entry.packageName, entry.activityName)
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            this.component = component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        context.startActivity(launchIntent)
        true
    }.getOrElse {
        runCatching {
            val fallback = packageManager.getLaunchIntentForPackage(entry.packageName) ?: return false
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun uninstallApp(packageName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun drawableToExactBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width == sizePx && bmp.height == sizePx) return bmp
            if (bmp.width <= sizePx * 3 && bmp.height <= sizePx * 3) {
                return Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }

    fun pickDefaultFavorites(apps: List<AppEntry>): List<String> {
        val preferredPackages = listOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.vivo.dialer",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.whatsapp",
            "com.android.chrome",
            "com.vivo.browser",
            "com.android.camera",
            "com.vivo.camera",
            "com.google.android.apps.photos",
            "com.vivo.gallery",
            "com.google.android.youtube",
            "com.android.settings"
        )
        val byPkg = apps.groupBy { it.packageName }
        val picked = mutableListOf<String>()
        for (pkg in preferredPackages) {
            val match = byPkg[pkg]?.firstOrNull() ?: continue
            if (picked.size < 6 && match.key !in picked) {
                picked.add(match.key)
            }
        }
        if (picked.isEmpty()) {
            picked.addAll(apps.take(5).map { it.key })
        }
        return picked.take(MAX_FAVORITES)
    }
}
