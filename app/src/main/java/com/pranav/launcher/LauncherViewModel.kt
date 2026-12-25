package com.pranav.launcher

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.BackupManager
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.LauncherSettings
import com.pranav.launcher.data.LauncherThemeMode
import com.pranav.launcher.data.NotificationPreview
import com.pranav.launcher.data.PreferencesRepository
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.service.PranavNotificationListenerService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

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
    val isLoadingApps: Boolean = true
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PranavLauncherApp
    private val prefsRepo: PreferencesRepository = app.preferencesRepository
    val appRepo: AppRepository = app.appRepository

    private val _rawInstalledApps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _isLoading = MutableStateFlow(true)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<LauncherUiState> = combine(
        prefsRepo.settingsFlow,
        _rawInstalledApps,
        PranavNotificationListenerService.previews,
        _isLoading
    ) { settings, rawApps, notifications, isLoading ->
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
            isLoadingApps = isLoading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState()
    )

    init {
        refreshApps()
    }

    fun refreshApps(changedPackage: String? = null) {
        viewModelScope.launch {
            if (!changedPackage.isNullOrBlank()) {
                appRepo.clearIconCacheForPackage(changedPackage)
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
        }
    }

    fun launchApp(entry: AppEntry) {
        val ok = appRepo.launchApp(entry)
        if (!ok) {
            _messages.tryEmit("Unable to launch ${entry.displayName}")
        }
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
            prefsRepo.update { s ->
                s.copy(favorites = newOrderKeys)
            }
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
                if (memberKey in members) {
                    members.remove(memberKey)
                } else {
                    members.add(memberKey)
                }
                if (members.isEmpty()) {
                    folders.remove(anchorKey)
                } else {
                    folders[anchorKey] = members
                }
                s.copy(popupFolders = folders)
            }
        }
    }

    fun removeAppFromFolder(anchorKey: String, memberKey: String) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val folders = s.popupFolders.toMutableMap()
                val members = folders[anchorKey].orEmpty().filterNot { it == memberKey }
                if (members.isEmpty()) {
                    folders.remove(anchorKey)
                } else {
                    folders[anchorKey] = members
                }
                s.copy(popupFolders = folders)
            }
        }
    }

    // --- Built-in Widget State ---
    fun updateQuickNote(note: String) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(quickNote = note) }
        }
    }

    fun incrementCounter() {
        viewModelScope.launch {
            prefsRepo.update { it.copy(tapCount = it.tapCount + 1) }
        }
    }

    fun decrementCounter() {
        viewModelScope.launch {
            prefsRepo.update { it.copy(tapCount = (it.tapCount - 1).coerceAtLeast(0)) }
        }
    }

    fun resetCounter() {
        viewModelScope.launch {
            prefsRepo.update { it.copy(tapCount = 0) }
        }
    }

    // --- Widget Stack Management ---
    fun addBuiltInWidget(type: BuiltInWidgetType) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val alreadyExists = s.widgetItems.any {
                    it.kind == WidgetItemKind.BUILT_IN && it.builtInType == type
                }
                if (alreadyExists) {
                    _messages.tryEmit("${type.displayName} is already in the stack")
                    s
                } else {
                    val newItem = WidgetStackItem(
                        id = "builtin_${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                        kind = WidgetItemKind.BUILT_IN,
                        builtInType = type,
                        label = type.displayName,
                        heightDp = if (type == BuiltInWidgetType.QUICK_NOTE) 136 else 128
                    )
                    _messages.tryEmit("Added ${type.displayName}")
                    s.copy(widgetItems = s.widgetItems + newItem)
                }
            }
        }
    }

    fun addAppWidget(appWidgetId: Int, label: String, suggestedHeightDp: Int) {
        viewModelScope.launch {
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
    }

    fun removeWidgetItem(itemId: String, onDeleteAppWidgetId: (Int) -> Unit) {
        viewModelScope.launch {
            prefsRepo.update { s ->
                val target = s.widgetItems.find { it.id == itemId }
                if (target?.kind == WidgetItemKind.APP_WIDGET && target.appWidgetId != null) {
                    onDeleteAppWidgetId(target.appWidgetId)
                }
                s.copy(widgetItems = s.widgetItems.filterNot { it.id == itemId })
            }
        }
    }

    fun resizeWidgetItem(itemId: String, heightDp: Int) {
        val clamped = heightDp.coerceIn(96, 380)
        viewModelScope.launch {
            prefsRepo.update { s ->
                s.copy(
                    widgetItems = s.widgetItems.map {
                        if (it.id == itemId) it.copy(heightDp = clamped) else it
                    }
                )
            }
        }
    }

    fun moveWidgetItem(itemId: String, delta: Int) {
        viewModelScope.launch {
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
    }

    // --- Settings ---
    fun setThemeMode(mode: LauncherThemeMode) = viewModelScope.launch {
        prefsRepo.update { it.copy(themeMode = mode) }
    }

    fun setIconStyle(style: IconStyle) = viewModelScope.launch {
        prefsRepo.update { it.copy(iconStyle = style) }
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

    fun setShowNotifications(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(showNotifications = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setUse24HourClock(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(use24HourClock = enabled) }
    }

    fun setDoubleTapToLock(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(doubleTapToLock = enabled) }
    }

    fun setSwipeDownForShade(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.update { it.copy(swipeDownForShade = enabled) }
    }

    // --- Backup & Restore ---
    fun exportBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            val json = prefsRepo.exportJson(uiState.value.settings)
            val result = BackupManager.writeBackupToUri(context, uri, json)
            result.onSuccess {
                _messages.tryEmit("Backup exported successfully")
            }.onFailure { err ->
                _messages.tryEmit("Export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }

    fun importBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            val rawResult = BackupManager.readBackupFromUri(context, uri)
            val rawJson = rawResult.getOrElse { err ->
                _messages.tryEmit("Restore failed: ${err.localizedMessage ?: "could not read file"}")
                return@launch
            }
            val parsed = prefsRepo.parseBackupJson(rawJson).getOrElse { err ->
                _messages.tryEmit("Invalid backup JSON: ${err.localizedMessage ?: "parse error"}")
                return@launch
            }
            val merged = BackupManager.mergeRestoredSettings(parsed.settings, uiState.value.settings)
            prefsRepo.replaceAll(merged)
            refreshApps()
            _messages.tryEmit("Backup restored (layout, names, folders & settings)")
        }
    }
}
