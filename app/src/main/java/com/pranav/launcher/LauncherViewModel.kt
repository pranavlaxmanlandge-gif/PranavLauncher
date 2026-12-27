package com.pranav.launcher

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.AppShortcutItem
import com.pranav.launcher.data.BackupManager
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.Calculator
import com.pranav.launcher.data.CustomIconStorageHelper
import com.pranav.launcher.data.HeaderCustomization
import com.pranav.launcher.data.IconPackInfo
import com.pranav.launcher.data.IconPackManager
import com.pranav.launcher.data.IconShapeStyle
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.LauncherSettings
import com.pranav.launcher.data.LauncherThemeMode
import com.pranav.launcher.data.MAX_FAVORITES
import com.pranav.launcher.data.NextAlarmInfo
import com.pranav.launcher.data.PocketLedgerRepository
import com.pranav.launcher.data.PocketLedgerUiState
import com.pranav.launcher.data.PreferencesRepository
import com.pranav.launcher.data.ScreenTimeHelper
import com.pranav.launcher.data.ScreenTimeState
import com.pranav.launcher.data.SearchResults
import com.pranav.launcher.data.ShortcutRepository
import com.pranav.launcher.data.WallpaperStorageHelper
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.data.WidgetsPanelSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val allApps: List<AppEntry> = emptyList(),
    val visibleApps: List<AppEntry> = emptyList(),
    val favoriteApps: List<AppEntry> = emptyList(),
    val hiddenAppsList: List<AppEntry> = emptyList(),
    val groupedByLetter: List<Pair<Char, List<AppEntry>>> = emptyList(),
    val availableLetters: List<Char> = emptyList(),
    val appsByKey: Map<String, AppEntry> = emptyMap(),
    val nextAlarm: NextAlarmInfo? = null,
    val screenTime: ScreenTimeState = ScreenTimeState(),
    val isLoadingApps: Boolean = true
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PranavLauncherApp
    private val prefsRepo: PreferencesRepository = app.preferencesRepository
    val appRepo: AppRepository = app.appRepository
    val iconPackManager: IconPackManager = app.iconPackManager
    val shortcutRepo: ShortcutRepository = app.shortcutRepository
    val widgetRepo = app.widgetRepository

    private val _rawInstalledApps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _isLoading = MutableStateFlow(true)
    private val _nextAlarm = MutableStateFlow<NextAlarmInfo?>(null)
    private val _screenTime = MutableStateFlow(ScreenTimeState())
    private val _allShortcuts = MutableStateFlow<List<AppShortcutItem>>(emptyList())
    private val _installedIconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    private val _customWallpaperBitmap = MutableStateFlow<ImageBitmap?>(null)
    private val _iconCacheVersion = MutableStateFlow(0)
    private val _pocketLedgerState = MutableStateFlow(PocketLedgerUiState())

    val installedIconPacks: StateFlow<List<IconPackInfo>> = _installedIconPacks.asStateFlow()
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    val customWallpaperBitmap: StateFlow<ImageBitmap?> = _customWallpaperBitmap.asStateFlow()
    val iconCacheVersion: StateFlow<Int> = _iconCacheVersion.asStateFlow()
    val pocketLedgerState: StateFlow<PocketLedgerUiState> = _pocketLedgerState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private var refreshJob: Job? = null

    val uiState: StateFlow<LauncherUiState> = combine(
        prefsRepo.settingsFlow,
        _rawInstalledApps,
        _nextAlarm,
        _screenTime
    ) { settings, rawApps, alarm, screenTime ->
        val renamedApps = rawApps.map { entry ->
            val customName = settings.customNames[entry.key]
            val customIcon = settings.customIconPaths[entry.key] ?: settings.customIconPaths[entry.packageName]
            if (customName != entry.customLabel || customIcon != entry.customIconPath) {
                entry.copy(customLabel = customName, customIconPath = customIcon)
            } else {
                entry
            }
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })

        val byKey = renamedApps.associateBy { it.key }
        val hidden = renamedApps.filter { it.key in settings.hiddenApps }
        val visible = renamedApps.filter { it.key !in settings.hiddenApps }
        val favorites = settings.favorites
            .distinct()
            .mapNotNull { key ->
                val entry = byKey[key]
                if (entry != null && entry.key !in settings.hiddenApps) entry else null
            }
            .take(MAX_FAVORITES)

        val groupedMap = linkedMapOf<Char, MutableList<AppEntry>>()
        for (entry in visible) {
            groupedMap.getOrPut(entry.sectionLetter) { mutableListOf() }.add(entry)
        }
        val orderedSections = groupedMap.entries
            .sortedWith(compareBy({ if (it.key == '#') 1 else 0 }, { it.key }))
            .map { it.key to it.value.toList() }

        val letters = orderedSections.map { it.first }

        LauncherUiState(
            settings = settings,
            allApps = renamedApps,
            visibleApps = visible,
            favoriteApps = favorites,
            hiddenAppsList = hidden,
            groupedByLetter = orderedSections,
            availableLetters = letters,
            appsByKey = byKey,
            nextAlarm = if (settings.header.showAlarm) alarm else null,
            screenTime = screenTime,
            isLoadingApps = _isLoading.value
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LauncherUiState()
        )

    /** Off-thread fuzzy search matching apps, hidden apps, pop-up folders, app shortcuts, and calculator. */
    val searchResults: StateFlow<SearchResults> = combine(
        _searchQuery,
        uiState,
        _allShortcuts
    ) { rawQuery, state, shortcuts ->
        val q = rawQuery.trim()
        val calc = Calculator.evaluate(q)
        if (q.isEmpty()) {
            return@combine SearchResults(
                query = "",
                calcResult = null,
                apps = state.visibleApps,
                hiddenApps = emptyList(),
                folders = emptyList(),
                shortcuts = emptyList()
            )
        }

        val ql = q.lowercase()
        val matchedVisible = state.visibleApps
            .mapNotNull { entry ->
                val s = maxOf(fuzzyMatchScore(entry, ql, false), fuzzyMatchScore(entry, ql, true) - 1)
                if (s > 0) entry to s else null
            }
            .sortedWith(compareByDescending<Pair<AppEntry, Int>> { it.second }.thenBy { it.first.normalizedDisplay })
            .map { it.first }

        val matchedHidden = state.hiddenAppsList
            .mapNotNull { entry ->
                val s = maxOf(fuzzyMatchScore(entry, ql, false), fuzzyMatchScore(entry, ql, true) - 1)
                if (s > 0) entry to s else null
            }
            .sortedWith(compareByDescending<Pair<AppEntry, Int>> { it.second }.thenBy { it.first.normalizedDisplay })
            .map { it.first }

        val folderAnchorKeys = state.settings.popupFolders.filterValues { it.isNotEmpty() }.keys
        val matchedFolders = folderAnchorKeys
            .mapNotNull { key -> state.appsByKey[key] }
            .filter { it.key !in state.settings.hiddenApps }
            .mapNotNull { entry ->
                val s = fuzzyMatchScore(entry, ql, false)
                if (s > 0) entry to s else null
            }
            .sortedByDescending { it.second }
            .map { it.first }

        val matchedShortcuts = shortcuts
            .mapNotNull { item ->
                val label = item.displayLabel.lowercase()
                val score = when {
                    label == ql -> 900
                    label.startsWith(ql) -> 650
                    label.contains(ql) -> 350
                    item.appLabel.lowercase().startsWith(ql) -> 200
                    else -> 0
                }
                if (score > 0) item to score else null
            }
            .sortedByDescending { it.second }
            .take(6)
            .map { it.first }

        SearchResults(
            query = q,
            calcResult = calc,
            apps = matchedVisible,
            hiddenApps = matchedHidden,
            folders = matchedFolders,
            shortcuts = matchedShortcuts
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SearchResults()
        )

    init {
        refreshApps(debounceMs = 0L)
        refreshIconPacks()
        refreshHeaderTelemetry()
        reloadCustomWallpaper()
        refreshPocketLedger()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearSearchQuery() {
        _searchQuery.value = ""
    }

    fun refreshApps(changedPackage: String? = null, debounceMs: Long = 180L) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            if (!changedPackage.isNullOrBlank()) {
                appRepo.clearIconCacheForPackage(changedPackage)
                shortcutRepo.clearCache()
            }
            val currentSettings = uiState.value.settings
            val apps = appRepo.loadInstalledApps(
                customNames = currentSettings.customNames,
                customIconPaths = currentSettings.customIconPaths
            )
            _rawInstalledApps.value = apps
            _isLoading.value = false

            prefsRepo.update { settings ->
                if (!settings.hasSeededFavorites && settings.favorites.isEmpty() && apps.isNotEmpty()) {
                    settings.copy(
                        favorites = appRepo.pickDefaultFavorites(apps),
                        hasSeededFavorites = true
                    )
                } else if (settings.favorites.size > MAX_FAVORITES) {
                    settings.copy(favorites = settings.favorites.distinct().take(MAX_FAVORITES))
                } else {
                    settings
                }
            }

            val iconPx = (currentSettings.iconSizeDp * app.resources.displayMetrics.density).toInt().coerceIn(64, 192)
            val warmup = (apps.filter { it.key in currentSettings.favorites } + apps.take(18)).distinctBy { it.key }
            launch(Dispatchers.IO) {
                appRepo.prewarmIcons(
                    apps = warmup,
                    iconPackPackage = currentSettings.selectedIconPackPackage,
                    customPackDrawables = currentSettings.customIconPackDrawables,
                    targetSizePx = iconPx,
                    cacheVersion = _iconCacheVersion.value
                )
            }
            launch(Dispatchers.IO) {
                _allShortcuts.value = shortcutRepo.getAllShortcutsForSearch(apps)
            }
            refreshIconPacks()
        }
    }

    fun refreshIconPacks() {
        viewModelScope.launch {
            _installedIconPacks.value = iconPackManager.getInstalledIconPacks()
        }
    }

    fun refreshHeaderTelemetry() {
        viewModelScope.launch {
            val use24h = uiState.value.settings.header.use24HourClock
            _nextAlarm.value = ScreenTimeHelper.loadNextAlarm(app, use24h)
            _screenTime.value = ScreenTimeHelper.loadTodayScreenTime(app)
        }
    }

    fun reloadCustomWallpaper() {
        viewModelScope.launch {
            _customWallpaperBitmap.value = WallpaperStorageHelper.loadCustomWallpaperBitmap(app)
        }
    }

    fun launchShortcut(shortcut: AppShortcutItem) {
        if (!shortcutRepo.startShortcut(shortcut)) {
            _messages.tryEmit("Could not open shortcut")
        }
    }

    fun launchApp(entry: AppEntry) {
        if (!appRepo.launchApp(entry)) {
            _messages.tryEmit("Unable to launch ${entry.displayName}")
        }
    }

    fun openAppInfo(packageName: String) = appRepo.openAppInfo(packageName)
    fun uninstallApp(packageName: String) = appRepo.uninstallApp(packageName)

    // --- Favorites (strict max 8) ---
    fun toggleFavorite(appKey: String) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val list = s.favorites.distinct().toMutableList()
                if (appKey in list) {
                    list.remove(appKey)
                    _messages.tryEmit("Removed from favorites")
                    s.copy(favorites = list)
                } else {
                    if (list.size >= MAX_FAVORITES) {
                        _messages.tryEmit("Maximum 8 favorites reached")
                        s
                    } else {
                        list.add(appKey)
                        _messages.tryEmit("Added to favorites (${list.size}/$MAX_FAVORITES)")
                        s.copy(favorites = list)
                    }
                }
            }
        }
    }

    fun reorderFavorites(newOrderKeys: List<String>) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(favorites = newOrderKeys.distinct().take(MAX_FAVORITES)) }
        }
    }

    // --- Rename, Custom Icons & Hide ---
    fun renameApp(appKey: String, newName: String) {
        val trimmed = newName.trim()
        viewModelScope.launch {
            prefsRepo.update { s ->
                val updated = s.customNames.toMutableMap()
                if (trimmed.isEmpty()) {
                    updated.remove(appKey)
                    _messages.tryEmit("Reset app name")
                } else {
                    updated[appKey] = trimmed
                    _messages.tryEmit("Renamed to $trimmed")
                }
                s.copy(customNames = updated)
            }
        }
    }

    fun commitSavedCustomIcon(appEntry: AppEntry, path: String) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val paths = s.customIconPaths.toMutableMap()
                val packDrawables = s.customIconPackDrawables.toMutableMap()
                paths[appEntry.key] = path
                packDrawables.remove(appEntry.key)
                s.copy(customIconPaths = paths, customIconPackDrawables = packDrawables)
            }
            invalidateIconCacheFor(appEntry.packageName)
            _messages.tryEmit("Custom icon saved for ${appEntry.displayName}")
        }
    }

    fun setCustomAppIconFromUri(appEntry: AppEntry, uri: Uri) {
        viewModelScope.launch {
            val result = CustomIconStorageHelper.saveCustomIcon(app, appEntry.packageName, uri)
            result.onSuccess { path ->
                commitSavedCustomIcon(appEntry, path)
            }.onFailure { err ->
                _messages.tryEmit("Icon failed — ${CustomIconStorageHelper.formatError(err)}")
            }
        }
    }

    fun setCustomAppIconFromPack(appEntry: AppEntry, drawableName: String) {
        viewModelScope.launch {
            val oldPath = uiState.value.settings.customIconPaths[appEntry.key]
            CustomIconStorageHelper.deleteCustomIcon(oldPath)
            prefsRepo.update { s ->
                val paths = s.customIconPaths.toMutableMap()
                val packDrawables = s.customIconPackDrawables.toMutableMap()
                paths.remove(appEntry.key)
                packDrawables[appEntry.key] = drawableName
                s.copy(customIconPaths = paths, customIconPackDrawables = packDrawables)
            }
            invalidateIconCacheFor(appEntry.packageName)
            _messages.tryEmit("Updated icon for ${appEntry.displayName}")
        }
    }

    fun resetCustomAppIcon(appEntry: AppEntry) {
        viewModelScope.launch {
            val oldPath = uiState.value.settings.customIconPaths[appEntry.key]
                ?: uiState.value.settings.customIconPaths[appEntry.packageName]
            CustomIconStorageHelper.deleteCustomIcon(oldPath)
            prefsRepo.update { s ->
                val paths = s.customIconPaths.toMutableMap()
                val packDrawables = s.customIconPackDrawables.toMutableMap()
                paths.remove(appEntry.key)
                paths.remove(appEntry.packageName)
                packDrawables.remove(appEntry.key)
                s.copy(customIconPaths = paths, customIconPackDrawables = packDrawables)
            }
            invalidateIconCacheFor(appEntry.packageName)
            _messages.tryEmit("Reset icon for ${appEntry.displayName}")
        }
    }

    private fun invalidateIconCacheFor(packageName: String) {
        appRepo.clearIconCacheForPackage(packageName)
        _iconCacheVersion.value += 1
    }

    fun setAppHidden(appKey: String, hidden: Boolean) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val updatedHidden = s.hiddenApps.toMutableSet()
                val updatedFavs = s.favorites.toMutableList()
                if (hidden) {
                    updatedHidden.add(appKey)
                    updatedFavs.remove(appKey)
                    _messages.tryEmit("App hidden (manage in Settings)")
                } else {
                    updatedHidden.remove(appKey)
                    _messages.tryEmit("App restored")
                }
                s.copy(hiddenApps = updatedHidden, favorites = updatedFavs)
            }
        }
    }

    // --- Pop-Up Folders ---
    fun toggleAppInFolder(anchorKey: String, memberKey: String) {
        if (anchorKey == memberKey) return
        viewModelScope.launch {
            prefsRepo.update { s ->
                val folders = s.popupFolders.toMutableMap()
                val members = folders[anchorKey].orEmpty().toMutableList()
                if (memberKey in members) members.remove(memberKey) else members.add(memberKey)
                if (members.isEmpty()) folders.remove(anchorKey) else folders[anchorKey] = members
                s.copy(popupFolders = folders)
            }
        }
    }

    // --- Built-in Widget State ---
    fun updateQuickNote(note: String) = viewModelScope.launch {
        prefsRepo.update { it.copy(quickNote = note) }
    }

    fun incrementCounter() = viewModelScope.launch {
        prefsRepo.update { it.copy(tapCount = it.tapCount + 1) }
    }

    fun decrementCounter() = viewModelScope.launch {
        prefsRepo.update { it.copy(tapCount = (it.tapCount - 1).coerceAtLeast(0)) }
    }

    fun resetCounter() = viewModelScope.launch {
        prefsRepo.update { it.copy(tapCount = 0) }
    }

    // --- Widget Panel Management ---
    fun updateWidgetsPanel(transform: (WidgetsPanelSettings) -> WidgetsPanelSettings) = viewModelScope.launch {
        prefsRepo.update { s -> s.copy(widgetsPanel = transform(s.widgetsPanel)) }
    }

    fun addBuiltInWidget(type: BuiltInWidgetType) = viewModelScope.launch {
        prefsRepo.update { s ->
            val exists = s.widgetItems.any { it.kind == WidgetItemKind.BUILT_IN && it.builtInType == type }
            if (exists) {
                _messages.tryEmit("${type.displayName} is already in the panel")
                s
            } else {
                val nextY = (s.widgetItems.maxOfOrNull { it.yDp + it.heightDp } ?: -12f) + 12f
                val nextZ = (s.widgetItems.maxOfOrNull { it.zIndex } ?: -1f) + 1f
                val item = WidgetStackItem(
                    id = "builtin_${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                    kind = WidgetItemKind.BUILT_IN,
                    builtInType = type,
                    label = type.displayName,
                    heightDp = if (type == BuiltInWidgetType.QUICK_NOTE) 136 else 128,
                    columnSpan = if (type == BuiltInWidgetType.CLOCK_DATE) s.widgetsPanel.gridColumns else 1,
                    xDp = 0f,
                    yDp = nextY.coerceAtLeast(0f),
                    widthDp = 320,
                    zIndex = nextZ
                )
                _messages.tryEmit("Added ${type.displayName}")
                s.copy(widgetItems = s.widgetItems + item)
            }
        }
    }

    fun addAppWidget(
        appWidgetId: Int,
        label: String,
        suggestedHeightDp: Int,
        suggestedSpan: Int = 2,
        suggestedWidthDp: Int = 320
    ) =
        viewModelScope.launch {
            prefsRepo.update { s ->
                if (s.widgetItems.any { it.appWidgetId == appWidgetId }) return@update s
                val nextY = (s.widgetItems.maxOfOrNull { it.yDp + it.heightDp } ?: -12f) + 12f
                val nextZ = (s.widgetItems.maxOfOrNull { it.zIndex } ?: -1f) + 1f
                val item = WidgetStackItem(
                    id = "appwidget_$appWidgetId",
                    kind = WidgetItemKind.APP_WIDGET,
                    appWidgetId = appWidgetId,
                    label = label.ifBlank { "Widget" },
                    heightDp = suggestedHeightDp.coerceIn(80, 440),
                    columnSpan = suggestedSpan.coerceIn(1, s.widgetsPanel.gridColumns),
                    xDp = 0f,
                    yDp = nextY.coerceAtLeast(0f),
                    widthDp = suggestedWidthDp.coerceIn(120, 420),
                    zIndex = nextZ
                )
                _messages.tryEmit("Added widget: ${item.label}")
                s.copy(widgetItems = s.widgetItems + item)
            }
        }

    fun removeWidgetItem(itemId: String, onDeleteAppWidgetId: (Int) -> Unit) = viewModelScope.launch {
        prefsRepo.update { s ->
            val target = s.widgetItems.find { it.id == itemId }
            if (target?.kind == WidgetItemKind.APP_WIDGET && target.appWidgetId != null) {
                onDeleteAppWidgetId(target.appWidgetId)
            }
            s.copy(widgetItems = s.widgetItems.filterNot { it.id == itemId })
        }
    }

    fun resizeWidgetItem(itemId: String, heightDp: Int) = viewModelScope.launch {
        val clamped = heightDp.coerceIn(80, 440)
        prefsRepo.update { s ->
            s.copy(widgetItems = s.widgetItems.map { if (it.id == itemId) it.copy(heightDp = clamped) else it })
        }
    }

    fun setWidgetColumnSpan(itemId: String, span: Int) = viewModelScope.launch {
        prefsRepo.update { s ->
            val maxSpan = s.widgetsPanel.gridColumns.coerceIn(1, 4)
            val clamped = span.coerceIn(1, maxSpan)
            s.copy(widgetItems = s.widgetItems.map { if (it.id == itemId) it.copy(columnSpan = clamped) else it })
        }
    }

    fun updateWidgetItem(itemId: String, transform: (WidgetStackItem) -> WidgetStackItem) = viewModelScope.launch {
        prefsRepo.update { s ->
            s.copy(widgetItems = s.widgetItems.map { if (it.id == itemId) transform(it) else it })
        }
    }

    fun bringWidgetForward(itemId: String) = viewModelScope.launch {
        prefsRepo.update { s ->
            val maxZ = s.widgetItems.maxOfOrNull { it.zIndex } ?: 0f
            s.copy(widgetItems = s.widgetItems.map {
                if (it.id == itemId) it.copy(zIndex = maxZ + 1f) else it
            })
        }
    }

    fun sendWidgetBackward(itemId: String) = viewModelScope.launch {
        prefsRepo.update { s ->
            val minZ = s.widgetItems.minOfOrNull { it.zIndex } ?: 0f
            s.copy(widgetItems = s.widgetItems.map {
                if (it.id == itemId) it.copy(zIndex = minZ - 1f) else it
            })
        }
    }

    fun refreshPocketLedger() = viewModelScope.launch {
        _pocketLedgerState.value = PocketLedgerRepository.loadSummary(app)
    }

    fun pruneDeadWidgets(
        isValidAppWidgetId: (Int) -> Boolean,
        onDeleteAppWidgetId: (Int) -> Unit
    ) = viewModelScope.launch {
        prefsRepo.update { s ->
            val kept = mutableListOf<WidgetStackItem>()
            var pruned = false
            for (item in s.widgetItems) {
                if (item.kind == WidgetItemKind.APP_WIDGET) {
                    val id = item.appWidgetId
                    if (id == null || !isValidAppWidgetId(id)) {
                        if (id != null) onDeleteAppWidgetId(id)
                        pruned = true
                    } else {
                        kept.add(item)
                    }
                } else {
                    kept.add(item)
                }
            }
            if (pruned) s.copy(widgetItems = kept) else s
        }
    }

    fun moveWidgetItem(itemId: String, delta: Int) = viewModelScope.launch {
        prefsRepo.update { s ->
            val list = s.widgetItems.toMutableList()
            val index = list.indexOfFirst { it.id == itemId }
            val target = (index + delta).coerceIn(0, list.lastIndex)
            if (index == -1 || target == index) return@update s
            val moved = list.removeAt(index)
            list.add(target, moved)
            s.copy(widgetItems = list)
        }
    }

    // --- Header Customization ---
    fun updateHeader(transform: (HeaderCustomization) -> HeaderCustomization) = viewModelScope.launch {
        prefsRepo.update { s -> s.copy(header = transform(s.header)) }
        refreshHeaderTelemetry()
    }

    // --- Wallpaper ---
    fun applyLauncherWallpaperFromUri(uri: Uri) = viewModelScope.launch {
        WallpaperStorageHelper.saveLauncherWallpaper(app, uri)
            .onSuccess { version ->
                _customWallpaperBitmap.value = WallpaperStorageHelper.loadCustomWallpaperBitmap(app)
                prefsRepo.update {
                    it.copy(
                        useCustomWallpaper = true,
                        customWallpaperVersion = version,
                        showWallpaperBehindHome = true
                    )
                }
                _messages.tryEmit("Wallpaper applied inside Pranav Launcher")
            }
            .onFailure { err ->
                _messages.tryEmit("Wallpaper failed: ${err.localizedMessage ?: "unknown error"}")
            }
    }

    fun setSystemWallpaperFromUri(uri: Uri) = viewModelScope.launch {
        WallpaperStorageHelper.setSystemHomeWallpaper(app, uri)
            .onSuccess {
                prefsRepo.update { it.copy(showWallpaperBehindHome = true) }
                _messages.tryEmit("System home screen wallpaper updated")
            }
            .onFailure { err ->
                _messages.tryEmit("Failed to set system wallpaper: ${err.localizedMessage ?: "error"}")
            }
    }

    fun resetCustomWallpaper() = viewModelScope.launch {
        WallpaperStorageHelper.clearCustomWallpaper(app)
        _customWallpaperBitmap.value = null
        prefsRepo.update {
            it.copy(
                useCustomWallpaper = false,
                customWallpaperVersion = 0L,
                wallpaperDimAlpha = 0.35f,
                wallpaperBlurDp = 0f
            )
        }
        _messages.tryEmit("Reset to system default wallpaper")
    }

    fun setWallpaperDimAlpha(alpha: Float) = viewModelScope.launch {
        prefsRepo.update { it.copy(wallpaperDimAlpha = alpha.coerceIn(0f, 0.8f)) }
    }

    fun setWallpaperBlurDp(dp: Float) = viewModelScope.launch {
        prefsRepo.update { it.copy(wallpaperBlurDp = dp.coerceIn(0f, 25f)) }
    }

    fun setShowWallpaperBehindHome(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showWallpaperBehindHome = enabled) }
    }

    // --- General Settings ---
    fun setThemeMode(mode: LauncherThemeMode) = viewModelScope.launch {
        prefsRepo.update { it.copy(themeMode = mode) }
    }

    fun setIconStyle(style: IconStyle) = viewModelScope.launch {
        prefsRepo.update { it.copy(iconStyle = style) }
    }

    fun setIconShape(shape: IconShapeStyle) = viewModelScope.launch {
        prefsRepo.update { it.copy(iconShape = shape) }
    }

    fun setIconSizeDp(dp: Int) = viewModelScope.launch {
        prefsRepo.update { it.copy(iconSizeDp = dp.coerceIn(24, 56)) }
    }

    fun setShowFavoriteIcons(show: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showFavoriteIcons = show) }
    }

    fun setSelectedIconPack(packageName: String?) = viewModelScope.launch {
        appRepo.clearAllIcons()
        iconPackManager.ensureLoaded(packageName)
        prefsRepo.update { it.copy(selectedIconPackPackage = packageName) }
        _iconCacheVersion.value += 1
        _messages.tryEmit(if (packageName == null) "Using default system icons" else "Icon pack applied")
    }

    fun setFontScale(scale: Float) = viewModelScope.launch {
        prefsRepo.update { it.copy(fontScale = scale.coerceIn(0.85f, 1.35f)) }
    }

    fun setListSpacingDp(dp: Int) = viewModelScope.launch {
        prefsRepo.update { it.copy(listSpacingDp = dp.coerceIn(0, 20)) }
    }

    fun setTopWidgetPaddingDp(dp: Int) = viewModelScope.launch {
        prefsRepo.update { it.copy(topWidgetPaddingDp = dp.coerceIn(0, 96)) }
    }

    fun setLeftHandedMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(leftHandedMode = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setSwipeUpForSearch(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(swipeUpForSearch = enabled) }
    }

    fun setAutoLaunchSingleMatch(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(autoLaunchSingleMatch = enabled) }
    }

    // --- Backup & Restore ---
    fun exportBackup(context: Context, uri: Uri) = viewModelScope.launch {
        val json = prefsRepo.exportJson(uiState.value.settings)
        BackupManager.writeBackupToUri(context, uri, json)
            .onSuccess { _messages.tryEmit("Backup exported successfully") }
            .onFailure { _messages.tryEmit("Export failed: ${it.localizedMessage ?: "unknown error"}") }
    }

    fun importBackup(context: Context, uri: Uri) = viewModelScope.launch {
        val rawJson = BackupManager.readBackupFromUri(context, uri).getOrElse {
            _messages.tryEmit("Restore failed: ${it.localizedMessage ?: "could not read file"}")
            return@launch
        }
        val parsed = prefsRepo.parseBackupJson(rawJson).getOrElse {
            _messages.tryEmit("Invalid backup JSON: ${it.localizedMessage ?: "parse error"}")
            return@launch
        }
        val merged = BackupManager.mergeRestoredSettings(parsed.settings, uiState.value.settings)
        prefsRepo.replaceAll(merged)
        appRepo.clearAllIcons()
        _iconCacheVersion.value += 1
        refreshApps(debounceMs = 0L)
        refreshHeaderTelemetry()
        _messages.tryEmit("Backup restored (layout, names, folders & settings)")
    }

    private fun fuzzyMatchScore(entry: AppEntry, queryLower: String, useRaw: Boolean): Int {
        val target = if (useRaw) entry.normalizedRaw else entry.normalizedDisplay
        if (queryLower.isEmpty()) return 1
        if (target == queryLower) return 1000
        if (target.startsWith(queryLower)) return 700 + (50 - (target.length - queryLower.length).coerceAtMost(50))

        if (!useRaw) {
            if (entry.displayWords.any { it.startsWith(queryLower) }) return 550
            if (entry.displayInitials.contains(queryLower)) return 500
        } else {
            val words = target.split(' ', '-', '_', '.')
            if (words.any { it.startsWith(queryLower) }) return 540
            val initials = words.mapNotNull { it.firstOrNull() }.joinToString("")
            if (initials.contains(queryLower)) return 490
        }

        val substringIdx = target.indexOf(queryLower)
        if (substringIdx >= 0) return 350 - substringIdx.coerceAtMost(40)

        var ti = 0
        var qi = 0
        var bonus = 0
        while (ti < target.length && qi < queryLower.length) {
            if (target[ti] == queryLower[qi]) {
                if (ti == 0 || target[ti - 1] == ' ') bonus += 15
                qi++
            }
            ti++
        }
        return if (qi == queryLower.length) 120 + bonus - (target.length - queryLower.length).coerceAtMost(60) else 0
    }
}
