# Pranav Launcher

A minimalist, ultra-smooth Niagara-style Android home screen launcher built in **native Kotlin + Jetpack Compose + Material 3**.

- **Package ID:** `com.pranav.launcher`
- **SDK:** `minSdk 26` · `targetSdk 35` · `compileSdk 35`
- **Privacy:** 100% offline — **NO `INTERNET` permission** (explicitly stripped via `tools:node="remove"`), no ads, no analytics, no paywalls, no subscriptions.

## Features

1. **Home Screen & A–Z Wave Scroller**
   - Registers as a default Android `HOME` app (`HOME` + `DEFAULT` intent filters).
   - Minimalist header with Clock, Day, Date, and subtle live Battery indicator.
   - Unlimited vertical Favorites list with add/remove and smooth **drag-to-reorder**.
   - Hardware-accelerated (`graphicsLayer`) **A–Z Alphabet Wave Scroller** with Gaussian wave animation, floating letter indicator, and subtle haptic ticks (plus **Left-handed mode** in Settings).
   - Live `PackageChangeReceiver` automatically updates installed, updated, and uninstalled apps.

2. **Unlimited Widget Stack & Built-in Minimalist Widgets**
   - Android `AppWidgetHost` + `AppWidgetManager` integration inside a horizontal pager with **unlimited** standard Android widgets, smooth pager indicator, reorder, height resize, and remove controls.
   - Built-in minimalist cards: **Minimal Clock & Date**, **Quick Note** (tap to edit, persisted locally), and **Tap Counter** (`+1` / `-1` / reset).

3. **Smart Pop-Up Folders & App Customization**
   - **Long-press** or **swipe right** on any favorite app to open its Pop-Up Folder with grouped apps and quick shortcuts (Favorite, Rename, Folder, Hide, App Info, Uninstall).
   - Full app renaming (custom labels) and app hiding (restorable in Settings → Hidden Apps).
   - Icon styles: **Text only**, **Minimal monochrome dots**, **Rounded app icons**, and **Grayscale icons**.

4. **Universal Instant Search & Inline Notifications**
   - Pull/swipe up (or tap Search) for instant **fuzzy app search** + live pure-Kotlin **inline calculator** (e.g., `450*12` → `= 5,400`, tap to copy).
   - Optional on-device `NotificationListenerService` displaying a subtle dot + 1-line notification preview directly beneath app names.

5. **Gestures, Themes, OriginOS Tips & JSON Backup**
   - Swipe down at the top to expand the Android notification shade; double-tap empty space to lock the screen (optional `AccessibilityService`).
   - 4 Themes: **Pure Black (AMOLED)**, **Dark Slate**, **Crisp Light**, and **High-Contrast Grayscale**.
   - Adjustable font scale, list spacing, and top widget padding.
   - **Settings → Device Tips** includes quick buttons for Default Home App and Vivo/OriginOS Battery/Autostart settings.
   - **JSON Backup & Restore** via Android Storage Access Framework (no storage permissions required).

## Architecture

```text
app/src/main/java/com/pranav/launcher/
├── PranavLauncherApp.kt
├── MainActivity.kt
├── LauncherViewModel.kt
├── data/
│   ├── Models.kt
│   ├── PreferencesRepository.kt
│   ├── AppRepository.kt
│   ├── BackupManager.kt
│   └── Calculator.kt
├── service/
│   ├── PackageChangeReceiver.kt
│   ├── PranavNotificationListenerService.kt
│   ├── PranavAccessibilityService.kt
│   └── DeviceSystemHelper.kt
└── ui/
    ├── theme/LauncherTheme.kt
    ├── components/
    │   ├── AppIconView.kt
    │   ├── AlphabetWaveScroller.kt
    │   └── PopupFolderDialog.kt
    ├── widgets/
    │   ├── WidgetStack.kt
    │   ├── BuiltInWidgets.kt
    │   └── AppWidgetHostContainer.kt
    ├── home/
    │   ├── HomeHeader.kt
    │   ├── HomeScreen.kt
    │   └── SearchSheet.kt
    └── settings/
        ├── SettingsScreen.kt
        ├── WidgetManagerDialog.kt
        └── HiddenAppsDialog.kt
```

## Build Locally or via GitHub Actions

- **Locally:**
  ```bash
  ./gradlew assembleDebug --stacktrace
  ```
  Output APK: `app/build/outputs/apk/debug/app-debug.apk`

- **GitHub Actions:**
  Push this folder to a GitHub repository. The included `.github/workflows/build-apk.yml` workflow builds with Java 21 + Gradle wrapper, verifies no `INTERNET` permission exists in the merged manifest, and uploads the `PranavLauncher-debug-apk` artifact.
