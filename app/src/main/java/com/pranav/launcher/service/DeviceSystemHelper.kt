package com.pranav.launcher.service

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import com.pranav.launcher.data.BatteryState
import com.pranav.launcher.data.WallpaperContrastState

object DeviceSystemHelper {

    @Volatile
    private var flashlightOn: Boolean = false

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

    @SuppressLint("WrongConstant")
    fun expandNotificationShade(context: Context): Boolean {
        return runCatching {
            val statusBarService = context.getSystemService("statusbar") ?: return@runCatching false
            val cls = Class.forName("android.app.StatusBarManager")
            val method = cls.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
            true
        }.getOrDefault(false)
    }

    /** Toggles device torch via CameraManager — requires NO CAMERA permission on Android 6+. */
    fun toggleFlashlight(context: Context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        runCatching {
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                Toast.makeText(context, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
                return
            }
            val next = !flashlightOn
            cm.setTorchMode(cameraId, next)
            flashlightOn = next
            Toast.makeText(context, if (next) "Flashlight ON" else "Flashlight OFF", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, "Unable to toggle flashlight", Toast.LENGTH_SHORT).show()
        }
    }

    fun openCamera(context: Context) {
        val candidates = listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )
        launchFirstAvailable(context, candidates)
    }

    fun openDialer(context: Context) {
        launchFirstAvailable(context, listOf(Intent(Intent.ACTION_DIAL)))
    }

    fun openCalculator(context: Context) {
        val candidates = listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR),
            Intent().setPackage("com.google.android.calculator"),
            Intent().setPackage("com.android.calculator2"),
            Intent().setPackage("com.vivo.calculator")
        )
        val launched = launchFirstAvailable(context, candidates)
        if (!launched) {
            Toast.makeText(context, "No Calculator app found", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWebSearch(context: Context, query: String) {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDefaultHomeSettings(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
                Intent(Settings.ACTION_HOME_SETTINGS),
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        )
    }

    fun openBatterySettings(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        )
    }

    fun openBatteryOrAutostartSettings(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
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
        )
    }

    fun openUsageAccessSettings(context: Context) {
        launchFirstAvailable(
            context,
            listOf(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        )
    }

    fun openDigitalWellbeingOrUsage(context: Context) {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.google.android.apps.wellbeing",
                    "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"
                )
            ),
            Intent().setPackage("com.google.android.apps.wellbeing"),
            Intent().setPackage("com.vivo.wellbeing"),
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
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

    private fun launchFirstAvailable(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
    }
}
