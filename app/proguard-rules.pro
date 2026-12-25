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
-keep class com.example.domain.model.** { *; }
-keepclassmembers class com.example.domain.model.** {
    public *;
    private *;
}
-keepclassmembers enum com.example.domain.model.** {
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
# AndroidX WorkManager, FCM, Foreground Service & Broadcast Receivers
# ------------------------------------------------------------------------------
-keep class com.example.RelayDoApplication { *; }
-keep class com.example.notifications.PendingTaskReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.notifications.RelayDoFirebaseMessagingService { *; }
-keep class com.example.notifications.RelayDoLiveSyncService { *; }
-keep class com.example.notifications.OverdueNudgeReceiver { *; }
-keep class com.example.notifications.NotificationActionReceiver { *; }
-keep class com.example.notifications.BootRescheduleReceiver { *; }
-keep class com.example.integrations.calendar.CalendarSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.widget.WidgetSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.widget.RelayDoSummaryWidgetProvider { *; }

# Strip verbose/debug/info logs from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# ------------------------------------------------------------------------------
# Kotlin Coroutines & Compose Runtime Safety
# ------------------------------------------------------------------------------
-dontwarn kotlinx.coroutines.debug.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.StringConcatFactory
