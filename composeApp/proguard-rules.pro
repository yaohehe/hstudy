-keepattributes Signature,InnerClasses,EnclosingMethod,LineNumberTable,SourceFile

-keep class androidx.room.** { *; }
-keep class com.hstudy.app.data.local.AppDatabase_Impl { *; }
-keep class kotlinx.serialization.** { *; }
-keep,includedescriptorclasses class com.hstudy.app.**$$serializer { *; }
-keep class com.hstudy.app.data.backup.BackupHelper$DbBackupEnvelope { *; }
-keep class com.google.firebase.** { *; }

-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler

# v3.3.6：关闭 R8 改名，保留 shrink 与优化。
# 实测依据（2026-12，本仓库）：
# - 应用没有按名字反射（无 Class.forName / getDeclaredMethod / getDeclaredField / getDeclaredConstructor）、
#   没有 JNI、没有 @Keep、没有基于类名的分支：混淆不保护任何东西，也没有任何功能依赖「名字是混淆的」。
# - 收益：堆栈无需 mapping 即可读。代价：APK +1.14%（11,506,199 -> 11,637,544），
#   应用自身约 1164 个类从短包恢复为原名、内部结构可读。
# 不成立的预期（同样实测）：它不会让 minified 包跑通插桩——那需要对测试触及的类同时放弃改名与 shrink。
#   只关改名仍崩在 androidx.tracing.Trace（被 shrink 掉）；再叠加库与测试侧 keep，
#   仍缺「只被测试用到的应用类」（FixedAppClock / DbTransactionRunner / ScheduleRepository 等），
#   且体积涨到 +18.19%。因此 minified 包的用例级证据仍由 debug 包承担，minified 包由 Robo 冒烟覆盖。
-dontobfuscate
