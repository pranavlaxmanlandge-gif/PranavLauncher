package com.pranav.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pranav.launcher.ui.theme.LocalLauncherPalette

/**
 * Safely hosts a real Android AppWidgetHostView using the Activity context (never Application context),
 * updates AppWidget size options (API 31+ SizeF list + legacy min/max dp bounds) on creation and resize,
 * and isolates inflation errors so one incompatible widget can never crash the panel.
 */
@Composable
fun AppWidgetHostContainer(
    activity: ComponentActivity,
    appWidgetId: Int,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    label: String,
    heightDp: Int,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current

    val widgetInfo = remember(appWidgetId) {
        runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }
    var widthDp by remember(appWidgetId) { mutableStateOf(0) }
    var inflationError by remember(appWidgetId) { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .onSizeChanged { size ->
                val measured = with(density) { size.width.toDp().value.toInt() }
                if (measured > 0 && measured != widthDp) {
                    widthDp = measured
                }
            }
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surface.copy(alpha = 0.90f))
            .border(1.dp, palette.hairline, RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (widgetInfo == null || inflationError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = palette.danger,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = inflationError ?: "${label.ifBlank { "Widget" }} could not be loaded",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .clickable(onClick = onRemove)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Remove broken widget",
                        tint = palette.danger,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.danger
                    )
                }
            }
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                factory = { _ ->
                    // Always pass Activity context so third-party widgets with theme attrs/dialogs inflate cleanly.
                    val container = FrameLayout(activity).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    runCatching {
                        val hostView = appWidgetHost.createView(activity, appWidgetId, widgetInfo).apply {
                            setAppWidget(appWidgetId, widgetInfo)
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        }
                        val initialWidthDp = (widthDp.takeIf { it > 0 }
                            ?: (activity.resources.displayMetrics.widthPixels / activity.resources.displayMetrics.density).toInt() - 40)
                            .coerceAtLeast(120)
                        applyWidgetSizeOptions(
                            hostView = hostView,
                            appWidgetManager = appWidgetManager,
                            appWidgetId = appWidgetId,
                            widthDp = initialWidthDp,
                            heightDp = heightDp
                        )
                        container.addView(hostView)
                    }.onFailure { err ->
                        inflationError = "${label.ifBlank { "Widget" }} failed to render (${err.javaClass.simpleName})"
                    }
                    container
                },
                update = { container ->
                    val hostView = container.getChildAt(0) as? AppWidgetHostView ?: return@AndroidView
                    val resolvedWidthDp = (widthDp.takeIf { it > 0 }
                        ?: (activity.resources.displayMetrics.widthPixels / activity.resources.displayMetrics.density).toInt() - 40)
                        .coerceAtLeast(120)
                    runCatching {
                        applyWidgetSizeOptions(
                            hostView = hostView,
                            appWidgetManager = appWidgetManager,
                            appWidgetId = appWidgetId,
                            widthDp = resolvedWidthDp,
                            heightDp = heightDp
                        )
                    }
                }
            )
        }
    }
}

fun buildAppWidgetOptionsBundle(widthDp: Int, heightDp: Int): Bundle {
    val w = widthDp.coerceAtLeast(80)
    val h = heightDp.coerceAtLeast(60)
    return Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
    }
}

private fun applyWidgetSizeOptions(
    hostView: AppWidgetHostView,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    widthDp: Int,
    heightDp: Int
) {
    val w = widthDp.coerceAtLeast(80)
    val h = heightDp.coerceAtLeast(60)
    val options = buildAppWidgetOptionsBundle(w, h)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val sizes = listOf(SizeF(w.toFloat(), h.toFloat()))
        hostView.updateAppWidgetSize(options, sizes)
    } else {
        @Suppress("DEPRECATION")
        hostView.updateAppWidgetSize(options, w, h, w, h)
    }
    runCatching {
        appWidgetManager.updateAppWidgetOptions(appWidgetId, options)
    }
}
