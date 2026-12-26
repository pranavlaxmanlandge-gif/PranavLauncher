package com.pranav.launcher.data

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CalendarHelper {

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Reads the next upcoming calendar event (if READ_CALENDAR permission is granted),
     * otherwise falls back cleanly to the next scheduled system alarm (needs zero permissions!).
     */
    suspend fun loadNextHeaderEvent(
        context: Context,
        use24HourClock: Boolean
    ): HeaderEventInfo? = withContext(Dispatchers.IO) {
        val timeFmt = DateTimeFormatter.ofPattern(
            if (use24HourClock) "HH:mm" else "h:mm a",
            Locale.getDefault()
        )
        val dayTimeFmt = DateTimeFormatter.ofPattern(
            if (use24HourClock) "EEE HH:mm" else "EEE h:mm a",
            Locale.getDefault()
        )
        val now = System.currentTimeMillis()
        val windowEnd = now + 48L * 60L * 60L * 1000L

        // 1. Optional local Calendar next event
        if (hasCalendarPermission(context)) {
            val event = runCatching {
                val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
                ContentUris.appendId(uriBuilder, now)
                ContentUris.appendId(uriBuilder, windowEnd)
                val projection = arrayOf(
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.ALL_DAY
                )
                context.contentResolver.query(
                    uriBuilder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val title = cursor.getString(0)?.trim().orEmpty()
                        val begin = cursor.getLong(1)
                        val allDay = cursor.getInt(2) == 1
                        if (title.isNotEmpty()) {
                            val zdt = Instant.ofEpochMilli(begin).atZone(ZoneId.systemDefault())
                            val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
                            val whenText = when {
                                allDay && zdt.toLocalDate() == today -> "Today · All day"
                                allDay -> "Tomorrow · All day"
                                zdt.toLocalDate() == today -> zdt.format(timeFmt)
                                else -> zdt.format(dayTimeFmt)
                            }
                            HeaderEventInfo(
                                label = title,
                                subtitle = whenText,
                                isCalendarEvent = true,
                                startTimeMillis = begin
                            )
                        } else null
                    } else null
                }
            }.getOrNull()
            if (event != null) return@withContext event
        }

        // 2. Fallback: Next scheduled system alarm (no permission needed!)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val nextAlarm = runCatching { alarmManager?.nextAlarmClock }.getOrNull()
        if (nextAlarm != null && nextAlarm.triggerTime > now) {
            val zdt = Instant.ofEpochMilli(nextAlarm.triggerTime).atZone(ZoneId.systemDefault())
            val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
            val whenText = if (zdt.toLocalDate() == today) {
                zdt.format(timeFmt)
            } else {
                zdt.format(dayTimeFmt)
            }
            return@withContext HeaderEventInfo(
                label = "Alarm",
                subtitle = whenText,
                isCalendarEvent = false,
                startTimeMillis = nextAlarm.triggerTime
            )
        }

        null
    }
}
