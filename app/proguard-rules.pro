# PureRun R8 / ProGuard configuration
# Preserve symbol names while retaining R8 dead-code shrinking and resource shrinking.
# PureRun is an open-source public repository; disabling identifier obfuscation prevents
# Google Play Protect static DEX heuristics from flagging sideloaded releases as obfuscated malware.
-dontobfuscate

# Keep Kotlinx Serialization generated serializers for GitHub Releases metadata DTOs
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.dwyanelin.run.core.data.updater.GitHubReleaseDto** { *; }
-keep class com.dwyanelin.run.core.data.updater.GitHubAssetDto** { *; }

# Keep Room database & entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.dwyanelin.run.core.data.local.** { *; }

# Keep Foreground Service component
-keep class com.dwyanelin.run.core.data.location.LocationForegroundService { *; }

# Google Maps SDK for Android
-keep class com.google.android.gms.maps.** { *; }
-dontwarn org.apache.http.**
