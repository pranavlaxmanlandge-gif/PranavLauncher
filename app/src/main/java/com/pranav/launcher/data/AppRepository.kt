package com.pranav.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val ownPackage: String = context.packageName

    // In-memory LRU icon cache avoids repeated Binder/Drawable decoding during 120Hz scrolling.
    private val iconCache = LruCache<String, Bitmap>(280)

    suspend fun loadInstalledApps(customNames: Map<String, String>): List<AppEntry> =
        withContext(Dispatchers.IO) {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0)
                )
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
                        customLabel = customNames[key]
                    )
                }
                .distinctBy { it.key }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
                .toList()
        }

    fun getCachedIcon(appKey: String): Bitmap? = iconCache.get(appKey)

    suspend fun loadIconBitmap(entry: AppEntry, targetSizePx: Int = 112): Bitmap? =
        withContext(Dispatchers.IO) {
            iconCache.get(entry.key)?.let { return@withContext it }
            runCatching {
                val component = ComponentName(entry.packageName, entry.activityName)
                val drawable = packageManager.getActivityIcon(component)
                val bitmap = drawableToBitmap(drawable, targetSizePx)
                iconCache.put(entry.key, bitmap)
                bitmap
            }.getOrNull()
        }

    fun clearIconCacheForPackage(packageName: String) {
        val keys = iconCache.snapshot().keys.filter { it.startsWith("$packageName/") }
        keys.forEach { iconCache.remove(it) }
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
        // Fallback to default launch intent for the package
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

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width <= sizePx * 2 && bmp.height <= sizePx * 2) {
                return Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }

    /** Picks sensible initial favorites from commonly installed apps on first launch only. */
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
        return picked
    }
}
