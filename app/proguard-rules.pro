# HonorFlashOptimizer ProGuard Rules

# Keep LSPosed module entry point
-keep class com.honor.flashoptimizer.HonorFlashOptimizerModule { *; }

# Keep engine and data classes
-keep class com.honor.flashoptimizer.FlashOptimizerEngine { *; }
-keep class com.honor.flashoptimizer.OptimizationResult { *; }
-keep class com.honor.flashoptimizer.OptimizationStatus { *; }

# Keep activities and services
-keep class com.honor.flashoptimizer.MainActivity { *; }
-keep class com.honor.flashoptimizer.SettingsActivity { *; }
-keep class com.honor.flashoptimizer.OptimizeService { *; }
-keep class com.honor.flashoptimizer.BootReceiver { *; }

# Keep Xposed annotations
-keepattributes *Annotation*

# Don't obfuscate resource references
-keepclassmembers class **.R$* {
    public static <fields>;
}

# Keep Parcelable implementations
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep enum values
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}