# Pikaa AI — Release R8 / ProGuard Rules

# Preserve line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Room Database Entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.pikaa.ai.data.local.** { *; }
-keep class com.pikaa.ai.domain.model.** { *; }

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Kotlinx Serialization (used internally by Firebase AI / Ktor and future DTOs)
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Jetpack DataStore & Preferences
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Firebase AI Logic & App Check
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }

# Google ML Kit On-Device Text Recognition (OCR)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }

# PDFBox Android (PDF Text Extraction)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**

# AndroidX WorkManager & Local Reminder Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.pikaa.ai.data.productivity.** { *; }
-keep class com.pikaa.ai.data.search.** { *; }
-keep class com.pikaa.ai.data.assistant.** { *; }
-dontwarn androidx.work.**

# Android org.json & Standard Android Intents
-keep class org.json.** { *; }
-dontwarn java.lang.invoke.**

# AndroidX Credential Manager & Google Identity (Phase 9 Google Sign-In)
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Jetpack Compose Canvas, Data Charts & Liquid Glass UI Components
-keep class com.pikaa.ai.ui.components.** { *; }

# AndroidX FileProvider (Safe File & Image Sharing)
-keep class androidx.core.content.FileProvider { *; }

# Android Keystore & AES-256-GCM / PBKDF2 Encryption Vault
-keep class com.pikaa.ai.data.security.** { *; }
-keep class javax.crypto.** { *; }
-dontwarn javax.crypto.**

# Phase 9, 10 & Multi-Provider Universal API Router, Auth, Sync, Telemetry & NotificationListenerService
-keep class com.pikaa.ai.data.ai.** { *; }
-keep class com.pikaa.ai.data.preferences.** { *; }
-keep class com.pikaa.ai.data.auth.** { *; }
-keep class com.pikaa.ai.data.sync.** { *; }
-keep class com.pikaa.ai.data.telemetry.** { *; }
-keep class com.pikaa.ai.data.vision.** { *; }
-keep class com.pikaa.ai.data.assistant.PikaaNotificationListenerService { *; }
-keep class * extends android.service.notification.NotificationListenerService { *; }
