package com.pranav.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Dedicated full-height vertical Widgets Panel (Page 0 of the 2-page HorizontalPager).
 * Keeps Home Screen (Page 1) ultra-minimal while giving unlimited room for widgets.
 */
@Composable
fun WidgetsPanel(
    activity: ComponentActivity,
    items: List<WidgetStackItem>,
    now: LocalDateTime,
    use24HourClock: Boolean,
    showBattery: Boolean,
    showWallpaperBehindHome: Boolean,
    batteryState: BatteryState,
    quickNote: String,
    tapCount: Int,
    hapticsEnabled: Boolean,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onOpenWidgetPicker: () -> Unit,
    onReturnToHome: () -> Unit,
    onSaveNote: (String) -> Unit,
    onIncrementCounter: () -> Unit,
    onDecrementCounter: () -> Unit,
    onResetCounter: () -> Unit,
    onMoveItem: (String, Int) -> Unit,
    onResizeItem: (String, Int) -> Unit,
    onReconfigureWidget: (Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current
    var isEditing by remember { mutableStateOf(false) }

    val panelBg = if (showWallpaperBehindHome) palette.scrimBackground else palette.background

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(panelBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Panel header with + Add, Edit/Done, and quick arrow back to Home
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Widgets",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = if (isEditing) "Resize, reorder, configure or remove" else "${items.size} active",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isEditing) palette.accent else palette.textMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (items.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isEditing) palette.accent.copy(alpha = 0.2f) else palette.surface)
                            .border(1.dp, if (isEditing) palette.accent else palette.hairline, CircleShape)
                            .clickable {
                                if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                isEditing = !isEditing
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isEditing) Icons.Rounded.Check else Icons.Rounded.Edit,
                            contentDescription = if (isEditing) "Done editing" else "Edit widgets",
                            tint = if (isEditing) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isEditing) "Done" else "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isEditing) palette.accent else palette.textPrimary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, CircleShape)
                        .clickable {
                            if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                            onOpenWidgetPicker()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add widget",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onReturnToHome() }
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Go to Home",
                        tint = palette.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Your Widgets panel is empty",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add Android widgets with live previews or Pranav minimalist cards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(onClick = onOpenWidgetPicker) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Widget")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, item -> item.id },
                    contentType = { _, item -> item.kind.name }
                ) { index, item ->
                    val providerInfo = remember(item.appWidgetId) {
                        item.appWidgetId?.let { id ->
                            runCatching { appWidgetManager.getAppWidgetInfo(id) }.getOrNull()
                        }
                    }
                    val canReconfigure = providerInfo?.configure != null

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Edit-mode control strip directly above each widget
                        AnimatedVisibility(
                            visible = isEditing,
                            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                expandVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
                            exit = fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) +
                                shrinkVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${item.label.ifBlank { item.builtInType?.displayName ?: "Widget" }} · ${item.heightDp}dp",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                            onMoveItem(item.id, -1)
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = "Move up",
                                            tint = if (index > 0) palette.textPrimary else palette.hairline,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                            onMoveItem(item.id, +1)
                                        },
                                        enabled = index < items.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Move down",
                                            tint = if (index < items.lastIndex) palette.textPrimary else palette.hairline,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (canReconfigure && item.appWidgetId != null) {
                                        IconButton(
                                            onClick = { onReconfigureWidget(item.appWidgetId) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Reconfigure widget",
                                                tint = palette.accent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                            onRemoveItem(item.id)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Remove widget",
                                            tint = palette.danger,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Height", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    Slider(
                                        value = item.heightDp.toFloat(),
                                        onValueChange = { onResizeItem(item.id, it.roundToInt()) },
                                        valueRange = 80f..420f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Actual widget card
                        when (item.kind) {
                            WidgetItemKind.BUILT_IN -> when (item.builtInType) {
                                BuiltInWidgetType.CLOCK_DATE -> ClockDateWidgetCard(
                                    now = now,
                                    use24HourClock = use24HourClock,
                                    showBattery = showBattery,
                                    batteryState = batteryState,
                                    heightDp = item.heightDp
                                )
                                BuiltInWidgetType.QUICK_NOTE -> QuickNoteWidgetCard(
                                    note = quickNote,
                                    heightDp = item.heightDp,
                                    onSaveNote = onSaveNote
                                )
                                BuiltInWidgetType.TAP_COUNTER -> TapCounterWidgetCard(
                                    count = tapCount,
                                    hapticsEnabled = hapticsEnabled,
                                    heightDp = item.heightDp,
                                    onIncrement = onIncrementCounter,
                                    onDecrement = onDecrementCounter,
                                    onReset = onResetCounter
                                )
                                null -> Unit
                            }

                            WidgetItemKind.APP_WIDGET -> {
                                val widgetId = item.appWidgetId
                                if (widgetId != null) {
                                    AppWidgetHostContainer(
                                        activity = activity,
                                        appWidgetId = widgetId,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        label = item.label,
                                        heightDp = item.heightDp,
                                        onRemove = { onRemoveItem(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom quick-add button
                item(key = "panel_bottom_add", contentType = "bottom_action") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 28.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface.copy(alpha = 0.72f))
                            .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenWidgetPicker)
                            .padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Widget",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}
