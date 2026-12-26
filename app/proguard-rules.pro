# Preserve Kotlinx Serialization metadata & generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.pranav.launcher.**$$serializer { *; }
-keepclassmembers class com.pranav.launcher.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.pranav.launcher.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.pranav.launcher.** { *; }

# Keep AndroidManifest entry points (Activity, Services, Receivers)
-keep class com.pranav.launcher.PranavLauncherApp { *; }
-keep class com.pranav.launcher.MainActivity { *; }
-keep class com.pranav.launcher.service.PranavNotificationListenerService { *; }
-keep class com.pranav.launcher.service.PranavAccessibilityService { *; }
-keep class com.pranav.launcher.service.PranavDeviceAdminReceiver { *; }
-keep class com.pranav.launcher.service.PackageChangeReceiver { *; }

# Preserve reflection target used for expanding notification shade safely
-keepclassmembers class android.app.StatusBarManager {
    public void expandNotificationsPanel();
}

# Preserve DataStore protobuf & Coroutines runtime internals
-dontwarn androidx.datastore.**
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
