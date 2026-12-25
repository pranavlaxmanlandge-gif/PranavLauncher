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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.pranav.launcher.LauncherUiState
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.LauncherThemeMode
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import com.pranav.launcher.ui.theme.paletteFor
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    appRepository: AppRepository,
    onBack: () -> Unit,
    onThemeSelected: (LauncherThemeMode) -> Unit,
    onIconStyleSelected: (IconStyle) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onListSpacingChange: (Int) -> Unit,
    onTopWidgetPaddingChange: (Int) -> Unit,
    onLeftHandedChange: (Boolean) -> Unit,
    onShowBatteryChange: (Boolean) -> Unit,
    onShowNotificationsChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onUse24HourChange: (Boolean) -> Unit,
    onDoubleTapLockChange: (Boolean) -> Unit,
    onSwipeDownShadeChange: (Boolean) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenWidgetManager: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val settings = uiState.settings

    BackHandler(onBack = onBack)

    var showHiddenDialog by remember { mutableStateOf(false) }

    var isDefaultHome by remember { mutableStateOf(DeviceSystemHelper.isDefaultHomeApp(context)) }
    var isNotifEnabled by remember { mutableStateOf(DeviceSystemHelper.isNotificationListenerEnabled(context)) }
    var isAccessEnabled by remember { mutableStateOf(DeviceSystemHelper.isAccessibilityServiceEnabled(context)) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isDefaultHome = DeviceSystemHelper.isDefaultHomeApp(context)
                isNotifEnabled = DeviceSystemHelper.isNotificationListenerEnabled(context)
                isAccessEnabled = DeviceSystemHelper.isAccessibilityServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                Text(
                    text = "Pranav Launcher · 100% offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Themes
            item {
                SettingsSection(title = "THEME") {
                    LauncherThemeMode.entries.forEachIndexed { idx, mode ->
                        val preview = paletteFor(mode)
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
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(preview.accent)
                                )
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
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                )
                            }
                        }
                        if (idx < LauncherThemeMode.entries.lastIndex) {
                            HorizontalDivider(
                                color = palette.hairline,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }

            // 2. Icon Style
            item {
                SettingsSection(title = "ICON STYLE") {
                    IconStyle.entries.forEachIndexed { idx, style ->
                        val selected = settings.iconStyle == style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onIconStyleSelected(style) }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = palette.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        color = if (selected) palette.accent else palette.textMuted,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    )
                                }
                            }
                        }
                        if (idx < IconStyle.entries.lastIndex) {
                            HorizontalDivider(
                                color = palette.hairline,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }

            // 3. Layout & Typography
            item {
                SettingsSection(title = "LAYOUT & TYPOGRAPHY") {
                    SliderSettingRow(
                        title = "Font size",
                        valueLabel = "${(settings.fontScale * 100).roundToInt()}%",
                        value = settings.fontScale,
                        range = 0.85f..1.35f,
                        onValueChange = onFontScaleChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SliderSettingRow(
                        title = "List spacing",
                        valueLabel = "${settings.listSpacingDp} dp",
                        value = settings.listSpacingDp.toFloat(),
                        range = 0f..20f,
                        onValueChange = { onListSpacingChange(it.roundToInt()) }
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SliderSettingRow(
                        title = "Top widget padding",
                        valueLabel = "${settings.topWidgetPaddingDp} dp",
                        value = settings.topWidgetPaddingDp.toFloat(),
                        range = 0f..96f,
                        onValueChange = { onTopWidgetPaddingChange(it.roundToInt()) }
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Left-handed mode",
                        subtitle = "Move A–Z wave scroller to the left edge",
                        checked = settings.leftHandedMode,
                        onCheckedChange = onLeftHandedChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Show battery indicator",
                        subtitle = "Subtle percentage in header & clock card",
                        checked = settings.showBattery,
                        onCheckedChange = onShowBatteryChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "24-hour clock",
                        subtitle = "Use HH:mm format on home and widget clock",
                        checked = settings.use24HourClock,
                        onCheckedChange = onUse24HourChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Haptic wave ticks",
                        subtitle = "Subtle vibration when dragging A–Z letters",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onHapticsChange
                    )
                }
            }

            // 4. Widgets & Hidden Apps
            item {
                SettingsSection(title = "WIDGETS & APPS") {
                    ActionSettingRow(
                        icon = Icons.Rounded.Widgets,
                        title = "Manage Widget Stack",
                        subtitle = "${settings.widgetItems.size} cards · Add, reorder, resize or remove",
                        onClick = onOpenWidgetManager
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "Hidden Apps",
                        subtitle = if (uiState.hiddenAppsList.isEmpty()) {
                            "No hidden apps"
                        } else {
                            "${uiState.hiddenAppsList.size} hidden · Tap to restore"
                        },
                        onClick = { showHiddenDialog = true }
                    )
                }
            }

            // 5. Gestures & Inline Notifications
            item {
                SettingsSection(title = "GESTURES & NOTIFICATIONS") {
                    SwitchSettingRow(
                        title = "Swipe down for notification shade",
                        subtitle = "Pull down when at the top of the home list",
                        checked = settings.swipeDownForShade,
                        onCheckedChange = onSwipeDownShadeChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Double-tap empty space to lock",
                        subtitle = if (isAccessEnabled) {
                            "Screen Lock service active"
                        } else {
                            "Requires optional Screen Lock accessibility service"
                        },
                        checked = settings.doubleTapToLock,
                        onCheckedChange = onDoubleTapLockChange
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = "Inline notification previews",
                        subtitle = if (isNotifEnabled) {
                            "On-device listener active · dot + 1-line preview"
                        } else {
                            "Grant Notification Access below (optional, never forced)"
                        },
                        checked = settings.showNotifications,
                        onCheckedChange = onShowNotificationsChange
                    )
                }
            }

            // 6. Device Tips (Vivo OriginOS Ready)
            item {
                SettingsSection(title = "DEVICE TIPS (VIVO ORIGINOS)") {
                    ActionSettingRow(
                        icon = Icons.Rounded.Home,
                        title = "Default Home App",
                        subtitle = if (isDefaultHome) "Active default launcher" else "Tap to set Pranav Launcher as default",
                        badge = if (isDefaultHome) "ON" else "SET",
                        badgeActive = isDefaultHome,
                        onClick = { DeviceSystemHelper.openDefaultHomeSettings(context) }
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Battery / Autostart Settings",
                        subtitle = "Allow high background power & autostart on OriginOS",
                        onClick = { DeviceSystemHelper.openBatteryOrAutostartSettings(context) }
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Notification Access",
                        subtitle = "Optional on-device listener for inline previews",
                        badge = if (isNotifEnabled) "ON" else "OFF",
                        badgeActive = isNotifEnabled,
                        onClick = { DeviceSystemHelper.openNotificationListenerSettings(context) }
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Screen Lock Accessibility",
                        subtitle = "Optional service solely for double-tap screen lock",
                        badge = if (isAccessEnabled) "ON" else "OFF",
                        badgeActive = isAccessEnabled,
                        onClick = { DeviceSystemHelper.openAccessibilitySettings(context) }
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Vivo OriginOS smoothness tips",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "• Set Pranav Launcher as Default Home in System Settings.\n" +
                                "• In Battery / Autostart, allow Autostart & High Background Usage so inline previews stay instant.\n" +
                                "• On 120Hz displays, keep Screen Refresh Rate on Smart Switch or High for buttery wave scrolling.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            // 7. Backup & Restore
            item {
                SettingsSection(title = "BACKUP & RESTORE (JSON)") {
                    ActionSettingRow(
                        icon = Icons.Rounded.Upload,
                        title = "Export JSON Backup",
                        subtitle = "Save favorites, folders, names, notes, counter & theme",
                        onClick = onExportBackup
                    )
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionSettingRow(
                        icon = Icons.Rounded.Download,
                        title = "Restore from JSON Backup",
                        subtitle = "Import a previously saved Pranav Launcher backup file",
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
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "100% Offline & Private",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "No INTERNET permission · No ads · No analytics · No paywalls · All data stays on your device.",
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
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderSettingRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun ActionSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    badgeActive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (badgeActive) palette.accent else palette.textMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
