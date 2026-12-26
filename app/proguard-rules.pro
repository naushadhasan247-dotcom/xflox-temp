# X Flox Release R8/ProGuard Rules
# Complete keep rules for Supabase, Ktor, Kotlinx Serialization, Firebase,
# Agora RTC, AdMob, Unity Ads, Start.io, Credential Manager, Media3, and Play Core
# so Release builds shrink safely with zero startup or runtime crashes.

# Preserve generics, annotations, JavascriptInterface, and readable stack traces
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,SourceFile,LineNumberTable,*Annotation*,JavascriptInterface
-renamesourcefileattribute SourceFile

# =====================================================================
# X Flox Entry Points, Models, DTOs & Enum State Types
# =====================================================================
-keep class com.arshfaris.xflox.XfloxApplication { *; }
-keep class com.arshfaris.xflox.MainActivity { *; }
-keep class com.arshfaris.xflox.notifications.** { *; }
-keep class com.arshfaris.xflox.model.** { *; }
-keep class com.arshfaris.xflox.data.SupabaseSession { *; }
-keep class com.arshfaris.xflox.data.SignUpChallenge { *; }
-keep class com.arshfaris.xflox.data.SignUpChallenge$** { *; }
-keep class com.arshfaris.xflox.data.AuthLoginOutcome { *; }
-keep class com.arshfaris.xflox.data.AuthLoginOutcome$** { *; }
-keep class com.arshfaris.xflox.data.PasswordResetChallenge { *; }
-keep class com.arshfaris.xflox.data.PasswordResetChallenge$** { *; }
-keep class com.arshfaris.xflox.data.MusicAttachment { *; }
-keep class com.arshfaris.xflox.camera.BeatPreset { *; }
-keep class com.arshfaris.xflox.camera.BeatSegment { *; }
-keep class com.arshfaris.xflox.camera.SplitRect { *; }
-keep class com.arshfaris.xflox.camera.TwinCloneStage { *; }
-keep class com.arshfaris.xflox.camera.TwinSplitLayout { *; }
-keep class com.arshfaris.xflox.camera.GreenScreenMode { *; }
-keep class com.arshfaris.xflox.sync.NetworkGenerationTier { *; }
-keep class com.arshfaris.xflox.sync.StreamingProfile { *; }
-keep class com.arshfaris.xflox.media.DevicePerformanceTier { *; }
-keep class com.arshfaris.xflox.media.DevicePerformanceProfile { *; }

# Keep @Keep annotated classes/members and standard enum accessors
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# =====================================================================
# Kotlinx Serialization & Reflection (Supabase + Ktor + DTOs)
# =====================================================================
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.arshfaris.xflox.**$$serializer { *; }
-keepclassmembers class com.arshfaris.xflox.** {
    *** Companion;
}
-keepclasseswithmembers class com.arshfaris.xflox.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.jan.supabase.**$$serializer { *; }
-keepclasseswithmembers class io.github.jan.supabase.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn kotlinx.serialization.**

# =====================================================================
# Supabase & Ktor (ServiceLoader, OkHttp Engine, Postgrest, Storage)
# =====================================================================
-keep class io.github.jan.supabase.** { *; }
-keep class io.ktor.** { *; }
-keep class * implements io.ktor.client.HttpClientEngineContainer
-keepclassmembers class * implements io.ktor.client.HttpClientEngineContainer { *; }
-keepnames class io.ktor.client.engine.okhttp.** { *; }
-keepclassmembers class * implements io.ktor.client.plugins.HttpClientPlugin { *; }
-dontwarn io.github.jan.supabase.**
-dontwarn io.ktor.**
-dontwarn org.slf4j.**

# =====================================================================
# Firebase (Core, Auth, RTDB, Storage, Messaging, Config, AI, AppCheck, Recaptcha)
# =====================================================================
-keep class com.google.firebase.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keep class com.google.android.play.core.integrity.** { *; }
-keep @com.google.firebase.database.IgnoreExtraProperties class * { *; }
-keepclassmembers class * {
    @com.google.firebase.database.PropertyName <fields>;
    @com.google.firebase.database.PropertyName <methods>;
}
-dontwarn com.google.firebase.**
-dontwarn com.google.android.recaptcha.**
-dontwarn com.google.android.gms.tasks.**

# =====================================================================
# AdMob, Unity Ads & Start.io SDKs
# =====================================================================
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-keep class com.unity3d.scar.** { *; }
-keep class com.startapp.** { *; }
-dontwarn com.google.android.gms.ads.**
-dontwarn com.unity3d.**
-dontwarn com.startapp.**

# =====================================================================
# Agora RTC JNI Callbacks (native C++ invokes Java callbacks by name)
# =====================================================================
-keep class io.agora.** { *; }
-dontwarn io.agora.**

# =====================================================================
# Native Google Sign-In, Credential Manager, Biometric, Play Core, Startup
# =====================================================================
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.biometric.** { *; }
-keep class androidx.startup.** { *; }
-keep class * implements androidx.startup.Initializer {
    public <init>();
    *;
}
-keep class com.russhwolf.settings.** { *; }
-keep class io.github.jan.supabase.storage.SupabaseInitializer { *; }
-keep class io.github.jan.supabase.auth.SupabaseInitializer { *; }
-keep class androidx.datastore.** { *; }
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.play.core.** { *; }
-keep class com.cloudinary.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class coil.** { *; }
-keep class androidx.media3.** { *; }
-keep class androidx.camera.** { *; }
-dontwarn com.russhwolf.settings.**
-dontwarn com.google.android.libraries.identity.googleid.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.play.core.**
-dontwarn com.cloudinary.**
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_**

# =====================================================================
# WorkManager Background Reels Prefetch (100-Reels Offline Cache)
# =====================================================================
-keep class com.arshfaris.xflox.media.ReelsPrefetchWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# =====================================================================
# Optional Transitive Dependency Warnings (OkHttp / Okio / TLS)
# =====================================================================
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
