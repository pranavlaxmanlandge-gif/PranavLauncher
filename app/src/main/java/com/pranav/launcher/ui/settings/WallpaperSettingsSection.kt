package com.pranav.launcher.ui.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

@Composable
fun WallpaperSettingsScreen(
    customWallpaper: ImageBitmap?,
    useCustomWallpaper: Boolean,
    showWallpaperBehindHome: Boolean,
    dimAlpha: Float,
    blurDp: Float,
    onPickApplyInLauncher: (Uri) -> Unit,
    onPickSetAsSystem: (Uri) -> Unit,
    onToggleShowSystemWallpaper: (Boolean) -> Unit,
    onDimAlphaChange: (Float) -> Unit,
    onBlurDpChange: (Float) -> Unit,
    onResetToDefault: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var pendingMode by remember { mutableStateOf("launcher") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (pendingMode == "launcher") {
                onPickApplyInLauncher(uri)
            } else {
                onPickSetAsSystem(uri)
            }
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
            Text("Wallpaper", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Live Preview Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (useCustomWallpaper && customWallpaper != null) {
                        Image(
                            bitmap = customWallpaper,
                            contentDescription = "Wallpaper preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = dimAlpha))
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("10:24", style = MaterialTheme.typography.displayLarge, color = Color.White)
                            Text("Pranav Launcher Preview", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(34.dp))
                            Text(
                                text = if (showWallpaperBehindHome) "Using System Wallpaper" else "Solid Theme Background",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }

            // Pick from Gallery (Modern Android Photo Picker — zero broad storage permissions)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("CHOOSE IMAGE FROM GALLERY", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Button(
                        onClick = {
                            pendingMode = "launcher"
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Apply inside Pranav Launcher only")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingMode = "system"
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set as System Home Screen Wallpaper")
                    }
                    Text(
                        text = "Launcher-only wallpapers are stored privately in app filesDir and never need storage permissions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            // Dim & Blur controls
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleShowSystemWallpaper(!showWallpaperBehindHome) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show wallpaper behind Home & Widgets", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            Text("Blends system or custom wallpaper on both pages", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(checked = showWallpaperBehindHome, onCheckedChange = onToggleShowSystemWallpaper)
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Dim / Contrast Overlay", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("${(dimAlpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                        Slider(value = dimAlpha, onValueChange = onDimAlphaChange, valueRange = 0f..0.8f)
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Blur", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("${blurDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                        Slider(value = blurDp, onValueChange = onBlurDpChange, valueRange = 0f..25f)
                    }
                }
            }

            // Reset button
            item {
                OutlinedButton(
                    onClick = onResetToDefault,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reset to System Default", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
