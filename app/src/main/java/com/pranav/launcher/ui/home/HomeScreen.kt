package com.pranav.launcher.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pranav.launcher.LauncherUiState
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.NotificationPreview
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.components.AlphabetWaveScroller
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import com.pranav.launcher.ui.widgets.MediaMiniWidget
import com.pranav.launcher.ui.widgets.WidgetStack
import kotlinx.coroutines.launch
import java.time.LocalDateTime

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    now: LocalDateTime,
    batteryState: BatteryState,
    appRepository: AppRepository,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenPopupFolder: (AppEntry) -> Unit,
    onOpenNotification: (NotificationPreview, AppEntry) -> Unit,
    onDismissNotification: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWidgetManager: () -> Unit,
    onAddSystemWidget: () -> Unit,
    onSaveNote: (String) -> Unit,
    onIncrementCounter: () -> Unit,
    onDecrementCounter: () -> Unit,
    onResetCounter: () -> Unit,
    onReorderFavorites: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val settings = uiState.settings

    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var isDraggingWave by remember { mutableStateOf(false) }
    var isReorderingFavorites by remember { mutableStateOf(false) }
    var draggedFavIndex by remember { mutableIntStateOf(-1) }
    var draggedFavOffsetY by remember { mutableFloatStateOf(0f) }

    val letterToIndex = remember(uiState.favoriteApps.size, uiState.groupedByLetter, isReorderingFavorites) {
        val map = mutableMapOf<Char, Int>()
        val favCount = if (uiState.favoriteApps.isEmpty()) 1 else uiState.favoriteApps.size
        var cursor = 2 + favCount + 1
        map['★'] = 0
        for ((letter, apps) in uiState.groupedByLetter) {
            map[letter] = cursor
            cursor += 1 + apps.size
        }
        map
    }

    val indexToLetter = remember(letterToIndex) {
        letterToIndex.entries.sortedBy { it.value }
    }

    // Track visible letter cleanly without forcing full list recompositions during scroll.
    val currentVisibleLetter by remember(indexToLetter) {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex
            indexToLetter.lastOrNull { it.value <= firstIdx }?.key ?: '★'
        }
    }

    val leftPad = if (settings.leftHandedMode) 50.dp else 22.dp
    val rightPad = if (settings.leftHandedMode) 22.dp else 50.dp

    val density = LocalDensity.current
    val shadeThresholdPx = with(density) { 80.dp.toPx() }
    val searchThresholdPx = with(density) { 80.dp.toPx() }
    val rowSwapStepPx = with(density) { 52.dp.toPx() }

    val overscrollGestures = remember(
        settings.swipeDownForShade,
        settings.swipeUpForSearch,
        shadeThresholdPx,
        searchThresholdPx
    ) {
        object : NestedScrollConnection {
            var downAccum = 0f
            var upAccum = 0f
            var triggered = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y < 0f) downAccum = 0f
                    if (available.y > 0f) upAccum = 0f
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput || triggered) return Offset.Zero
                if (available.y > 0f && settings.swipeDownForShade &&
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                ) {
                    downAccum += available.y
                    if (downAccum >= shadeThresholdPx) {
                        triggered = true
                        downAccum = 0f
                        DeviceSystemHelper.expandNotificationShade(context)
                    }
                } else if (available.y < 0f && settings.swipeUpForSearch && !listState.canScrollForward) {
                    upAccum += -available.y
                    if (upAccum >= searchThresholdPx) {
                        triggered = true
                        upAccum = 0f
                        onOpenSearch()
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                downAccum = 0f
                upAccum = 0f
                triggered = false
                return Velocity.Zero
            }
        }
    }

    val rootBackground = if (settings.showWallpaperBehindHome) palette.scrimBackground else palette.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(rootBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .nestedScroll(overscrollGestures)
            .pointerInput(settings.doubleTapToLock, settings.useDeviceAdminLockFallback) {
                if (settings.doubleTapToLock) {
                    detectTapGestures(
                        onDoubleTap = {
                            DeviceSystemHelper.lockScreenOrNotify(
                                context,
                                allowDeviceAdminFallback = settings.useDeviceAdminLockFallback
                            )
                        }
                    )
                }
            }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = leftPad,
                end = rightPad,
                top = 12.dp,
                bottom = 84.dp
            )
        ) {
            // Item 0: Header + Active Media Mini-Widget + Unlimited Widget Stack
            item(key = "home_header_widgets", contentType = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HomeHeader(
                        now = now,
                        use24HourClock = settings.use24HourClock,
                        showBattery = settings.showBattery,
                        batteryState = batteryState,
                        headerEvent = uiState.headerEvent,
                        onOpenSearch = onOpenSearch,
                        onOpenSettings = onOpenSettings
                    )

                    if (settings.showMediaWidget) {
                        MediaMiniWidget(
                            media = uiState.mediaPlayback,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(settings.topWidgetPaddingDp.dp))

                    WidgetStack(
                        items = settings.widgetItems,
                        now = now,
                        use24HourClock = settings.use24HourClock,
                        showBattery = settings.showBattery,
                        batteryState = batteryState,
                        quickNote = settings.quickNote,
                        tapCount = settings.tapCount,
                        hapticsEnabled = settings.hapticsEnabled,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        onSaveNote = onSaveNote,
                        onIncrementCounter = onIncrementCounter,
                        onDecrementCounter = onDecrementCounter,
                        onResetCounter = onResetCounter,
                        onOpenWidgetManager = onOpenWidgetManager,
                        onAddSystemWidget = onAddSystemWidget
                    )

                    Spacer(modifier = Modifier.height(18.dp))
                }
            }

            // Item 1: Favorites section title + reorder toggle
            item(key = "favorites_header", contentType = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isReorderingFavorites) "REORDER FAVORITES" else "FAVORITES",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isReorderingFavorites) palette.accent else palette.textMuted
                    )
                    if (uiState.favoriteApps.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (settings.hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                    isReorderingFavorites = !isReorderingFavorites
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Reorder favorites",
                                tint = if (isReorderingFavorites) palette.accent else palette.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isReorderingFavorites) "Done" else "Reorder",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isReorderingFavorites) palette.accent else palette.textMuted
                            )
                        }
                    }
                }
            }

            if (uiState.favoriteApps.isEmpty()) {
                item(key = "favorites_empty", contentType = "hint") {
                    Text(
                        text = "Long-press any app below to pin it to Favorites.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.favoriteApps,
                    key = { _, app -> "fav_${app.key}" },
                    contentType = { _, _ -> "favorite_row" }
                ) { index, app ->
                    val folderMembersCount = settings.popupFolders[app.key]?.size ?: 0
                    val notif = uiState.notifications[app.packageName]
                    val isDraggingThis = draggedFavIndex == index
                    FavoriteAppRow(
                        entry = app,
                        appRepository = appRepository,
                        iconStyle = settings.iconStyle,
                        iconPackPackage = settings.selectedIconPackPackage,
                        fontScale = settings.fontScale,
                        spacingDp = settings.listSpacingDp,
                        notification = notif,
                        folderCount = folderMembersCount,
                        hapticsEnabled = settings.hapticsEnabled,
                        isReordering = isReorderingFavorites,
                        isDragging = isDraggingThis,
                        dragOffsetY = if (isDraggingThis) draggedFavOffsetY else 0f,
                        canMoveUp = index > 0,
                        canMoveDown = index < uiState.favoriteApps.lastIndex,
                        onLaunch = { onLaunchApp(app) },
                        onOpenFolder = { onOpenPopupFolder(app) },
                        onOpenNotification = { preview -> onOpenNotification(preview, app) },
                        onDismissNotification = onDismissNotification,
                        onMoveUp = {
                            if (index > 0) {
                                val updated = uiState.favoriteApps.map { it.key }.toMutableList()
                                val item = updated.removeAt(index)
                                updated.add(index - 1, item)
                                onReorderFavorites(updated)
                                if (settings.hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                            }
                        },
                        onMoveDown = {
                            if (index < uiState.favoriteApps.lastIndex) {
                                val updated = uiState.favoriteApps.map { it.key }.toMutableList()
                                val item = updated.removeAt(index)
                                updated.add(index + 1, item)
                                onReorderFavorites(updated)
                                if (settings.hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                            }
                        },
                        onDragStart = {
                            draggedFavIndex = index
                            draggedFavOffsetY = 0f
                            if (settings.hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                        },
                        onDragDelta = { deltaY ->
                            if (draggedFavIndex == -1) return@FavoriteAppRow
                            draggedFavOffsetY += deltaY
                            if (draggedFavOffsetY > rowSwapStepPx && draggedFavIndex < uiState.favoriteApps.lastIndex) {
                                val from = draggedFavIndex
                                val to = from + 1
                                val updated = uiState.favoriteApps.map { it.key }.toMutableList()
                                val moved = updated.removeAt(from)
                                updated.add(to, moved)
                                onReorderFavorites(updated)
                                draggedFavIndex = to
                                draggedFavOffsetY -= rowSwapStepPx
                                if (settings.hapticsEnabled) DeviceSystemHelper.tickScrubber(view)
                            } else if (draggedFavOffsetY < -rowSwapStepPx && draggedFavIndex > 0) {
                                val from = draggedFavIndex
                                val to = from - 1
                                val updated = uiState.favoriteApps.map { it.key }.toMutableList()
                                val moved = updated.removeAt(from)
                                updated.add(to, moved)
                                onReorderFavorites(updated)
                                draggedFavIndex = to
                                draggedFavOffsetY += rowSwapStepPx
                                if (settings.hapticsEnabled) DeviceSystemHelper.tickScrubber(view)
                            }
                        },
                        onDragEnd = {
                            draggedFavIndex = -1
                            draggedFavOffsetY = 0f
                        }
                    )
                }
            }

            item(key = "az_divider", contentType = "divider") {
                Spacer(modifier = Modifier.height(26.dp))
                Text(
                    text = "ALL APPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            uiState.groupedByLetter.forEach { (letter, apps) ->
                item(key = "letter_$letter", contentType = "letter_header") {
                    Text(
                        text = letter.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = palette.accent,
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
                    )
                }

                items(
                    items = apps,
                    key = { app -> "all_${app.key}" },
                    contentType = { "app_row" }
                ) { app ->
                    val notif = uiState.notifications[app.packageName]
                    val folderCount = settings.popupFolders[app.key]?.size ?: 0
                    AppRow(
                        entry = app,
                        appRepository = appRepository,
                        iconStyle = settings.iconStyle,
                        iconPackPackage = settings.selectedIconPackPackage,
                        fontScale = settings.fontScale,
                        spacingDp = settings.listSpacingDp,
                        notification = notif,
                        folderCount = folderCount,
                        hapticsEnabled = settings.hapticsEnabled,
                        onLaunch = { onLaunchApp(app) },
                        onOpenFolder = { onOpenPopupFolder(app) },
                        onOpenNotification = { preview -> onOpenNotification(preview, app) },
                        onDismissNotification = onDismissNotification
                    )
                }
            }
        }

        // Subtle floating pull-up search pill at bottom center
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .clip(CircleShape)
                .background(palette.surface.copy(alpha = 0.92f))
                .clickable { onOpenSearch() }
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
        }

        // Fluid A–Z Wave Scroller
        AlphabetWaveScroller(
            letters = uiState.availableLetters,
            activeLetter = activeLetter,
            currentVisibleLetter = currentVisibleLetter,
            isLeftHanded = settings.leftHandedMode,
            hapticsEnabled = settings.hapticsEnabled,
            onLetterSelected = { letter ->
                activeLetter = letter
                val targetIndex = letterToIndex[letter]
                if (targetIndex != null) {
                    scope.launch {
                        listState.scrollToItem(targetIndex)
                    }
                }
            },
            onDragStateChanged = { dragging ->
                isDraggingWave = dragging
                if (!dragging) activeLetter = null
            },
            modifier = Modifier
                .align(if (settings.leftHandedMode) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxHeight(0.68f)
                .padding(
                    start = if (settings.leftHandedMode) 4.dp else 0.dp,
                    end = if (settings.leftHandedMode) 0.dp else 4.dp
                )
                .zIndex(5f)
        )
    }
}

@Composable
private fun InlineNotificationLine(
    notification: NotificationPreview,
    hapticsEnabled: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 80.dp.toPx() }
    var offsetX by remember(notification.notificationKey) { mutableFloatStateOf(0f) }
    val animatedX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "notifSwipeX"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = animatedX
                alpha = (1f - kotlin.math.abs(animatedX) / (dismissThresholdPx * 1.6f)).coerceIn(0.2f, 1f)
            }
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(notification.notificationKey, notification.isClearable) {
                if (notification.isClearable) {
                    var dismissed = false
                    detectHorizontalDragGestures(
                        onDragCancel = { offsetX = 0f },
                        onDragEnd = {
                            if (!dismissed) offsetX = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (dragAmount < 0f || offsetX < 0f) {
                                offsetX = (offsetX + dragAmount).coerceAtMost(0f)
                                if (!dismissed && offsetX <= -dismissThresholdPx) {
                                    dismissed = true
                                    if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                    onDismiss()
                                }
                            }
                        }
                    )
                }
            }
            .clickable(onClick = onOpen)
            .padding(top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = notification.singleLine,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (notification.count > 1) {
            Text(
                text = "${notification.count}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.accent
            )
        }
        if (notification.isClearable) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss notification",
                tint = palette.textMuted.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(13.dp)
                    .clickable {
                        if (hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                        onDismiss()
                    }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteAppRow(
    entry: AppEntry,
    appRepository: AppRepository,
    iconStyle: IconStyle,
    iconPackPackage: String?,
    fontScale: Float,
    spacingDp: Int,
    notification: NotificationPreview?,
    folderCount: Int,
    hapticsEnabled: Boolean,
    isReordering: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onLaunch: () -> Unit,
    onOpenFolder: () -> Unit,
    onOpenNotification: (NotificationPreview) -> Unit,
    onDismissNotification: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current
    val density = LocalDensity.current
    val swipeTriggerPx = with(density) { 52.dp.toPx() }
    val maxSwipePx = with(density) { 74.dp.toPx() }

    var swipeOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = swipeOffsetX,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "swipeFolderX"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = if (isDragging) dragOffsetY else 0f
                val lift = if (isDragging) 1.03f else 1f
                scaleX = lift
                scaleY = lift
                alpha = if (isDragging) 0.94f else 1f
            }
            .padding(vertical = (spacingDp * 0.5f).dp)
    ) {
        if (animatedOffsetX > 8f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = palette.accent.copy(alpha = (animatedOffsetX / swipeTriggerPx).coerceIn(0f, 1f)),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = animatedOffsetX }
                .clip(RoundedCornerShape(14.dp))
                .background(if (isDragging) palette.surfaceElevated else Color.Transparent)
                .pointerInput(isReordering, entry.key) {
                    if (!isReordering) {
                        var triggered = false
                        detectHorizontalDragGestures(
                            onDragStart = { triggered = false },
                            onDragCancel = { swipeOffsetX = 0f },
                            onDragEnd = { swipeOffsetX = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                val next = (swipeOffsetX + dragAmount).coerceIn(0f, maxSwipePx)
                                swipeOffsetX = next
                                if (!triggered && next >= swipeTriggerPx) {
                                    triggered = true
                                    if (hapticsEnabled) DeviceSystemHelper.tickScrubber(view)
                                    swipeOffsetX = 0f
                                    onOpenFolder()
                                }
                            }
                        )
                    }
                }
                .combinedClickable(
                    onClick = { if (!isReordering) onLaunch() },
                    onLongClick = {
                        if (hapticsEnabled) DeviceSystemHelper.tickPopupOpen(view)
                        onOpenFolder()
                    }
                )
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isReordering) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = "Drag to reorder",
                    tint = if (isDragging) palette.accent else palette.textMuted,
                    modifier = Modifier
                        .size(28.dp)
                        .pointerInput(entry.key) {
                            detectVerticalDragGestures(
                                onDragStart = { onDragStart() },
                                onDragEnd = { onDragEnd() },
                                onDragCancel = { onDragEnd() },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    onDragDelta(dragAmount)
                                }
                            )
                        }
                        .padding(end = 6.dp)
                )
            }

            AppIconView(
                entry = entry,
                appRepository = appRepository,
                iconStyle = iconStyle,
                iconPackPackage = iconPackPackage,
                size = 38.dp,
                hasNotification = notification != null
            )

            if (iconStyle != IconStyle.TEXT_ONLY || notification != null) {
                Spacer(modifier = Modifier.width(if (iconStyle == IconStyle.TEXT_ONLY) 8.dp else 14.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (19f * fontScale).sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (folderCount > 0) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = "Pop-up folder ($folderCount apps)",
                            tint = palette.textMuted.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                if (notification != null) {
                    InlineNotificationLine(
                        notification = notification,
                        hapticsEnabled = hapticsEnabled,
                        onOpen = { onOpenNotification(notification) },
                        onDismiss = { onDismissNotification(notification.notificationKey) }
                    )
                }
            }

            if (isReordering) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = canMoveUp) { onMoveUp() }
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Move up",
                            tint = if (canMoveUp) palette.textPrimary else palette.hairline,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = canMoveDown) { onMoveDown() }
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Move down",
                            tint = if (canMoveDown) palette.textPrimary else palette.hairline,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    entry: AppEntry,
    appRepository: AppRepository,
    iconStyle: IconStyle,
    iconPackPackage: String?,
    fontScale: Float,
    spacingDp: Int,
    notification: NotificationPreview?,
    folderCount: Int,
    hapticsEnabled: Boolean,
    onLaunch: () -> Unit,
    onOpenFolder: () -> Unit,
    onOpenNotification: (NotificationPreview) -> Unit,
    onDismissNotification: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = (spacingDp * 0.4f).dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onLaunch,
                onLongClick = {
                    if (hapticsEnabled) DeviceSystemHelper.tickPopupOpen(view)
                    onOpenFolder()
                }
            )
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconView(
            entry = entry,
            appRepository = appRepository,
            iconStyle = iconStyle,
            iconPackPackage = iconPackPackage,
            size = 34.dp,
            hasNotification = notification != null
        )

        if (iconStyle != IconStyle.TEXT_ONLY || notification != null) {
            Spacer(modifier = Modifier.width(if (iconStyle == IconStyle.TEXT_ONLY) 8.dp else 12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (17f * fontScale).sp
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (folderCount > 0) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = "Pop-up folder",
                        tint = palette.textMuted.copy(alpha = 0.65f),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            if (notification != null) {
                InlineNotificationLine(
                    notification = notification,
                    hapticsEnabled = hapticsEnabled,
                    onOpen = { onOpenNotification(notification) },
                    onDismiss = { onDismissNotification(notification.notificationKey) }
                )
            }
        }
    }
}
