package com.pranav.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.AppShortcutItem
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.NotificationPreview
import com.pranav.launcher.data.ShortcutRepository
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PopupFolderSheet(
    anchorApp: AppEntry,
    folderApps: List<AppEntry>,
    allVisibleApps: List<AppEntry>,
    isFavorite: Boolean,
    notification: NotificationPreview?,
    notificationsByPkg: Map<String, NotificationPreview>,
    iconStyle: IconStyle,
    iconPackPackage: String?,
    appRepository: AppRepository,
    shortcutRepository: ShortcutRepository,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onOpenNotification: (NotificationPreview, AppEntry) -> Unit,
    onDismissNotification: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onRenameApp: (String) -> Unit,
    onHideApp: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onToggleFolderMember: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showRenameDialog by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var editingFolderMembers by remember { mutableStateOf(false) }

    val shortcuts by produceState<List<AppShortcutItem>>(
        initialValue = emptyList(),
        key1 = anchorApp.packageName
    ) {
        value = shortcutRepository.getShortcutsForPackage(anchorApp.packageName, anchorApp.displayName, limit = 5)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Anchor app header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onDismiss()
                        onLaunchApp(anchorApp)
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconView(
                    entry = anchorApp,
                    appRepository = appRepository,
                    iconStyle = iconStyle,
                    iconPackPackage = iconPackPackage,
                    size = 46.dp,
                    hasNotification = notification != null,
                    forceShowIcon = true
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = anchorApp.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (anchorApp.customLabel != null) {
                        Text(
                            text = anchorApp.rawLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "Open",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Inline notification with tap-to-open & dismiss
            if (notification != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onOpenNotification(notification, anchorApp)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = notification.singleLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (notification.isClearable) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onDismissNotification(notification.notificationKey) }
                                .padding(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss notification",
                                tint = palette.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // App Shortcuts from LauncherApps.getShortcuts()
            if (shortcuts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "APP SHORTCUTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                ) {
                    shortcuts.forEachIndexed { idx, shortcut ->
                        val icon by produceState<ImageBitmap?>(initialValue = null, key1 = shortcut.key) {
                            value = shortcutRepository.loadShortcutIcon(shortcut, 64)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onLaunchShortcut(shortcut)
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val img = icon
                            if (img != null) {
                                Image(
                                    bitmap = img,
                                    contentDescription = shortcut.displayLabel,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = shortcut.displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (idx < shortcuts.lastIndex) {
                            HorizontalDivider(
                                color = palette.hairline,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = palette.hairline)
            Spacer(modifier = Modifier.height(12.dp))

            // Pop-up Folder grouped apps section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (folderApps.isEmpty()) "POP-UP FOLDER" else "POP-UP FOLDER (${folderApps.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (folderApps.isNotEmpty()) {
                        Text(
                            text = if (editingFolderMembers) "Done" else "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { editingFolderMembers = !editingFolderMembers }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showFolderPicker = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add apps to folder",
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (folderApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .clickable { showFolderPicker = true }
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Group related apps here for quick swipe-right access",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                ) {
                    folderApps.forEachIndexed { index, app ->
                        val appNotif = notificationsByPkg[app.packageName]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (editingFolderMembers) {
                                        onToggleFolderMember(app.key)
                                    } else {
                                        onDismiss()
                                        onLaunchApp(app)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconView(
                                entry = app,
                                appRepository = appRepository,
                                iconStyle = iconStyle,
                                iconPackPackage = iconPackPackage,
                                size = 34.dp,
                                hasNotification = appNotif != null,
                                forceShowIcon = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (appNotif != null) {
                                    Text(
                                        text = appNotif.singleLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (editingFolderMembers) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove from folder",
                                    tint = palette.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (index < folderApps.lastIndex) {
                            HorizontalDivider(
                                color = palette.hairline,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "QUICK ACTIONS",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutTile(
                    icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    label = if (isFavorite) "Unfavorite" else "Favorite",
                    onClick = {
                        onToggleFavorite()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                ShortcutTile(
                    icon = Icons.Rounded.Edit,
                    label = "Rename",
                    onClick = { showRenameDialog = true },
                    modifier = Modifier.weight(1f)
                )
                ShortcutTile(
                    icon = Icons.Rounded.CreateNewFolder,
                    label = "Folder",
                    onClick = { showFolderPicker = true },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutTile(
                    icon = Icons.Rounded.VisibilityOff,
                    label = "Hide",
                    onClick = {
                        onHideApp()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                ShortcutTile(
                    icon = Icons.Rounded.Info,
                    label = "App Info",
                    onClick = {
                        onDismiss()
                        onAppInfo()
                    },
                    modifier = Modifier.weight(1f)
                )
                ShortcutTile(
                    icon = Icons.Rounded.Delete,
                    label = "Uninstall",
                    tintDanger = true,
                    onClick = {
                        onDismiss()
                        onUninstall()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showRenameDialog) {
        var nameDraft by remember(anchorApp.key) { mutableStateOf(anchorApp.displayName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        singleLine = true,
                        label = { Text("Display label") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Original: ${anchorApp.rawLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameApp(nameDraft)
                        showRenameDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (anchorApp.customLabel != null) {
                        TextButton(
                            onClick = {
                                onRenameApp("")
                                showRenameDialog = false
                            }
                        ) {
                            Text("Reset")
                        }
                    }
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (showFolderPicker) {
        val currentMemberKeys = remember(folderApps) { folderApps.map { it.key }.toSet() }
        var searchQuery by remember { mutableStateOf("") }
        val candidates = remember(allVisibleApps, anchorApp.key, searchQuery) {
            allVisibleApps
                .filter { it.key != anchorApp.key }
                .filter {
                    searchQuery.isBlank() ||
                        it.normalizedDisplay.contains(searchQuery.lowercase()) ||
                        it.normalizedRaw.contains(searchQuery.lowercase())
                }
        }

        AlertDialog(
            onDismissRequest = { showFolderPicker = false },
            title = { Text("Folder for ${anchorApp.displayName}") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter apps…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(candidates, key = { it.key }) { app ->
                            val selected = app.key in currentMemberKeys
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleFolderMember(app.key) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = selected,
                                    onCheckedChange = { onToggleFolderMember(app.key) }
                                )
                                AppIconView(
                                    entry = app,
                                    appRepository = appRepository,
                                    iconStyle = IconStyle.ROUNDED_ICON,
                                    iconPackPackage = iconPackPackage,
                                    size = 30.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFolderPicker = false }) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun ShortcutTile(
    icon: ImageVector,
    label: String,
    tintDanger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val tint = if (tintDanger) palette.danger else palette.textPrimary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
