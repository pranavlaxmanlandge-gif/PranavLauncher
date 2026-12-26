package com.pranav.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries app dynamic, pinned, and manifest shortcuts using LauncherApps off the UI thread.
 * Android requires the app to hold default Home launcher shortcut host permission.
 */
class ShortcutRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val shortcutIconCache = LruCache<String, ImageBitmap>(120)

    fun hasPermission(): Boolean = runCatching {
        launcherApps?.hasShortcutHostPermission() == true
    }.getOrDefault(false)

    suspend fun getShortcutsForPackage(
        packageName: String,
        appLabel: String,
        limit: Int = 5
    ): List<AppShortcutItem> = withContext(Dispatchers.IO) {
        val la = launcherApps ?: return@withContext emptyList()
        if (!hasPermission()) return@withContext emptyList()
        runCatching {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            la.getShortcuts(query, Process.myUserHandle())
                .orEmpty()
                .sortedWith(compareBy<ShortcutInfo> { !it.isDynamic }.thenBy { it.rank })
                .take(limit)
                .map { info ->
                    val short = info.shortLabel?.toString()?.trim().orEmpty()
                    val long = info.longLabel?.toString()?.trim().orEmpty()
                    AppShortcutItem(
                        id = info.id,
                        packageName = info.`package`,
                        appLabel = appLabel,
                        shortLabel = short.ifEmpty { long.ifEmpty { info.id } },
                        longLabel = long,
                        isDynamic = info.isDynamic
                    )
                }
        }.getOrDefault(emptyList())
    }

    suspend fun getAllShortcutsForSearch(apps: List<AppEntry>): List<AppShortcutItem> =
        withContext(Dispatchers.IO) {
            val la = launcherApps ?: return@withContext emptyList()
            if (!hasPermission()) return@withContext emptyList()
            val labelByPkg = apps.associate { it.packageName to it.displayName }
            runCatching {
                val query = LauncherApps.ShortcutQuery().apply {
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                    )
                }
                la.getShortcuts(query, Process.myUserHandle())
                    .orEmpty()
                    .mapNotNull { info ->
                        val appLabel = labelByPkg[info.`package`] ?: return@mapNotNull null
                        val short = info.shortLabel?.toString()?.trim().orEmpty()
                        val long = info.longLabel?.toString()?.trim().orEmpty()
                        if (short.isEmpty() && long.isEmpty()) return@mapNotNull null
                        AppShortcutItem(
                            id = info.id,
                            packageName = info.`package`,
                            appLabel = appLabel,
                            shortLabel = short.ifEmpty { long },
                            longLabel = long,
                            isDynamic = info.isDynamic
                        )
                    }
                    .take(250)
            }.getOrDefault(emptyList())
        }

    suspend fun loadShortcutIcon(item: AppShortcutItem, sizePx: Int = 72): ImageBitmap? =
        withContext(Dispatchers.IO) {
            shortcutIconCache.get(item.key)?.let { return@withContext it }
            val la = launcherApps ?: return@withContext null
            if (!hasPermission()) return@withContext null
            runCatching {
                val query = LauncherApps.ShortcutQuery().apply {
                    setPackage(item.packageName)
                    setShortcutIds(listOf(item.id))
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                    )
                }
                val info = la.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
                    ?: return@withContext null
                val drawable = la.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi)
                    ?: return@withContext null
                val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
                val img = bmp.asImageBitmap()
                shortcutIconCache.put(item.key, img)
                img
            }.getOrNull()
        }

    fun startShortcut(item: AppShortcutItem): Boolean = runCatching {
        val la = launcherApps ?: return false
        la.startShortcut(item.packageName, item.id, null, null, Process.myUserHandle())
        true
    }.getOrDefault(false)

    fun clearCache() {
        shortcutIconCache.evictAll()
    }
}
