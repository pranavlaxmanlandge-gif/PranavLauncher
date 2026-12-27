package com.pranav.launcher.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BackupManager {

    suspend fun writeBackupToUri(
        context: Context,
        uri: Uri,
        jsonContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open destination file")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(jsonContent)
            }
        }
    }

    suspend fun readBackupFromUri(
        context: Context,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open selected backup file")
            stream.bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readText()
            }
        }
    }

    /**
     * Keeps all launcher preferences, favorites, folders, hidden apps, custom names, notes,
     * counter, and built-in widget cards. System Android AppWidget bindings (appWidgetId)
     * belong to the current OS host instance so we preserve currently bound live widgets.
     */
    fun mergeRestoredSettings(
        restored: LauncherSettings,
        current: LauncherSettings
    ): LauncherSettings {
        val currentLiveAppWidgets = current.widgetItems.filter { it.kind == WidgetItemKind.APP_WIDGET }
        val restoredBuiltIns = restored.widgetItems.filter { it.kind == WidgetItemKind.BUILT_IN }
        val mergedWidgets = if (restoredBuiltIns.isEmpty() && currentLiveAppWidgets.isEmpty()) {
            defaultWidgetStack()
        } else {
            restoredBuiltIns + currentLiveAppWidgets
        }
        return restored.copy(
            favorites = restored.favorites.distinct().take(MAX_FAVORITES),
            fontScale = restored.fontScale.coerceIn(0.85f, 1.35f),
            listSpacingDp = restored.listSpacingDp.coerceIn(0, 20),
            topWidgetPaddingDp = restored.topWidgetPaddingDp.coerceIn(0, 96),
            widgetItems = mergedWidgets,
            hasSeededFavorites = true
        )
    }
}
