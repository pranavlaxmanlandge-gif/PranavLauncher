package com.pranav.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pranav.launcher.ui.theme.LocalLauncherPalette

/**
 * Clean, lightweight Setup & Smoothness checklist (Vivo / OriginOS ready).
 * Only keeps Default Home, Screen Time Usage Access, and Battery/Autostart settings.
 */
@Composable
fun SetupChecklistCard(
    isDefaultHome: Boolean,
    hasUsageAccess: Boolean,
    onSetDefaultHome: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenBatteryAutostart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "SETUP & SMOOTHNESS",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
        ) {
            ChecklistRow(
                done = isDefaultHome,
                title = "Default Home App",
                subtitle = if (isDefaultHome) "Active default launcher & shortcuts enabled" else "Required for Home button & app shortcuts",
                onClick = onSetDefaultHome
            )
            HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
            ChecklistRow(
                done = hasUsageAccess,
                title = "Usage Access (Screen Time)",
                subtitle = if (hasUsageAccess) "Today's screen time active in Home Header" else "Optional — shows today's screen time on Home",
                onClick = onOpenUsageAccess
            )
            HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(horizontal = 16.dp))
            ChecklistRow(
                done = false,
                neutral = true,
                title = "Battery / Autostart Settings",
                subtitle = "Keep launcher responsive on Vivo / OriginOS",
                onClick = onOpenBatteryAutostart
            )
        }
    }
}

@Composable
private fun ChecklistRow(
    done: Boolean,
    neutral: Boolean = false,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    when {
                        done -> palette.accent.copy(alpha = 0.2f)
                        neutral -> palette.surfaceElevated
                        else -> palette.hairline.copy(alpha = 0.7f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                contentDescription = null,
                tint = if (done) palette.accent else palette.textMuted,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (done) FontWeight.Medium else FontWeight.Normal
                ),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
