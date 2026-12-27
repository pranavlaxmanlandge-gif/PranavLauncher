package com.pranav.launcher.ui.ledger

import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranav.launcher.data.LedgerHistoryPoint
import com.pranav.launcher.data.PocketLedgerRepository
import com.pranav.launcher.data.PocketLedgerStatus
import com.pranav.launcher.data.PocketLedgerUiState
import com.pranav.launcher.ui.theme.LocalLauncherPalette

private enum class LedgerChartMode(val label: String) {
    WEALTH_VS_DEBT("Wealth vs Debt"),
    NET_WORTH("Net Worth")
}

/**
 * Locked, read-only Swipe-Left Pocket Ledger Finance Dashboard (Page 2).
 * Displays live INR summary cards (Total Wealth, Total Debt, Net Worth),
 * a smooth native Compose Canvas history chart, last-updated timestamp, and quick launch button.
 */
@Composable
fun PocketLedgerDashboard(
    ledgerState: PocketLedgerUiState,
    useTransparentRoot: Boolean,
    onRefresh: () -> Unit,
    onReturnToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    var chartMode by remember { mutableStateOf(LedgerChartMode.WEALTH_VS_DEBT) }

    val wealthColor = Color(0xFF34D399)
    val debtColor = Color(0xFFFB7185)
    val netColor = palette.accent

    fun openLedgerApp() {
        val opened = PocketLedgerRepository.openPocketLedger(context, ledgerState.matchedPackageName)
        if (!opened) {
            Toast.makeText(context, "Pocket Ledger app is not installed on this device", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (useTransparentRoot) Color.Transparent else palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Minimal header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onReturnToHome() }
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = palette.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Pocket Ledger",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                            color = palette.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Read-only",
                            tint = palette.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "Read-only finance snapshot · INR (₹)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.surface.copy(alpha = 0.85f))
                    .border(1.dp, palette.hairline, CircleShape)
                    .clickable(onClick = onRefresh)
                    .padding(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh summary",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (ledgerState.status) {
                PocketLedgerStatus.LOADING -> {
                    item(key = "ledger_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(palette.surface.copy(alpha = 0.86f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                        }
                    }
                }

                PocketLedgerStatus.NOT_INSTALLED,
                PocketLedgerStatus.NO_SNAPSHOT,
                PocketLedgerStatus.PERMISSION_DENIED,
                PocketLedgerStatus.ERROR -> {
                    item(key = "ledger_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(palette.surface.copy(alpha = 0.88f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(22.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.hairline, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            val keysDiffer = ledgerState.launcherCertHex8 != null &&
                                ledgerState.ledgerCertHex8 != null &&
                                ledgerState.launcherCertHex8 != ledgerState.ledgerCertHex8
                            val keysMatch = ledgerState.launcherCertHex8 != null &&
                                ledgerState.ledgerCertHex8 != null &&
                                ledgerState.launcherCertHex8 == ledgerState.ledgerCertHex8
                            Text(
                                text = when (ledgerState.status) {
                                    PocketLedgerStatus.NOT_INSTALLED -> "Connect Pocket Ledger"
                                    PocketLedgerStatus.NO_SNAPSHOT -> "Open Pocket Ledger Once"
                                    PocketLedgerStatus.PERMISSION_DENIED ->
                                        if (keysDiffer) "Signature Key Mismatch" else "Ledger Access Denied"
                                    else -> "Summary Unavailable"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = ledgerState.message
                                    ?: "Open Pocket Ledger once to publish a read-only INR snapshot to Pranav Launcher.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated.copy(alpha = 0.72f))
                                    .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Provider: content://${ledgerState.expectedAuthority}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                    ),
                                    color = palette.textMuted
                                )
                                if (ledgerState.status == PocketLedgerStatus.PERMISSION_DENIED) {
                                    Text(
                                        text = "Permission: ${ledgerState.expectedPermission}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                        ),
                                        color = palette.textMuted
                                    )
                                }
                                if (!ledgerState.exactError.isNullOrBlank()) {
                                    Text(
                                        text = "Error: ${ledgerState.exactError}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                        ),
                                        color = debtColor
                                    )
                                }
                                if (ledgerState.launcherCertHex8 != null || ledgerState.ledgerCertHex8 != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Launcher SHA-256: ${ledgerState.launcherCertHex8 ?: "unavailable"}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                        ),
                                        color = palette.textSecondary
                                    )
                                    Text(
                                        text = "Pocket Ledger SHA-256: ${ledgerState.ledgerCertHex8 ?: "unavailable"}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                        ),
                                        color = palette.textSecondary
                                    )
                                    if (keysMatch || keysDiffer) {
                                        Text(
                                            text = if (keysMatch) "Status: Certificates match" else "Status: Certificates differ",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (keysMatch) wealthColor else debtColor
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(onClick = ::openLedgerApp) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Pocket Ledger")
                            }
                        }
                    }
                }

                PocketLedgerStatus.LOADED -> {
                    val summary = ledgerState.summary!!

                    // Hero Net Worth Card
                    item(key = "net_worth_card") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(palette.surface.copy(alpha = 0.90f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(22.dp))
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "NET WORTH",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Text(
                                text = PocketLedgerRepository.formatInr(summary.netWorth),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (summary.netWorth >= 0) "Assets minus liabilities" else "Debt exceeds assets",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    // Side-by-side Total Wealth & Total Debt cards
                    item(key = "wealth_debt_row") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SummaryMetricCard(
                                label = "TOTAL WEALTH",
                                amountText = PocketLedgerRepository.formatInr(summary.totalWealth),
                                accentColor = wealthColor,
                                icon = Icons.Rounded.TrendingUp,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricCard(
                                label = "TOTAL DEBT",
                                amountText = PocketLedgerRepository.formatInr(summary.totalDebt),
                                accentColor = debtColor,
                                icon = Icons.Rounded.TrendingDown,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Smooth Native Compose Canvas Financial History Chart
                    item(key = "history_chart_card") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(palette.surface.copy(alpha = 0.90f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(22.dp))
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "HISTORY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LedgerChartMode.entries.forEach { mode ->
                                        val selected = chartMode == mode
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) palette.accent.copy(alpha = 0.18f) else palette.surfaceElevated)
                                                .border(
                                                    1.dp,
                                                    if (selected) palette.accent else palette.hairline,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { chartMode = mode }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (selected) palette.accent else palette.textSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            if (summary.history.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No history points yet — updates as snapshots accrue.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textMuted
                                    )
                                }
                            } else {
                                FinancialHistoryCanvas(
                                    points = summary.history,
                                    mode = chartMode,
                                    wealthColor = wealthColor,
                                    debtColor = debtColor,
                                    netColor = netColor,
                                    gridColor = palette.hairline,
                                    labelColor = palette.textMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                )
                                // Legend row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (chartMode == LedgerChartMode.WEALTH_VS_DEBT) {
                                        LegendDot("Wealth", wealthColor)
                                        LegendDot("Debt", debtColor)
                                    } else {
                                        LegendDot("Net Worth", netColor)
                                    }
                                }
                            }
                        }
                    }

                    // Footer: Last updated + Open Pocket Ledger button
                    item(key = "ledger_footer") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Last updated",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                                Text(
                                    text = summary.lastUpdatedText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(onClick = ::openLedgerApp) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Pocket Ledger")
                            }
                        }
                    }
                }
            }
        }

        // Minimal centered developer credit softly blended above the gesture bar
        val creditText = remember {
            buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        color = Color(0xFF6E6E6E)
                    )
                ) {
                    append("Developed by ")
                }
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFFB5B5B5),
                        letterSpacing = 1.4.sp
                    )
                ) {
                    append("LANDGE")
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = creditText)
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    amountText: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface.copy(alpha = 0.90f))
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        }
        Text(
            text = amountText,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val palette = LocalLauncherPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
    }
}

@Composable
private fun FinancialHistoryCanvas(
    points: List<LedgerHistoryPoint>,
    mode: LedgerChartMode,
    wealthColor: Color,
    debtColor: Color,
    netColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textSizePx = with(density) { 10.sp.toPx() }
    val strokeWidthPx = with(density) { 2.5.dp.toPx() }
    val labelPaint = remember(labelColor, textSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor.toArgb()
            textSize = textSizePx
            textAlign = Paint.Align.RIGHT
        }
    }
    val xLabelPaint = remember(labelColor, textSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor.toArgb()
            textSize = textSizePx
            textAlign = Paint.Align.CENTER
        }
    }

    val allValues = remember(points, mode) {
        if (mode == LedgerChartMode.WEALTH_VS_DEBT) {
            points.flatMap { listOf(it.wealth, it.debt) }
        } else {
            points.map { it.netWorth }
        }
    }
    val rawMin = (allValues.minOrNull() ?: 0.0).let { if (mode == LedgerChartMode.WEALTH_VS_DEBT) minOf(0.0, it) else it }
    val rawMax = allValues.maxOrNull() ?: 1.0
    val pad = ((rawMax - rawMin).coerceAtLeast(1.0)) * 0.12
    val minVal = if (mode == LedgerChartMode.WEALTH_VS_DEBT && rawMin == 0.0) 0.0 else rawMin - pad
    val maxVal = rawMax + pad
    val range = (maxVal - minVal).coerceAtLeast(1.0)

    Canvas(modifier = modifier) {
        val leftPad = with(density) { 50.dp.toPx() }
        val rightPad = with(density) { 10.dp.toPx() }
        val topPad = with(density) { 10.dp.toPx() }
        val bottomPad = with(density) { 26.dp.toPx() }

        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        // Horizontal gridlines & compact INR Y-axis labels
        val gridSteps = 4
        for (i in 0..gridSteps) {
            val fraction = i.toFloat() / gridSteps.toFloat()
            val y = topPad + plotH * fraction
            val value = maxVal - range * fraction
            drawLine(
                color = gridColor.copy(alpha = 0.65f),
                start = Offset(leftPad, y),
                end = Offset(leftPad + plotW, y),
                strokeWidth = 1f,
                pathEffect = if (i == gridSteps) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
            drawContext.canvas.nativeCanvas.drawText(
                PocketLedgerRepository.formatCompactInr(value),
                leftPad - with(density) { 6.dp.toPx() },
                y + textSizePx * 0.35f,
                labelPaint
            )
        }

        fun xFor(idx: Int): Float = if (points.size <= 1) {
            leftPad + plotW / 2f
        } else {
            leftPad + plotW * (idx.toFloat() / (points.size - 1).toFloat())
        }

        fun yFor(value: Double): Float {
            val norm = ((value - minVal) / range).toFloat().coerceIn(0f, 1f)
            return topPad + plotH * (1f - norm)
        }

        fun drawSeries(values: List<Double>, color: Color, fillArea: Boolean, dashed: Boolean = false) {
            if (values.isEmpty()) return
            val coords = values.mapIndexed { idx, v -> Offset(xFor(idx), yFor(v)) }
            if (coords.size == 1) {
                drawCircle(color = color, radius = strokeWidthPx * 2.2f, center = coords.first())
                return
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.lastIndex) {
                    val p0 = coords[i]
                    val p1 = coords[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }

            if (fillArea) {
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, topPad + plotH)
                    lineTo(coords.first().x, topPad + plotH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.24f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + plotH
                    )
                )
            }

            drawPath(
                path = linePath,
                color = color,
                style = Stroke(
                    width = strokeWidthPx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) else null
                )
            )
            // Subtle endpoint dot highlighting latest snapshot
            drawCircle(color = color, radius = strokeWidthPx * 1.7f, center = coords.last())
        }

        if (mode == LedgerChartMode.WEALTH_VS_DEBT) {
            drawSeries(points.map { it.wealth }, wealthColor, fillArea = true)
            drawSeries(points.map { it.debt }, debtColor, fillArea = false, dashed = true)
        } else {
            drawSeries(points.map { it.netWorth }, netColor, fillArea = true)
        }

        // X-axis date ticks (up to 4 evenly spaced)
        val tickIndices = when {
            points.size <= 1 -> listOf(0)
            points.size <= 4 -> points.indices.toList()
            else -> listOf(0, points.size / 3, (points.size * 2) / 3, points.lastIndex).distinct()
        }
        for (idx in tickIndices) {
            val label = points[idx].label
            if (label.isNotBlank()) {
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    xFor(idx),
                    size.height - with(density) { 4.dp.toPx() },
                    xLabelPaint
                )
            }
        }
    }
}
