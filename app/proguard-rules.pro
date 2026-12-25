# Preserve Kotlinx Serialization metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.pranav.launcher.**$$serializer { *; }
-keepclassmembers class com.pranav.launcher.** {
    *** Companion;
}
-keepclasseswithmembers class com.pranav.launcher.** {
    kotlinx.serialization.KSerializer serializer(...);
}
