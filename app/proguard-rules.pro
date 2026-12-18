# =====================================================================
# NetShield Gaming — R8 / ProGuard Optimization & Keep Rules
# Developer: AzeitaoDEV
# =====================================================================

# Preserve readable stack traces without leaking original filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep AndroidManifest entry points (Activity, Foreground Service & Boot Receiver)
-keep public class com.example.MainActivity { *; }
-keep public class com.example.monitor.GameAutomationService { *; }
-keep public class com.example.monitor.BootCompletedReceiver { *; }

# Keep ViewModel constructors instantiated via reflection by viewModel()
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# Keep Kotlin metadata needed by Compose, Lifecycle, and Navigation
-keep class kotlin.Metadata { *; }
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Keep DataStore Preferences & Protobuf Lite generated models
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Keep Kotlin Coroutines MainDispatcher & ExceptionHandler service loaders
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Strip verbose debug logs in Release builds (keep warnings/errors)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
