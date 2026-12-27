package com.pranav.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.BatteryStyle
import com.pranav.launcher.data.HeaderAlignment
import com.pranav.launcher.data.HeaderCustomization
import com.pranav.launcher.data.HeaderFontWeight
import com.pranav.launcher.data.NextAlarmInfo
import com.pranav.launcher.data.ScreenTimeState
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun HeaderFontWeight.toCompose(): FontWeight = when (this) {
    HeaderFontWeight.THIN -> FontWeight.Thin
    HeaderFontWeight.LIGHT -> FontWeight.Light
    HeaderFontWeight.NORMAL -> FontWeight.Normal
    HeaderFontWeight.MEDIUM -> FontWeight.Medium
    HeaderFontWeight.SEMIBOLD -> FontWeight.SemiBold
    HeaderFontWeight.BOLD -> FontWeight.Bold
}

@Composable
fun HomeHeader(
    now: LocalDateTime,
    header: HeaderCustomization,
    batteryState: BatteryState,
    nextAlarm: NextAlarmInfo?,
    screenTime: ScreenTimeState,
    onOpenWidgetsPanel: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current

    val horizontalAlign = when (header.alignment) {
        HeaderAlignment.LEFT -> Alignment.Start
        HeaderAlignment.CENTER -> Alignment.CenterHorizontally
        HeaderAlignment.RIGHT -> Alignment.End
    }
    val rowArrangement = when (header.alignment) {
        HeaderAlignment.LEFT -> Arrangement.Start
        HeaderAlignment.CENTER -> Arrangement.Center
        HeaderAlignment.RIGHT -> Arrangement.End
    }
    val textAlign = when (header.alignment) {
        HeaderAlignment.LEFT -> TextAlign.Start
        HeaderAlignment.CENTER -> TextAlign.Center
        HeaderAlignment.RIGHT -> TextAlign.End
    }

    val clockColor = header.clockColorArgb?.let { Color(it) } ?: palette.textPrimary
    val dateColor = header.dateColorArgb?.let { Color(it) } ?: palette.textSecondary
    val alarmColor = header.alarmColorArgb?.let { Color(it) } ?: palette.textSecondary
    val batteryColor = header.batteryColorArgb?.let { Color(it) } ?: palette.textMuted
    val screenTimeColor = header.screenTimeColorArgb?.let { Color(it) } ?: palette.textSecondary

    val timePattern = buildString {
        append(if (header.use24HourClock) "HH:mm" else "h:mm")
        if (header.showSeconds) append(":ss")
    }
    val timeText = remember(now.hour, now.minute, if (header.showSeconds) now.second else 0, timePattern) {
        now.format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))
    }
    val dateText = remember(now.toLocalDate(), header.dateFormat) {
        now.format(DateTimeFormatter.ofPattern(header.dateFormat.pattern, Locale.getDefault()))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Subtle top-right action bar (Widgets, Search, Settings)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenWidgetsPanel() }
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = "Open Widgets Panel",
                    tint = palette.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenSearch() }
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search apps",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenSettings() }
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Launcher settings",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = horizontalAlign,
            verticalArrangement = Arrangement.spacedBy(header.headerSpacingDp.dp)
        ) {
            if (header.showClock) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = header.clockFontSizeSp.sp,
                        fontWeight = header.clockFontWeight.toCompose(),
                        fontFeatureSettings = "tnum"
                    ),
                    color = clockColor,
                    textAlign = textAlign,
                    modifier = Modifier.clickable { DeviceSystemHelper.openClockApp(context) }
                )
            }

            if (header.showDate) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = dateColor,
                    textAlign = textAlign,
                    modifier = Modifier.clickable { DeviceSystemHelper.openCalendarApp(context) }
                )
            }

            // Info row: Next Alarm · Battery · Screen Time
            val showAnyMeta = (header.showAlarm && nextAlarm != null) ||
                header.showBattery ||
                (header.showScreenTime && screenTime.hasPermission)

            if (showAnyMeta) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = rowArrangement,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (header.showAlarm && nextAlarm != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { DeviceSystemHelper.openClockApp(context) }
                                .padding(vertical = 2.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = "Next alarm",
                                tint = alarmColor,
                                modifier = Modifier.size((header.alarmFontSizeSp + 1).dp)
                            )
                            Text(
                                text = nextAlarm.timeText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = header.alarmFontSizeSp.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = alarmColor
                            )
                        }
                        if (header.showBattery || (header.showScreenTime && screenTime.hasPermission)) {
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                    }

                    if (header.showBattery) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { DeviceSystemHelper.openBatterySettings(context) }
                                .padding(vertical = 2.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            when (header.batteryStyle) {
                                BatteryStyle.TEXT_ONLY -> Unit
                                BatteryStyle.ICON_TEXT -> Icon(
                                    imageVector = if (batteryState.isCharging) {
                                        Icons.Rounded.BatteryChargingFull
                                    } else {
                                        Icons.Rounded.BatteryStd
                                    },
                                    contentDescription = "Battery",
                                    tint = if (batteryState.isCharging) palette.accent else batteryColor,
                                    modifier = Modifier.size((header.batteryFontSizeSp + 2).dp)
                                )
                                BatteryStyle.BAR_TEXT -> {
                                    Box(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.hairline)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((batteryState.percent / 100f).coerceIn(0f, 1f))
                                                .height(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (batteryState.isCharging) palette.accent else batteryColor
                                                )
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${batteryState.percent}%${if (batteryState.isCharging && header.batteryStyle != BatteryStyle.ICON_TEXT) "⚡" else ""}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = header.batteryFontSizeSp.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = batteryColor
                            )
                        }
                        if (header.showScreenTime && screenTime.hasPermission) {
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                    }

                    if (header.showScreenTime && screenTime.hasPermission) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { DeviceSystemHelper.openDigitalWellbeingOrUsage(context) }
                                .padding(vertical = 2.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = "Screen time today",
                                tint = screenTimeColor,
                                modifier = Modifier.size((header.screenTimeFontSizeSp + 1).dp)
                            )
                            Text(
                                text = screenTime.formattedText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = header.screenTimeFontSizeSp.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = screenTimeColor
                            )
                        }
                    }
                }
            }
        }
    }
}
