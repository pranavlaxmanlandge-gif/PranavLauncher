package com.pranav.launcher

import android.Manifest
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.WallpaperContrastState
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.service.PackageChangeReceiver
import com.pranav.launcher.ui.components.PopupFolderSheet
import com.pranav.launcher.ui.home.HomeScreen
import com.pranav.launcher.ui.home.SearchOverlay
import com.pranav.launcher.ui.settings.SettingsScreen
import com.pranav.launcher.ui.settings.WidgetManagerSheet
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import com.pranav.launcher.ui.theme.PranavLauncherTheme
import com.pranav.launcher.ui.theme.paletteFor
import java.time.LocalDate
import java.time.LocalDateTime

private enum class LauncherRoute {
    HOME,
    SEARCH,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private val currentTimeState = mutableStateOf(LocalDateTime.now())
    private val batteryState = mutableStateOf(BatteryState())
    private val wallpaperContrastState = mutableStateOf(WallpaperContrastState())

    private lateinit var packageChangeReceiver: PackageChangeReceiver
    private lateinit var systemTickReceiver: BroadcastReceiver

    private var wallpaperColorsListener: WallpaperManager.OnColorsChangedListener? = null

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshHeaderEvent()
            Toast.makeText(this, "Next calendar event enabled", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Calendar access denied — showing next alarm instead", Toast.LENGTH_SHORT).show()
        }
    }

    private val pickWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val widgetId = data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: pendingWidgetId

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            handleWidgetPicked(widgetId)
        } else if (pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(pendingWidgetId) }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            pendingWidgetId
        ) ?: pendingWidgetId

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            handleWidgetPicked(widgetId)
        } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            pendingWidgetId
        ) ?: pendingWidgetId

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            finalizeWidgetAddition(widgetId)
        } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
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
                        viewModel.refreshHeaderEvent()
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
            val wallpaperContrast by wallpaperContrastState
            val palette = paletteFor(uiState.settings.themeMode, wallpaperContrast)

            LaunchedEffect(palette.isDark) {
                val style = if (palette.isDark) {
                    SystemBarStyle.dark(Color.Transparent.toArgb())
                } else {
                    SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(uiState.settings.showWallpaperBehindHome) {
                if (uiState.settings.showWallpaperBehindHome) {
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

            var currentRoute by remember { mutableStateOf(LauncherRoute.HOME) }
            var popupFolderAnchorKey by remember { mutableStateOf<String?>(null) }
            var showWidgetManager by remember { mutableStateOf(false) }

            val now by currentTimeState
            val battery by batteryState

            PranavLauncherTheme(
                themeMode = uiState.settings.themeMode,
                wallpaperContrast = wallpaperContrast
            ) {
                val activePalette = LocalLauncherPalette.current

                // Smart Back button: never exits the home launcher awkwardly.
                BackHandler(
                    enabled = currentRoute == LauncherRoute.HOME &&
                        popupFolderAnchorKey == null &&
                        !showWidgetManager
                ) {
                    // Stay cleanly on Home
                }

                val rootColor = if (uiState.settings.showWallpaperBehindHome && currentRoute == LauncherRoute.HOME) {
                    Color.Transparent
                } else {
                    activePalette.background
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(rootColor)
                ) {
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
                            LauncherRoute.HOME -> HomeScreen(
                                uiState = uiState,
                                now = now,
                                batteryState = battery,
                                appRepository = viewModel.appRepo,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                onLaunchApp = { viewModel.launchApp(it) },
                                onOpenPopupFolder = { popupFolderAnchorKey = it.key },
                                onOpenNotification = { preview, app -> viewModel.openNotification(preview, app) },
                                onDismissNotification = { viewModel.dismissNotification(it) },
                                onOpenSearch = {
                                    viewModel.clearSearchQuery()
                                    currentRoute = LauncherRoute.SEARCH
                                },
                                onOpenSettings = { currentRoute = LauncherRoute.SETTINGS },
                                onOpenWidgetManager = { showWidgetManager = true },
                                onAddSystemWidget = { startAddWidgetFlow() },
                                onSaveNote = { viewModel.updateQuickNote(it) },
                                onIncrementCounter = { viewModel.incrementCounter() },
                                onDecrementCounter = { viewModel.decrementCounter() },
                                onResetCounter = { viewModel.resetCounter() },
                                onReorderFavorites = { viewModel.reorderFavorites(it) }
                            )

                            LauncherRoute.SEARCH -> SearchOverlay(
                                query = searchQuery,
                                results = searchResults,
                                notifications = uiState.notifications,
                                iconStyle = uiState.settings.iconStyle,
                                iconPackPackage = uiState.settings.selectedIconPackPackage,
                                fontScale = uiState.settings.fontScale,
                                appRepository = viewModel.appRepo,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onDismiss = {
                                    viewModel.clearSearchQuery()
                                    currentRoute = LauncherRoute.HOME
                                },
                                onLaunchApp = { viewModel.launchApp(it) },
                                onOpenFolder = { anchor ->
                                    viewModel.clearSearchQuery()
                                    currentRoute = LauncherRoute.HOME
                                    popupFolderAnchorKey = anchor.key
                                },
                                onLaunchShortcut = { viewModel.launchShortcut(it) },
                                onLongPressApp = { popupFolderAnchorKey = it.key }
                            )

                            LauncherRoute.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                installedIconPacks = iconPacks,
                                wallpaperContrast = wallpaperContrast,
                                appRepository = viewModel.appRepo,
                                onBack = { currentRoute = LauncherRoute.HOME },
                                onThemeSelected = { viewModel.setThemeMode(it) },
                                onShowWallpaperChange = { viewModel.setShowWallpaperBehindHome(it) },
                                onIconStyleSelected = { viewModel.setIconStyle(it) },
                                onIconPackSelected = { viewModel.setSelectedIconPack(it) },
                                onRefreshIconPacks = { viewModel.refreshIconPacks() },
                                onFontScaleChange = { viewModel.setFontScale(it) },
                                onListSpacingChange = { viewModel.setListSpacingDp(it) },
                                onTopWidgetPaddingChange = { viewModel.setTopWidgetPaddingDp(it) },
                                onLeftHandedChange = { viewModel.setLeftHandedMode(it) },
                                onShowBatteryChange = { viewModel.setShowBattery(it) },
                                onShowNextEventChange = { viewModel.setShowNextEvent(it) },
                                onRequestCalendarPermission = {
                                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                },
                                onShowMediaWidgetChange = { viewModel.setShowMediaWidget(it) },
                                onShowNotificationsChange = { viewModel.setShowNotifications(it) },
                                onHapticsChange = { viewModel.setHapticsEnabled(it) },
                                onUse24HourChange = { viewModel.setUse24HourClock(it) },
                                onDoubleTapLockChange = { viewModel.setDoubleTapToLock(it) },
                                onDeviceAdminFallbackChange = { viewModel.setUseDeviceAdminLockFallback(it) },
                                onSwipeDownShadeChange = { viewModel.setSwipeDownForShade(it) },
                                onSwipeUpSearchChange = { viewModel.setSwipeUpForSearch(it) },
                                onUnhideApp = { viewModel.setAppHidden(it, false) },
                                onOpenWidgetManager = { showWidgetManager = true },
                                onExportBackup = {
                                    val filename = "pranav-launcher-backup-${LocalDate.now()}.json"
                                    exportBackupLauncher.launch(filename)
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                                }
                            )
                        }
                    }

                    // Smart Pop-Up Folder sheet with app shortcuts & inline notifications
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
                            notification = uiState.notifications[anchorApp.packageName],
                            notificationsByPkg = uiState.notifications,
                            iconStyle = uiState.settings.iconStyle,
                            iconPackPackage = uiState.settings.selectedIconPackPackage,
                            appRepository = viewModel.appRepo,
                            shortcutRepository = viewModel.shortcutRepo,
                            onDismiss = { popupFolderAnchorKey = null },
                            onLaunchApp = { viewModel.launchApp(it) },
                            onLaunchShortcut = { viewModel.launchShortcut(it) },
                            onOpenNotification = { preview, app -> viewModel.openNotification(preview, app) },
                            onDismissNotification = { viewModel.dismissNotification(it) },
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

                    // Widget Stack Manager sheet
                    if (showWidgetManager) {
                        WidgetManagerSheet(
                            items = uiState.settings.widgetItems,
                            onDismiss = { showWidgetManager = false },
                            onAddSystemWidget = {
                                showWidgetManager = false
                                startAddWidgetFlow()
                            },
                            onAddBuiltInWidget = { viewModel.addBuiltInWidget(it) },
                            onMoveItem = { id, delta -> viewModel.moveWidgetItem(id, delta) },
                            onResizeItem = { id, heightDp -> viewModel.resizeWidgetItem(id, heightDp) },
                            onRemoveItem = { id ->
                                viewModel.removeWidgetItem(id) { widgetId ->
                                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                                }
                            }
                        )
                    }
                }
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
        viewModel.refreshHeaderEvent()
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

    private fun startAddWidgetFlow() {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        runCatching {
            pickWidgetLauncher.launch(pickIntent)
        }.onFailure {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            Toast.makeText(this, "Could not open system widget picker", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleWidgetPicked(widgetId: Int) {
        val info: AppWidgetProviderInfo? = appWidgetManager.getAppWidgetInfo(widgetId)
        if (info == null) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            Toast.makeText(this, "Selected widget could not be loaded", Toast.LENGTH_SHORT).show()
            return
        }

        val bound = appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
        if (!bound) {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            val launched = runCatching {
                bindWidgetLauncher.launch(bindIntent)
                true
            }.getOrDefault(false)
            if (launched) return
        }

        if (info.configure != null) {
            val configIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = info.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            val launched = runCatching {
                configureWidgetLauncher.launch(configIntent)
                true
            }.getOrDefault(false)
            if (launched) return
        }

        finalizeWidgetAddition(widgetId)
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    private fun finalizeWidgetAddition(widgetId: Int) {
        val info = appWidgetManager.getAppWidgetInfo(widgetId) ?: return
        val label = info.loadLabel(packageManager)?.toString().orEmpty()
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val suggestedHeightDp = (info.minHeight / density).toInt().coerceIn(110, 300)
        viewModel.addAppWidget(
            appWidgetId = widgetId,
            label = label,
            suggestedHeightDp = suggestedHeightDp
        )
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
    }
}
