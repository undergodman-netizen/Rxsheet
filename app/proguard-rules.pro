# Preserve line numbers for stack traces
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*

# Kotlinx Serialization (type-safe Navigation routes & :data DTOs)
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class com.example.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.ui.navigation.**$$serializer { *; }

-keepclassmembers class com.example.data.repository.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.data.repository.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.data.repository.**$$serializer { *; }

# Room entities, DAOs & database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Fts4 class * { *; }

# WorkManager workers instantiated via reflection
-keep public class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
