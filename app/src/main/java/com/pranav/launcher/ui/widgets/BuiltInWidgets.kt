package com.pranav.launcher.ui.widgets

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ClockDateWidgetCard(
    now: LocalDateTime,
    use24HourClock: Boolean,
    showBattery: Boolean,
    batteryState: BatteryState,
    heightDp: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current

    val timePattern = if (use24HourClock) "HH:mm" else "h:mm"
    val timeText = remember(now.hour, now.minute, use24HourClock) {
        now.format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))
    }
    val amPm = remember(now.hour, use24HourClock) {
        if (use24HourClock) "" else now.format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }
    val dateText = remember(now.toLocalDate()) {
        now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(1.dp, palette.hairline, RoundedCornerShape(20.dp))
            .clickable { DeviceSystemHelper.openClockApp(context) }
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 44.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
                if (amPm.isNotEmpty()) {
                    Text(
                        text = amPm,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    modifier = Modifier.clickable { DeviceSystemHelper.openCalendarApp(context) }
                )
                if (showBattery) {
                    Text(
                        text = "${batteryState.percent}%${if (batteryState.isCharging) " ⚡" else ""}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
fun QuickNoteWidgetCard(
    note: String,
    heightDp: Int,
    onSaveNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    var showEditor by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(1.dp, palette.hairline, RoundedCornerShape(20.dp))
            .clickable { showEditor = true }
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK NOTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = "Edit note",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note.ifBlank { "Tap to jot a quick note…" },
                style = MaterialTheme.typography.bodyLarge,
                color = if (note.isBlank()) palette.textMuted else palette.textPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showEditor) {
        var draft by remember(note) { mutableStateOf(note) }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("Quick Note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Write anything — stored locally offline") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNote(draft.trim())
                        showEditor = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (draft.isNotEmpty()) {
                        TextButton(onClick = { draft = "" }) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showEditor = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@Composable
fun TapCounterWidgetCard(
    count: Int,
    hapticsEnabled: Boolean,
    heightDp: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current

    fun tick() {
        if (hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(1.dp, palette.hairline, RoundedCornerShape(20.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TAP COUNTER",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            tick()
                            onReset()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset counter",
                            tint = palette.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.hairline, CircleShape)
                            .clickable {
                                tick()
                                onDecrement()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease",
                            tint = palette.textPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .clickable {
                                tick()
                                onIncrement()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increment",
                            tint = if (palette.isDark && palette.accent == androidx.compose.ui.graphics.Color.White) {
                                androidx.compose.ui.graphics.Color.Black
                            } else {
                                androidx.compose.ui.graphics.Color.White
                            }
                        )
                    }
                }
            }
        }
    }
}
