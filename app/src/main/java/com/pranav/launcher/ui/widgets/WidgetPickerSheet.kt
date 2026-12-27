package com.pranav.launcher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pranav.launcher.data.BuiltInWidgetType
import com.pranav.launcher.data.WidgetAppGroup
import com.pranav.launcher.data.WidgetItemKind
import com.pranav.launcher.data.WidgetPickerEntry
import com.pranav.launcher.data.WidgetRepository
import com.pranav.launcher.data.WidgetStackItem
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WidgetPickerSheet(
    activity: ComponentActivity,
    widgetRepository: WidgetRepository,
    currentWidgets: List<WidgetStackItem>,
    onPickSystemWidget: (AppWidgetProviderInfo, WidgetPickerEntry) -> Unit,
    onAddBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf("") }
    var groups by remember { mutableStateOf<List<WidgetAppGroup>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        groups = widgetRepository.loadGroupedWidgets()
        isLoading = false
    }

    val filteredGroups = remember(groups, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            groups
        } else {
            groups.mapNotNull { group ->
                val matches = group.widgets.filter { it.normalizedSearch.contains(q) }
                if (matches.isEmpty()) null else group.copy(widgets = matches)
            }
        }
    }

    val presentBuiltIns = remember(currentWidgets) {
        currentWidgets
            .filter { it.kind == WidgetItemKind.BUILT_IN }
            .mapNotNull { it.builtInType }
            .toSet()
    }
    val missingBuiltIns = remember(presentBuiltIns) {
        BuiltInWidgetType.entries.filter { it !in presentBuiltIns }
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
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Add Widget",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Tap any preview to add it to your Widgets panel",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close picker",
                        tint = palette.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Instant search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search widgets by app or name…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { searchQuery = "" }
                                .padding(6.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Built-in minimalist cards section (only when search is empty)
                    if (searchQuery.isBlank() && missingBuiltIns.isNotEmpty()) {
                        item(key = "builtin_section", contentType = "builtin_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "PRANAV MINIMALIST CARDS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    missingBuiltIns.forEach { type ->
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(palette.surfaceElevated)
                                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onAddBuiltInWidget(type)
                                                    onDismiss()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = type.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textPrimary
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }

                    if (filteredGroups.isEmpty()) {
                        item(key = "empty_widgets", contentType = "empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No matching widgets found",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted
                                )
                            }
                        }
                    } else {
                        filteredGroups.forEach { group ->
                            item(key = "grp_${group.packageName}", contentType = "group_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.appLabel,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "${group.widgets.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }

                            items(
                                items = group.widgets,
                                key = { it.key },
                                contentType = { "widget_preview_card" }
                            ) { entry ->
                                WidgetPreviewCard(
                                    activity = activity,
                                    entry = entry,
                                    widgetRepository = widgetRepository,
                                    onClick = {
                                        onDismiss()
                                        onPickSystemWidget(entry.info, entry)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    activity: ComponentActivity,
    entry: WidgetPickerEntry,
    widgetRepository: WidgetRepository,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current

    var previewLayoutFailed by remember(entry.key) { mutableStateOf(false) }

    val previewImage by produceState<ImageBitmap?>(
        initialValue = widgetRepository.getCachedPreview(entry.key),
        key1 = entry.key,
        key2 = previewLayoutFailed
    ) {
        if ((!entry.hasPreviewLayout || previewLayoutFailed) && value == null) {
            value = widgetRepository.loadPreviewImage(entry)
        }
    }

    val fallbackIcon by produceState<ImageBitmap?>(
        initialValue = widgetRepository.getCachedIcon(entry.key),
        key1 = entry.key,
        key2 = previewImage,
        key3 = previewLayoutFailed
    ) {
        if (previewImage == null && (!entry.hasPreviewLayout || previewLayoutFailed) && value == null) {
            value = widgetRepository.loadFallbackIcon(entry)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Real preview stage (1. API 31+ previewLayout -> 2. previewImage -> 3. styled app icon fallback)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.background.copy(alpha = 0.55f))
                .border(1.dp, palette.hairline.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                entry.hasPreviewLayout && !previewLayoutFailed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        factory = { _ ->
                            val container = NonInteractiveFrameLayout(activity).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                            runCatching {
                                val remoteViews = RemoteViews(entry.info.provider.packageName, entry.info.previewLayout)
                                val inflated = remoteViews.apply(activity, container)
                                container.addView(
                                    inflated,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }.onFailure {
                                previewLayoutFailed = true
                            }
                            container
                        }
                    )
                }

                previewImage != null -> {
                    Image(
                        bitmap = previewImage!!,
                        contentDescription = entry.widgetLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }

                fallbackIcon != null -> {
                    val aspectRatio = (entry.gridCols.toFloat() / entry.gridRows.coerceAtLeast(1).toFloat())
                        .coerceIn(0.8f, 3.0f)
                    val frameWidth = (76f * aspectRatio).coerceIn(76f, 200f).dp
                    Box(
                        modifier = Modifier
                            .width(frameWidth)
                            .height(76.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = fallbackIcon!!,
                            contentDescription = entry.widgetLabel,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        // Metadata row: label + grid size badge + optional description
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.widgetLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.gridLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (!entry.description.isNullOrBlank()) {
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** FrameLayout that blocks touch events so previewLayout RemoteViews never intercept picker taps. */
private class NonInteractiveFrameLayout(context: android.content.Context) : FrameLayout(context) {
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true
    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}
