package com.pranav.launcher.data

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ScreenTimeHelper {

    fun hasUsageAccessPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Computes today's total screen-on foreground app usage from local midnight to now using UsageEvents.
     * More accurate than daily bucket totals on OEM skins like Vivo OriginOS.
     */
    suspend fun loadTodayScreenTime(context: Context): ScreenTimeState = withContext(Dispatchers.IO) {
        if (!hasUsageAccessPermission(context)) {
            return@withContext ScreenTimeState(hasPermission = false, totalMillis = 0L, formattedText = "")
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext ScreenTimeState(hasPermission = true, totalMillis = 0L, formattedText = "0m")

        val zone = ZoneId.systemDefault()
        val startMillis = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMillis = System.currentTimeMillis()
        if (nowMillis <= startMillis) {
            return@withContext ScreenTimeState(hasPermission = true, totalMillis = 0L, formattedText = "0m")
        }

        val totalMs = runCatching {
            val events = usm.queryEvents(startMillis, nowMillis)
            val event = UsageEvents.Event()
            val activeStarts = HashMap<String, Long>()
            var accumulated = 0L

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg == context.packageName) continue
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (pkg !in activeStarts) {
                            activeStarts[pkg] = event.timeStamp
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val started = activeStarts.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            accumulated += (event.timeStamp - started)
                        }
                    }
                }
            }
            // Add any currently open foreground session
            for ((_, started) in activeStarts) {
                if (nowMillis > started) {
                    accumulated += (nowMillis - started)
                }
            }
            accumulated.coerceIn(0L, nowMillis - startMillis)
        }.getOrDefault(0L)

        ScreenTimeState(
            hasPermission = true,
            totalMillis = totalMs,
            formattedText = formatDuration(totalMs)
        )
    }

    fun loadNextAlarm(context: Context, use24HourClock: Boolean): NextAlarmInfo? {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val next = runCatching { alarmManager.nextAlarmClock }.getOrNull() ?: return null
        val now = System.currentTimeMillis()
        if (next.triggerTime <= now) return null

        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(next.triggerTime).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val fmt = DateTimeFormatter.ofPattern(
            if (use24HourClock) "HH:mm" else "h:mm a",
            Locale.getDefault()
        )
        val dayFmt = DateTimeFormatter.ofPattern(
            if (use24HourClock) "EEE HH:mm" else "EEE h:mm a",
            Locale.getDefault()
        )
        val text = if (zdt.toLocalDate() == today) zdt.format(fmt) else zdt.format(dayFmt)
        return NextAlarmInfo(timeText = text, triggerTimeMillis = next.triggerTime)
    }

    private fun formatDuration(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }
}
