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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetLayoutMode
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.data.WidgetsPanelSettings
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Full Android-style Swipe-Right Widgets Panel (Page 0 of 2-page HorizontalPager):
 * - Vertical Stack OR customizable 2–4 column Grid layout
 * - Long-press any widget (or tap Edit) for inline Resize (column span + height), Reorder, Reconfigure & Remove
 * - Inline Appearance drawer for padding, widget gap, corner radius, and translucent card background
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WidgetsPanel(
    activity: ComponentActivity,
    items: List<WidgetStackItem>,
    panelSettings: WidgetsPanelSettings,
    now: LocalDateTime,
    use24HourClock: Boolean,
    showBattery: Boolean,
    useTransparentRoot: Boolean,
    batteryState: BatteryState,
    quickNote: String,
    tapCount: Int,
    hapticsEnabled: Boolean,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onUpdatePanelSettings: ((WidgetsPanelSettings) -> WidgetsPanelSettings) -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onReturnToHome: () -> Unit,
    onSaveNote: (String) -> Unit,
    onIncrementCounter: () -> Unit,
    onDecrementCounter: () -> Unit,
    onResetCounter: () -> Unit,
    onMoveItem: (String, Int) -> Unit,
    onResizeHeight: (String, Int) -> Unit,
    onResizeSpan: (String, Int) -> Unit,
    onReconfigureWidget: (Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current
    var isEditing by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }

    val effectiveColumns = if (panelSettings.layoutMode == WidgetLayoutMode.MULTI_COLUMN_GRID) {
        panelSettings.gridColumns.coerceIn(2, 4)
    } else {
        1
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (useTransparentRoot) Color.Transparent else palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Panel header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = panelSettings.panelPaddingDp.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Widgets", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                Text(
                    text = if (isEditing) "Resize span/height, reorder or remove" else "${items.size} active",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isEditing) palette.accent else palette.textMuted
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Appearance / Grid settings toggle
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (showAppearance) palette.accent.copy(alpha = 0.2f) else palette.surface)
                        .border(1.dp, if (showAppearance) palette.accent else palette.hairline, CircleShape)
                        .clickable {
                            if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                            showAppearance = !showAppearance
                        }
                        .padding(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Layout & appearance",
                        tint = if (showAppearance) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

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
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isEditing) Icons.Rounded.Check else Icons.Rounded.Edit,
                            contentDescription = if (isEditing) "Done" else "Edit",
                            tint = if (isEditing) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isEditing) "Done" else "Edit",
                            style = MaterialTheme.typography.labelSmall,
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
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add widget", tint = palette.accent, modifier = Modifier.size(15.dp))
                    Text("Add", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onReturnToHome() }
                        .padding(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Return to Home",
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Expandable Grid & Appearance controls drawer
        AnimatedVisibility(
            visible = showAppearance,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                expandVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) +
                shrinkVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = panelSettings.panelPaddingDp.dp)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Vertical Stack vs Grid selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LayoutModeChip(
                        icon = Icons.Rounded.ViewAgenda,
                        label = "Stack",
                        selected = panelSettings.layoutMode == WidgetLayoutMode.VERTICAL_STACK,
                        onClick = { onUpdatePanelSettings { it.copy(layoutMode = WidgetLayoutMode.VERTICAL_STACK) } },
                        modifier = Modifier.weight(1f)
                    )
                    LayoutModeChip(
                        icon = Icons.Rounded.GridView,
                        label = "Grid",
                        selected = panelSettings.layoutMode == WidgetLayoutMode.MULTI_COLUMN_GRID,
                        onClick = { onUpdatePanelSettings { it.copy(layoutMode = WidgetLayoutMode.MULTI_COLUMN_GRID) } },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (panelSettings.layoutMode == WidgetLayoutMode.MULTI_COLUMN_GRID) {
                    CompactSlider("Columns", "${panelSettings.gridColumns}", panelSettings.gridColumns.toFloat(), 2f..4f) {
                        onUpdatePanelSettings { s -> s.copy(gridColumns = it.roundToInt().coerceIn(2, 4)) }
                    }
                }
                CompactSlider("Panel padding", "${panelSettings.panelPaddingDp} dp", panelSettings.panelPaddingDp.toFloat(), 4f..32f) {
                    onUpdatePanelSettings { s -> s.copy(panelPaddingDp = it.roundToInt()) }
                }
                CompactSlider("Widget gap", "${panelSettings.widgetGapDp} dp", panelSettings.widgetGapDp.toFloat(), 4f..24f) {
                    onUpdatePanelSettings { s -> s.copy(widgetGapDp = it.roundToInt()) }
                }
                CompactSlider("Corner radius", "${panelSettings.cornerRadiusDp} dp", panelSettings.cornerRadiusDp.toFloat(), 4f..32f) {
                    onUpdatePanelSettings { s -> s.copy(cornerRadiusDp = it.roundToInt()) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Translucent card background", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    Switch(
                        checked = panelSettings.showCardBackground,
                        onCheckedChange = { checked -> onUpdatePanelSettings { it.copy(showCardBackground = checked) } }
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
                Icon(Icons.Rounded.Widgets, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(44.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("Your Widgets panel is empty", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Add Android widgets with live previews or Pranav minimalist cards.", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                Spacer(modifier = Modifier.height(18.dp))
                Button(onClick = onOpenWidgetPicker) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Widget")
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(effectiveColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = panelSettings.panelPaddingDp.dp,
                    end = panelSettings.panelPaddingDp.dp,
                    top = 4.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(panelSettings.widgetGapDp.dp),
                horizontalArrangement = Arrangement.spacedBy(panelSettings.widgetGapDp.dp)
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, item -> item.id },
                    span = { _, item ->
                        GridItemSpan(item.columnSpan.coerceIn(1, effectiveColumns))
                    },
                    contentType = { _, item -> item.kind.name }
                ) { index, item ->
                    val providerInfo = remember(item.appWidgetId) {
                        item.appWidgetId?.let { id -> runCatching { appWidgetManager.getAppWidgetInfo(id) }.getOrNull() }
                    }
                    val canReconfigure = providerInfo?.configure != null

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (hapticsEnabled) DeviceSystemHelper.tickPopupOpen(view)
                                    isEditing = true
                                }
                            )
                    ) {
                        // Crisp Edit controls + visual resize handles (column span + height)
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.label.ifBlank { item.builtInType?.displayName ?: "Widget" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onMoveItem(item.id, -1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Move earlier",
                                            tint = if (index > 0) palette.textPrimary else palette.hairline,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveItem(item.id, +1) },
                                        enabled = index < items.lastIndex,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = "Move later",
                                            tint = if (index < items.lastIndex) palette.textPrimary else palette.hairline,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    if (canReconfigure && item.appWidgetId != null) {
                                        IconButton(
                                            onClick = { onReconfigureWidget(item.appWidgetId) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = "Reconfigure", tint = palette.accent, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveItem(item.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = palette.danger, modifier = Modifier.size(15.dp))
                                    }
                                }
                                if (effectiveColumns > 1) {
                                    CompactSlider(
                                        label = "Width (span)",
                                        valueLabel = "${item.columnSpan.coerceIn(1, effectiveColumns)} / $effectiveColumns",
                                        value = item.columnSpan.coerceIn(1, effectiveColumns).toFloat(),
                                        range = 1f..effectiveColumns.toFloat()
                                    ) {
                                        onResizeSpan(item.id, it.roundToInt())
                                    }
                                }
                                CompactSlider(
                                    label = "Height",
                                    valueLabel = "${item.heightDp} dp",
                                    value = item.heightDp.toFloat(),
                                    range = 80f..440f
                                ) {
                                    onResizeHeight(item.id, it.roundToInt())
                                }
                            }
                        }

                        // Widget card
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
                                        cornerRadiusDp = panelSettings.cornerRadiusDp,
                                        showCardBackground = panelSettings.showCardBackground,
                                        onRemove = { onRemoveItem(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom full-width Add Widget button
                item(
                    key = "panel_bottom_add",
                    span = { GridItemSpan(effectiveColumns) },
                    contentType = "bottom_action"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(panelSettings.cornerRadiusDp.dp))
                            .background(palette.surface.copy(alpha = 0.72f))
                            .border(1.dp, palette.hairline, RoundedCornerShape(panelSettings.cornerRadiusDp.dp))
                            .clickable(onClick = onOpenWidgetPicker)
                            .padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Widget", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutModeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.accent.copy(alpha = 0.18f) else palette.surfaceElevated)
            .border(1.dp, if (selected) palette.accent else palette.hairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) palette.accent else palette.textMuted, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) palette.accent else palette.textPrimary)
    }
}

@Composable
private fun CompactSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = palette.accent)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
