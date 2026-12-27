package com.pranav.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pranav.launcher.LauncherUiState
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.LauncherThemeMode
import com.pranav.launcher.data.ScreenTimeHelper
import com.pranav.launcher.data.SwipeLeftAction
import com.pranav.launcher.data.SwipeLeftActionType
import com.pranav.launcher.data.WallpaperContrastState
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.components.SetupChecklistCard
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import com.pranav.launcher.ui.theme.paletteFor
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    wallpaperContrast: WallpaperContrastState,
    cacheVersion: Int,
    appRepository: AppRepository,
    onBack: () -> Unit,
    onOpenHeaderSettings: () -> Unit,
    onOpenWallpaperSettings: () -> Unit,
    onOpenCustomizeApps: () -> Unit,
    onOpenWidgetsPanel: () -> Unit,
    onThemeSelected: (LauncherThemeMode) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onListSpacingChange: (Int) -> Unit,
    onTopWidgetPaddingChange: (Int) -> Unit,
    onLeftHandedChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onSwipeUpSearchChange: (Boolean) -> Unit,
    onAutoLaunchSingleMatchChange: (Boolean) -> Unit,
    onSwipeLeftActionChange: (SwipeLeftAction) -> Unit,
    onUnhideApp: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val settings = uiState.settings

    BackHandler(onBack = onBack)

    var showHiddenDialog by remember { mutableStateOf(false) }
    var showSwipeLeftDialog by remember { mutableStateOf(false) }
    var showSwipeLeftAppPicker by remember { mutableStateOf(false) }

    var isDefaultHome by remember { mutableStateOf(DeviceSystemHelper.isDefaultHomeApp(context)) }
    var hasUsageAccess by remember { mutableStateOf(ScreenTimeHelper.hasUsageAccessPermission(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultHome = DeviceSystemHelper.isDefaultHomeApp(context)
                hasUsageAccess = ScreenTimeHelper.hasUsageAccessPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val swipeLeftSummary = remember(settings.swipeLeftAction, uiState.appsByKey) {
        if (settings.swipeLeftAction.type == SwipeLeftActionType.APP) {
            val appName = settings.swipeLeftAction.appKey?.let { uiState.appsByKey[it]?.displayName }
            appName ?: "Choose app"
        } else {
            settings.swipeLeftAction.type.displayName
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text("Settings", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text("Pranav Launcher · 100% offline", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Setup & Smoothness (Default Home, Usage Access, Battery/Autostart)
            item {
                SetupChecklistCard(
                    isDefaultHome = isDefaultHome,
                    hasUsageAccess = hasUsageAccess,
                    onSetDefaultHome = { DeviceSystemHelper.openDefaultHomeSettings(context) },
                    onOpenUsageAccess = { DeviceSystemHelper.openUsageAccessSettings(context) },
                    onOpenBatteryAutostart = { DeviceSystemHelper.openBatteryOrAutostartSettings(context) }
                )
            }

            // 2. Dedicated Customization Sections
            item {
                SettingsSection(title = "PERSONALIZE") {
                    ActionSettingRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Home Header",
                        subtitle = "Clock, date, alignment, next alarm, battery & screen time",
                        onClick = onOpenHeaderSettings
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.Wallpaper,
                        title = "Wallpaper",
                        subtitle = "Gallery picker, launcher-only or system, dim & blur",
                        onClick = onOpenWallpaperSettings
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.AppShortcut,
                        title = "Customize Apps (Name & Icon)",
                        subtitle = "Rename apps, gallery icons, icon pack, shape & size",
                        onClick = onOpenCustomizeApps
                    )
                }
            }

            // 3. Theme
            item {
                SettingsSection(title = "THEME") {
                    LauncherThemeMode.entries.forEachIndexed { idx, mode ->
                        val preview = paletteFor(mode, wallpaperContrast)
                        val selected = settings.themeMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onThemeSelected(mode) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(preview.background)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) palette.accent else preview.hairline,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(preview.accent))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = palette.textPrimary
                                )
                                Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            if (selected) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(palette.accent))
                            }
                        }
                        if (idx < LauncherThemeMode.entries.lastIndex) {
                            HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            // 4. Search & Gestures
            item {
                SettingsSection(title = "SEARCH & GESTURES") {
                    SwitchSettingRow(
                        title = "Swipe up for search",
                        subtitle = "Swipe up anywhere on Home to open instant search",
                        checked = settings.swipeUpForSearch,
                        onCheckedChange = onSwipeUpSearchChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Auto-launch single search match",
                        subtitle = "Open immediately when search narrows to 1 app",
                        checked = settings.autoLaunchSingleMatch,
                        onCheckedChange = onAutoLaunchSingleMatchChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.SwipeLeft,
                        title = "Swipe Left Action",
                        subtitle = "Current: $swipeLeftSummary",
                        onClick = { showSwipeLeftDialog = true }
                    )
                }
            }

            // 5. Layout & Spacing
            item {
                SettingsSection(title = "LAYOUT & TYPOGRAPHY") {
                    SliderSettingRow("Font size", "${(settings.fontScale * 100).roundToInt()}%", settings.fontScale, 0.85f..1.35f, onFontScaleChange)
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SliderSettingRow("List spacing", "${settings.listSpacingDp} dp", settings.listSpacingDp.toFloat(), 0f..20f) {
                        onListSpacingChange(it.roundToInt())
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SliderSettingRow("Header-to-favorites gap", "${settings.topWidgetPaddingDp} dp", settings.topWidgetPaddingDp.toFloat(), 0f..96f) {
                        onTopWidgetPaddingChange(it.roundToInt())
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Left-handed A–Z scroller",
                        subtitle = "Move the curved wave scroller to the left edge",
                        checked = settings.leftHandedMode,
                        onCheckedChange = onLeftHandedChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Crisp haptic ticks",
                        subtitle = "Subtle tick while scrubbing A–Z or reordering",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onHapticsChange
                    )
                }
            }

            // 6. Widgets & Hidden Apps
            item {
                SettingsSection(title = "WIDGETS & APPS") {
                    ActionSettingRow(
                        icon = Icons.Rounded.Widgets,
                        title = "Open Widgets Panel",
                        subtitle = "${settings.widgetItems.size} widgets · Swipe right from Home to customize",
                        onClick = onOpenWidgetsPanel
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "Hidden Apps",
                        subtitle = if (uiState.hiddenAppsList.isEmpty()) "No hidden apps" else "${uiState.hiddenAppsList.size} hidden · Tap to restore",
                        onClick = { showHiddenDialog = true }
                    )
                }
            }

            // 7. Backup & Restore
            item {
                SettingsSection(title = "BACKUP & RESTORE (JSON)") {
                    ActionSettingRow(
                        icon = Icons.Rounded.Upload,
                        title = "Export JSON Backup",
                        subtitle = "Save favorites, header, folders, names, notes & theme",
                        onClick = onExportBackup
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.Download,
                        title = "Restore from JSON Backup",
                        subtitle = "Import a previously saved Pranav Launcher backup",
                        onClick = onImportBackup
                    )
                }
            }

            // 8. Offline Privacy Footer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                    Column {
                        Text("100% Offline & Private", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                        Text(
                            "No INTERNET permission · No ads · No analytics · No notification/accessibility services.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showHiddenDialog) {
        HiddenAppsDialog(
            hiddenApps = uiState.hiddenAppsList,
            appRepository = appRepository,
            onUnhide = onUnhideApp,
            onDismiss = { showHiddenDialog = false }
        )
    }

    if (showSwipeLeftDialog) {
        AlertDialog(
            onDismissRequest = { showSwipeLeftDialog = false },
            title = { Text("Swipe Left Action") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(SwipeLeftActionType.entries) { type ->
                        val selected = settings.swipeLeftAction.type == type
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (type == SwipeLeftActionType.APP) {
                                        showSwipeLeftDialog = false
                                        showSwipeLeftAppPicker = true
                                    } else {
                                        onSwipeLeftActionChange(SwipeLeftAction(type = type, appKey = null))
                                        showSwipeLeftDialog = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (selected) palette.accent else palette.textPrimary
                            )
                            if (selected) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(palette.accent))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwipeLeftDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSwipeLeftAppPicker) {
        var q by remember { mutableStateOf("") }
        val filtered = remember(uiState.allApps, q) {
            if (q.isBlank()) uiState.allApps
            else uiState.allApps.filter { it.normalizedDisplay.contains(q.lowercase()) }
        }
        AlertDialog(
            onDismissRequest = { showSwipeLeftAppPicker = false },
            title = { Text("Pick app for Swipe Left") },
            text = {
                Column {
                    OutlinedTextField(
                        value = q,
                        onValueChange = { q = it },
                        placeholder = { Text("Filter apps…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.key }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSwipeLeftActionChange(SwipeLeftAction(type = SwipeLeftActionType.APP, appKey = app.key))
                                        showSwipeLeftAppPicker = false
                                    }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconView(
                                    entry = app,
                                    appRepository = appRepository,
                                    iconStyle = IconStyle.ROUNDED_ICON,
                                    iconShape = settings.iconShape,
                                    iconPackPackage = settings.selectedIconPackPackage,
                                    customPackDrawable = settings.customIconPackDrawables[app.key],
                                    cacheVersion = cacheVersion,
                                    size = 32.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(app.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwipeLeftAppPicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
        ) { content() }
    }
}

@Composable
private fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderSettingRow(title: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = palette.accent)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun ActionSettingRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
    }
}
