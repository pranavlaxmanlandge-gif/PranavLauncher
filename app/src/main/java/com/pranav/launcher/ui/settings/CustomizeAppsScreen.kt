package com.pranav.launcher.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.CustomIconStorageHelper
import com.pranav.launcher.data.IconPackInfo
import com.pranav.launcher.data.IconPackManager
import com.pranav.launcher.data.IconShapeStyle
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.LauncherSettings
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun CustomizeAppsScreen(
    allApps: List<AppEntry>,
    settings: LauncherSettings,
    installedIconPacks: List<IconPackInfo>,
    cacheVersion: Int,
    appRepository: AppRepository,
    iconPackManager: IconPackManager,
    onIconPackSelected: (String?) -> Unit,
    onRefreshIconPacks: () -> Unit,
    onIconStyleSelected: (IconStyle) -> Unit,
    onIconShapeSelected: (IconShapeStyle) -> Unit,
    onIconSizeChange: (Int) -> Unit,
    onShowFavoriteIconsChange: (Boolean) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onCustomIconSaved: (AppEntry, String) -> Unit,
    onSetCustomIconFromPack: (AppEntry, String) -> Unit,
    onResetCustomIcon: (AppEntry) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<AppEntry?>(null) }
    var pendingIconAppKey by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredApps = remember(allApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allApps
        else allApps.filter { it.normalizedDisplay.contains(q) || it.normalizedRaw.contains(q) }
    }

    // Immediately copy/decode the selected URI on Dispatchers.IO inside the callback
    // using the Activity context so the temporary read grant stays valid on Vivo / OriginOS 6.
    fun handlePickedIconUri(uri: Uri?) {
        val target = editingApp ?: pendingIconAppKey?.let { key -> allApps.firstOrNull { it.key == key } }
        pendingIconAppKey = null
        if (uri == null) return
        if (target == null) {
            Toast.makeText(context, "Icon failed: No target app selected", Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            val result = CustomIconStorageHelper.saveCustomIcon(context, target.packageName, uri)
            result.onSuccess { path ->
                onCustomIconSaved(target, path)
            }.onFailure { err ->
                val msg = CustomIconStorageHelper.formatError(err)
                Log.e("CustomizeAppsScreen", "Custom icon save failed: $msg", err)
                Toast.makeText(context, "Icon failed — $msg", Toast.LENGTH_LONG).show()
            }
        }
    }

    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        handlePickedIconUri(uri)
    }

    val fallbackGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        handlePickedIconUri(uri)
    }

    fun launchFallbackGalleryPicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            fallbackGetContentLauncher.launch(Intent.createChooser(intent, "Select icon image"))
        }.onFailure { err ->
            val msg = CustomIconStorageHelper.formatError(err)
            Log.e("CustomizeAppsScreen", "Fallback picker failed: $msg", err)
            Toast.makeText(context, "No gallery picker available — $msg", Toast.LENGTH_LONG).show()
        }
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text("Customize Apps", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text("Name, custom icon, shape & global icon pack", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Global App Icon Controls
            item(key = "global_icon_controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onShowFavoriteIconsChange(!settings.showFavoriteIcons) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show icons on Favorites", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            Text("Hide for ultra-minimal text-only Home", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                        Switch(checked = settings.showFavoriteIcons, onCheckedChange = onShowFavoriteIconsChange)
                    }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                    // Icon Style
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Icon style", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconStyle.entries.forEach { style ->
                                SelectChip(style.displayName, settings.iconStyle == style) { onIconStyleSelected(style) }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                    // Icon Shape
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Icon shape", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconShapeStyle.entries.forEach { shape ->
                                SelectChip(shape.displayName, settings.iconShape == shape) { onIconShapeSelected(shape) }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                    // Icon Size slider
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Icon size", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("${settings.iconSizeDp} dp", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                        Slider(
                            value = settings.iconSizeDp.toFloat(),
                            onValueChange = { onIconSizeChange(it.roundToInt()) },
                            valueRange = 24f..56f
                        )
                    }

                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                    // Third-Party Icon Pack Selector
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Icon pack", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRefreshIconPacks() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = palette.accent, modifier = Modifier.size(13.dp))
                                Text("Rescan", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectChip("Default", settings.selectedIconPackPackage.isNullOrBlank()) {
                                onIconPackSelected(null)
                            }
                            installedIconPacks.forEach { pack ->
                                SelectChip(pack.label, settings.selectedIconPackPackage == pack.packageName) {
                                    onIconPackSelected(pack.packageName)
                                }
                            }
                        }
                    }
                }
            }

            // Search bar for apps
            item(key = "app_search_field") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search apps to customize…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            Box(
                                modifier = Modifier.clip(CircleShape).clickable { searchQuery = "" }.padding(6.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredApps, key = { it.key }) { app ->
                val hasCustomDrawable = settings.customIconPackDrawables.containsKey(app.key)
                val isCustomized = app.isCustomized || hasCustomDrawable
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .clickable { editingApp = app }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconView(
                        entry = app,
                        appRepository = appRepository,
                        iconStyle = IconStyle.ROUNDED_ICON,
                        iconShape = settings.iconShape,
                        iconPackPackage = settings.selectedIconPackPackage,
                        customPackDrawable = settings.customIconPackDrawables[app.key],
                        cacheVersion = cacheVersion,
                        size = 40.dp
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
                        if (app.customLabel != null) {
                            Text(
                                text = "Original: ${app.rawLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isCustomized) {
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accent.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }

    // Per-app Customization Dialog
    val targetApp = editingApp
    if (targetApp != null) {
        var nameDraft by remember(targetApp.key) { mutableStateOf(targetApp.displayName) }
        var showPackPicker by remember { mutableStateOf(false) }
        val activePack = settings.selectedIconPackPackage

        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppIconView(
                        entry = targetApp,
                        appRepository = appRepository,
                        iconStyle = IconStyle.ROUNDED_ICON,
                        iconShape = settings.iconShape,
                        iconPackPackage = activePack,
                        customPackDrawable = settings.customIconPackDrawables[targetApp.key],
                        cacheVersion = cacheVersion,
                        size = 38.dp
                    )
                    Text(targetApp.rawLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Custom app name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (targetApp.customLabel != null) {
                        TextButton(onClick = {
                            nameDraft = targetApp.rawLabel
                            onRenameApp(targetApp.key, "")
                        }) {
                            Text("Reset Name")
                        }
                    }
                    HorizontalDivider(color = palette.hairline)
                    Text("CUSTOM ICON", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Button(
                        onClick = {
                            pendingIconAppKey = targetApp.key
                            runCatching {
                                iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }.onFailure {
                                launchFallbackGalleryPicker()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick from Gallery")
                    }
                    TextButton(
                        onClick = {
                            pendingIconAppKey = targetApp.key
                            launchFallbackGalleryPicker()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Try Classic File / Gallery Picker")
                    }
                    if (!activePack.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { showPackPicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick from Icon Pack")
                        }
                    }
                    if (targetApp.customIconPath != null || settings.customIconPackDrawables.containsKey(targetApp.key)) {
                        TextButton(onClick = { onResetCustomIcon(targetApp) }) {
                            Text("Reset Icon")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = nameDraft.trim()
                    if (trimmed != targetApp.displayName) {
                        if (trimmed == targetApp.rawLabel || trimmed.isEmpty()) {
                            onRenameApp(targetApp.key, "")
                        } else {
                            onRenameApp(targetApp.key, trimmed)
                        }
                    }
                    editingApp = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingApp = null }) { Text("Close") }
            }
        )

        if (showPackPicker && !activePack.isNullOrBlank()) {
            var drawables by remember(activePack) { mutableStateOf<List<String>>(emptyList()) }
            LaunchedEffect(activePack) {
                drawables = iconPackManager.getAvailableDrawables(activePack, limit = 180)
            }
            AlertDialog(
                onDismissRequest = { showPackPicker = false },
                title = { Text("Pick icon from pack") },
                text = {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(drawables, key = { it }) { drawableName ->
                            val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = drawableName) {
                                value = withContext(Dispatchers.IO) {
                                    iconPackManager.loadDrawableByName(activePack, drawableName)
                                        ?.let { iconPackManager.drawableToExactBitmap(it, 96).asImageBitmap() }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceElevated)
                                    .clickable {
                                        onSetCustomIconFromPack(targetApp, drawableName)
                                        showPackPicker = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                val img = bmp
                                if (img != null) {
                                    Image(bitmap = img, contentDescription = drawableName, modifier = Modifier.size(40.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPackPicker = false }) { Text("Close") }
                }
            )
        }
    }
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.accent.copy(alpha = 0.2f) else palette.surfaceElevated)
            .border(1.dp, if (selected) palette.accent else palette.hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) palette.accent else palette.textPrimary
        )
    }
}
