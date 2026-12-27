package com.pranav.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.AppShortcutItem
import com.pranav.launcher.data.IconShapeStyle
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.SearchResults
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@Composable
fun SearchOverlay(
    query: String,
    results: SearchResults,
    autoLaunchSingleMatch: Boolean,
    iconStyle: IconStyle,
    iconShape: IconShapeStyle,
    iconPackPackage: String?,
    customPackDrawables: Map<String, String>,
    cacheVersion: Int,
    fontScale: Float,
    appRepository: AppRepository,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenFolder: (AppEntry) -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onLongPressApp: (AppEntry) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var autoLaunchedKey by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Auto-launch the last matching app immediately when exactly 1 app matches (if enabled).
    LaunchedEffect(query, results, autoLaunchSingleMatch) {
        if (!autoLaunchSingleMatch || query.isBlank() || results.calcResult != null) return@LaunchedEffect
        val matchedApps = results.apps + results.hiddenApps
        if (matchedApps.size == 1 && results.query == query.trim()) {
            val soleMatch = matchedApps.first()
            if (autoLaunchedKey != soleMatch.key) {
                autoLaunchedKey = soleMatch.key
                onDismiss()
                onLaunchApp(soleMatch)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background.copy(alpha = 0.98f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = palette.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search apps, folders, shortcuts, math…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = {
                        autoLaunchedKey = null
                        onQueryChange(it)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            when {
                                results.calcResult != null -> {
                                    DeviceSystemHelper.copyToClipboard(context, "Calculation", results.calcResult)
                                }
                                results.apps.isNotEmpty() -> {
                                    onDismiss()
                                    onLaunchApp(results.apps.first())
                                }
                                results.hiddenApps.isNotEmpty() -> {
                                    onDismiss()
                                    onLaunchApp(results.hiddenApps.first())
                                }
                                results.shortcuts.isNotEmpty() -> {
                                    onDismiss()
                                    onLaunchShortcut(results.shortcuts.first())
                                }
                                query.isNotBlank() -> {
                                    DeviceSystemHelper.openWebSearch(context, query)
                                    onDismiss()
                                }
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        if (query.isNotEmpty()) {
                            autoLaunchedKey = null
                            onQueryChange("")
                        } else {
                            onDismiss()
                        }
                    }
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = if (query.isNotEmpty()) "Clear" else "Close search",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        val calcResult = results.calcResult
        if (calcResult != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .clickable { DeviceSystemHelper.copyToClipboard(context, "Calculation", calcResult) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = "Calculator result",
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "= $calcResult",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Tap to copy result",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (results.folders.isNotEmpty() && query.isNotBlank()) {
                item(key = "sec_folders", contentType = "section") {
                    SearchSectionLabel("POP-UP FOLDERS")
                }
                items(results.folders, key = { "folder_${it.key}" }, contentType = { "folder" }) { folderAnchor ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenFolder(folderAnchor) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "${folderAnchor.displayName} folder",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = (16f * fontScale).sp),
                            color = palette.textPrimary
                        )
                    }
                }
            }

            if (results.shortcuts.isNotEmpty()) {
                item(key = "sec_shortcuts", contentType = "section") {
                    SearchSectionLabel("SHORTCUTS")
                }
                items(results.shortcuts, key = { "sc_${it.key}" }, contentType = { "shortcut" }) { shortcut ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onDismiss()
                                onLaunchShortcut(shortcut)
                            }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = shortcut.displayLabel,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = (16f * fontScale).sp),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = shortcut.appLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }

            if (results.apps.isNotEmpty()) {
                if (query.isNotBlank() && (results.folders.isNotEmpty() || results.shortcuts.isNotEmpty())) {
                    item(key = "sec_apps", contentType = "section") {
                        SearchSectionLabel("APPS")
                    }
                }
                items(results.apps, key = { "app_${it.key}" }, contentType = { "search_app" }) { app ->
                    SearchAppRow(
                        entry = app,
                        appRepository = appRepository,
                        iconStyle = iconStyle,
                        iconShape = iconShape,
                        iconPackPackage = iconPackPackage,
                        customPackDrawable = customPackDrawables[app.key],
                        cacheVersion = cacheVersion,
                        fontScale = fontScale,
                        isHidden = false,
                        onClick = {
                            onDismiss()
                            onLaunchApp(app)
                        },
                        onLongClick = { onLongPressApp(app) }
                    )
                }
            }

            if (results.hiddenApps.isNotEmpty()) {
                item(key = "sec_hidden", contentType = "section") {
                    SearchSectionLabel("HIDDEN APPS")
                }
                items(results.hiddenApps, key = { "hidden_${it.key}" }, contentType = { "hidden_app" }) { app ->
                    SearchAppRow(
                        entry = app,
                        appRepository = appRepository,
                        iconStyle = iconStyle,
                        iconShape = iconShape,
                        iconPackPackage = iconPackPackage,
                        customPackDrawable = customPackDrawables[app.key],
                        cacheVersion = cacheVersion,
                        fontScale = fontScale,
                        isHidden = true,
                        onClick = {
                            onDismiss()
                            onLaunchApp(app)
                        },
                        onLongClick = { onLongPressApp(app) }
                    )
                }
            }

            if (query.isNotBlank() && calcResult == null) {
                item(key = "web_search_fallback", contentType = "web") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                            .clickable {
                                DeviceSystemHelper.openWebSearch(context, query)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Search the web for \"$query\"",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Opens your default browser",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionLabel(text: String) {
    val palette = LocalLauncherPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = palette.textMuted,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchAppRow(
    entry: AppEntry,
    appRepository: AppRepository,
    iconStyle: IconStyle,
    iconShape: IconShapeStyle,
    iconPackPackage: String?,
    customPackDrawable: String?,
    cacheVersion: Int,
    fontScale: Float,
    isHidden: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconView(
            entry = entry,
            appRepository = appRepository,
            iconStyle = iconStyle,
            iconShape = iconShape,
            iconPackPackage = iconPackPackage,
            customPackDrawable = customPackDrawable,
            cacheVersion = cacheVersion,
            size = 36.dp
        )
        if (iconStyle != IconStyle.TEXT_ONLY) {
            Spacer(modifier = Modifier.width(14.dp))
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
            if (isHidden) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = "Hidden app",
                    tint = palette.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
