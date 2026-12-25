# Keep kotlinx.serialization descriptors & serializers
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.blocked.engine.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.blocked.app.data.repository.**$$serializer { *; }
-keepclassmembers class com.blocked.engine.model.** {
    *** Companion;
}
-keepclassmembers class com.blocked.app.data.repository.** {
    *** Companion;
}
-keep @kotlinx.serialization.Serializable class * { *; }

# Keep Room entities, DAOs, and databases
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers class com.blocked.app.data.local.db.*Tuple { *; }
-dontwarn androidx.room.paging.**

# Keep Hilt & WorkManager entry points
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.blocked.app.BlockedApplication
-keep class com.blocked.app.MainActivity
-keep class com.blocked.app.ui.InterventionActivity
-keep class com.blocked.app.engine.BlockedAccessibilityService
-keep class com.blocked.app.engine.BlockedVpnService
-keep class com.blocked.app.engine.BootCompletedReceiver
-keep class com.blocked.app.engine.EngineWatchdogWorker

# DataStore protobuf runtime
-dontwarn androidx.datastore.**

# Preserve source/line info for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
