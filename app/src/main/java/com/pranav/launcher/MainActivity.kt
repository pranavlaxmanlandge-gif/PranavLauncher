package com.pranav.launcher

import android.app.Activity
import android.app.WallpaperManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.SwipeLeftActionType
import com.pranav.launcher.data.WallpaperContrastState
import com.pranav.launcher.data.WidgetPickerEntry
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.service.PackageChangeReceiver
import com.pranav.launcher.ui.components.PopupFolderSheet
import com.pranav.launcher.ui.home.HomeScreen
import com.pranav.launcher.ui.home.SearchOverlay
import com.pranav.launcher.ui.settings.CustomizeAppsScreen
import com.pranav.launcher.ui.settings.HomeHeaderSettingsScreen
import com.pranav.launcher.ui.settings.SettingsScreen
import com.pranav.launcher.ui.settings.WallpaperSettingsScreen
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import com.pranav.launcher.ui.theme.PranavLauncherTheme
import com.pranav.launcher.ui.theme.paletteFor
import com.pranav.launcher.ui.widgets.WidgetPickerSheet
import com.pranav.launcher.ui.widgets.WidgetsPanel
import com.pranav.launcher.ui.widgets.buildAppWidgetOptionsBundle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

private enum class LauncherRoute {
    MAIN,
    SEARCH,
    SETTINGS,
    SETTINGS_HEADER,
    SETTINGS_WALLPAPER,
    SETTINGS_CUSTOMIZE_APPS
}

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetInfo: AppWidgetProviderInfo? = null
    private var pendingWidgetLabel: String = ""
    private var pendingWidgetHeightDp: Int = 148
    private var pendingWidgetWidthDp: Int = 320
    private var pendingWidgetSpan: Int = 2

    private val currentTimeState = mutableStateOf(LocalDateTime.now())
    private val batteryState = mutableStateOf(BatteryState())
    private val wallpaperContrastState = mutableStateOf(WallpaperContrastState())

    private lateinit var packageChangeReceiver: PackageChangeReceiver
    private lateinit var systemTickReceiver: BroadcastReceiver
    private var wallpaperColorsListener: WallpaperManager.OnColorsChangedListener? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            pendingWidgetId
        ) ?: pendingWidgetId
        val info = pendingWidgetInfo ?: runCatching { appWidgetManager.getAppWidgetInfo(widgetId) }.getOrNull()

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && info != null) {
            proceedAfterWidgetBound(widgetId, info)
        } else {
            cleanupPendingWidget(widgetId)
        }
    }

    private val configureWidgetFallbackLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            pendingWidgetId
        ) ?: pendingWidgetId

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            finalizePendingWidget(widgetId)
        } else {
            cleanupPendingWidget(widgetId)
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(this, uri)
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(this, uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        appWidgetHost = AppWidgetHost(applicationContext, APPWIDGET_HOST_ID)

        batteryState.value = DeviceSystemHelper.getBatteryState(this)
        currentTimeState.value = LocalDateTime.now()
        wallpaperContrastState.value = DeviceSystemHelper.getWallpaperContrast(this)

        pruneDeadWidgetsSafely()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val wm = WallpaperManager.getInstance(this)
            val listener = WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    wallpaperContrastState.value = DeviceSystemHelper.getWallpaperContrast(this)
                }
            }
            wallpaperColorsListener = listener
            runCatching { wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        }

        packageChangeReceiver = PackageChangeReceiver { pkg ->
            viewModel.refreshApps(changedPackage = pkg)
            pruneDeadWidgetsSafely()
        }
        val pkgFilter = PackageChangeReceiver.createIntentFilter()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, pkgFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(packageChangeReceiver, pkgFilter)
        }

        systemTickReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_TIME_TICK,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_DATE_CHANGED -> {
                        currentTimeState.value = LocalDateTime.now()
                        viewModel.refreshHeaderTelemetry()
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        batteryState.value = DeviceSystemHelper.getBatteryState(this@MainActivity)
                    }
                }
            }
        }
        val tickFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemTickReceiver, tickFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(systemTickReceiver, tickFilter)
        }

        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val iconPacks by viewModel.installedIconPacks.collectAsStateWithLifecycle()
            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
            val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
            val customWallpaper by viewModel.customWallpaperBitmap.collectAsStateWithLifecycle()
            val cacheVersion by viewModel.iconCacheVersion.collectAsStateWithLifecycle()
            val wallpaperContrast by wallpaperContrastState
            val palette = paletteFor(uiState.settings.themeMode, wallpaperContrast)

            // Tick every second ONLY when Show Seconds is enabled (zero idle battery drain otherwise!).
            LaunchedEffect(uiState.settings.header.showSeconds) {
                while (uiState.settings.header.showSeconds) {
                    currentTimeState.value = LocalDateTime.now()
                    delay(1000L)
                }
            }

            LaunchedEffect(palette.isDark) {
                val style = if (palette.isDark) {
                    SystemBarStyle.dark(Color.Transparent.toArgb())
                } else {
                    SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(uiState.settings.showWallpaperBehindHome, uiState.settings.useCustomWallpaper) {
                if (uiState.settings.showWallpaperBehindHome && !uiState.settings.useCustomWallpaper) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    window.setBackgroundDrawableResource(android.R.color.transparent)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                }
            }

            LaunchedEffect(Unit) {
                viewModel.messages.collect { message ->
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
            }

            var currentRoute by remember { mutableStateOf(LauncherRoute.MAIN) }
            var popupFolderAnchorKey by remember { mutableStateOf<String?>(null) }
            var showWidgetPicker by remember { mutableStateOf(false) }
            var isDraggingWave by remember { mutableStateOf(false) }

            val pagerState = rememberPagerState(initialPage = PAGE_HOME, pageCount = { 2 })
            val pagerScope = rememberCoroutineScope()
            val density = LocalDensity.current
            val swipeLeftThresholdPx = with(density) { 68.dp.toPx() }

            val now by currentTimeState
            val battery by batteryState

            fun runSwipeLeftAction() {
                val action = uiState.settings.swipeLeftAction
                when (action.type) {
                    SwipeLeftActionType.NONE -> Unit
                    SwipeLeftActionType.CAMERA -> DeviceSystemHelper.openCamera(this@MainActivity)
                    SwipeLeftActionType.DIALER -> DeviceSystemHelper.openDialer(this@MainActivity)
                    SwipeLeftActionType.FLASHLIGHT -> DeviceSystemHelper.toggleFlashlight(this@MainActivity)
                    SwipeLeftActionType.CALCULATOR -> DeviceSystemHelper.openCalculator(this@MainActivity)
                    SwipeLeftActionType.SEARCH -> {
                        viewModel.clearSearchQuery()
                        currentRoute = LauncherRoute.SEARCH
                    }
                    SwipeLeftActionType.NOTIFICATION_SHADE -> DeviceSystemHelper.expandNotificationShade(this@MainActivity)
                    SwipeLeftActionType.SETTINGS -> currentRoute = LauncherRoute.SETTINGS
                    SwipeLeftActionType.APP -> {
                        val app = action.appKey?.let { uiState.appsByKey[it] }
                        if (app != null) viewModel.launchApp(app)
                        else Toast.makeText(this@MainActivity, "Pick an app in Settings → Swipe Left Action", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            // Captures unconsumed leftward overscroll on Page 1 (Home) so Swipe Left works smoothly
            // with ZERO conflict against HorizontalPager swipe-right (Widgets) or A-Z wave scroller!
            val pagerSwipeLeftConnection = remember(swipeLeftThresholdPx, uiState.settings.swipeLeftAction, isDraggingWave) {
                object : NestedScrollConnection {
                    var leftAccum = 0f
                    var fired = false

                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput && available.x > 0f) {
                            leftAccum = 0f
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput &&
                            !fired &&
                            !isDraggingWave &&
                            pagerState.currentPage == PAGE_HOME &&
                            available.x < 0f
                        ) {
                            leftAccum += -available.x
                            if (leftAccum >= swipeLeftThresholdPx) {
                                fired = true
                                leftAccum = 0f
                                runSwipeLeftAction()
                            }
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        leftAccum = 0f
                        fired = false
                        return Velocity.Zero
                    }
                }
            }

            PranavLauncherTheme(
                themeMode = uiState.settings.themeMode,
                wallpaperContrast = wallpaperContrast
            ) {
                val activePalette = LocalLauncherPalette.current

                BackHandler(
                    enabled = currentRoute == LauncherRoute.MAIN &&
                        popupFolderAnchorKey == null &&
                        !showWidgetPicker
                ) {
                    if (pagerState.currentPage != PAGE_HOME) {
                        pagerScope.launch {
                            pagerState.animateScrollToPage(
                                PAGE_HOME,
                                animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
                            )
                        }
                    }
                }

                val hasCustomWallpaperLayer = uiState.settings.useCustomWallpaper && customWallpaper != null
                val useTransparentPager = hasCustomWallpaperLayer || uiState.settings.showWallpaperBehindHome

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (useTransparentPager && currentRoute == LauncherRoute.MAIN) Color.Transparent
                            else activePalette.background
                        )
                ) {
                    // Shared Wallpaper layer rendered behind BOTH Widgets Panel (Page 0) and Home (Page 1)
                    if (currentRoute == LauncherRoute.MAIN && hasCustomWallpaperLayer && customWallpaper != null) {
                        Image(
                            bitmap = customWallpaper!!,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (uiState.settings.wallpaperBlurDp > 0.5f) {
                                        Modifier.blur(uiState.settings.wallpaperBlurDp.dp)
                                    } else Modifier
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = uiState.settings.wallpaperDimAlpha))
                        )
                    } else if (currentRoute == LauncherRoute.MAIN && uiState.settings.showWallpaperBehindHome) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = uiState.settings.wallpaperDimAlpha))
                        )
                    }

                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            if (targetState == LauncherRoute.SEARCH) {
                                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                    slideInVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { it / 10 }) togetherWith
                                    fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                            } else if (initialState == LauncherRoute.SEARCH) {
                                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                    (fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) +
                                        slideOutVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { it / 10 })
                            } else {
                                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                    fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        },
                        label = "launcherRoute"
                    ) { route ->
                        when (route) {
                            LauncherRoute.MAIN -> HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !isDraggingWave,
                                beyondViewportPageCount = 1,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(pagerSwipeLeftConnection)
                            ) { page ->
                                when (page) {
                                    PAGE_WIDGETS -> WidgetsPanel(
                                        activity = this@MainActivity,
                                        items = uiState.settings.widgetItems,
                                        panelSettings = uiState.settings.widgetsPanel,
                                        now = now,
                                        use24HourClock = uiState.settings.header.use24HourClock,
                                        showBattery = uiState.settings.header.showBattery,
                                        useTransparentRoot = useTransparentPager,
                                        batteryState = battery,
                                        quickNote = uiState.settings.quickNote,
                                        tapCount = uiState.settings.tapCount,
                                        hapticsEnabled = uiState.settings.hapticsEnabled,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager,
                                        onUpdatePanelSettings = { viewModel.updateWidgetsPanel(it) },
                                        onOpenWidgetPicker = { showWidgetPicker = true },
                                        onReturnToHome = {
                                            pagerScope.launch {
                                                pagerState.animateScrollToPage(
                                                    PAGE_HOME,
                                                    animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
                                                )
                                            }
                                        },
                                        onSaveNote = { viewModel.updateQuickNote(it) },
                                        onIncrementCounter = { viewModel.incrementCounter() },
                                        onDecrementCounter = { viewModel.decrementCounter() },
                                        onResetCounter = { viewModel.resetCounter() },
                                        onMoveItem = { id, delta -> viewModel.moveWidgetItem(id, delta) },
                                        onResizeHeight = { id, heightDp -> viewModel.resizeWidgetItem(id, heightDp) },
                                        onResizeSpan = { id, span -> viewModel.setWidgetColumnSpan(id, span) },
                                        onReconfigureWidget = { id -> reconfigureWidget(id) },
                                        onRemoveItem = { id ->
                                            viewModel.removeWidgetItem(id) { widgetId ->
                                                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                                            }
                                        }
                                    )

                                    else -> HomeScreen(
                                        uiState = uiState,
                                        now = now,
                                        batteryState = battery,
                                        cacheVersion = cacheVersion,
                                        appRepository = viewModel.appRepo,
                                        onLaunchApp = { viewModel.launchApp(it) },
                                        onOpenPopupFolder = { popupFolderAnchorKey = it.key },
                                        onOpenWidgetsPanel = {
                                            pagerScope.launch {
                                                pagerState.animateScrollToPage(
                                                    PAGE_WIDGETS,
                                                    animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
                                                )
                                            }
                                        },
                                        onOpenSearch = {
                                            viewModel.clearSearchQuery()
                                            currentRoute = LauncherRoute.SEARCH
                                        },
                                        onOpenSettings = { currentRoute = LauncherRoute.SETTINGS },
                                        onReorderFavorites = { viewModel.reorderFavorites(it) },
                                        onWaveDragStateChanged = { dragging -> isDraggingWave = dragging }
                                    )
                                }
                            }

                            LauncherRoute.SEARCH -> SearchOverlay(
                                query = searchQuery,
                                results = searchResults,
                                autoLaunchSingleMatch = uiState.settings.autoLaunchSingleMatch,
                                iconStyle = uiState.settings.iconStyle,
                                iconShape = uiState.settings.iconShape,
                                iconPackPackage = uiState.settings.selectedIconPackPackage,
                                customPackDrawables = uiState.settings.customIconPackDrawables,
                                cacheVersion = cacheVersion,
                                fontScale = uiState.settings.fontScale,
                                appRepository = viewModel.appRepo,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onDismiss = {
                                    viewModel.clearSearchQuery()
                                    currentRoute = LauncherRoute.MAIN
                                },
                                onLaunchApp = { viewModel.launchApp(it) },
                                onOpenFolder = { anchor ->
                                    viewModel.clearSearchQuery()
                                    currentRoute = LauncherRoute.MAIN
                                    popupFolderAnchorKey = anchor.key
                                },
                                onLaunchShortcut = { viewModel.launchShortcut(it) },
                                onLongPressApp = { popupFolderAnchorKey = it.key }
                            )

                            LauncherRoute.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                wallpaperContrast = wallpaperContrast,
                                cacheVersion = cacheVersion,
                                appRepository = viewModel.appRepo,
                                onBack = { currentRoute = LauncherRoute.MAIN },
                                onOpenHeaderSettings = { currentRoute = LauncherRoute.SETTINGS_HEADER },
                                onOpenWallpaperSettings = { currentRoute = LauncherRoute.SETTINGS_WALLPAPER },
                                onOpenCustomizeApps = { currentRoute = LauncherRoute.SETTINGS_CUSTOMIZE_APPS },
                                onOpenWidgetsPanel = {
                                    currentRoute = LauncherRoute.MAIN
                                    pagerScope.launch {
                                        pagerState.animateScrollToPage(
                                            PAGE_WIDGETS,
                                            animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
                                        )
                                    }
                                },
                                onThemeSelected = { viewModel.setThemeMode(it) },
                                onFontScaleChange = { viewModel.setFontScale(it) },
                                onListSpacingChange = { viewModel.setListSpacingDp(it) },
                                onTopWidgetPaddingChange = { viewModel.setTopWidgetPaddingDp(it) },
                                onLeftHandedChange = { viewModel.setLeftHandedMode(it) },
                                onHapticsChange = { viewModel.setHapticsEnabled(it) },
                                onSwipeUpSearchChange = { viewModel.setSwipeUpForSearch(it) },
                                onAutoLaunchSingleMatchChange = { viewModel.setAutoLaunchSingleMatch(it) },
                                onSwipeLeftActionChange = { viewModel.setSwipeLeftAction(it) },
                                onUnhideApp = { viewModel.setAppHidden(it, false) },
                                onExportBackup = {
                                    val filename = "pranav-launcher-backup-${LocalDate.now()}.json"
                                    exportBackupLauncher.launch(filename)
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                                }
                            )

                            LauncherRoute.SETTINGS_HEADER -> HomeHeaderSettingsScreen(
                                now = now,
                                header = uiState.settings.header,
                                batteryState = battery,
                                nextAlarm = uiState.nextAlarm,
                                screenTime = uiState.screenTime,
                                onUpdateHeader = { viewModel.updateHeader(it) },
                                onRefreshTelemetry = { viewModel.refreshHeaderTelemetry() },
                                onBack = { currentRoute = LauncherRoute.SETTINGS }
                            )

                            LauncherRoute.SETTINGS_WALLPAPER -> WallpaperSettingsScreen(
                                customWallpaper = customWallpaper,
                                useCustomWallpaper = uiState.settings.useCustomWallpaper,
                                showWallpaperBehindHome = uiState.settings.showWallpaperBehindHome,
                                dimAlpha = uiState.settings.wallpaperDimAlpha,
                                blurDp = uiState.settings.wallpaperBlurDp,
                                onPickApplyInLauncher = { viewModel.applyLauncherWallpaperFromUri(it) },
                                onPickSetAsSystem = { viewModel.setSystemWallpaperFromUri(it) },
                                onToggleShowSystemWallpaper = { viewModel.setShowWallpaperBehindHome(it) },
                                onDimAlphaChange = { viewModel.setWallpaperDimAlpha(it) },
                                onBlurDpChange = { viewModel.setWallpaperBlurDp(it) },
                                onResetToDefault = { viewModel.resetCustomWallpaper() },
                                onBack = { currentRoute = LauncherRoute.SETTINGS }
                            )

                            LauncherRoute.SETTINGS_CUSTOMIZE_APPS -> CustomizeAppsScreen(
                                allApps = uiState.allApps,
                                settings = uiState.settings,
                                installedIconPacks = iconPacks,
                                cacheVersion = cacheVersion,
                                appRepository = viewModel.appRepo,
                                iconPackManager = viewModel.iconPackManager,
                                onIconPackSelected = { viewModel.setSelectedIconPack(it) },
                                onRefreshIconPacks = { viewModel.refreshIconPacks() },
                                onIconStyleSelected = { viewModel.setIconStyle(it) },
                                onIconShapeSelected = { viewModel.setIconShape(it) },
                                onIconSizeChange = { viewModel.setIconSizeDp(it) },
                                onShowFavoriteIconsChange = { viewModel.setShowFavoriteIcons(it) },
                                onRenameApp = { key, name -> viewModel.renameApp(key, name) },
                                onSetCustomIconFromUri = { app, uri -> viewModel.setCustomAppIconFromUri(app, uri) },
                                onSetCustomIconFromPack = { app, drawable -> viewModel.setCustomAppIconFromPack(app, drawable) },
                                onResetCustomIcon = { app -> viewModel.resetCustomAppIcon(app) },
                                onBack = { currentRoute = LauncherRoute.SETTINGS }
                            )
                        }
                    }

                    // Smart Pop-Up Folder sheet
                    val anchorApp: AppEntry? = popupFolderAnchorKey?.let { uiState.appsByKey[it] }
                    if (anchorApp != null) {
                        val memberKeys = uiState.settings.popupFolders[anchorApp.key].orEmpty()
                        val folderApps = memberKeys.mapNotNull { uiState.appsByKey[it] }
                        val isFavorite = anchorApp.key in uiState.settings.favorites

                        PopupFolderSheet(
                            anchorApp = anchorApp,
                            folderApps = folderApps,
                            allVisibleApps = uiState.visibleApps,
                            isFavorite = isFavorite,
                            iconStyle = uiState.settings.iconStyle,
                            iconShape = uiState.settings.iconShape,
                            iconPackPackage = uiState.settings.selectedIconPackPackage,
                            customPackDrawables = uiState.settings.customIconPackDrawables,
                            cacheVersion = cacheVersion,
                            appRepository = viewModel.appRepo,
                            shortcutRepository = viewModel.shortcutRepo,
                            onDismiss = { popupFolderAnchorKey = null },
                            onLaunchApp = { viewModel.launchApp(it) },
                            onLaunchShortcut = { viewModel.launchShortcut(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(anchorApp.key) },
                            onRenameApp = { viewModel.renameApp(anchorApp.key, it) },
                            onHideApp = { viewModel.setAppHidden(anchorApp.key, true) },
                            onAppInfo = { viewModel.openAppInfo(anchorApp.packageName) },
                            onUninstall = { viewModel.uninstallApp(anchorApp.packageName) },
                            onToggleFolderMember = { memberKey ->
                                viewModel.toggleAppInFolder(anchorApp.key, memberKey)
                            }
                        )
                    }

                    // Visual In-App Widget Picker with real previews
                    if (showWidgetPicker) {
                        WidgetPickerSheet(
                            activity = this@MainActivity,
                            widgetRepository = viewModel.widgetRepo,
                            currentWidgets = uiState.settings.widgetItems,
                            onPickSystemWidget = { info, entry -> beginAddWidgetSequence(info, entry) },
                            onAddBuiltInWidget = { viewModel.addBuiltInWidget(it) },
                            onDismiss = { showWidgetPicker = false }
                        )
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = data?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                pendingWidgetId
            ) ?: pendingWidgetId
            if (resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                finalizePendingWidget(widgetId)
            } else {
                cleanupPendingWidget(widgetId)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        currentTimeState.value = LocalDateTime.now()
        batteryState.value = DeviceSystemHelper.getBatteryState(this)
        wallpaperContrastState.value = DeviceSystemHelper.getWallpaperContrast(this)
        viewModel.refreshHeaderTelemetry()
        pruneDeadWidgetsSafely()
    }

    override fun onStop() {
        runCatching { appWidgetHost.stopListening() }
        super.onStop()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            wallpaperColorsListener?.let {
                runCatching { WallpaperManager.getInstance(this).removeOnColorsChangedListener(it) }
            }
        }
        runCatching { unregisterReceiver(packageChangeReceiver) }
        runCatching { unregisterReceiver(systemTickReceiver) }
        super.onDestroy()
    }

    private fun beginAddWidgetSequence(info: AppWidgetProviderInfo, entry: WidgetPickerEntry) {
        val screenWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        val widthDp = (screenWidthDp - 36).coerceAtLeast(160)
        val heightDp = entry.defaultHeightDp.coerceIn(96, 360)

        val widgetId = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrElse {
            Toast.makeText(this, "Unable to allocate widget ID", Toast.LENGTH_SHORT).show()
            return
        }

        pendingWidgetId = widgetId
        pendingWidgetInfo = info
        pendingWidgetLabel = entry.widgetLabel
        pendingWidgetWidthDp = widthDp
        pendingWidgetHeightDp = heightDp
        pendingWidgetSpan = entry.gridCols.coerceIn(1, viewModel.uiState.value.settings.widgetsPanel.gridColumns)

        val options = buildAppWidgetOptionsBundle(widthDp, heightDp)
        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.profile, info.provider, options)
        }.getOrElse {
            runCatching { appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider, options) }.getOrDefault(false)
        }

        if (bound) {
            proceedAfterWidgetBound(widgetId, info)
            return
        }

        val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
        }
        runCatching { bindWidgetLauncher.launch(bindIntent) }.onFailure {
            Toast.makeText(this, "Could not bind ${entry.widgetLabel}", Toast.LENGTH_SHORT).show()
            cleanupPendingWidget(widgetId)
        }
    }

    private fun proceedAfterWidgetBound(widgetId: Int, info: AppWidgetProviderInfo) {
        val options = buildAppWidgetOptionsBundle(pendingWidgetWidthDp, pendingWidgetHeightDp)
        runCatching { appWidgetManager.updateAppWidgetOptions(widgetId, options) }

        if (info.configure != null) {
            val startedViaHost = runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(this, widgetId, 0, REQUEST_CONFIGURE_WIDGET, options)
                true
            }.getOrDefault(false)
            if (startedViaHost) return

            val configIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = info.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            val startedViaIntent = runCatching {
                configureWidgetFallbackLauncher.launch(configIntent)
                true
            }.getOrDefault(false)
            if (startedViaIntent) return
        }

        finalizePendingWidget(widgetId)
    }

    private fun finalizePendingWidget(widgetId: Int) {
        val info = runCatching { appWidgetManager.getAppWidgetInfo(widgetId) }.getOrNull()
        if (info == null) {
            Toast.makeText(this, "Widget could not be initialized", Toast.LENGTH_SHORT).show()
            cleanupPendingWidget(widgetId)
            return
        }
        val options = buildAppWidgetOptionsBundle(pendingWidgetWidthDp, pendingWidgetHeightDp)
        runCatching { appWidgetManager.updateAppWidgetOptions(widgetId, options) }
        val label = pendingWidgetLabel.ifBlank {
            runCatching { info.loadLabel(packageManager)?.toString() }.getOrNull().orEmpty()
        }
        viewModel.addAppWidget(
            appWidgetId = widgetId,
            label = label,
            suggestedHeightDp = pendingWidgetHeightDp,
            suggestedSpan = pendingWidgetSpan
        )
        clearPendingWidgetRefs()
    }

    private fun reconfigureWidget(appWidgetId: Int) {
        val info = runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull() ?: return
        if (info.configure == null) return
        val started = runCatching {
            appWidgetHost.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0, REQUEST_RECONFIGURE_WIDGET, null)
            true
        }.getOrDefault(false)
        if (!started) {
            Toast.makeText(this, "Widget cannot be reconfigured", Toast.LENGTH_SHORT).show()
        }
    }

    private fun cleanupPendingWidget(widgetId: Int) {
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
        clearPendingWidgetRefs()
    }

    private fun clearPendingWidgetRefs() {
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetInfo = null
        pendingWidgetLabel = ""
    }

    private fun pruneDeadWidgetsSafely() {
        viewModel.pruneDeadWidgets(
            isValidAppWidgetId = { id -> runCatching { appWidgetManager.getAppWidgetInfo(id) != null }.getOrDefault(false) },
            onDeleteAppWidgetId = { id -> runCatching { appWidgetHost.deleteAppWidgetId(id) } }
        )
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
        private const val PAGE_WIDGETS = 0
        private const val PAGE_HOME = 1
        private const val REQUEST_CONFIGURE_WIDGET = 2001
        private const val REQUEST_RECONFIGURE_WIDGET = 2002
    }
}
