# PureRun R8 / ProGuard configuration
# Keep Kotlinx Serialization generated serializers for GitHub Releases updater DTOs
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

# Keep FileProvider & Foreground Service components
-keep class androidx.core.content.FileProvider { *; }
-keep class com.dwyanelin.run.core.data.location.LocationForegroundService { *; }

# Google Maps SDK for Android
-keep class com.google.android.gms.maps.** { *; }
-dontwarn org.apache.http.**
