# Xaut Signal Institutional Trading Terminal — R8 Release Hardening & Obfuscation Rules

# Keep class obfuscation enabled without repackaging SDK package-private/manifest classes
-renamesourcefileattribute SourceFile

# Strip verbose, debug, and info logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Preserve raw animated brand assets & drawables referenced via reflection if any
-keep class com.example.R$raw { *; }
-keep class com.example.R$drawable { *; }
-keep class com.example.R$string { *; }

# Keep Firebase initialization providers, AI Logic, App Check, and ComponentRegistrars
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-keep class com.google.firebase.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class com.google.firebase.provider.FirebaseInitProvider { *; }
-keep class com.google.firebase.components.ComponentDiscoveryService { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Keep OkHttp / Kotlin Coroutines / DataStore internals safe under R8 full mode
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
