package com.pranav.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalDateTime

@Composable
fun WidgetStack(
    items: List<WidgetStackItem>,
    now: LocalDateTime,
    use24HourClock: Boolean,
    showBattery: Boolean,
    batteryState: BatteryState,
    quickNote: String,
    tapCount: Int,
    hapticsEnabled: Boolean,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onSaveNote: (String) -> Unit,
    onIncrementCounter: () -> Unit,
    onDecrementCounter: () -> Unit,
    onResetCounter: () -> Unit,
    onOpenWidgetManager: () -> Unit,
    onAddSystemWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current

    if (items.isEmpty()) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onOpenWidgetManager() }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add widget",
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Add a minimalist or Android widget",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { items.size })

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            key = { index -> items.getOrNull(index)?.id ?: index },
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val item = items[page]
            when (item.kind) {
                WidgetItemKind.BUILT_IN -> {
                    when (item.builtInType) {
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
                }
                WidgetItemKind.APP_WIDGET -> {
                    val widgetId = item.appWidgetId
                    if (widgetId != null) {
                        AppWidgetHostContainer(
                            appWidgetId = widgetId,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager,
                            heightDp = item.heightDp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Subtle pager indicator + manage/add widget icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Keep pager dots compact even with unlimited widgets
                if (items.size <= 12) {
                    repeat(items.size) { idx ->
                        val selected = pagerState.currentPage == idx
                        val width by animateDpAsState(if (selected) 18.dp else 6.dp, label = "dotW")
                        val color by animateColorAsState(
                            if (selected) palette.accent else palette.hairline,
                            label = "dotColor"
                        )
                        Box(
                            modifier = Modifier
                                .height(5.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                } else {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${items.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onAddSystemWidget() }
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Android widget",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenWidgetManager() }
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Manage widget stack",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
