package com.pranav.launcher

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.AppShortcutItem
import com.pranav.launcher.data.BackupManager
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.Calculator
import com.pranav.launcher.data.CalendarHelper
import com.pranav.launcher.data.HeaderEventInfo
import com.pranav.launcher.data.IconPackInfo
import com.pranav.launcher.data.IconPackManager
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.LauncherSettings
import com.pranav.launcher.data.LauncherThemeMode
import com.pranav.launcher.data.MediaPlaybackState
import com.pranav.launcher.data.NotificationPreview
import com.pranav.launcher.data.PreferencesRepository
import com.pranav.launcher.data.SearchResults
import com.pranav.launcher.data.ShortcutRepository
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.service.MediaControllerMonitor
import com.pranav.launcher.service.PranavNotificationListenerService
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
    val notifications: Map<String, NotificationPreview> = emptyMap(),
    val headerEvent: HeaderEventInfo? = null,
    val mediaPlayback: MediaPlaybackState = MediaPlaybackState(),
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
    private val _headerEvent = MutableStateFlow<HeaderEventInfo?>(null)
    private val _allShortcuts = MutableStateFlow<List<AppShortcutItem>>(emptyList())
    private val _installedIconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private val _searchQuery = MutableStateFlow("")

    val installedIconPacks: StateFlow<List<IconPackInfo>> = _installedIconPacks.asStateFlow()
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private var refreshJob: Job? = null

    val uiState: StateFlow<LauncherUiState> = combine(
        prefsRepo.settingsFlow,
        _rawInstalledApps,
        PranavNotificationListenerService.previews,
        _headerEvent,
        MediaControllerMonitor.playbackState
    ) { settings, rawApps, notifications, headerEvent, media ->
        val renamedApps = rawApps.map { entry ->
            val custom = settings.customNames[entry.key]
            if (custom != entry.customLabel) entry.copy(customLabel = custom) else entry
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })

        val byKey = renamedApps.associateBy { it.key }
        val hidden = renamedApps.filter { it.key in settings.hiddenApps }
        val visible = renamedApps.filter { it.key !in settings.hiddenApps }
        val favorites = settings.favorites.mapNotNull { key ->
            val entry = byKey[key]
            if (entry != null && entry.key !in settings.hiddenApps) entry else null
        }

        val groupedMap = linkedMapOf<Char, MutableList<AppEntry>>()
        for (entry in visible) {
            groupedMap.getOrPut(entry.sectionLetter) { mutableListOf() }.add(entry)
        }
        val orderedSections = groupedMap.entries
            .sortedWith(compareBy({ if (it.key == '#') 1 else 0 }, { it.key }))
            .map { it.key to it.value.toList() }

        val letters = buildList {
            add('★')
            orderedSections.forEach { add(it.first) }
        }

        LauncherUiState(
            settings = settings,
            allApps = renamedApps,
            visibleApps = visible,
            favoriteApps = favorites,
            hiddenAppsList = hidden,
            groupedByLetter = orderedSections,
            availableLetters = letters,
            appsByKey = byKey,
            notifications = if (settings.showNotifications) notifications else emptyMap(),
            headerEvent = if (settings.showNextEvent) headerEvent else null,
            mediaPlayback = if (settings.showMediaWidget) media else MediaPlaybackState(isPlaying = false),
            isLoadingApps = _isLoading.value
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LauncherUiState()
        )

    /** Universal fuzzy search executed completely off the main thread on Dispatchers.Default. */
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
                folders = state.favoriteApps.filter { state.settings.popupFolders[it.key]?.isNotEmpty() == true },
                shortcuts = emptyList()
            )
        }

        val ql = q.lowercase()
        val matchedVisible = state.visibleApps
            .mapNotNull { entry ->
                val s = maxOf(fuzzyMatchScore(entry, ql, useRaw = false), fuzzyMatchScore(entry, ql, useRaw = true) - 1)
                if (s > 0) entry to s else null
            }
            .sortedWith(compareByDescending<Pair<AppEntry, Int>> { it.second }.thenBy { it.first.normalizedDisplay })
            .map { it.first }

        val matchedHidden = state.hiddenAppsList
            .mapNotNull { entry ->
                val s = maxOf(fuzzyMatchScore(entry, ql, useRaw = false), fuzzyMatchScore(entry, ql, useRaw = true) - 1)
                if (s > 0) entry to s else null
            }
            .sortedWith(compareByDescending<Pair<AppEntry, Int>> { it.second }.thenBy { it.first.normalizedDisplay })
            .map { it.first }

        val folderAnchorKeys = state.settings.popupFolders.filterValues { it.isNotEmpty() }.keys
        val matchedFolders = folderAnchorKeys
            .mapNotNull { key -> state.appsByKey[key] }
            .filter { it.key !in state.settings.hiddenApps }
            .mapNotNull { entry ->
                val s = fuzzyMatchScore(entry, ql, useRaw = false)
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
        refreshHeaderEvent()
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
            val apps = appRepo.loadInstalledApps(currentSettings.customNames)
            _rawInstalledApps.value = apps
            _isLoading.value = false

            // Seed helpful default favorites once on first launch
            prefsRepo.update { settings ->
                if (!settings.hasSeededFavorites && settings.favorites.isEmpty() && apps.isNotEmpty()) {
                    settings.copy(
                        favorites = appRepo.pickDefaultFavorites(apps),
                        hasSeededFavorites = true
                    )
                } else {
                    settings
                }
            }

            // Pre-warm favorite + first screen icons off the main thread for instant 120Hz scrolling
            val iconPx = (42f * app.resources.displayMetrics.density).toInt().coerceIn(64, 168)
            val warmup = (apps.filter { it.key in currentSettings.favorites } + apps.take(18)).distinctBy { it.key }
            launch(Dispatchers.IO) {
                appRepo.prewarmIcons(warmup, currentSettings.selectedIconPackPackage, iconPx)
            }
            // Refresh cached shortcuts & icon packs in background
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

    fun refreshHeaderEvent() {
        viewModelScope.launch {
            val use24h = uiState.value.settings.use24HourClock
            _headerEvent.value = CalendarHelper.loadNextHeaderEvent(app, use24h)
        }
    }

    suspend fun loadShortcutsForApp(entry: AppEntry): List<AppShortcutItem> =
        shortcutRepo.getShortcutsForPackage(entry.packageName, entry.displayName, limit = 5)

    fun launchShortcut(shortcut: AppShortcutItem) {
        val ok = shortcutRepo.startShortcut(shortcut)
        if (!ok) {
            _messages.tryEmit("Could not open shortcut")
        }
    }

    fun launchApp(entry: AppEntry) {
        val ok = appRepo.launchApp(entry)
        if (!ok) {
            _messages.tryEmit("Unable to launch ${entry.displayName}")
        }
    }

    fun openNotification(preview: NotificationPreview, fallbackApp: AppEntry?) {
        val opened = PranavNotificationListenerService.openNotification(preview)
        if (!opened && fallbackApp != null) {
            launchApp(fallbackApp)
        }
    }

    fun dismissNotification(notificationKey: String) {
        PranavNotificationListenerService.dismissNotification(notificationKey)
    }

    fun openAppInfo(packageName: String) = appRepo.openAppInfo(packageName)
    fun uninstallApp(packageName: String) = appRepo.uninstallApp(packageName)

    // --- Favorites ---
    fun toggleFavorite(appKey: String) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val list = s.favorites.toMutableList()
                if (appKey in list) {
                    list.remove(appKey)
                    _messages.tryEmit("Removed from favorites")
                } else {
                    list.add(appKey)
                    _messages.tryEmit("Added to favorites")
                }
                s.copy(favorites = list)
            }
        }
    }

    fun reorderFavorites(newOrderKeys: List<String>) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(favorites = newOrderKeys) }
        }
    }

    // --- Rename & Hide ---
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

    fun setAppHidden(appKey: String, hidden: Boolean) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val updatedHidden = s.hiddenApps.toMutableSet()
                val updatedFavs = s.favorites.toMutableList()
                if (hidden) {
                    updatedHidden.add(appKey)
                    updatedFavs.remove(appKey)
                    _messages.tryEmit("App hidden (still searchable & in Settings)")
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

    // --- Widget Stack Management ---
    fun addBuiltInWidget(type: BuiltInWidgetType) = viewModelScope.launch {
        prefsRepo.update { s ->
            val exists = s.widgetItems.any { it.kind == WidgetItemKind.BUILT_IN && it.builtInType == type }
            if (exists) {
                _messages.tryEmit("${type.displayName} is already in the stack")
                s
            } else {
                val item = WidgetStackItem(
                    id = "builtin_${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                    kind = WidgetItemKind.BUILT_IN,
                    builtInType = type,
                    label = type.displayName,
                    heightDp = if (type == BuiltInWidgetType.QUICK_NOTE) 136 else 128
                )
                _messages.tryEmit("Added ${type.displayName}")
                s.copy(widgetItems = s.widgetItems + item)
            }
        }
    }

    fun addAppWidget(appWidgetId: Int, label: String, suggestedHeightDp: Int) = viewModelScope.launch {
        prefsRepo.update { s ->
            if (s.widgetItems.any { it.appWidgetId == appWidgetId }) return@update s
            val item = WidgetStackItem(
                id = "appwidget_$appWidgetId",
                kind = WidgetItemKind.APP_WIDGET,
                appWidgetId = appWidgetId,
                label = label.ifBlank { "Widget" },
                heightDp = suggestedHeightDp.coerceIn(96, 360)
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
        val clamped = heightDp.coerceIn(80, 420)
        prefsRepo.update { s ->
            s.copy(widgetItems = s.widgetItems.map { if (it.id == itemId) it.copy(heightDp = clamped) else it })
        }
    }

    /** Validates every saved APP_WIDGET id with AppWidgetManager and prunes dead/uninstalled widgets cleanly. */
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

    // --- Settings ---
    fun setThemeMode(mode: LauncherThemeMode) = viewModelScope.launch {
        prefsRepo.update { it.copy(themeMode = mode) }
    }

    fun setIconStyle(style: IconStyle) = viewModelScope.launch {
        prefsRepo.update { it.copy(iconStyle = style) }
    }

    fun setSelectedIconPack(packageName: String?) = viewModelScope.launch {
        appRepo.clearAllIcons()
        iconPackManager.ensureLoaded(packageName)
        prefsRepo.update { it.copy(selectedIconPackPackage = packageName) }
        val iconPx = (42f * app.resources.displayMetrics.density).toInt().coerceIn(64, 168)
        appRepo.prewarmIcons(uiState.value.favoriteApps + uiState.value.visibleApps.take(18), packageName, iconPx)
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

    fun setShowBattery(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showBattery = enabled) }
    }

    fun setShowNextEvent(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showNextEvent = enabled) }
        if (enabled) refreshHeaderEvent()
    }

    fun setShowMediaWidget(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showMediaWidget = enabled) }
    }

    fun setShowNotifications(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showNotifications = enabled) }
    }

    fun setShowWallpaperBehindHome(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showWallpaperBehindHome = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setUse24HourClock(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(use24HourClock = enabled) }
        refreshHeaderEvent()
    }

    fun setDoubleTapToLock(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(doubleTapToLock = enabled) }
    }

    fun setSwipeDownForShade(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(swipeDownForShade = enabled) }
    }

    fun setSwipeUpForSearch(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(swipeUpForSearch = enabled) }
    }

    fun setUseDeviceAdminLockFallback(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(useDeviceAdminLockFallback = enabled) }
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
        refreshApps(debounceMs = 0L)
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
