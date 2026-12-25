package com.pranav.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@Composable
fun AppIconView(
    entry: AppEntry,
    appRepository: AppRepository,
    iconStyle: IconStyle,
    size: Dp = 38.dp,
    hasNotification: Boolean = false,
    forceShowIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val effectiveStyle = if (forceShowIcon && (iconStyle == IconStyle.TEXT_ONLY || iconStyle == IconStyle.MONOCHROME_DOT)) {
        IconStyle.ROUNDED_ICON
    } else {
        iconStyle
    }

    when (effectiveStyle) {
        IconStyle.TEXT_ONLY -> {
            if (hasNotification) {
                Box(
                    modifier = modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.notificationDot)
                )
            }
        }

        IconStyle.MONOCHROME_DOT -> {
            Box(
                modifier = modifier.size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (hasNotification) 9.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasNotification) palette.notificationDot
                            else palette.textSecondary.copy(alpha = 0.65f)
                        )
                )
            }
        }

        IconStyle.ROUNDED_ICON, IconStyle.GRAYSCALE_ICON -> {
            val initialBitmap = remember(entry.key) { appRepository.getCachedIcon(entry.key) }
            val bitmap by produceState<Bitmap?>(initialValue = initialBitmap, key1 = entry.key) {
                if (value == null) {
                    value = appRepository.loadIconBitmap(entry, targetSizePx = 112)
                }
            }

            val grayscaleFilter = remember(effectiveStyle) {
                if (effectiveStyle == IconStyle.GRAYSCALE_ICON) {
                    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                } else {
                    null
                }
            }

            val shape = RoundedCornerShape(size * 0.28f)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(palette.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = entry.displayName,
                        contentScale = ContentScale.Crop,
                        colorFilter = grayscaleFilter,
                        modifier = Modifier.size(size)
                    )
                }
            }
        }
    }
}
