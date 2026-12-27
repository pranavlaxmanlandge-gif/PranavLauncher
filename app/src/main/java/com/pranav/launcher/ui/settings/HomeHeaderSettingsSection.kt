package com.pranav.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.BatteryStyle
import com.pranav.launcher.data.DateFormatStyle
import com.pranav.launcher.data.HeaderAlignment
import com.pranav.launcher.data.HeaderCustomization
import com.pranav.launcher.data.HeaderFontWeight
import com.pranav.launcher.data.NextAlarmInfo
import com.pranav.launcher.data.ScreenTimeHelper
import com.pranav.launcher.data.ScreenTimeState
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.home.HomeHeader
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime
import kotlin.math.roundToInt

private val colorSwatches = listOf(
    null to "Auto",
    0xFFFFFFFFL to "White",
    0xFFE2E8F0L to "Mist",
    0xFF94A3B8L to "Slate",
    0xFF0F172AL to "Ink",
    0xFF38BDF8L to "Sky",
    0xFF818CF8L to "Indigo",
    0xFF34D399L to "Mint",
    0xFFFBBF24L to "Amber",
    0xFFFB7185L to "Rose"
)

@Composable
fun HomeHeaderSettingsScreen(
    now: LocalDateTime,
    header: HeaderCustomization,
    batteryState: BatteryState,
    nextAlarm: NextAlarmInfo?,
    screenTime: ScreenTimeState,
    onUpdateHeader: ((HeaderCustomization) -> HeaderCustomization) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    var hasUsageAccess by remember { mutableStateOf(ScreenTimeHelper.hasUsageAccessPermission(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsageAccess = ScreenTimeHelper.hasUsageAccessPermission(context)
                onRefreshTelemetry()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)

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
            Text("Home Header", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Live Header Preview Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    HomeHeader(
                        now = now,
                        header = header,
                        batteryState = batteryState,
                        nextAlarm = nextAlarm,
                        screenTime = screenTime,
                        onOpenWidgetsPanel = {},
                        onOpenSearch = {},
                        onOpenSettings = {}
                    )
                }
            }

            // Clock & Date
            item {
                HeaderSectionCard("CLOCK & DATE") {
                    HeaderSwitchRow("Show clock", header.showClock) { v -> onUpdateHeader { it.copy(showClock = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSwitchRow("Show date", header.showDate) { v -> onUpdateHeader { it.copy(showDate = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSwitchRow("24-hour format", header.use24HourClock) { v -> onUpdateHeader { it.copy(use24HourClock = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSwitchRow("Show seconds", header.showSeconds) { v -> onUpdateHeader { it.copy(showSeconds = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                    HeaderChipPicker(
                        label = "Alignment",
                        options = HeaderAlignment.entries.map { it to it.displayName },
                        selected = header.alignment
                    ) { v -> onUpdateHeader { it.copy(alignment = v) } }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSliderRow("Clock size", "${header.clockFontSizeSp} sp", header.clockFontSizeSp.toFloat(), 28f..72f) { v ->
                        onUpdateHeader { it.copy(clockFontSizeSp = v.roundToInt()) }
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                    HeaderChipPicker(
                        label = "Font weight",
                        options = HeaderFontWeight.entries.map { it to it.displayName },
                        selected = header.clockFontWeight
                    ) { v -> onUpdateHeader { it.copy(clockFontWeight = v) } }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ColorSwatchRow("Clock color", header.clockColorArgb) { c -> onUpdateHeader { it.copy(clockColorArgb = c) } }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderChipPicker(
                        label = "Date format",
                        options = DateFormatStyle.entries.map { it to it.displayName },
                        selected = header.dateFormat
                    ) { v -> onUpdateHeader { it.copy(dateFormat = v) } }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ColorSwatchRow("Date color", header.dateColorArgb) { c -> onUpdateHeader { it.copy(dateColorArgb = c) } }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSliderRow("Element spacing", "${header.headerSpacingDp} dp", header.headerSpacingDp.toFloat(), 0f..28f) { v ->
                        onUpdateHeader { it.copy(headerSpacingDp = v.roundToInt()) }
                    }
                }
            }

            // Next Alarm
            item {
                HeaderSectionCard("NEXT ALARM") {
                    HeaderSwitchRow("Show next alarm", header.showAlarm) { v -> onUpdateHeader { it.copy(showAlarm = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSliderRow("Alarm text size", "${header.alarmFontSizeSp} sp", header.alarmFontSizeSp.toFloat(), 10f..22f) { v ->
                        onUpdateHeader { it.copy(alarmFontSizeSp = v.roundToInt()) }
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ColorSwatchRow("Alarm color", header.alarmColorArgb) { c -> onUpdateHeader { it.copy(alarmColorArgb = c) } }
                }
            }

            // Battery
            item {
                HeaderSectionCard("BATTERY") {
                    HeaderSwitchRow("Show battery", header.showBattery) { v -> onUpdateHeader { it.copy(showBattery = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderChipPicker(
                        label = "Style",
                        options = BatteryStyle.entries.map { it to it.displayName },
                        selected = header.batteryStyle
                    ) { v -> onUpdateHeader { it.copy(batteryStyle = v) } }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSliderRow("Battery text size", "${header.batteryFontSizeSp} sp", header.batteryFontSizeSp.toFloat(), 10f..22f) { v ->
                        onUpdateHeader { it.copy(batteryFontSizeSp = v.roundToInt()) }
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ColorSwatchRow("Battery color", header.batteryColorArgb) { c -> onUpdateHeader { it.copy(batteryColorArgb = c) } }
                }
            }

            // Screen Time
            item {
                HeaderSectionCard("SCREEN TIME (TODAY)") {
                    HeaderSwitchRow("Show today's screen time", header.showScreenTime) { v -> onUpdateHeader { it.copy(showScreenTime = v) } }
                    if (!hasUsageAccess) {
                        HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Text("Usage Access required to read today's screen time.", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            Button(onClick = { DeviceSystemHelper.openUsageAccessSettings(context) }) {
                                Text("Grant Usage Access")
                            }
                        }
                    } else {
                        HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { DeviceSystemHelper.openDigitalWellbeingOrUsage(context) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Today so far: ${screenTime.formattedText}", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    HeaderSliderRow("Screen time text size", "${header.screenTimeFontSizeSp} sp", header.screenTimeFontSizeSp.toFloat(), 10f..22f) { v ->
                        onUpdateHeader { it.copy(screenTimeFontSizeSp = v.roundToInt()) }
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    ColorSwatchRow("Screen time color", header.screenTimeColorArgb) { c -> onUpdateHeader { it.copy(screenTimeColorArgb = c) } }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HeaderSectionCard(title: String, content: @Composable () -> Unit) {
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
private fun HeaderSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HeaderSliderRow(title: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = palette.accent)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun <T> HeaderChipPicker(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) palette.accent.copy(alpha = 0.2f) else palette.surfaceElevated)
                        .border(1.dp, if (isSelected) palette.accent else palette.hairline, RoundedCornerShape(10.dp))
                        .clickable { onSelect(value) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal), color = if (isSelected) palette.accent else palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(label: String, selectedArgb: Long?, onSelect: (Long?) -> Unit) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            colorSwatches.forEach { (argb, name) ->
                val isSelected = argb == selectedArgb
                val swatchColor = if (argb != null) Color(argb) else palette.textPrimary
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) palette.accent else palette.hairline,
                                shape = CircleShape
                            )
                            .clickable { onSelect(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (argb == 0xFF0F172AL) Color.White else Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(name, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                }
            }
        }
    }
}
