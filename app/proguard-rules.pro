# ==============================================================================
# RelayDo — R8 / ProGuard Rules for Production Release Builds
# ==============================================================================

# Preserve stack trace line numbers and generic signatures/annotations
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Keep @androidx.annotation.Keep classes and members intact
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# ------------------------------------------------------------------------------
# Firebase Firestore Models & CustomClassMapper Serialization
# ------------------------------------------------------------------------------
# Firestore uses reflection to map documents to Kotlin data classes and enums.
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.model.** {
    public *;
    private *;
}
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Firestore document mapping annotations
-keep class com.google.firebase.firestore.DocumentId { *; }
-keep class com.google.firebase.firestore.ServerTimestamp { *; }
-keep class com.google.firebase.firestore.IgnoreExtraProperties { *; }
-keep class com.google.firebase.firestore.PropertyName { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.PropertyName *;
}

# ------------------------------------------------------------------------------
# Jetpack Credential Manager & Google Sign-In
# ------------------------------------------------------------------------------
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# ------------------------------------------------------------------------------
# AndroidX WorkManager, Foreground Service & Broadcast Receivers
# ------------------------------------------------------------------------------
-keep class com.example.notifications.PendingTaskReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.notifications.RelayDoLiveSyncService { *; }
-keep class com.example.notifications.OverdueNudgeReceiver { *; }
-keep class com.example.notifications.BackgroundTaskSyncReceiver { *; }
-keep class com.example.notifications.BootRescheduleReceiver { *; }

# ------------------------------------------------------------------------------
# Kotlin Coroutines & Compose Runtime Safety
# ------------------------------------------------------------------------------
-dontwarn kotlinx.coroutines.debug.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.StringConcatFactory
