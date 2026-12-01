-keepattributes Signature,InnerClasses,EnclosingMethod,LineNumberTable,SourceFile

-keep class androidx.room.** { *; }
-keep class com.hstudy.app.data.local.AppDatabase_Impl { *; }
-keep class kotlinx.serialization.** { *; }
-keep,includedescriptorclasses class com.hstudy.app.**$$serializer { *; }
-keep class com.hstudy.app.data.backup.BackupHelper$DbBackupEnvelope { *; }
-keep class com.google.firebase.** { *; }

-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
