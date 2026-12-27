package com.pranav.launcher.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Event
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.HeaderEventInfo
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeHeader(
    now: LocalDateTime,
    use24HourClock: Boolean,
    showBattery: Boolean,
    batteryState: BatteryState,
    headerEvent: HeaderEventInfo?,
    onOpenWidgetsPanel: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current

    val timePattern = if (use24HourClock) "HH:mm" else "h:mm"
    val timeText = remember(now.hour, now.minute, use24HourClock) {
        now.format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))
    }
    val dayText = remember(now.toLocalDate()) {
        now.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
    }
    val dateText = remember(now.toLocalDate()) {
        now.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 48.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                modifier = Modifier.clickable { DeviceSystemHelper.openClockApp(context) }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "$dayText · $dateText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    modifier = Modifier.clickable { DeviceSystemHelper.openCalendarApp(context) }
                )
                if (showBattery) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (batteryState.isCharging) {
                                Icons.Rounded.BatteryChargingFull
                            } else {
                                Icons.Rounded.BatteryStd
                            },
                            contentDescription = "Battery",
                            tint = if (batteryState.isCharging) palette.accent else palette.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${batteryState.percent}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textMuted
                        )
                    }
                }
            }

            if (headerEvent != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (headerEvent.isCalendarEvent) {
                                DeviceSystemHelper.openCalendarApp(context)
                            } else {
                                DeviceSystemHelper.openClockApp(context)
                            }
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (headerEvent.isCalendarEvent) Icons.Rounded.Event else Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${headerEvent.label} · ${headerEvent.subtitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenWidgetsPanel() }
                    .padding(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = "Open widgets panel",
                    tint = palette.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenSearch() }
                    .padding(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search apps",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenSettings() }
                    .padding(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Launcher settings",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}
