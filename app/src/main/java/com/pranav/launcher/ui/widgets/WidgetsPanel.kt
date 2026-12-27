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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.FlipToFront
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
 * Full Freeform / Grid / Stack Widgets Panel (Page 0 of 3-page HorizontalPager):
 * - Freeform mode: drag-anywhere, edge/corner resize handles, Z-order layering,
 *   per-widget background/corner radius/padding/shadow/lock, and snap-to-grid!
 * - Also preserves Vertical Stack and 2–4 column Grid modes.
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
    onUpdateWidgetItem: (String, (WidgetStackItem) -> WidgetStackItem) -> Unit,
    onBringForward: (String) -> Unit,
    onSendBackward: (String) -> Unit,
    onWidgetInteractionChanged: (Boolean) -> Unit,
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
    val density = LocalDensity.current

    var isEditing by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var selectedWidgetId by remember { mutableStateOf<String?>(null) }
    var stylingWidgetId by remember { mutableStateOf<String?>(null) }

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
        // Panel header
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
                    text = if (isEditing) {
                        if (panelSettings.layoutMode == WidgetLayoutMode.FREEFORM) {
                            "Drag anywhere · resize edges/corners · Z-order"
                        } else {
                            "Resize span/height, reorder or remove"
                        }
                    } else {
                        "${items.size} active · ${panelSettings.layoutMode.displayName}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isEditing) palette.accent else palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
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
                                if (!isEditing) selectedWidgetId = null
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
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Home", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Expandable Layout & Appearance Drawer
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
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LayoutModeChip(
                        icon = Icons.Rounded.OpenWith,
                        label = "Freeform",
                        selected = panelSettings.layoutMode == WidgetLayoutMode.FREEFORM,
                        onClick = { onUpdatePanelSettings { it.copy(layoutMode = WidgetLayoutMode.FREEFORM) } },
                        modifier = Modifier.weight(1f)
                    )
                    LayoutModeChip(
                        icon = Icons.Rounded.GridView,
                        label = "Grid",
                        selected = panelSettings.layoutMode == WidgetLayoutMode.MULTI_COLUMN_GRID,
                        onClick = { onUpdatePanelSettings { it.copy(layoutMode = WidgetLayoutMode.MULTI_COLUMN_GRID) } },
                        modifier = Modifier.weight(1f)
                    )
                    LayoutModeChip(
                        icon = Icons.Rounded.ViewAgenda,
                        label = "Stack",
                        selected = panelSettings.layoutMode == WidgetLayoutMode.VERTICAL_STACK,
                        onClick = { onUpdatePanelSettings { it.copy(layoutMode = WidgetLayoutMode.VERTICAL_STACK) } },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (panelSettings.layoutMode == WidgetLayoutMode.FREEFORM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Snap to grid (${panelSettings.snapGridSizeDp} dp)", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        Switch(
                            checked = panelSettings.snapToGrid,
                            onCheckedChange = { checked -> onUpdatePanelSettings { it.copy(snapToGrid = checked) } }
                        )
                    }
                    CompactSlider("Grid step", "${panelSettings.snapGridSizeDp} dp", panelSettings.snapGridSizeDp.toFloat(), 4f..32f) {
                        onUpdatePanelSettings { s -> s.copy(snapGridSizeDp = it.roundToInt()) }
                    }
                } else if (panelSettings.layoutMode == WidgetLayoutMode.MULTI_COLUMN_GRID) {
                    CompactSlider("Columns", "${panelSettings.gridColumns}", panelSettings.gridColumns.toFloat(), 2f..4f) {
                        onUpdatePanelSettings { s -> s.copy(gridColumns = it.roundToInt().coerceIn(2, 4)) }
                    }
                }
                CompactSlider("Panel padding", "${panelSettings.panelPaddingDp} dp", panelSettings.panelPaddingDp.toFloat(), 4f..32f) {
                    onUpdatePanelSettings { s -> s.copy(panelPaddingDp = it.roundToInt()) }
                }
                CompactSlider("Default corner radius", "${panelSettings.cornerRadiusDp} dp", panelSettings.cornerRadiusDp.toFloat(), 0f..36f) {
                    onUpdatePanelSettings { s -> s.copy(cornerRadiusDp = it.roundToInt()) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Default card background", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    Switch(
                        checked = panelSettings.showCardBackground,
                        onCheckedChange = { checked -> onUpdatePanelSettings { it.copy(showCardBackground = checked) } }
                    )
                }
            }
        }

        if (items.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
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
        } else if (panelSettings.layoutMode == WidgetLayoutMode.FREEFORM) {
            // Selected widget quick toolbar in Freeform Edit mode
            val selectedItem = items.firstOrNull { it.id == selectedWidgetId }
            AnimatedVisibility(visible = isEditing && selectedItem != null) {
                if (selectedItem != null) {
                    val info = remember(selectedItem.appWidgetId) {
                        selectedItem.appWidgetId?.let { runCatching { appWidgetManager.getAppWidgetInfo(it) }.getOrNull() }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = panelSettings.panelPaddingDp.dp)
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = selectedItem.label.ifBlank { selectedItem.builtInType?.displayName ?: "Widget" },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onSendBackward(selectedItem.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.FlipToBack, contentDescription = "Send backward", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onBringForward(selectedItem.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.FlipToFront, contentDescription = "Bring forward", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                onUpdateWidgetItem(selectedItem.id) { it.copy(isLocked = !it.isLocked) }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedItem.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (selectedItem.isLocked) "Unlock" else "Lock",
                                tint = if (selectedItem.isLocked) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { stylingWidgetId = selectedItem.id }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Style", tint = palette.accent, modifier = Modifier.size(16.dp))
                        }
                        if (info?.configure != null && selectedItem.appWidgetId != null) {
                            IconButton(onClick = { onReconfigureWidget(selectedItem.appWidgetId) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Reconfigure", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        IconButton(
                            onClick = {
                                onRemoveItem(selectedItem.id)
                                selectedWidgetId = null
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = palette.danger, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Freeform Canvas with vertical scroll
            val sortedItems = remember(items) { items.sortedBy { it.zIndex } }
            val canvasHeightDp = remember(sortedItems) {
                ((sortedItems.maxOfOrNull { it.yDp + it.heightDp } ?: 520f) + 220f).coerceAtLeast(640f)
            }
            val snapStep = if (panelSettings.snapToGrid) panelSettings.snapGridSizeDp.coerceAtLeast(4).toFloat() else 1f
            fun snap(v: Float): Float = if (panelSettings.snapToGrid) (v / snapStep).roundToInt() * snapStep else v

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = panelSettings.panelPaddingDp.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(canvasHeightDp.dp)
                ) {
                    sortedItems.forEach { item ->
                        val isSelected = isEditing && selectedWidgetId == item.id
                        var dragX by remember(item.id, item.xDp) { mutableFloatStateOf(item.xDp) }
                        var dragY by remember(item.id, item.yDp) { mutableFloatStateOf(item.yDp) }
                        var dragW by remember(item.id, item.widthDp) { mutableFloatStateOf(item.widthDp.toFloat()) }
                        var dragH by remember(item.id, item.heightDp) { mutableFloatStateOf(item.heightDp.toFloat()) }

                        val cornerRadius = item.cornerRadiusDp ?: panelSettings.cornerRadiusDp
                        val showBg = item.showBackground ?: panelSettings.showCardBackground
                        val itemShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius.dp) }

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = with(density) { dragX.dp.roundToPx() },
                                        y = with(density) { dragY.dp.roundToPx() }
                                    )
                                }
                                .width(dragW.dp)
                                .height(dragH.dp)
                                .zIndex(item.zIndex + if (isSelected) 100f else 0f)
                                .then(
                                    if (item.elevationDp > 0) Modifier.shadow(item.elevationDp.dp, itemShape, clip = false)
                                    else Modifier
                                )
                                .then(
                                    if (isEditing && isSelected) Modifier.border(1.5.dp, palette.accent, itemShape)
                                    else Modifier
                                )
                                .combinedClickable(
                                    onClick = { if (isEditing) selectedWidgetId = item.id },
                                    onLongClick = {
                                        if (hapticsEnabled) DeviceSystemHelper.tickPopupOpen(view)
                                        isEditing = true
                                        selectedWidgetId = item.id
                                    }
                                )
                        ) {
                            // Actual widget body
                            when (item.kind) {
                                WidgetItemKind.BUILT_IN -> when (item.builtInType) {
                                    BuiltInWidgetType.CLOCK_DATE -> ClockDateWidgetCard(
                                        now = now,
                                        use24HourClock = use24HourClock,
                                        showBattery = showBattery,
                                        batteryState = batteryState,
                                        heightDp = dragH.roundToInt()
                                    )
                                    BuiltInWidgetType.QUICK_NOTE -> QuickNoteWidgetCard(
                                        note = quickNote,
                                        heightDp = dragH.roundToInt(),
                                        onSaveNote = onSaveNote
                                    )
                                    BuiltInWidgetType.TAP_COUNTER -> TapCounterWidgetCard(
                                        count = tapCount,
                                        hapticsEnabled = hapticsEnabled,
                                        heightDp = dragH.roundToInt(),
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
                                            heightDp = dragH.roundToInt(),
                                            cornerRadiusDp = cornerRadius,
                                            paddingDp = item.paddingDp,
                                            elevationDp = item.elevationDp,
                                            showCardBackground = showBg,
                                            onRemove = { onRemoveItem(item.id) }
                                        )
                                    }
                                }
                            }

                            // Drag-anywhere overlay while in Edit mode (and not locked)
                            if (isEditing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(item.id, item.isLocked, panelSettings.snapToGrid, panelSettings.snapGridSizeDp) {
                                            if (item.isLocked) return@pointerInput
                                            detectDragGestures(
                                                onDragStart = {
                                                    selectedWidgetId = item.id
                                                    onWidgetInteractionChanged(true)
                                                    if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                                },
                                                onDragEnd = {
                                                    onWidgetInteractionChanged(false)
                                                    val fx = snap(dragX).coerceAtLeast(0f)
                                                    val fy = snap(dragY).coerceAtLeast(0f)
                                                    dragX = fx
                                                    dragY = fy
                                                    onUpdateWidgetItem(item.id) { it.copy(xDp = fx, yDp = fy) }
                                                },
                                                onDragCancel = { onWidgetInteractionChanged(false) },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragX = (dragX + with(density) { dragAmount.x.toDp().value }).coerceAtLeast(0f)
                                                    dragY = (dragY + with(density) { dragAmount.y.toDp().value }).coerceAtLeast(0f)
                                                }
                                            )
                                        }
                                )

                                if (item.isLocked) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.surfaceElevated.copy(alpha = 0.9f))
                                            .padding(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = palette.accent, modifier = Modifier.size(13.dp))
                                    }
                                } else if (isSelected) {
                                    // Right-edge width resize handle
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(width = 16.dp, height = 42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.accent)
                                            .pointerInput(item.id, panelSettings.snapToGrid, panelSettings.snapGridSizeDp) {
                                                detectDragGestures(
                                                    onDragStart = { onWidgetInteractionChanged(true) },
                                                    onDragEnd = {
                                                        onWidgetInteractionChanged(false)
                                                        val fw = snap(dragW).roundToInt().coerceIn(96, 460)
                                                        dragW = fw.toFloat()
                                                        onUpdateWidgetItem(item.id) { it.copy(widthDp = fw) }
                                                    },
                                                    onDragCancel = { onWidgetInteractionChanged(false) },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragW = (dragW + with(density) { dragAmount.x.toDp().value }).coerceIn(96f, 460f)
                                                    }
                                                )
                                            }
                                    )

                                    // Bottom-edge height resize handle
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .size(width = 42.dp, height = 14.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.accent)
                                            .pointerInput(item.id, panelSettings.snapToGrid, panelSettings.snapGridSizeDp) {
                                                detectDragGestures(
                                                    onDragStart = { onWidgetInteractionChanged(true) },
                                                    onDragEnd = {
                                                        onWidgetInteractionChanged(false)
                                                        val fh = snap(dragH).roundToInt().coerceIn(80, 460)
                                                        dragH = fh.toFloat()
                                                        onUpdateWidgetItem(item.id) { it.copy(heightDp = fh) }
                                                    },
                                                    onDragCancel = { onWidgetInteractionChanged(false) },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragH = (dragH + with(density) { dragAmount.y.toDp().value }).coerceIn(80f, 460f)
                                                    }
                                                )
                                            }
                                    )

                                    // Bottom-right corner diagonal resize handle
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                            .border(2.dp, palette.background, CircleShape)
                                            .pointerInput(item.id, panelSettings.snapToGrid, panelSettings.snapGridSizeDp) {
                                                detectDragGestures(
                                                    onDragStart = { onWidgetInteractionChanged(true) },
                                                    onDragEnd = {
                                                        onWidgetInteractionChanged(false)
                                                        val fw = snap(dragW).roundToInt().coerceIn(96, 460)
                                                        val fh = snap(dragH).roundToInt().coerceIn(80, 460)
                                                        dragW = fw.toFloat()
                                                        dragH = fh.toFloat()
                                                        onUpdateWidgetItem(item.id) { it.copy(widthDp = fw, heightDp = fh) }
                                                    },
                                                    onDragCancel = { onWidgetInteractionChanged(false) },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragW = (dragW + with(density) { dragAmount.x.toDp().value }).coerceIn(96f, 460f)
                                                        dragH = (dragH + with(density) { dragAmount.y.toDp().value }).coerceIn(80f, 460f)
                                                    }
                                                )
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Vertical Stack or Multi-Column Grid mode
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
                    span = { _, item -> GridItemSpan(item.columnSpan.coerceIn(1, effectiveColumns)) },
                    contentType = { _, item -> item.kind.name }
                ) { index, item ->
                    val providerInfo = remember(item.appWidgetId) {
                        item.appWidgetId?.let { id -> runCatching { appWidgetManager.getAppWidgetInfo(id) }.getOrNull() }
                    }
                    val canReconfigure = providerInfo?.configure != null
                    val cornerRadius = item.cornerRadiusDp ?: panelSettings.cornerRadiusDp
                    val showBg = item.showBackground ?: panelSettings.showCardBackground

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
                        AnimatedVisibility(visible = isEditing) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.label.ifBlank { item.builtInType?.displayName ?: "Widget" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onMoveItem(item.id, -1) }, enabled = index > 0, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move earlier", tint = if (index > 0) palette.textPrimary else palette.hairline, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(onClick = { onMoveItem(item.id, +1) }, enabled = index < items.lastIndex, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move later", tint = if (index < items.lastIndex) palette.textPrimary else palette.hairline, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(onClick = { stylingWidgetId = item.id }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Palette, contentDescription = "Style", tint = palette.accent, modifier = Modifier.size(15.dp))
                                    }
                                    if (canReconfigure && item.appWidgetId != null) {
                                        IconButton(onClick = { onReconfigureWidget(item.appWidgetId) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.Tune, contentDescription = "Reconfigure", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    IconButton(onClick = { onRemoveItem(item.id) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = palette.danger, modifier = Modifier.size(15.dp))
                                    }
                                }
                                if (effectiveColumns > 1) {
                                    CompactSlider("Width (span)", "${item.columnSpan.coerceIn(1, effectiveColumns)} / $effectiveColumns", item.columnSpan.coerceIn(1, effectiveColumns).toFloat(), 1f..effectiveColumns.toFloat()) {
                                        onResizeSpan(item.id, it.roundToInt())
                                    }
                                }
                                CompactSlider("Height", "${item.heightDp} dp", item.heightDp.toFloat(), 80f..440f) {
                                    onResizeHeight(item.id, it.roundToInt())
                                }
                            }
                        }

                        when (item.kind) {
                            WidgetItemKind.BUILT_IN -> when (item.builtInType) {
                                BuiltInWidgetType.CLOCK_DATE -> ClockDateWidgetCard(now, use24HourClock, showBattery, batteryState, item.heightDp)
                                BuiltInWidgetType.QUICK_NOTE -> QuickNoteWidgetCard(quickNote, item.heightDp, onSaveNote)
                                BuiltInWidgetType.TAP_COUNTER -> TapCounterWidgetCard(tapCount, hapticsEnabled, item.heightDp, onIncrementCounter, onDecrementCounter, onResetCounter)
                                null -> Unit
                            }
                            WidgetItemKind.APP_WIDGET -> item.appWidgetId?.let { id ->
                                AppWidgetHostContainer(
                                    activity = activity,
                                    appWidgetId = id,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager,
                                    label = item.label,
                                    heightDp = item.heightDp,
                                    cornerRadiusDp = cornerRadius,
                                    paddingDp = item.paddingDp,
                                    elevationDp = item.elevationDp,
                                    showCardBackground = showBg,
                                    onRemove = { onRemoveItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Per-widget Style Dialog (background, corner radius, padding, shadow, lock)
    val styleTarget = items.firstOrNull { it.id == stylingWidgetId }
    if (styleTarget != null) {
        val currentCorner = styleTarget.cornerRadiusDp ?: panelSettings.cornerRadiusDp
        val currentShowBg = styleTarget.showBackground ?: panelSettings.showCardBackground

        AlertDialog(
            onDismissRequest = { stylingWidgetId = null },
            title = { Text("Style: ${styleTarget.label.ifBlank { "Widget" }}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Card background", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = currentShowBg,
                            onCheckedChange = { checked ->
                                onUpdateWidgetItem(styleTarget.id) { it.copy(showBackground = checked) }
                            }
                        )
                    }
                    CompactSlider("Corner radius", "$currentCorner dp", currentCorner.toFloat(), 0f..36f) { v ->
                        onUpdateWidgetItem(styleTarget.id) { it.copy(cornerRadiusDp = v.roundToInt()) }
                    }
                    CompactSlider("Inner padding", "${styleTarget.paddingDp} dp", styleTarget.paddingDp.toFloat(), 0f..20f) { v ->
                        onUpdateWidgetItem(styleTarget.id) { it.copy(paddingDp = v.roundToInt()) }
                    }
                    CompactSlider("Shadow elevation", "${styleTarget.elevationDp} dp", styleTarget.elevationDp.toFloat(), 0f..18f) { v ->
                        onUpdateWidgetItem(styleTarget.id) { it.copy(elevationDp = v.roundToInt()) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lock position & size", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = styleTarget.isLocked,
                            onCheckedChange = { checked ->
                                onUpdateWidgetItem(styleTarget.id) { it.copy(isLocked = checked) }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { stylingWidgetId = null }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun LayoutModeChip(
    icon: ImageVector,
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
        Icon(icon, contentDescription = null, tint = if (selected) palette.accent else palette.textMuted, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) palette.accent else palette.textPrimary)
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
