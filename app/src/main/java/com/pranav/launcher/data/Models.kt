package com.pranav.launcher.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

const val MAX_FAVORITES = 8

@Serializable
enum class LauncherThemeMode(val displayName: String, val subtitle: String) {
    WALLPAPER_ADAPTIVE("Auto (Wallpaper)", "Adapts light/dark contrast to your wallpaper"),
    PURE_BLACK("Pure Black (AMOLED)", "True #000000 for maximum OLED contrast"),
    DARK_SLATE("Dark Slate", "Soft midnight slate for calm night use"),
    CRISP_LIGHT("Crisp Light", "Clean high-clarity paper white"),
    HIGH_CONTRAST("High-Contrast Grayscale", "Sharp monochrome accessibility theme")
}

@Serializable
enum class IconStyle(val displayName: String) {
    TEXT_ONLY("Text only"),
    MONOCHROME_DOT("Minimal monochrome dots"),
    ROUNDED_ICON("Color icons"),
    GRAYSCALE_ICON("Grayscale icons")
}

@Serializable
enum class IconShapeStyle(val displayName: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded"),
    SQUIRCLE("Squircle"),
    TEARDROP("Teardrop")
}

@Serializable
enum class HeaderAlignment(val displayName: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
enum class HeaderFontWeight(val displayName: String) {
    THIN("Thin"),
    LIGHT("Light"),
    NORMAL("Regular"),
    MEDIUM("Medium"),
    SEMIBOLD("SemiBold"),
    BOLD("Bold")
}

@Serializable
enum class DateFormatStyle(val displayName: String, val pattern: String) {
    SHORT("Sun · 27 Dec", "EEE · d MMM"),
    DAY_DATE("Sunday, 27 Dec", "EEEE, d MMM"),
    FULL("Sunday, 27 Dec 2026", "EEEE, d MMMM yyyy"),
    NUMERIC("27/12/2026", "dd/MM/yyyy")
}

@Serializable
enum class BatteryStyle(val displayName: String) {
    TEXT_ONLY("Text only"),
    ICON_TEXT("Icon + %"),
    BAR_TEXT("Bar + %")
}

@Immutable
@Serializable
data class HeaderCustomization(
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val use24HourClock: Boolean = false,
    val showSeconds: Boolean = false,
    val alignment: HeaderAlignment = HeaderAlignment.LEFT,
    val clockFontSizeSp: Int = 48,
    val clockFontWeight: HeaderFontWeight = HeaderFontWeight.LIGHT,
    val clockColorArgb: Long? = null,
    val dateFormat: DateFormatStyle = DateFormatStyle.DAY_DATE,
    val dateColorArgb: Long? = null,
    val headerSpacingDp: Int = 4,
    val showAlarm: Boolean = true,
    val alarmFontSizeSp: Int = 12,
    val alarmColorArgb: Long? = null,
    val showBattery: Boolean = true,
    val batteryStyle: BatteryStyle = BatteryStyle.ICON_TEXT,
    val batteryFontSizeSp: Int = 12,
    val batteryColorArgb: Long? = null,
    val showScreenTime: Boolean = true,
    val screenTimeFontSizeSp: Int = 12,
    val screenTimeColorArgb: Long? = null
)

@Serializable
enum class WidgetLayoutMode(val displayName: String) {
    VERTICAL_STACK("Vertical stack"),
    MULTI_COLUMN_GRID("Grid"),
    FREEFORM("Freeform")
}

@Immutable
@Serializable
data class WidgetsPanelSettings(
    val layoutMode: WidgetLayoutMode = WidgetLayoutMode.FREEFORM,
    val gridColumns: Int = 2,
    val panelPaddingDp: Int = 14,
    val widgetGapDp: Int = 12,
    val cornerRadiusDp: Int = 22,
    val showCardBackground: Boolean = true,
    val snapToGrid: Boolean = true,
    val snapGridSizeDp: Int = 16
)

@Serializable
enum class BuiltInWidgetType(val displayName: String) {
    CLOCK_DATE("Minimal Clock & Date"),
    QUICK_NOTE("Quick Note"),
    TAP_COUNTER("Tap Counter")
}

@Serializable
enum class WidgetItemKind {
    BUILT_IN,
    APP_WIDGET
}

@Immutable
@Serializable
data class WidgetStackItem(
    val id: String,
    val kind: WidgetItemKind,
    val builtInType: BuiltInWidgetType? = null,
    val appWidgetId: Int? = null,
    val label: String = "",
    val heightDp: Int = 148,
    val columnSpan: Int = 2,
    // Freeform positioning, sizing, layering, styling & lock properties
    val xDp: Float = 0f,
    val yDp: Float = 0f,
    val widthDp: Int = 320,
    val zIndex: Float = 0f,
    val cornerRadiusDp: Int? = null,
    val paddingDp: Int = 4,
    val showBackground: Boolean? = null,
    val elevationDp: Int = 0,
    val isLocked: Boolean = false
)

@Immutable
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val rawLabel: String,
    val customLabel: String? = null,
    val customIconPath: String? = null
) {
    val key: String = "$packageName/$activityName"
    val displayName: String = customLabel?.takeIf { it.isNotBlank() } ?: rawLabel
    val isCustomized: Boolean = !customLabel.isNullOrBlank() || !customIconPath.isNullOrBlank()
    val sectionLetter: Char = run {
        val first = displayName.trim().firstOrNull()?.uppercaseChar() ?: '#'
        if (first in 'A'..'Z') first else '#'
    }
    val normalizedDisplay: String = displayName.lowercase()
    val normalizedRaw: String = rawLabel.lowercase()
    val displayWords: List<String> = normalizedDisplay.split(' ', '-', '_', '.')
    val displayInitials: String = displayWords.mapNotNull { it.firstOrNull() }.joinToString("")
}

@Immutable
data class IconPackInfo(
    val packageName: String,
    val label: String
)

@Immutable
data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val shortLabel: String,
    val longLabel: String,
    val isDynamic: Boolean,
    val userHandleSerial: Long = 0L
) {
    val displayLabel: String get() = longLabel.takeIf { it.isNotBlank() && it.length <= 26 } ?: shortLabel
    val key: String get() = "$packageName::$id"
}

@Immutable
data class NextAlarmInfo(
    val timeText: String,
    val triggerTimeMillis: Long
)

@Immutable
data class ScreenTimeState(
    val hasPermission: Boolean = false,
    val totalMillis: Long = 0L,
    val formattedText: String = "0m"
)

@Immutable
data class BatteryState(
    val percent: Int = 100,
    val isCharging: Boolean = false
)

@Immutable
data class WallpaperContrastState(
    val isDarkTextPreferred: Boolean = false,
    val accentArgb: Int? = null,
    val primaryArgb: Int? = null
)

@Immutable
data class SearchResults(
    val query: String = "",
    val calcResult: String? = null,
    val apps: List<AppEntry> = emptyList(),
    val hiddenApps: List<AppEntry> = emptyList(),
    val folders: List<AppEntry> = emptyList(),
    val shortcuts: List<AppShortcutItem> = emptyList()
)

@Immutable
@Serializable
data class LauncherSettings(
    val themeMode: LauncherThemeMode = LauncherThemeMode.PURE_BLACK,
    val iconStyle: IconStyle = IconStyle.ROUNDED_ICON,
    val iconShape: IconShapeStyle = IconShapeStyle.ROUNDED_SQUARE,
    val iconSizeDp: Int = 38,
    val showFavoriteIcons: Boolean = true,
    val selectedIconPackPackage: String? = null,
    /** Maps app key (package/activity) or packageName to a custom icon file path inside filesDir/icons/. */
    val customIconPaths: Map<String, String> = emptyMap(),
    /** Maps app key to an explicit drawable name chosen from an icon pack. */
    val customIconPackDrawables: Map<String, String> = emptyMap(),
    val fontScale: Float = 1.0f,
    val listSpacingDp: Int = 8,
    val topWidgetPaddingDp: Int = 20,
    val leftHandedMode: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val swipeUpForSearch: Boolean = true,
    val autoLaunchSingleMatch: Boolean = true,
    val header: HeaderCustomization = HeaderCustomization(),
    val widgetsPanel: WidgetsPanelSettings = WidgetsPanelSettings(),
    // Custom wallpaper settings (inside Pranav Launcher only)
    val useCustomWallpaper: Boolean = false,
    val customWallpaperVersion: Long = 0L,
    val showWallpaperBehindHome: Boolean = false,
    val wallpaperDimAlpha: Float = 0.35f,
    val wallpaperBlurDp: Float = 0f,
    val favorites: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val customNames: Map<String, String> = emptyMap(),
    val popupFolders: Map<String, List<String>> = emptyMap(),
    val widgetItems: List<WidgetStackItem> = defaultWidgetStack(),
    val quickNote: String = "Tap to jot a quick note…",
    val tapCount: Int = 0,
    val hasSeededFavorites: Boolean = false
)

fun defaultWidgetStack(): List<WidgetStackItem> = listOf(
    WidgetStackItem(
        id = "builtin_clock_date",
        kind = WidgetItemKind.BUILT_IN,
        builtInType = BuiltInWidgetType.CLOCK_DATE,
        label = BuiltInWidgetType.CLOCK_DATE.displayName,
        heightDp = 128,
        columnSpan = 2,
        xDp = 0f,
        yDp = 0f,
        widthDp = 340,
        zIndex = 0f
    ),
    WidgetStackItem(
        id = "builtin_quick_note",
        kind = WidgetItemKind.BUILT_IN,
        builtInType = BuiltInWidgetType.QUICK_NOTE,
        label = BuiltInWidgetType.QUICK_NOTE.displayName,
        heightDp = 136,
        columnSpan = 1,
        xDp = 0f,
        yDp = 144f,
        widthDp = 164,
        zIndex = 1f
    ),
    WidgetStackItem(
        id = "builtin_tap_counter",
        kind = WidgetItemKind.BUILT_IN,
        builtInType = BuiltInWidgetType.TAP_COUNTER,
        label = BuiltInWidgetType.TAP_COUNTER.displayName,
        heightDp = 128,
        columnSpan = 1,
        xDp = 176f,
        yDp = 144f,
        widthDp = 164,
        zIndex = 2f
    )
)

@Serializable
data class LauncherBackup(
    val schemaVersion: Int = 3,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: LauncherSettings
)
