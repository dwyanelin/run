# PureRun R8 / ProGuard configuration
# Full R8 shrinking, obfuscation, and resource shrinking are enabled for Google Play App Bundle
# releases; mapping.txt is uploaded alongside each release for crash de-obfuscation.
-keepattributes *Annotation*, InnerClasses, Signature

# Keep Room database & entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.dwyanelin.run.core.data.local.** { *; }

# Keep Foreground Service component
-keep class com.dwyanelin.run.core.data.location.LocationForegroundService { *; }

# Google Maps SDK for Android
-keep class com.google.android.gms.maps.** { *; }
-dontwarn org.apache.http.**
