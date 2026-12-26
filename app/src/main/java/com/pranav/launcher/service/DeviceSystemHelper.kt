package com.pranav.launcher.service

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.app.admin.DevicePolicyManager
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
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.WallpaperContrastState

object DeviceSystemHelper {

    fun tickScrubber(view: View) {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(flag)
    }

    fun tickConfirm(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun tickPopupOpen(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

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

    fun getWallpaperContrast(context: Context): WallpaperContrastState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            return WallpaperContrastState()
        }
        return runCatching {
            val wm = WallpaperManager.getInstance(context)
            val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: return@runCatching WallpaperContrastState()
            val primary = colors.primaryColor
            val luminance = primary.luminance()
            val supportsDarkText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (colors.colorHints and android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
            } else {
                luminance > 0.52f
            }
            WallpaperContrastState(
                isDarkTextPreferred = supportsDarkText,
                accentArgb = colors.secondaryColor?.toArgb(),
                primaryArgb = primary.toArgb()
            )
        }.getOrDefault(WallpaperContrastState())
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

    fun isDeviceAdminEnabled(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        val component = ComponentName(context, PranavDeviceAdminReceiver::class.java)
        return runCatching { dpm.isAdminActive(component) }.getOrDefault(false)
    }

    fun requestDeviceAdmin(context: Context) {
        val component = ComponentName(context, PranavDeviceAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Optional fallback to lock the screen on double-tap when Screen Lock accessibility is off."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @SuppressLint("WrongConstant")
    fun expandNotificationShade(context: Context): Boolean {
        val reflected = runCatching {
            val statusBarService = context.getSystemService("statusbar") ?: return@runCatching false
            val cls = Class.forName("android.app.StatusBarManager")
            val method = cls.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
            true
        }.getOrDefault(false)
        if (reflected) return true
        return PranavAccessibilityService.expandNotifications()
    }

    fun lockScreenOrNotify(context: Context, allowDeviceAdminFallback: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && PranavAccessibilityService.lockScreen()) {
            return
        }
        if (allowDeviceAdminFallback && isDeviceAdminEnabled(context)) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            val locked = runCatching { dpm?.lockNow(); true }.getOrDefault(false)
            if (locked) return
        }
        Toast.makeText(
            context,
            "Enable Screen Lock in Settings → Setup & Smoothness",
            Toast.LENGTH_SHORT
        ).show()
    }

    /** Launches the user's browser for web search — requires ZERO INTERNET permission in Pranav Launcher. */
    fun openWebSearch(context: Context, query: String) {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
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
     * Tries Vivo / iQOO OriginOS 6 / FuntouchOS autostart & background power screens first,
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
