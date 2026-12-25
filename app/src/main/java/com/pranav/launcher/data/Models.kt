package com.pranav.launcher.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class LauncherThemeMode(val displayName: String, val subtitle: String) {
    PURE_BLACK("Pure Black (AMOLED)", "True #000000 for maximum OLED contrast"),
    DARK_SLATE("Dark Slate", "Soft midnight slate for calm night use"),
    CRISP_LIGHT("Crisp Light", "Clean high-clarity paper white"),
    HIGH_CONTRAST("High-Contrast Grayscale", "Sharp monochrome accessibility theme")
}

@Serializable
enum class IconStyle(val displayName: String) {
    TEXT_ONLY("Text only"),
    MONOCHROME_DOT("Minimal monochrome dots"),
    ROUNDED_ICON("Rounded app icons"),
    GRAYSCALE_ICON("Grayscale icons")
}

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
    val heightDp: Int = 148
)

@Immutable
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val rawLabel: String,
    val customLabel: String? = null
) {
    val key: String get() = "$packageName/$activityName"
    val displayName: String get() = customLabel?.takeIf { it.isNotBlank() } ?: rawLabel

    val sectionLetter: Char
        get() {
            val first = displayName.trim().firstOrNull()?.uppercaseChar() ?: '#'
            return if (first in 'A'..'Z') first else '#'
        }
}

@Immutable
data class NotificationPreview(
    val packageName: String,
    val title: String,
    val text: String,
    val count: Int,
    val timestamp: Long
) {
    val singleLine: String
        get() = when {
            title.isNotBlank() && text.isNotBlank() -> "$title: $text"
            text.isNotBlank() -> text
            else -> title
        }.replace('\n', ' ').trim()
}

@Immutable
data class BatteryState(
    val percent: Int = 100,
    val isCharging: Boolean = false
)

@Immutable
@Serializable
data class LauncherSettings(
    val themeMode: LauncherThemeMode = LauncherThemeMode.PURE_BLACK,
    val iconStyle: IconStyle = IconStyle.ROUNDED_ICON,
    val fontScale: Float = 1.0f,
    val listSpacingDp: Int = 8,
    val topWidgetPaddingDp: Int = 16,
    val leftHandedMode: Boolean = false,
    val showBattery: Boolean = true,
    val showNotifications: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val use24HourClock: Boolean = false,
    val doubleTapToLock: Boolean = true,
    val swipeDownForShade: Boolean = true,
    val favorites: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val customNames: Map<String, String> = emptyMap(),
    /** Maps an anchor app key (package/activity) to the ordered list of grouped app keys inside its pop-up folder. */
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
        heightDp = 128
    ),
    WidgetStackItem(
        id = "builtin_quick_note",
        kind = WidgetItemKind.BUILT_IN,
        builtInType = BuiltInWidgetType.QUICK_NOTE,
        label = BuiltInWidgetType.QUICK_NOTE.displayName,
        heightDp = 136
    ),
    WidgetStackItem(
        id = "builtin_tap_counter",
        kind = WidgetItemKind.BUILT_IN,
        builtInType = BuiltInWidgetType.TAP_COUNTER,
        label = BuiltInWidgetType.TAP_COUNTER.displayName,
        heightDp = 128
    )
)

@Serializable
data class LauncherBackup(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: LauncherSettings
)
