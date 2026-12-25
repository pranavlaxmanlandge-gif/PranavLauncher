package com.pranav.launcher.service

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.pranav.launcher.data.BatteryState

object DeviceSystemHelper {

    fun getBatteryState(context: Context): BatteryState {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatteryState()

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 100
        return BatteryState(percent = percent, isCharging = isCharging)
    }

    fun isDefaultHomeApp(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val target = ComponentName(context, PranavNotificationListenerService::class.java).flattenToString()
        val shortTarget = ComponentName(context, PranavNotificationListenerService::class.java).flattenToShortString()
        return flat.split(':').any { it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true) }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (PranavAccessibilityService.isRunning) return true
        val flat = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val target = ComponentName(context, PranavAccessibilityService::class.java).flattenToString()
        val shortTarget = ComponentName(context, PranavAccessibilityService::class.java).flattenToShortString()
        return flat.split(':').any { it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true) }
    }

    @SuppressLint("WrongConstant")
    fun expandNotificationShade(context: Context): Boolean {
        // First try the standard reflection call with EXPAND_STATUS_BAR permission
        val reflected = runCatching {
            val statusBarService = context.getSystemService("statusbar") ?: return@runCatching false
            val cls = Class.forName("android.app.StatusBarManager")
            val method = cls.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
            true
        }.getOrDefault(false)

        if (reflected) return true
        // Fallback to AccessibilityService if enabled
        return PranavAccessibilityService.expandNotifications()
    }

    fun lockScreenOrNotify(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Toast.makeText(context, "Double-tap lock requires Android 9+", Toast.LENGTH_SHORT).show()
            return
        }
        val locked = PranavAccessibilityService.lockScreen()
        if (!locked) {
            Toast.makeText(
                context,
                "Enable Screen Lock accessibility service in Settings",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openDefaultHomeSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        launchFirstAvailable(context, candidates)
    }

    /**
     * Tries Vivo / iQOO OriginOS / FuntouchOS autostart & background power screens first,
     * falling back cleanly to standard Android battery optimization and app details.
     */
    fun openBatteryOrAutostartSettings(context: Context) {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.vivo.abe",
                    "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"
                )
            ),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        )
        launchFirstAvailable(context, candidates)
    }

    fun openNotificationListenerSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        launchFirstAvailable(context, candidates)
    }

    fun openAccessibilitySettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        launchFirstAvailable(context, candidates)
    }

    fun openClockApp(context: Context) {
        val intent = Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openCalendarApp(context: Context) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALENDAR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied: $text", Toast.LENGTH_SHORT).show()
    }

    private fun launchFirstAvailable(context: Context, intents: List<Intent>) {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
    }
}
