package com.pranav.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pranav.launcher.LauncherUiState
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.IconShapeStyle
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.MAX_FAVORITES
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.components.AlphabetWaveScroller
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * Ultra-minimalist resting Home Screen:
 * - Shows ONLY the customized Header + up to 8 Favorites + right-edge A–Z wave scroller.
 * - All Apps appear ONLY inside a smooth alphabetical overlay while scrolling the A–Z wave bar
 *   (with a short 1.8s grace period + optional pin so tapping any revealed app is effortless).
 * - Swipe UP anywhere opens instant Search (with auto-launch on single match).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    now: LocalDateTime,
    batteryState: BatteryState,
    cacheVersion: Int,
    appRepository: AppRepository,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenPopupFolder: (AppEntry) -> Unit,
    onOpenWidgetsPanel: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onReorderFavorites: (List<String>) -> Unit,
    onWaveDragStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var isDraggingWave by remember { mutableStateOf(false) }
    var showAlphabetOverlay by remember { mutableStateOf(false) }
    var pinAlphabetOverlay by remember { mutableStateOf(false) }
    var isReorderingFavorites by remember { mutableStateOf(false) }
    var draggedFavIndex by remember { mutableIntStateOf(-1) }
    var draggedFavOffsetY by remember { mutableFloatStateOf(0f) }

    val overlayListState = rememberLazyListState()

    val letterToOverlayIndex = remember(uiState.groupedByLetter) {
        val map = mutableMapOf<Char, Int>()
        var cursor = 0
        for ((letter, apps) in uiState.groupedByLetter) {
            map[letter] = cursor
            cursor += 1 + apps.size
        }
        map
    }

    // Gentle grace timer after lifting finger from A–Z wave bar so user can effortlessly tap an app.
    LaunchedEffect(isDraggingWave, showAlphabetOverlay, pinAlphabetOverlay, overlayListState.isScrollInProgress) {
        if (showAlphabetOverlay && !isDraggingWave && !pinAlphabetOverlay && !overlayListState.isScrollInProgress) {
            delay(1800L)
            showAlphabetOverlay = false
            activeLetter = null
        }
    }

    val leftPad = if (settings.leftHandedMode) 50.dp else 22.dp
    val rightPad = if (settings.leftHandedMode) 22.dp else 50.dp
    val swipeUpThresholdPx = with(density) { 56.dp.toPx() }
    val rowSwapStepPx = with(density) { 52.dp.toPx() }

    val useTransparentRoot = settings.useCustomWallpaper || settings.showWallpaperBehindHome

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (useTransparentRoot) Color.Transparent else palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(settings.swipeUpForSearch, showAlphabetOverlay, isReorderingFavorites) {
                if (!settings.swipeUpForSearch || showAlphabetOverlay || isReorderingFavorites) return@pointerInput
                var totalY = 0f
                var fired = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalY = 0f
                        fired = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        totalY += dragAmount
                        if (!fired && totalY < -swipeUpThresholdPx) {
                            fired = true
                            if (settings.hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                            onOpenSearch()
                        }
                    }
                )
            }
    ) {
        // Resting ultra-clean Home Screen: Header + up to 8 Favorites ONLY
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = leftPad, end = rightPad, top = 8.dp, bottom = 74.dp)
        ) {
            HomeHeader(
                now = now,
                header = settings.header,
                batteryState = batteryState,
                nextAlarm = uiState.nextAlarm,
                screenTime = uiState.screenTime,
                onOpenWidgetsPanel = onOpenWidgetsPanel,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings
            )

            Spacer(modifier = Modifier.height(settings.topWidgetPaddingDp.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isReorderingFavorites) {
                        "REORDER FAVORITES (${uiState.favoriteApps.size}/$MAX_FAVORITES)"
                    } else {
                        "FAVORITES"
                    },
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

            if (uiState.favoriteApps.isEmpty()) {
                Text(
                    text = "Drag the A–Z edge bar and long-press any app to pin up to $MAX_FAVORITES favorites.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(
                        items = uiState.favoriteApps,
                        key = { _, app -> "fav_${app.key}" },
                        contentType = { _, _ -> "favorite_row" }
                    ) { index, app ->
                        val folderMembersCount = settings.popupFolders[app.key]?.size ?: 0
                        val isDraggingThis = draggedFavIndex == index
                        FavoriteAppRow(
                            entry = app,
                            appRepository = appRepository,
                            showIcon = settings.showFavoriteIcons,
                            iconStyle = settings.iconStyle,
                            iconShape = settings.iconShape,
                            iconSizeDp = settings.iconSizeDp,
                            iconPackPackage = settings.selectedIconPackPackage,
                            customPackDrawable = settings.customIconPackDrawables[app.key],
                            cacheVersion = cacheVersion,
                            fontScale = settings.fontScale,
                            spacingDp = settings.listSpacingDp,
                            folderCount = folderMembersCount,
                            hapticsEnabled = settings.hapticsEnabled,
                            isReordering = isReorderingFavorites,
                            isDragging = isDraggingThis,
                            dragOffsetY = if (isDraggingThis) draggedFavOffsetY else 0f,
                            canMoveUp = index > 0,
                            canMoveDown = index < uiState.favoriteApps.lastIndex,
                            onLaunch = { onLaunchApp(app) },
                            onOpenFolder = { onOpenPopupFolder(app) },
                            onMoveUp = {
                                if (index > 0) {
                                    val updated = uiState.favoriteApps.map { it.key }.toMutableList()
                                    val moved = updated.removeAt(index)
                                    updated.add(index - 1, moved)
                                    onReorderFavorites(updated)
                                    if (settings.hapticsEnabled) DeviceSystemHelper.tickConfirm(view)
                                }
                            },
                            onMoveDown = {
                                if (index < uiState.favoriteApps.lastIndex) {
                                    val updated = uiState.favoriteApps.map { it.key }.toMutableList()
                                    val moved = updated.removeAt(index)
                                    updated.add(index + 1, moved)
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
            }
        }

        // Scroll-only Alphabetical All-Apps Overlay (hidden at rest, revealed on A–Z wave drag!)
        AnimatedVisibility(
            visible = showAlphabetOverlay,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                scaleIn(initialScale = 0.96f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) +
                scaleOut(targetScale = 0.96f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = 0.94f))
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            pinAlphabetOverlay = false
                            showAlphabetOverlay = false
                            activeLetter = null
                        })
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = leftPad, end = rightPad, top = 16.dp, bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (activeLetter != null) "APPS · $activeLetter" else "ALL APPS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (pinAlphabetOverlay) palette.accent.copy(alpha = 0.2f) else palette.surface)
                                    .clickable { pinAlphabetOverlay = !pinAlphabetOverlay }
                                    .padding(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = if (pinAlphabetOverlay) "Unpin list" else "Keep list open",
                                    tint = if (pinAlphabetOverlay) palette.accent else palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.surface)
                                    .clickable {
                                        pinAlphabetOverlay = false
                                        showAlphabetOverlay = false
                                        activeLetter = null
                                    }
                                    .padding(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close app list",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        state = overlayListState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 48.dp)
                    ) {
                        uiState.groupedByLetter.forEach { (letter, apps) ->
                            item(key = "ov_letter_$letter", contentType = "letter_header") {
                                Text(
                                    text = letter.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    ),
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                )
                            }

                            items(
                                items = apps,
                                key = { app -> "ov_${app.key}" },
                                contentType = { "app_row" }
                            ) { app ->
                                OverlayAppRow(
                                    entry = app,
                                    appRepository = appRepository,
                                    iconStyle = settings.iconStyle,
                                    iconShape = settings.iconShape,
                                    iconSizeDp = settings.iconSizeDp.coerceAtMost(40),
                                    iconPackPackage = settings.selectedIconPackPackage,
                                    customPackDrawable = settings.customIconPackDrawables[app.key],
                                    cacheVersion = cacheVersion,
                                    fontScale = settings.fontScale,
                                    spacingDp = settings.listSpacingDp,
                                    folderCount = settings.popupFolders[app.key]?.size ?: 0,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    onLaunch = {
                                        pinAlphabetOverlay = false
                                        showAlphabetOverlay = false
                                        activeLetter = null
                                        onLaunchApp(app)
                                    },
                                    onOpenFolder = {
                                        pinAlphabetOverlay = false
                                        showAlphabetOverlay = false
                                        activeLetter = null
                                        onOpenPopupFolder(app)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subtle floating Search pill at bottom center
        if (!showAlphabetOverlay) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .clip(CircleShape)
                    .background(palette.surface.copy(alpha = 0.88f))
                    .border(1.dp, palette.hairline, CircleShape)
                    .clickable { onOpenSearch() }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
                    .zIndex(2f)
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
        }

        // Iconic Right/Left-edge A–Z Wave Scroller (reveals alphabetical All Apps overlay on touch/drag!)
        AlphabetWaveScroller(
            letters = uiState.availableLetters,
            activeLetter = activeLetter,
            currentVisibleLetter = activeLetter,
            isLeftHanded = settings.leftHandedMode,
            hapticsEnabled = settings.hapticsEnabled,
            onLetterSelected = { letter ->
                activeLetter = letter
                showAlphabetOverlay = true
                val targetIndex = letterToOverlayIndex[letter]
                if (targetIndex != null) {
                    scope.launch {
                        overlayListState.scrollToItem(targetIndex)
                    }
                }
            },
            onDragStateChanged = { dragging ->
                isDraggingWave = dragging
                onWaveDragStateChanged(dragging)
                if (dragging) {
                    showAlphabetOverlay = true
                }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteAppRow(
    entry: AppEntry,
    appRepository: AppRepository,
    showIcon: Boolean,
    iconStyle: IconStyle,
    iconShape: IconShapeStyle,
    iconSizeDp: Int,
    iconPackPackage: String?,
    customPackDrawable: String?,
    cacheVersion: Int,
    fontScale: Float,
    spacingDp: Int,
    folderCount: Int,
    hapticsEnabled: Boolean,
    isReordering: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onLaunch: () -> Unit,
    onOpenFolder: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isDragging) palette.surfaceElevated else Color.Transparent)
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

            if (showIcon && iconStyle != IconStyle.TEXT_ONLY) {
                AppIconView(
                    entry = entry,
                    appRepository = appRepository,
                    iconStyle = iconStyle,
                    iconShape = iconShape,
                    iconPackPackage = iconPackPackage,
                    customPackDrawable = customPackDrawable,
                    cacheVersion = cacheVersion,
                    size = iconSizeDp.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
            }

            Row(
                modifier = Modifier.weight(1f),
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
private fun OverlayAppRow(
    entry: AppEntry,
    appRepository: AppRepository,
    iconStyle: IconStyle,
    iconShape: IconShapeStyle,
    iconSizeDp: Int,
    iconPackPackage: String?,
    customPackDrawable: String?,
    cacheVersion: Int,
    fontScale: Float,
    spacingDp: Int,
    folderCount: Int,
    hapticsEnabled: Boolean,
    onLaunch: () -> Unit,
    onOpenFolder: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val view = LocalView.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = (spacingDp * 0.35f).dp)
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
        if (iconStyle != IconStyle.TEXT_ONLY) {
            AppIconView(
                entry = entry,
                appRepository = appRepository,
                iconStyle = iconStyle,
                iconShape = iconShape,
                iconPackPackage = iconPackPackage,
                customPackDrawable = customPackDrawable,
                cacheVersion = cacheVersion,
                size = iconSizeDp.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = (17f * fontScale).sp),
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
    }
}
