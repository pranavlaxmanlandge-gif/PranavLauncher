package com.pranav.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@Composable
fun AppWidgetHostContainer(
    appWidgetId: Int,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    heightDp: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val widgetInfo = remember(appWidgetId) {
        runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface.copy(alpha = 0.85f))
            .border(1.dp, palette.hairline, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (widgetInfo == null) {
            Text(
                text = "Widget unavailable — remove or re-add in Widget Manager",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                factory = { ctx ->
                    val container = FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    runCatching {
                        val hostView = appWidgetHost.createView(ctx, appWidgetId, widgetInfo).apply {
                            setAppWidget(appWidgetId, widgetInfo)
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        }
                        container.addView(hostView)
                    }
                    container
                },
                update = { _ ->
                    // Host view automatically receives live RemoteViews updates via AppWidgetHost.startListening().
                }
            )
        }
    }
}
