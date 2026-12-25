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
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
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
import com.pranav.launcher.data.Calculator
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.data.NotificationPreview
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchOverlay(
    allVisibleApps: List<AppEntry>,
    notifications: Map<String, NotificationPreview>,
    iconStyle: IconStyle,
    fontScale: Float,
    appRepository: AppRepository,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val calcResult = remember(query) { Calculator.evaluate(query) }

    val matchedApps = remember(query, allVisibleApps) {
        val q = query.trim()
        if (q.isEmpty()) {
            allVisibleApps
        } else {
            allVisibleApps
                .mapNotNull { entry ->
                    val score = maxOf(
                        fuzzyMatchScore(entry.displayName, q),
                        fuzzyMatchScore(entry.rawLabel, q) - 1
                    )
                    if (score > 0) entry to score else null
                }
                .sortedWith(compareByDescending<Pair<AppEntry, Int>> { it.second }.thenBy { it.first.displayName.lowercase() })
                .map { it.first }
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

        // Search bar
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
                        text = "Search apps or calculate (e.g. 450*12)…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (calcResult != null) {
                                DeviceSystemHelper.copyToClipboard(context, "Calculation", calcResult)
                            } else {
                                matchedApps.firstOrNull()?.let {
                                    onDismiss()
                                    onLaunchApp(it)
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
                        if (query.isNotEmpty()) query = "" else onDismiss()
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

        // Inline calculator result card
        if (calcResult != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .clickable {
                        DeviceSystemHelper.copyToClipboard(context, "Calculation", calcResult)
                    }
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

        Spacer(modifier = Modifier.height(12.dp))

        if (matchedApps.isEmpty() && calcResult == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching apps for \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(
                    items = matchedApps,
                    key = { it.key },
                    contentType = { "search_app" }
                ) { app ->
                    val notif = notifications[app.packageName]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = {
                                    onDismiss()
                                    onLaunchApp(app)
                                },
                                onLongClick = { onLongPressApp(app) }
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconView(
                            entry = app,
                            appRepository = appRepository,
                            iconStyle = iconStyle,
                            size = 36.dp,
                            hasNotification = notif != null
                        )
                        if (iconStyle != IconStyle.TEXT_ONLY || notif != null) {
                            Spacer(modifier = Modifier.width(14.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (17f * fontScale).sp
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (notif != null) {
                                Text(
                                    text = notif.singleLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lightweight fuzzy scorer:
 * - Exact match: 1000
 * - Starts with: 700
 * - Word-start prefix or acronym (e.g. "ytm" -> "YouTube Music"): 500
 * - Substring: 350
 * - Ordered subsequence: 100+
 */
private fun fuzzyMatchScore(targetRaw: String, queryRaw: String): Int {
    val target = targetRaw.lowercase()
    val query = queryRaw.lowercase()
    if (query.isEmpty()) return 1
    if (target == query) return 1000
    if (target.startsWith(query)) return 700 + (50 - (target.length - query.length).coerceAtMost(50))

    val words = target.split(' ', '-', '_', '.')
    if (words.any { it.startsWith(query) }) return 550

    // Acronym / initials match
    val initials = words.mapNotNull { it.firstOrNull() }.joinToString("")
    if (initials.contains(query)) return 500

    val substringIdx = target.indexOf(query)
    if (substringIdx >= 0) return 350 - substringIdx.coerceAtMost(40)

    // Subsequence fuzzy match
    var ti = 0
    var qi = 0
    var bonus = 0
    while (ti < target.length && qi < query.length) {
        if (target[ti] == query[qi]) {
            if (ti == 0 || target[ti - 1] == ' ') bonus += 15
            qi++
        }
        ti++
    }
    return if (qi == query.length) 120 + bonus - (target.length - query.length).coerceAtMost(60) else 0
}
