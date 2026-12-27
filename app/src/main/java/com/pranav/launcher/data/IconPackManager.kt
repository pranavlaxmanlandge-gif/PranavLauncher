package com.pranav.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

/**
 * Offline third-party Icon Pack loader.
 * Discovers installed icon packs via PackageManager theme intents and parses appfilter.xml
 * completely on Dispatchers.IO.
 */
class IconPackManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    @Volatile
    private var loadedPackage: String? = null

    @Volatile
    private var componentToDrawable: Map<String, String> = emptyMap()

    @Volatile
    private var packResources: Resources? = null

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.fede.launcher.THEME_ICONPACK"
        )
        val seen = linkedMapOf<String, IconPackInfo>()
        for (action in actions) {
            val intent = Intent(action)
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(intent, 0)
                }
            }.getOrDefault(emptyList())

            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || pkg in seen) continue
                val label = info.loadLabel(packageManager)?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: pkg
                seen[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }
        seen.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    suspend fun ensureLoaded(iconPackPackage: String?) = withContext(Dispatchers.IO) {
        if (iconPackPackage.isNullOrBlank()) {
            loadedPackage = null
            componentToDrawable = emptyMap()
            packResources = null
            return@withContext
        }
        if (loadedPackage == iconPackPackage && packResources != null) return@withContext

        val resources = runCatching {
            packageManager.getResourcesForApplication(iconPackPackage)
        }.getOrNull()

        if (resources == null) {
            loadedPackage = null
            componentToDrawable = emptyMap()
            packResources = null
            return@withContext
        }

        val mappings = parseAppFilter(resources, iconPackPackage)
        packResources = resources
        componentToDrawable = mappings
        loadedPackage = iconPackPackage
    }

    fun loadIconDrawable(component: ComponentName, iconPackPackage: String?): Drawable? {
        if (iconPackPackage.isNullOrBlank() || loadedPackage != iconPackPackage) return null
        val resources = packResources ?: return null
        val fullKey = "ComponentInfo{${component.packageName}/${component.className}}"
        val shortKey = component.packageName
        val drawableName = componentToDrawable[fullKey] ?: componentToDrawable[shortKey] ?: return null
        return loadDrawableByName(iconPackPackage, drawableName)
    }

    fun loadDrawableByName(iconPackPackage: String, drawableName: String): Drawable? {
        if (loadedPackage != iconPackPackage) return null
        val resources = packResources ?: return null
        val resId = resources.getIdentifier(drawableName, "drawable", iconPackPackage)
        if (resId == 0) return null
        return runCatching { resources.getDrawable(resId, null) }.getOrNull()
    }

    suspend fun getAvailableDrawables(iconPackPackage: String, limit: Int = 240): List<String> =
        withContext(Dispatchers.IO) {
            ensureLoaded(iconPackPackage)
            componentToDrawable.values.distinct().sorted().take(limit)
        }

    fun drawableToExactBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val safeSize = sizePx.coerceIn(32, 256)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, safeSize, safeSize)
        drawable.draw(canvas)
        return bitmap
    }

    private fun parseAppFilter(resources: Resources, packageName: String): Map<String, String> {
        val map = HashMap<String, String>(512)

        val xmlResId = resources.getIdentifier("appfilter", "xml", packageName)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    readAppFilter(parser, map)
                }
            }
            if (map.isNotEmpty()) return map
        }

        runCatching {
            val stream: InputStream = resources.assets.open("appfilter.xml")
            stream.use { input ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(input, "UTF-8")
                readAppFilter(parser, map)
            }
        }
        return map
    }

    private fun readAppFilter(parser: XmlPullParser, map: MutableMap<String, String>) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    map[component] = drawable
                    if (component.startsWith("ComponentInfo{") && component.contains('/')) {
                        val pkg = component.removePrefix("ComponentInfo{").substringBefore('/')
                        if (pkg.isNotBlank() && pkg !in map) {
                            map[pkg] = drawable
                        }
                    }
                }
            }
            event = parser.next()
        }
    }
}
