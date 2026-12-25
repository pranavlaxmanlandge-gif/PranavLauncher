package com.pranav.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pranav.launcher.data.AppEntry
import com.pranav.launcher.data.AppRepository
import com.pranav.launcher.data.IconStyle
import com.pranav.launcher.ui.components.AppIconView
import com.pranav.launcher.ui.theme.LocalLauncherPalette

@Composable
fun HiddenAppsDialog(
    hiddenApps: List<AppEntry>,
    appRepository: AppRepository,
    onUnhide: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hidden Apps (${hiddenApps.size})") },
        text = {
            if (hiddenApps.isEmpty()) {
                Text(
                    text = "No apps are hidden. Long-press any app on the home screen to hide it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(hiddenApps, key = { it.key }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconView(
                                entry = app,
                                appRepository = appRepository,
                                iconStyle = IconStyle.ROUNDED_ICON,
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onUnhide(app.key) }) {
                                Text("Unhide")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
