# Proguard/R8 Rules for Remote Administration Client

-keep class com.example.remoteagent.** { *; }

# Keep all Activity, Service, and BroadcastReceiver classes
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# Keep WebSocket listener
-keep class okhttp3.WebSocketListener { *; }
-keep class okio.** { *; }

# Keep Gson
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapter
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.JsonDeserializer
-keep class * extends com.google.gson.JsonDeserializer
-keep class * implements com.google.gson.JsonSerializer
-keep class * extends com.google.gson.JsonSerializer

# Keep OkHttp3
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keep class okhttp3.** { *; }

# Keep CameraX
-keep class androidx.camera.** { *; }

# Keep Coroutines
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Keep Lifecycle
-keep class androidx.lifecycle.** { *; }

# Keep AndroidX Core
-keep class androidx.core.** { *; }

# Keep view binding
-keep class * extends androidx.viewbinding.ViewBinding { *; }

# Keep enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep methods that are only called via reflection
-keepclassmembers class * {
    *** **(***);
}

# Remove logging in release builds
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}

# Optimize
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*
-optimizationpasses 5
-allowaccessmodification
-dontpreverify

# Verbose
-verbose

# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
